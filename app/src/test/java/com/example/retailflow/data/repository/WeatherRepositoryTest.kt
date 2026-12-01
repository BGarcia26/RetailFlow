package com.example.retailflow.data.repository

import com.example.retailflow.data.remote.weather.CurrentWeatherDto
import com.example.retailflow.data.remote.weather.WeatherApi
import com.example.retailflow.data.remote.weather.WeatherResponse
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/** Convierte la respuesta de Open-Meteo en datos listos para mostrar y maneja sus errores. */
class WeatherRepositoryTest : FunSpec({

    val api = mockk<WeatherApi>()
    val repo = WeatherRepository(api)

    afterTest { clearAllMocks() }

    test("redondea los valores, traduce el código y extrae la hora") {
        coEvery { api.getCurrentWeather(any(), any(), any(), any()) } returns WeatherResponse(
            CurrentWeatherDto(
                time = "2026-12-01T13:15", temperature = 28.4, apparentTemperature = 31.1,
                humidity = 39, precipitation = 0.0, windSpeed = 9.6, weatherCode = 0
            )
        )

        val w = repo.getCurrentWeather().getOrThrow()

        w.temperature shouldBe 28
        w.feelsLike shouldBe 31
        w.windSpeed shouldBe 10
        w.humidity shouldBe 39
        w.description shouldBe "Despejado"
        w.emoji shouldBe "☀️"
        w.updatedAt shouldBe "13:15"
    }

    test("si faltan datos opcionales usa valores por defecto") {
        coEvery { api.getCurrentWeather(any(), any(), any(), any()) } returns WeatherResponse(
            CurrentWeatherDto(null, 12.0, null, null, null, null, 61)
        )

        val w = repo.getCurrentWeather().getOrThrow()

        w.feelsLike shouldBe 12
        w.humidity shouldBe 0
        w.description shouldBe "Lluvia"
        w.updatedAt shouldBe ""
    }

    test("una respuesta sin temperatura es un error") {
        coEvery { api.getCurrentWeather(any(), any(), any(), any()) } returns WeatherResponse(null)

        repo.getCurrentWeather().exceptionOrNull()?.message shouldBe "El servicio de clima no envió datos"
    }

    test("un error HTTP conserva el código") {
        coEvery { api.getCurrentWeather(any(), any(), any(), any()) } throws
            HttpException(Response.error<Any>(503, "".toResponseBody(null)))

        val error = repo.getCurrentWeather().exceptionOrNull() as ApiException

        error.code shouldBe 503
        error.message!! shouldContain "503"
    }

    test("sin internet avisa que no se pudo consultar") {
        coEvery { api.getCurrentWeather(any(), any(), any(), any()) } throws IOException("sin red")

        repo.getCurrentWeather().exceptionOrNull()?.message!! shouldContain "No se pudo consultar el clima"
    }

    test("cancelar la corrutina no se trata como error") {
        coEvery { api.getCurrentWeather(any(), any(), any(), any()) } throws CancellationException("salió")

        shouldThrow<CancellationException> { repo.getCurrentWeather() }
    }

    test("describe traduce los grupos de códigos WMO") {
        WeatherRepository.describe(2).first shouldBe "Parcialmente nublado"
        WeatherRepository.describe(3).first shouldBe "Nublado"
        WeatherRepository.describe(45).first shouldBe "Niebla"
        WeatherRepository.describe(53).first shouldBe "Llovizna"
        WeatherRepository.describe(80).first shouldBe "Lluvia"
        WeatherRepository.describe(73).first shouldBe "Nieve"
        WeatherRepository.describe(95).first shouldBe "Tormenta"
        WeatherRepository.describe(null).first shouldBe "Sin información"
    }
})
