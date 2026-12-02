package com.pacefit.ai.ui

import android.app.Application
import androidx.core.net.toUri
import androidx.lifecycle.*
import com.pacefit.ai.PaceFitApplication
import com.pacefit.ai.data.*
import com.pacefit.ai.domain.*
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class PhotoClassification(val suggestion: PhotoSuggestion? = null, val error: String? = null,
    val showDialog: Boolean = true) {
    val pending get() = suggestion == null && error == null
}

data class CityDraft(val latitude: String = "", val longitude: String = "", val photoUri: String? = null,
    val quantity: WasteQuantity = WasteQuantity.LITTLE, val kind: ReportKind = ReportKind.WASTE,
    val description: String = "", val publishConsent: Boolean = false,
    val classification: PhotoClassification? = null)

data class LocalUiState(val loaded: Boolean = false, val storageError: Boolean = false, val busy: Boolean = false,
    val message: String? = null, val segments: List<TransportSegmentEntity> = emptyList(),
    val plogging: List<PloggingEntity> = emptyList(), val reports: List<UrbanReportEntity> = emptyList(),
    val draft: CityDraft = CityDraft(), val windowSeconds: Int = 30, val windowDraft: String = "30",
    val capturingLocation: Boolean = false, val cityPreferences: CityPreferences = CityPreferences())

