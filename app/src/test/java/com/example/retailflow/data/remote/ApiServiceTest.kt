package com.example.retailflow.data.remote

import com.google.gson.JsonParser
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import retrofit2.HttpException

/**
 * Prueba cada método de ApiService contra MockWebServer, un servidor HTTP falso que corre en el test:
 * se verifica qué petición envía Retrofit (método, ruta, cuerpo) y cómo interpreta la respuesta.
 */
class ApiServiceTest : FunSpec({

    lateinit var server: MockWebServer
    lateinit var api: ApiService

    beforeTest {
        server = MockWebServer()
        server.start()
        api = RetrofitClient.create(server.url("/").toString())
    }

    afterTest { server.shutdown() }

    test("getTurnos hace GET a api/turnos y convierte la lista JSON") {
        server.enqueue(MockResponse().setBody("[${TestTurnos.json(2)}, ${TestTurnos.json(1, notes = null)}]"))

        val turnos = api.getTurnos()

        turnos shouldHaveSize 2
        turnos[0].id shouldBe 2L
        turnos[0].notes shouldBe "Lluvia"
        turnos[1].notes shouldBe null
        val request = server.takeRequest()
        request.method shouldBe "GET"
        request.path shouldBe "/api/turnos"
    }

    test("getTurno pone el id en la ruta") {
        server.enqueue(MockResponse().setBody(TestTurnos.json(7)))

        api.getTurno(7).transitOnlyPercentage shouldBe 67

        server.takeRequest().path shouldBe "/api/turnos/7"
    }

    test("createTurno hace POST con el turno en el cuerpo como JSON") {
        server.enqueue(MockResponse().setResponseCode(201).setBody(TestTurnos.json(1)))

        val created = api.createTurno(TestTurnos.shift().toRequest("Lluvia"))

        created.id shouldBe 1L
        val request = server.takeRequest()
        request.method shouldBe "POST"
        request.path shouldBe "/api/turnos"
        val body = JsonParser.parseString(request.body.readUtf8()).asJsonObject
        body["totalFlow"].asInt shouldBe 6
        body["notes"].asString shouldBe "Lluvia"
        // El id lo decide el servidor: la app no lo envía
        body.has("id") shouldBe false
    }

    test("updateTurno hace PUT a api/turnos/{id}") {
        server.enqueue(MockResponse().setBody(TestTurnos.json(3, notes = "Editada")))

        api.updateTurno(3, TestTurnos.shift().toRequest("Editada")).notes shouldBe "Editada"

        val request = server.takeRequest()
        request.method shouldBe "PUT"
        request.path shouldBe "/api/turnos/3"
    }

    test("deleteTurno hace DELETE y un 204 es exitoso") {
        server.enqueue(MockResponse().setResponseCode(204))

        api.deleteTurno(4).isSuccessful shouldBe true

        val request = server.takeRequest()
        request.method shouldBe "DELETE"
        request.path shouldBe "/api/turnos/4"
    }

    test("un 404 en un GET llega como HttpException con el código") {
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"error":"No existe el turno 9"}"""))

        val error = shouldThrow<HttpException> { api.getTurno(9) }

        error.code() shouldBe 404
    }
})
