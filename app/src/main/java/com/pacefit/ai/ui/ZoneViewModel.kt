package com.pacefit.ai.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pacefit.ai.PaceFitApplication
import com.pacefit.ai.data.RemoteError
import com.pacefit.ai.data.ZoneCell
import com.pacefit.ai.data.ZoneRank
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

data class ZoneUiState(
    val loaded: Boolean = false,
    val busy: Boolean = false,
    val cells: List<ZoneCell> = emptyList(),
    val ranking: List<ZoneRank> = emptyList(),
    val pending: Int = 0,
    val message: String? = null,
    val error: String? = null,
)

class ZoneViewModel(application: Application) : AndroidViewModel(application) {
    private val app get() = getApplication<PaceFitApplication>()
    private val repository get() = app.remoteRepository
    val configured get() = repository.configured
    val session = repository.session
    private val mutable = MutableStateFlow(ZoneUiState())
    val state = mutable.asStateFlow()

    init {
        viewModelScope.launch {
            app.initialization.join()
            mutable.update { it.copy(loaded = true) }
        }
        viewModelScope.launch {
            session.map { it?.userId }.distinctUntilChanged().collectLatest { owner ->
                mutable.value = ZoneUiState(loaded = true)
                if (owner != null) app.localRepository.pendingZones(owner).collect { count ->
                    mutable.update { it.copy(pending = count) }
                }
            }
        }
    }

    fun refresh(share: Boolean = false) {
        val owner = session.value?.userId
        if (owner == null) {
            mutable.update { it.copy(error = "Inicia sesión para competir por zonas.", message = null) }
            return
        }
        if (state.value.busy) return
        mutable.update { it.copy(busy = true, error = null, message = null) }
        viewModelScope.launch {
            try {
                val cells = if (share) repository.flushZones(owner) else repository.zoneOwners()
                val ranking = repository.zoneRanking()
                if (session.value?.userId != owner) return@launch
                mutable.update { it.copy(cells = cells, ranking = ranking, busy = false,
                    message = if (cells.isEmpty() && ranking.isEmpty()) "Todavía no hay metros registrados esta semana." else null) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (session.value?.userId != owner) return@launch
                mutable.update { it.copy(busy = false,
                    error = when {
                        error is RemoteError && error.status == 404 ->
                            "Zonas aún no está disponible en el servidor. Los metros pendientes siguen guardados en el teléfono."
                        error is RemoteError -> error.message
                        else -> "No se pudieron actualizar las zonas. Revisa tu conexión e inténtalo de nuevo."
                    }) }
            }
        }
    }

    fun dismiss() = mutable.update { it.copy(message = null, error = null) }
}
