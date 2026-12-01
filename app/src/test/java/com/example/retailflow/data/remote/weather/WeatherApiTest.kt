package com.example.retailflow.data.remote.weather

import com.example.retailflow.data.remote.RetrofitClient
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldStartWith
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer

/** Comprueba la petición a la API externa y la lectura de su JSON, con un servidor falso. */
class WeatherApiTest : FunSpec({

    lateinit var server: MockWebServer

    beforeTest {
        server = MockWebServer()
        server.start()
    }

    afterTest { server.shutdown() }

    test("consulta v1/forecast con coordenadas, campos y zona horaria, y convierte el JSON") {
        server.enqueue(
            MockResponse().setBody(
                """{"current":{"time":"2026-12-01T13:15","temperature_2m":28.4,"apparent_temperature":31.1,
                   "relative_humidity_2m":39,"precipitation":0.0,"weather_code":0,"wind_speed_10m":9.1}}"""
            )
        )
        val api = RetrofitClient.createWeather(server.url("/").toString())

        val current = api.getCurrentWeather(-33.45, -70.66).current!!

        current.temperature shouldBe 28.4
        current.humidity shouldBe 39
        current.weatherCode shouldBe 0
        val path = server.takeRequest().path!!
        path shouldStartWith "/v1/forecast?"
        path shouldContain "latitude=-33.45"
        path shouldContain "longitude=-70.66"
        path shouldContain "current=temperature_2m"
        path shouldContain "timezone=America%2FSantiago"
    }

    test("la URL base de la API externa es HTTPS y distinta del backend propio") {
        RetrofitClient.WEATHER_BASE_URL shouldBe "https://api.open-meteo.com/"
    }
})
