package com.example.retailflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.retailflow.data.repository.CurrentWeather
import com.example.retailflow.data.repository.WeatherRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface WeatherState {
    data object Loading : WeatherState
    data class Success(val weather: CurrentWeather) : WeatherState
    data class Error(val message: String) : WeatherState
}

/**
 * Estado de la tarjeta de clima del Dashboard (API externa).
 * Se consulta una vez al crearse y luego solo cuando el usuario toca "Actualizar".
 */
class WeatherViewModel(private val repository: WeatherRepository) : ViewModel() {

    private val _state = MutableStateFlow<WeatherState>(WeatherState.Loading)
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        _state.value = WeatherState.Loading
        viewModelScope.launch {
            _state.value = repository.getCurrentWeather().fold(
                onSuccess = { WeatherState.Success(it) },
                onFailure = { WeatherState.Error(it.message ?: "Error desconocido") }
            )
        }
    }
}
