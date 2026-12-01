package com.example.retailflow.data.remote

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldEndWith
import io.kotest.matchers.string.shouldStartWith
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer

/** Comprueba la configuración de Retrofit: URL base, tiempos de espera y armado de rutas. */
class RetrofitClientTest : FunSpec({

    test("la URL base es http(s) y termina en / como exige Retrofit") {
        RetrofitClient.BASE_URL shouldStartWith "http"
        RetrofitClient.BASE_URL shouldEndWith "/"
    }

    test("los tiempos de espera alcanzan para despertar Render (hasta 60 s)") {
        RetrofitClient.okHttpClient.readTimeoutMillis shouldBe 60_000
        RetrofitClient.okHttpClient.connectTimeoutMillis shouldBe 30_000
    }

    test("las rutas de ApiService se suman a la URL base") {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setBody("[]"))

            RetrofitClient.create(server.url("/v1/").toString()).getTurnos()

            server.takeRequest().path shouldBe "/v1/api/turnos"
        } finally {
            server.shutdown()
        }
    }

    test("una URL base sin / final se rechaza al crear el cliente") {
        shouldThrow<IllegalArgumentException> { RetrofitClient.create("http://10.0.2.2:8080/api") }
    }
})
