package com.example.retailflow.data.repository

import com.example.retailflow.data.remote.ApiError
import com.example.retailflow.data.remote.ApiService
import com.example.retailflow.data.remote.TurnoRequest
import com.example.retailflow.data.remote.TurnoResponse
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException

/** Error del servidor o de red, con un mensaje listo para mostrar. code es null si no hubo respuesta HTTP. */
class ApiException(message: String, val code: Int? = null) : Exception(message)

/**
 * Acceso a la nube. Envuelve ApiService y devuelve Result en vez de lanzar excepciones,
 * así la UI siempre recibe un éxito o un mensaje de error en español.
 */
class RemoteTurnoRepository(private val api: ApiService) {

    suspend fun getAll(): Result<List<TurnoResponse>> = safeCall { api.getTurnos() }

    suspend fun getById(id: Long): Result<TurnoResponse> = safeCall { api.getTurno(id) }

    suspend fun create(request: TurnoRequest): Result<TurnoResponse> = safeCall { api.createTurno(request) }

    suspend fun update(id: Long, request: TurnoRequest): Result<TurnoResponse> =
        safeCall { api.updateTurno(id, request) }

    suspend fun delete(id: Long): Result<Unit> = safeCall {
        val response = api.deleteTurno(id)
        // DELETE no lanza HttpException por sí solo porque devuelve Response: se revisa el código aquí
        if (!response.isSuccessful) throw HttpException(response)
    }

    private suspend fun <T> safeCall(block: suspend () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            // Cancelar la corrutina (ej: salir de la pantalla) no es un error: se deja pasar
            throw e
        } catch (e: HttpException) {
            Result.failure(ApiException(serverMessage(e), e.code()))
        } catch (e: IOException) {
            Result.failure(ApiException("No se pudo conectar con el servidor. Revisa tu conexión a internet."))
        }

    // En errores 4xx el backend explica qué pasó en { "error": "..." }. En 5xx no se usa el cuerpo:
    // Spring responde { "error": "Internal Server Error" }, que no le sirve al usuario.
    private fun serverMessage(e: HttpException): String {
        val fromBody = if (e.code() in 400..499) {
            runCatching {
                Gson().fromJson(e.response()?.errorBody()?.string(), ApiError::class.java)?.error
            }.getOrNull()
        } else null
        return fromBody ?: when (e.code()) {
            404 -> "El turno ya no existe en el servidor"
            in 500..599 -> "El servidor tuvo un problema. Intenta más tarde."
            else -> "Error del servidor (${e.code()})"
        }
    }
}
