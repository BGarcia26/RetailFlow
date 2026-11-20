package com.example.retailflow.data.repository

import com.example.retailflow.data.remote.ApiService
import com.example.retailflow.data.remote.TestTurnos
import com.example.retailflow.data.remote.toRequest
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/**
 * El ApiService es un mock de MockK: cada test decide qué responde (éxito, error HTTP o falta de red)
 * y se comprueba que el repositorio lo traduzca a un Result con un mensaje en español.
 */
class RemoteTurnoRepositoryTest : FunSpec({

    val api = mockk<ApiService>()
    val repository = RemoteTurnoRepository(api)

    fun httpError(code: Int, body: String) = HttpException(
        Response.error<Any>(code, body.toResponseBody("application/json".toMediaType()))
    )

    afterTest { clearAllMocks() }

    test("getAll devuelve la lista cuando el servidor responde bien") {
        coEvery { api.getTurnos() } returns listOf(TestTurnos.response(1))

        val result = repository.getAll()

        result.isSuccess shouldBe true
        result.getOrThrow().single().id shouldBe 1L
    }

    test("un 404 usa el mensaje del backend y conserva el código") {
        coEvery { api.getTurno(9) } throws httpError(404, """{"error":"No existe el turno 9"}""")

        val error = repository.getById(9).exceptionOrNull()

        error.shouldBeInstanceOf<ApiException>()
        error.message shouldBe "No existe el turno 9"
        error.code shouldBe 404
    }

    test("un 500 muestra un texto en español aunque Spring envíe su propio error en inglés") {
        coEvery { api.getTurnos() } throws httpError(500, """{"status":500,"error":"Internal Server Error"}""")

        repository.getAll().exceptionOrNull()?.message shouldBe "El servidor tuvo un problema. Intenta más tarde."
    }

    test("sin internet (IOException) avisa que no hubo conexión") {
        coEvery { api.getTurnos() } throws IOException("timeout")

        val error = repository.getAll().exceptionOrNull()

        error.shouldBeInstanceOf<ApiException>()
        error.message shouldContain "No se pudo conectar"
        error.code shouldBe null
    }

    test("create envía el request y devuelve el turno creado") {
        val request = TestTurnos.shift().toRequest("Lluvia")
        coEvery { api.createTurno(request) } returns TestTurnos.response(5)

        repository.create(request).getOrThrow().id shouldBe 5L
        coVerify(exactly = 1) { api.createTurno(request) }
    }

    test("delete es exitoso con 204 y falla con 404") {
        coEvery { api.deleteTurno(1) } returns Response.success(204, Unit)
        coEvery { api.deleteTurno(2) } returns Response.error(404, "".toResponseBody(null))

        repository.delete(1).isSuccess shouldBe true
        (repository.delete(2).exceptionOrNull() as ApiException).code shouldBe 404
    }

    test("cancelar la corrutina no se trata como error") {
        coEvery { api.getTurnos() } throws CancellationException("pantalla cerrada")

        shouldThrow<CancellationException> { repository.getAll() }
    }
})
