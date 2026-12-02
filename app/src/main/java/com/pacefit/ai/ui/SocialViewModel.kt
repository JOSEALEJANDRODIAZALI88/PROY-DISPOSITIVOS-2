package com.pacefit.ai.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pacefit.ai.PaceFitApplication
import com.pacefit.ai.data.ActivityRecording
import com.pacefit.ai.data.BlockedUser
import com.pacefit.ai.data.ChatMessage
import com.pacefit.ai.data.NearbyRunner
import com.pacefit.ai.data.RemoteError
import com.pacefit.ai.data.SocialMatch
import com.pacefit.ai.data.SocialRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SocialUiState(
    val loaded: Boolean = false,
    val busy: Boolean = false,
    val nearby: List<NearbyRunner> = emptyList(),
    val incoming: List<SocialRequest> = emptyList(),
    val outgoing: List<SocialRequest> = emptyList(),
    val matches: List<SocialMatch> = emptyList(),
    val blocked: List<BlockedUser> = emptyList(),
    val presence: Boolean = false,
    val activityRunning: Boolean = false,
    val activeMatch: SocialMatch? = null,
    val messages: List<ChatMessage> = emptyList(),
    val messagesBusy: Boolean = false,
    val message: String? = null,
    val error: String? = null,
)

class SocialViewModel(application: Application) : AndroidViewModel(application) {
    private val app get() = getApplication<PaceFitApplication>()
    private val repository get() = app.remoteRepository
    val configured get() = repository.configured
    val session = repository.session
    suspend fun searchProfiles(name: String) = repository.searchPublicProfiles(name)
    suspend fun profileAvatar(path: String) = repository.signedAvatar(path)
    private val mutable = MutableStateFlow(SocialUiState())
    val state = mutable.asStateFlow()
    private var lastLatitude: Double? = null
    private var lastLongitude: Double? = null

    init {
        viewModelScope.launch {
            app.initialization.join()
            val presence = runCatching { app.localRepository.presenceEnabled() }.getOrDefault(false)
            mutable.update { it.copy(loaded = true, presence = presence) }
        }
        viewModelScope.launch {
            ActivityRecording.state.map { it.running }.distinctUntilChanged().collect { running ->
                mutable.update { it.copy(activityRunning = running) }
            }
        }
        viewModelScope.launch {
            session.map { it?.userId }.distinctUntilChanged().collect { userId ->
                if (userId == null) mutable.update {
                    it.copy(nearby = emptyList(), incoming = emptyList(), outgoing = emptyList(),
                        matches = emptyList(), blocked = emptyList(), activeMatch = null, messages = emptyList())
                }
            }
        }
    }

    fun refresh(latitude: Double? = null, longitude: Double? = null) {
        if (session.value == null) {
            mutable.update { it.copy(error = "Inicia sesion para ver corredores y solicitudes.", message = null) }
            return
        }
        lastLatitude = latitude ?: lastLatitude
        lastLongitude = longitude ?: lastLongitude
        if (state.value.busy) return
        mutable.update { it.copy(busy = true, error = null, message = null) }
        viewModelScope.launch {
            try {
                load(lastLatitude, lastLongitude)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                mutable.update { it.copy(error = socialError(error)) }
            } finally {
                mutable.update { it.copy(busy = false) }
            }
        }
    }

    fun setPresence(enabled: Boolean) {
        if (state.value.busy) return
        if (enabled && session.value == null) {
            mutable.update { it.copy(error = "Inicia sesion para compartir tu ubicacion aproximada.") }
            return
        }
        mutable.update { it.copy(busy = true, error = null, message = null) }
        viewModelScope.launch {
            try {
                app.localRepository.setPresenceEnabled(enabled)
                if (!enabled) runCatching { repository.clearRunnerPosition() }
                mutable.update { it.copy(presence = enabled,
                    message = if (enabled) "Visibilidad activada solo mientras la actividad esta en curso."
                    else "Visibilidad desactivada; tu ubicacion dejara de mostrarse.") }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                mutable.update { it.copy(error = socialError(error)) }
            } finally {
                mutable.update { it.copy(busy = false) }
            }
        }
    }

