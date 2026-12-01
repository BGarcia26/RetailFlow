package com.example.retailflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.retailflow.data.local.HistoryEntity
import com.example.retailflow.data.repository.FlowRepository
import com.example.retailflow.domain.ShiftEditForm
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditShiftUiState(
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
    val form: ShiftEditForm? = null,
    val isSaving: Boolean = false,
    // true = se guardó: la pantalla vuelve atrás. resultMessage explica si la nube también se actualizó.
    val saved: Boolean = false,
    val resultMessage: String? = null
)

/**
 * Formulario "Editar turno" del historial. Se crea uno por pantalla (por turno).
 * Toda la validación vive en ShiftEditForm; aquí solo se carga, se modifica y se guarda.
 */
class EditShiftViewModel(private val repo: FlowRepository) : ViewModel() {

    private val _state = MutableStateFlow(EditShiftUiState())
    val state: StateFlow<EditShiftUiState> = _state.asStateFlow()

    private var original: HistoryEntity? = null

    fun load(shiftId: Int) {
        if (original?.id == shiftId) return // ya cargado (ej: al girar la pantalla)
        viewModelScope.launch {
            val shift = repo.getShift(shiftId)
            if (shift == null) {
                _state.value = EditShiftUiState(isLoading = false, notFound = true)
                return@launch
            }
            original = shift
            _state.value = EditShiftUiState(
                isLoading = false,
                form = ShiftEditForm.fromShift(shift, repo.getShiftStats(shiftId))
            )
        }
    }

    /** Aplica un cambio a un campo; la UI vuelve a leer los errores del formulario nuevo. */
    fun onChange(change: (ShiftEditForm) -> ShiftEditForm) {
        _state.update { s -> s.copy(form = s.form?.let(change)) }
    }

    fun onAccessChange(index: Int, people: String? = null, buyers: String? = null) = onChange { form ->
        form.copy(accesses = form.accesses.mapIndexed { i, row ->
            if (i != index) row else row.copy(people = people ?: row.people, buyers = buyers ?: row.buyers)
        })
    }

    fun save() {
        val shift = original ?: return
        val form = _state.value.form ?: return
        if (!form.isValid || _state.value.isSaving) return
        _state.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val (updated, stats) = form.toResult(shift)
            val cloud = repo.updateShift(updated, stats)
            _state.update {
                it.copy(
                    isSaving = false,
                    saved = true,
                    resultMessage = when {
                        updated.remoteId == null -> "Turno actualizado"
                        cloud.isSuccess -> "Turno actualizado en el teléfono y en la nube"
                        else -> "Turno actualizado en el teléfono. No se pudo actualizar la nube: ${cloud.exceptionOrNull()?.message}"
                    }
                )
            }
        }
    }

    /** Tras navegar atrás: se baja la marca para no volver a salir si la pantalla se recrea. */
    fun onSavedHandled() = _state.update { it.copy(saved = false) }

    companion object {
        /** Solo dígitos y máximo 5 caracteres (0..99999). */
        fun digits(input: String): String = input.filter(Char::isDigit).take(5)
    }
}
