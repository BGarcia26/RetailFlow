package com.example.retailflow.data.remote.weather

import retrofit2.http.GET
import retrofit2.http.Query

/**
 * API externa Open-Meteo (https://open-meteo.com): clima actual, gratuita y sin clave.
 * Es independiente del backend propio y de Room: solo se lee y se muestra.
 * Ejemplo: GET https://api.open-meteo.com/v1/forecast?latitude=-33.45&longitude=-70.66&current=...
 */
interface WeatherApi {

    @GET("v1/forecast")
    suspend fun getCurrentWeather(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") fields: String = CURRENT_FIELDS,
        @Query("timezone") timezone: String = "America/Santiago"
    ): WeatherResponse

    companion object {
        const val CURRENT_FIELDS =
            "temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m"
    }
}