    fun follow(userId: String) = action {
        val result = repository.follow(userId)
        load(lastLatitude, lastLongitude)
        mutable.update { it.copy(message = if (result.status == "MATCHED")
            "Ahora se siguen mutuamente y pueden conversar." else "Solicitud enviada. Ignorar o aceptar no se notifica automaticamente.") }
    }

    fun respond(userId: String, accept: Boolean) = action {
        repository.respondFollow(userId, accept)
        load(lastLatitude, lastLongitude)
        mutable.update { it.copy(message = if (accept) "Solicitud aceptada." else "Solicitud ignorada.") }
    }

    fun block(userId: String) = action {
        repository.blockUser(userId)
        val active = state.value.activeMatch
        load(lastLatitude, lastLongitude)
        mutable.update { it.copy(message = "Usuario bloqueado: se eliminaron match, mensajes y visibilidad.",
            activeMatch = active?.takeUnless { match -> match.userId == userId }, messages = emptyList()) }
    }

    fun unblock(userId: String) = action {
        repository.unblockUser(userId)
        load(lastLatitude, lastLongitude)
        mutable.update { it.copy(message = "Usuario desbloqueado. El match anterior no se restaura.") }
    }

    fun openChat(match: SocialMatch) {
        mutable.update { it.copy(activeMatch = match, messages = emptyList(), error = null, message = null) }
        messages(match.id)
    }

    fun closeChat() = mutable.update { it.copy(activeMatch = null, messages = emptyList(), messagesBusy = false) }

    fun messages(matchId: String) {
        if (state.value.messagesBusy) return
        mutable.update { it.copy(messagesBusy = true, error = null) }
        viewModelScope.launch {
            try {
                val rows = repository.messages(matchId)
                if (state.value.activeMatch?.id == matchId) mutable.update { it.copy(messages = rows) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                mutable.update { it.copy(error = socialError(error)) }
            } finally {
                mutable.update { it.copy(messagesBusy = false) }
            }
        }
    }

    fun send(matchId: String, body: String, onSent: () -> Unit = {}) {
        if (state.value.messagesBusy) return
        if (body.trim().isEmpty()) return
        mutable.update { it.copy(messagesBusy = true, error = null) }
        viewModelScope.launch {
            try {
                val sent = repository.sendMessage(matchId, body)
                if (state.value.activeMatch?.id == matchId) mutable.update {
                    it.copy(messages = it.messages + sent, message = null)
                }
                onSent()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                mutable.update { it.copy(error = socialError(error)) }
            } finally {
                mutable.update { it.copy(messagesBusy = false) }
            }
        }
    }

    fun dismiss() = mutable.update { it.copy(message = null, error = null) }

    private suspend fun load(latitude: Double?, longitude: Double?) {
        val nearby = if (latitude != null && longitude != null) repository.nearbyRunners(latitude, longitude) else emptyList()
        val requests = repository.socialRequests()
        val matches = repository.socialMatches()
        val blocked = repository.blockedUsers()
        mutable.update { it.copy(nearby = nearby, incoming = requests.filter { row -> row.direction == "INCOMING" },
            outgoing = requests.filter { row -> row.direction == "OUTGOING" }, matches = matches, blocked = blocked,
            error = null) }
    }

    private fun action(block: suspend () -> Unit) {
        if (session.value == null) {
            mutable.update { it.copy(error = "Inicia sesion para participar en la comunidad.") }
            return
        }
        if (state.value.busy) return
        mutable.update { it.copy(busy = true, error = null, message = null) }
        viewModelScope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                mutable.update { it.copy(error = socialError(error)) }
            } finally {
                mutable.update { it.copy(busy = false) }
            }
        }
    }

    private fun socialError(error: Exception): String = when (error) {
        is RemoteError -> error.message ?: "No se pudo completar la operacion social."
        is IllegalArgumentException -> error.message ?: "Revisa los datos."
        else -> "No se pudo actualizar la comunidad. Revisa tu conexion."
    }
}