/** City drafts and local settings; activity lifecycle and cloud/account have their own VMs. */
class LocalViewModel(application: Application, private val repository: LocalRepository) : AndroidViewModel(application) {
    private val app get() = getApplication<PaceFitApplication>()
    private val mutable = MutableStateFlow(LocalUiState())
    val state = mutable.asStateFlow()
    private var locationJob: Job? = null
    private var photoJob: Job? = null
    private val drafts = mutableMapOf<Boolean, CityDraft>()
    private var draftIsPlogging = true
    init {
        viewModelScope.launch {
            try {
                app.initialization.join()
                repository.initialize()
                val window = repository.windowSeconds()
                mutable.update { it.copy(windowSeconds = window, windowDraft = window.toString()) }
                combine(repository.segments, repository.plogging, repository.reports, repository.cityPreferences) {
                    segments, plogging, reports, preferences ->
                    mutable.update { it.copy(loaded = true, segments = segments, plogging = plogging, reports = reports,
                        cityPreferences = preferences) }
                }.collect()
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                mutable.update { it.copy(storageError = true, message = "No se pudo abrir el almacenamiento. Vuelve a abrir la app.") }
            }
        }
    }
    fun editDraft(draft: CityDraft) {
        if (!state.value.busy) { drafts[draftIsPlogging] = draft; mutable.update { it.copy(draft = draft) } }
    }
    fun openDraft(plogging: Boolean) {
        locationJob?.cancel()
        if (draftIsPlogging != plogging && state.value.draft.classification?.pending == true) closePhotoClassification()
        drafts[draftIsPlogging] = state.value.draft
        draftIsPlogging = plogging
        mutable.update { it.copy(draft = drafts[plogging] ?: CityDraft()) }
    }
    fun clearDrafts() {
        locationJob?.cancel()
        photoJob?.cancel()
        drafts.clear()
        mutable.update { it.copy(draft = CityDraft()) }
    }
    fun saveCityPreferences(setupSeen: Boolean, preference: PhotoAiPreference?) {
        if (!ready()) return
        if (preference?.enabled == false && state.value.draft.classification?.pending == true) closePhotoClassification()
        action { repository.saveCityPreferences(setupSeen, preference) }
    }
    fun selectCityPhoto(uri: String, userId: String?): Boolean {
        if (!ready()) return false
        photoJob?.cancel()
        val plogging = draftIsPlogging
        val draft = state.value.draft.copy(photoUri = uri, publishConsent = false, classification = null)
        if (userId == null || state.value.cityPreferences.photoAi[userId] != true ||
            app.remoteRepository.session.value?.userId != userId) {
            editDraft(draft)
            return false
        }
        val request = PhotoClassification()
        editDraft(draft.copy(classification = request))
        photoJob = viewModelScope.launch {
            val result = try {
                val suggestion = withContext(Dispatchers.IO) {
                    val store = PrivatePhotoStore(app, File(app.cacheDir, "ai-preview"))
                    val name = store.importPhoto(uri.toUri(), PhotoDirectory.REPORTS)
                    try {
                        ensureActive()
                        app.remoteRepository.classify(store.file(PhotoDirectory.REPORTS, name), plogging, userId)
                    } finally { store.delete(PhotoDirectory.REPORTS, name) }
                }
                PhotoClassification(suggestion = suggestion)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                PhotoClassification(error = if (error is RemoteError || error is IllegalArgumentException)
                    error.message ?: "No se pudo clasificar la foto."
                    else "No se pudo preparar la foto. Puedes elegir otra o clasificar manualmente.")
            }
            val current = state.value.draft
            if (current.classification !== request) return@launch
            if (app.remoteRepository.session.value?.userId != userId) {
                editDraft(current.copy(classification = null))
                return@launch
            }
            val suggestion = result.suggestion?.takeUnless { it.unsafe }
            val updated = if (suggestion == null) current else if (plogging) {
                current.copy(quantity = WasteQuantity.valueOf(suggestion.label))
            } else {
                current.copy(kind = ReportKind.valueOf(suggestion.label))
            }
            editDraft(updated.copy(classification = result))
        }
        return true
    }
    fun closePhotoClassification() {
        val draft = state.value.draft
        val result = draft.classification ?: return
        if (result.pending) photoJob?.cancel()
        editDraft(draft.copy(classification = if (result.pending) null else result.copy(showDialog = false)))
    }
    fun editWindow(value: String) { if (!state.value.busy) mutable.update { it.copy(windowDraft = value) } }
    fun saveWindow() {
        val seconds = LocalInput.windowSeconds(state.value.windowDraft)
        if (seconds == null) { showMessage("La ventana debe ser de 15 a 120 segundos."); return }
        action {
            require(app.activityRepository.unfinished() == null) { "Finaliza primero la actividad." }
            repository.saveWindow(seconds)
            mutable.update { it.copy(windowSeconds = seconds, message = "Ajuste guardado.") }
        }
    }
    fun captureLocation() {
        if (!ready() || state.value.capturingLocation) return
        mutable.update { it.copy(capturingLocation = true) }
        locationJob = viewModelScope.launch {
            try {
                val coordinates = captureCoordinates(app)
                editDraft(state.value.draft.copy(latitude = coordinates.latitude.toString(), longitude = coordinates.longitude.toString()))
            } catch (_: TimeoutCancellationException) { showMessage("No se obtuvo GPS preciso en 30 segundos. Puedes escribir las coordenadas.") }
            catch (error: Exception) {
                if (error is CancellationException) throw error
                showMessage("Activa el GPS y el permiso preciso, o escribe las coordenadas.")
            } finally { mutable.update { it.copy(capturingLocation = false) } }
        }
    }
    fun saveCityEntry(plogging: Boolean, publish: Boolean, onSaved: () -> Unit) {
        val draft = state.value.draft
        val coordinates = LocalInput.coordinates(draft.latitude, draft.longitude)
        if (coordinates == null) { showMessage("Escribe coordenadas válidas; se acepta coma decimal."); return }
        val photo = draft.photoUri
        if (photo == null) { showMessage("Selecciona una foto."); return }
        if (draft.classification?.pending == true) return
        action {
            val id = if (plogging) repository.addPlogging(draft.quantity, coordinates, photo.toUri(), true)
                else repository.addReport(draft.kind, draft.description, coordinates, photo.toUri(), true)
            // Local success is durable even if cloud publication fails: retry the SAME id from history.
            drafts[plogging] = CityDraft()
            mutable.update { it.copy(draft = CityDraft()) }
            var message = "Registro guardado en este teléfono."
            if (publish && draft.publishConsent && draft.classification?.suggestion?.unsafe != true) try {
                app.remoteRepository.publish(id, plogging, true)
                message = "Guardado y publicado. Puntos calculados por el servidor."
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                message = "Guardado localmente; no se publicó. Reintenta desde Mis registros con conexión y cuenta."
            }
            showMessage(message); onSaved()
        }
    }
    fun resolveReport(report: UrbanReportEntity) = action { repository.resolveReport(report.id, !report.resolved) }
    fun deleteReport(id: String) = action { repository.deleteReport(id); showMessage("Copia local y foto eliminadas.") }
    fun deletePlogging(id: String) = action { repository.deletePlogging(id); showMessage("Copia local y foto eliminadas.") }
    fun eraseAll(onErased: () -> Unit) = action {
        require(app.activityRepository.unfinished() == null) { "Finaliza primero la actividad." }
        locationJob?.cancelAndJoin()
        repository.eraseAll()
        clearDrafts()
        mutable.value = LocalUiState(loaded = true, busy = true, message = "Datos locales eliminados. La cuenta remota se conserva.")
        onErased()
    }
    fun photoFile(kind: PhotoDirectory, name: String): File = repository.photos.file(kind, name)
    fun showMessage(message: String) = mutable.update { it.copy(message = message) }
    fun dismissMessage() = mutable.update { it.copy(message = null) }
    private fun ready() = state.value.loaded && !state.value.busy && !state.value.storageError
    private fun action(block: suspend () -> Unit) {
        if (!ready()) return
        mutable.update { it.copy(busy = true) }
        viewModelScope.launch {
            try { block() }
            catch (error: Exception) {
                if (error is CancellationException) throw error
                showMessage(if (error is IllegalArgumentException || error is IllegalStateException)
                    error.message ?: "Entrada no válida." else "No se pudo completar el cambio. Reintenta; tus datos no se sustituyen por valores inventados.")
            } finally { mutable.update { it.copy(busy = false) } }
        }
    }
    class Factory(private val application: Application, private val repository: LocalRepository) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(LocalViewModel::class.java))
            @Suppress("UNCHECKED_CAST") return LocalViewModel(application, repository) as T
        }
    }
}
