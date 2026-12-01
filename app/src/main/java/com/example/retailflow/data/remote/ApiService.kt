package com.example.retailflow.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/**
 * Métodos HTTP del backend. Retrofit genera la implementación a partir de las anotaciones:
 * cada función es una petición. Son suspend para llamarlas desde corrutinas sin bloquear la UI.
 * Las rutas no empiezan con "/" para que se sumen a la URL base de RetrofitClient.
 */
interface ApiService {

    @GET("api/turnos")
    suspend fun getTurnos(): List<TurnoResponse>

    @GET("api/turnos/{id}")
    suspend fun getTurno(@Path("id") id: Long): TurnoResponse

    @POST("api/turnos")
    suspend fun createTurno(@Body request: TurnoRequest): TurnoResponse

    @PUT("api/turnos/{id}")
    suspend fun updateTurno(@Path("id") id: Long, @Body request: TurnoRequest): TurnoResponse

    // DELETE responde 204 sin cuerpo: Response<Unit> permite revisar el código sin leer JSON
    @DELETE("api/turnos/{id}")
    suspend fun deleteTurno(@Path("id") id: Long): Response<Unit>
}
