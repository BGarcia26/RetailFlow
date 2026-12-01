package com.example.retailflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.retailflow.data.local.HistoryEntity
import com.example.retailflow.data.remote.TurnoResponse
import com.example.retailflow.data.remote.toRequest
import com.example.retailflow.data.repository.ApiException
import com.example.retailflow.data.repository.FlowRepository
import com.example.retailflow.data.repository.RemoteTurnoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Estados de la lista de la nube: la pantalla dibuja uno distinto para cada caso. */
sealed interface CloudListState {
    data object Loading : CloudListState
    data class Success(val turnos: List<TurnoResponse>) : CloudListState
    data class Error(val message: String) : CloudListState
}

/** Estado de la sección "Nube" en el detalle de un turno local. */
data class CloudDetailState(
    val isLoading: Boolean = false,
    val remote: TurnoResponse? = null,
    val message: String? = null,
    val isError: Boolean = false
)

/**
 * Operaciones con el backend que inicia el usuario. Cada una corre en una corrutina
 * (viewModelScope) para que la red nunca bloquee la pantalla.
 */
class CloudViewModel(
    private val flowRepo: FlowRepository,
    private val remote: RemoteTurnoRepository
) : ViewModel() {

    private val _listState = MutableStateFlow<CloudListState>(CloudListState.Loading)
    val listState: StateFlow<CloudListState> = _listState.asStateFlow()

    private val _detail = MutableStateFlow(CloudDetailState())
    val detail: StateFlow<CloudDetailState> = _detail.asStateFlow()

    // ---------- GET lista ----------
    fun loadCloudList() {
        _listState.value = CloudListState.Loading
        viewModelScope.launch {
            _listState.value = remote.getAll().fold(
                onSuccess = { CloudListState.Success(it) },
                onFailure = { CloudListState.Error(it.message ?: "Error desconocido") }
            )
        }
    }

    // ---------- GET por id ----------
    fun loadDetail(shift: HistoryEntity) {
        val remoteId = shift.remoteId
        // Tras subir o borrar, Room cambia remoteId y la pantalla vuelve a llamar aquí:
        // se conserva el mensaje del resultado en vez de borrarlo con un estado nuevo.
        if (remoteId == null) {
            _detail.update { CloudDetailState(message = it.message, isError = it.isError) }
            return
        }
        if (_detail.value.remote?.id == remoteId) return // ya se tiene este turno: no repetir el GET
        _detail.value = CloudDetailState(isLoading = true)
        viewModelScope.launch {
            remote.getById(remoteId)
                .onSuccess { _detail.value = CloudDetailState(remote = it) }
                .onFailure { error ->
                    if ((error as? ApiException)?.code == 404) {
                        // Lo borraron desde otro dispositivo o desde el servidor: se desvincula
                        flowRepo.unlinkFromCloud(shift.id)
                        _detail.value = CloudDetailState(message = "Este turno ya no estaba en la nube", isError = true)
                    } else {
                        _detail.value = CloudDetailState(message = error.message, isError = true)
                    }
                }
        }
    }

    // ---------- POST ----------
    fun upload(shift: HistoryEntity) = runAction(
        action = { flowRepo.uploadShift(shift.id) },
        success = { CloudDetailState(remote = it, message = "Turno subido a la nube (id #${it.id})") }
    )

    // ---------- PUT ----------
    fun saveNotes(shift: HistoryEntity, notes: String) {
        val remoteId = shift.remoteId ?: return
        runAction(
            action = { remote.update(remoteId, shift.toRequest(notes)) },
            success = { CloudDetailState(remote = it, message = "Observación guardada en la nube") }
        )
    }

    // ---------- DELETE ----------
    fun deleteFromCloud(shift: HistoryEntity) = runAction(
        action = { flowRepo.deleteFromCloud(shift) },
        success = { CloudDetailState(message = "Turno eliminado de la nube. Sigue guardado en el teléfono.") }
    )

    fun clearMessage() = _detail.update { it.copy(message = null) }

    // Patrón común: mostrar carga, ejecutar y mostrar el resultado; si falla se conserva lo que había
    private fun <T> runAction(action: suspend () -> Result<T>, success: (T) -> CloudDetailState) {
        _detail.update { it.copy(isLoading = true, message = null) }
        viewModelScope.launch {
            action().fold(
                onSuccess = { _detail.value = success(it) },
                onFailure = { error -> _detail.update { it.copy(isLoading = false, message = error.message, isError = true) } }
            )
        }
    }
}
