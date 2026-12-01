package com.example.retailflow.data.remote.weather

import com.google.gson.annotations.SerializedName

/**
 * Respuesta de la API externa Open-Meteo (solo los campos que usa la app).
 * @SerializedName traduce los nombres del JSON (snake_case) a nombres de Kotlin.
 */
data class WeatherResponse(
    @SerializedName("current") val current: CurrentWeatherDto?
)

data class CurrentWeatherDto(
    @SerializedName("time") val time: String?,
    @SerializedName("temperature_2m") val temperature: Double?,
    @SerializedName("apparent_temperature") val apparentTemperature: Double?,
    @SerializedName("relative_humidity_2m") val humidity: Int?,
    @SerializedName("precipitation") val precipitation: Double?,
    @SerializedName("wind_speed_10m") val windSpeed: Double?,
    @SerializedName("weather_code") val weatherCode: Int?
)
