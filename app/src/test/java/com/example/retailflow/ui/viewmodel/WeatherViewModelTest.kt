package com.example.retailflow.ui.viewmodel

import com.example.retailflow.data.repository.ApiException
import com.example.retailflow.data.repository.CurrentWeather
import com.example.retailflow.data.repository.WeatherRepository
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class WeatherViewModelTest : FunSpec({

    val repo = mockk<WeatherRepository>()
    val sunny = CurrentWeather(28, 31, 39, 9, 0.0, "Despejado", "☀️", "13:15")

    beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    afterTest {
        Dispatchers.resetMain()
        clearAllMocks()
    }

    test("al crearse consulta el clima y muestra el resultado") {
        coEvery { repo.getCurrentWeather(any(), any()) } returns Result.success(sunny)

        val vm = WeatherViewModel(repo)

        val state = vm.state.value
        state.shouldBeInstanceOf<WeatherState.Success>()
        state.weather.temperature shouldBe 28
    }

    test("si falla muestra el mensaje y Actualizar vuelve a consultar") {
        coEvery { repo.getCurrentWeather(any(), any()) } returns
            Result.failure(ApiException("No se pudo consultar el clima")) andThen Result.success(sunny)

        val vm = WeatherViewModel(repo)
        vm.state.value shouldBe WeatherState.Error("No se pudo consultar el clima")

        vm.refresh()

        vm.state.value.shouldBeInstanceOf<WeatherState.Success>()
        coVerify(exactly = 2) { repo.getCurrentWeather(any(), any()) }
    }
})
