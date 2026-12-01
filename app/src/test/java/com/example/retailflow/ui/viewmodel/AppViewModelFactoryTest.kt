package com.example.retailflow.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.example.retailflow.data.repository.FlowRepository
import com.example.retailflow.data.repository.RemoteTurnoRepository
import com.example.retailflow.data.repository.UserRepository
import com.example.retailflow.data.repository.WeatherRepository
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

/** La fábrica entrega cada ViewModel con su repositorio y rechaza clases desconocidas. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModelFactoryTest : FunSpec({

    beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    afterTest { Dispatchers.resetMain() }

    // relaxed = true: los repositorios devuelven valores vacíos sin tener que programar cada llamada
    val factory = AppViewModelFactory(
        mockk<FlowRepository>(relaxed = true),
        mockk<UserRepository>(relaxed = true),
        mockk<RemoteTurnoRepository>(relaxed = true),
        mockk<WeatherRepository>(relaxed = true)
    )

    test("crea cada ViewModel de la app") {
        factory.create(HistoryViewModel::class.java).shouldBeInstanceOf<HistoryViewModel>()
        factory.create(AuthViewModel::class.java).shouldBeInstanceOf<AuthViewModel>()
        factory.create(CloudViewModel::class.java).shouldBeInstanceOf<CloudViewModel>()
        factory.create(WeatherViewModel::class.java).shouldBeInstanceOf<WeatherViewModel>()
    }

    test("una clase que no conoce lanza IllegalArgumentException") {
        class Desconocido : ViewModel()
        shouldThrow<IllegalArgumentException> { factory.create(Desconocido::class.java) }
    }
})
