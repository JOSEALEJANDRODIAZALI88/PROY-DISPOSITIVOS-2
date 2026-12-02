package com.pacefit.ai.ui

import android.app.Application
import androidx.core.net.toUri
import androidx.lifecycle.*
import com.pacefit.ai.PaceFitApplication
import com.pacefit.ai.data.*
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CloudUiState(val loaded: Boolean = false, val busy: Boolean = false, val critical: Boolean = false,
    val message: String? = null, val error: String? = null, val entries: List<SharedCityEntry> = emptyList(),
    val more: Boolean = true, val verificationEmail: String? = null,
    val recoveryNeeded: Boolean = false, val publicName: String? = null,
    val loadingFeed: Boolean = false, val feedError: String? = null,
    val socialProfile: SocialProfile? = null, val profileOwnerId: String? = null, val isProfilePublic: Boolean? = null,
    val publicActivity: PublicProfileActivity? = null,
    val avatarUrl: String? = null)

class CloudViewModel(application: Application) : AndroidViewModel(application) {
    private val app get() = getApplication<PaceFitApplication>()
    private val repository get() = app.remoteRepository
    val configured get() = repository.configured
    val session = repository.session
    private val mutable = MutableStateFlow(CloudUiState())
    val state = mutable.asStateFlow()
    private var feedJob: Job? = null
    private var socialFetchJob: Job? = null
    init {
        viewModelScope.launch {
            try {
                app.initialization.join()
                mutable.update { it.copy(loaded = true, recoveryNeeded = app.accountRecoveryError, error = if (app.accountRecoveryError)
                    "No se pudo recuperar la eliminación pendiente. Reintenta la recuperación antes de compartir." else null) }
            }
            catch (_: Exception) { mutable.update { it.copy(loaded = true, error = "No se pudo restaurar la sesión. Reintenta desde Cuenta.") } }
        }
        viewModelScope.launch {
            try {
                app.initialization.join()
                combine(session.map { it?.userId }, app.localRepository.socialProfile) { userId, profile ->
                    profile?.takeIf { it.userId == userId }
                }.distinctUntilChanged().collectLatest { profile ->
                    mutable.update { it.copy(socialProfile = profile) }
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { /* The private avatar preview is optional; never expose another account's photo. */ }
        }
        viewModelScope.launch {
            session.map { it?.userId }.distinctUntilChanged().collectLatest { userId ->
                feedJob?.cancel()
                socialFetchJob?.cancel()
                mutable.update { it.copy(entries = emptyList(), more = true, publicName = null,
                    socialProfile = null, profileOwnerId = userId, isProfilePublic = null,
                    publicActivity = null, avatarUrl = null, loadingFeed = false, feedError = null) }
                if (userId != null) {
                    app.initialization.join()
                    // A row saved on this device must belong to the account now signed in.
                    val local = withContext(Dispatchers.IO) { app.localRepository.socialProfileNow() }
                    if (session.value?.userId == userId)
                        mutable.update { it.copy(socialProfile = local?.takeIf { row -> row.userId == userId }) }
                    socialFetchJob = viewModelScope.launch { fetchPublicActivity(userId) }
                }
            }
        }
    }

    private suspend fun fetchPublicActivity(userId: String) {
        try {
            val name = repository.publicName(userId)
            if (session.value?.userId != userId) return
            mutable.update { it.copy(publicName = name) }
            val activity = repository.publicActivity(userId)
            if (session.value?.userId != userId) return
            mutable.update { it.copy(publicActivity = activity, isProfilePublic = activity != null,
                avatarUrl = if (it.publicActivity?.photoName == activity?.photoName) it.avatarUrl else null) }
            val path = activity?.photoName ?: return
            val url = repository.signedAvatar(path)
            if (session.value?.userId == userId && state.value.publicActivity?.photoName == path)
                mutable.update { it.copy(avatarUrl = url) }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { /* Offline: private features and the local preview remain available. */ }
    }

    /** Refresh the confirmed server visibility and renew the avatar link. */
    fun refreshSocial() {
        val userId = session.value?.userId ?: return
        socialFetchJob?.cancel()
        socialFetchJob = viewModelScope.launch { fetchPublicActivity(userId) }
    }

    fun profilePhotoFile(name: String): File = app.localRepository.profilePhotoFile(name)
    suspend fun communityProfile(userId: String) = repository.publicActivity(userId)
    suspend fun avatarUrl(path: String) = repository.signedAvatar(path)
    fun signIn(email: String, password: String, create: Boolean, consent: Boolean) = action {
        require(!create || consent) { "Confirma que quieres crear una cuenta." }
        val signedIn = repository.signIn(email, password, create)
        if (!signedIn) mutable.update { it.copy(verificationEmail = email.trim(),
            message = "Revisa tu correo e introduce el código de confirmación. No compartas el código.") }
    }
    fun verifyEmail(email: String, code: String) = action {
        repository.verifyEmail(email, code)
        mutable.update { it.copy(verificationEmail = null,
            message = "Correo confirmado.") }
    }
    fun resendConfirmation(email: String) = action {
        repository.resendConfirmation(email)
        mutable.update { it.copy(message = "Solicitud enviada. Revisa también spam; espera antes de pedir otro código.") }
    }
    /** Editing the public name is explicit; the health profile is never sent. */
    fun savePublicName(name: String) = action {
        repository.acceptProfile(name)
        mutable.update { it.copy(message = "Nombre público guardado.", publicName = name.trim()) }
        refreshSocial()
    }
    /** The photo is always imported privately first; upload happens only when the user keeps the public switch on. */
    fun saveProfilePhoto(uri: String, publish: Boolean) = action {
        val userId = session.value?.userId ?: throw RemoteError("Inicia sesión para tener un perfil público.")
        val name = withContext(Dispatchers.IO) { app.localRepository.saveProfilePhoto(userId, uri.toUri()) }
        if (publish) {
            repository.uploadProfilePhoto(app.localRepository.profilePhotoFile(name), true)
            repository.updateSocialVisibility(true, true)
            mutable.update { it.copy(avatarUrl = null) }
            refreshSocial()
        }
        mutable.update { it.copy(message = if (publish) "Foto de perfil guardada y publicada." else "Foto guardada solo en este teléfono.") }
    }
    fun setSocialVisibility(isPublic: Boolean) = action {
        val userId = session.value?.userId ?: throw RemoteError("Inicia sesión para hacer público tu perfil.")
        val photo = state.value.socialProfile?.takeIf { it.userId == userId }?.photoName
        if (isPublic && photo != null) repository.uploadProfilePhoto(app.localRepository.profilePhotoFile(photo), true)
        repository.updateSocialVisibility(isPublic, isPublic && photo != null)
        mutable.update { it.copy(isProfilePublic = isPublic,
            publicActivity = if (isPublic) it.publicActivity else null, avatarUrl = null) }
        refreshSocial()
        val row = withContext(Dispatchers.IO) { app.localRepository.setSocialVisibility(userId, isPublic) }
        mutable.update { it.copy(socialProfile = row, message = if (isPublic) "Tu perfil público ya es visible."
            else "Perfil público ocultado. Tu salud sigue solo en este teléfono.") }
    }
    fun logout() = action(critical = true) { repository.logout(); mutable.update { it.copy(message = "Sesión cerrada en todos los dispositivos.") } }
    fun retryRecovery(onErased: () -> Unit) = action(critical = true) {
        if (repository.restore()) onErased()
        mutable.update { it.copy(message = "Recuperación completada.", recoveryNeeded = false) }
    }
    fun feed(more: Boolean = false) {
        val userId = session.value?.userId ?: return
        if (!state.value.loaded || state.value.critical || feedJob?.isActive == true) return
        val old = if (more) state.value.entries else emptyList()
        mutable.update { it.copy(loadingFeed = true, feedError = null) }
        feedJob = viewModelScope.launch {
            try {
                val entries = repository.feed(old.size)
                if (session.value?.userId == userId && !state.value.critical)
                    mutable.update { it.copy(entries = (old + entries).distinctBy { row -> row.id }, more = entries.size == 100) }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) {
                if (session.value?.userId == userId && !state.value.critical)
                    mutable.update { it.copy(feedError = if (error is RemoteError) error.message else "No se pudieron actualizar las publicaciones. Inténtalo de nuevo.") }
            } finally {
                if (session.value?.userId == userId) mutable.update { it.copy(loadingFeed = false) }
            }
        }
    }
    fun publish(id: String, plogging: Boolean) = action {
        repository.publish(id, plogging, true)
        mutable.update { it.copy(message = "Publicado. Los puntos se calculan en el servidor.") }
    }
    fun resolve(entry: SharedCityEntry) = action {
        repository.resolve(entry.id, !entry.resolved)
        mutable.update { it.copy(entries = it.entries.map { row -> if (row.id == entry.id) row.copy(resolved = !row.resolved) else row }) }
    }
    fun delete(entry: SharedCityEntry) = action {
        repository.deletePublication(entry.id)
        mutable.update { it.copy(entries = it.entries.filterNot { row -> row.id == entry.id }, message = "Publicación y foto eliminadas del servidor.") }
    }
    fun deleteAccount(confirmation: String, onErased: () -> Unit) = action(critical = true) {
        require(confirmation == "ELIMINAR") { "Escribe ELIMINAR exactamente." }
        require(app.activityRepository.unfinished() == null) { "Finaliza primero la actividad para evitar nuevas escrituras." }
        repository.deleteAccount(confirmation)
        onErased()
        mutable.update { CloudUiState(loaded = true, busy = true, critical = true, message = "Cuenta, publicaciones, fotos y datos locales eliminados.") }
    }
    suspend fun photoUrl(path: String) = repository.signedPhoto(path)
    fun dismiss() = mutable.update { it.copy(message = null) }
    private fun action(critical: Boolean = false, block: suspend () -> Unit) {
        if (!state.value.loaded || state.value.busy) return
        if (critical) feedJob?.cancel()
        mutable.update { it.copy(busy = true, critical = critical, error = null) }
        viewModelScope.launch {
            try { block() }
            catch (error: Exception) {
                if (error is CancellationException) throw error
                mutable.update { it.copy(error = if (error is RemoteError || error is IllegalArgumentException)
                    error.message else "No se pudo completar la operación. Tus datos locales se conservan.") }
            } finally { mutable.update { it.copy(busy = false, critical = false) } }
        }
    }
}
