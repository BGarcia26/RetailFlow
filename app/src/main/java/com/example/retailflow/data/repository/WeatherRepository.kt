package com.example.retailflow.data.repository

import com.example.retailflow.data.remote.weather.WeatherApi
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException
import kotlin.math.roundToInt

/** Clima ya listo para mostrar: la UI no necesita saber cómo es el JSON de Open-Meteo. */
data class CurrentWeather(
    val temperature: Int,
    val feelsLike: Int,
    val humidity: Int,
    val windSpeed: Int,
    val precipitation: Double,
    val description: String,
    val emoji: String,
    val updatedAt: String
)

/** Lee el clima de la API externa y lo convierte a CurrentWeather, con errores en español. */
class WeatherRepository(private val api: WeatherApi) {

    suspend fun getCurrentWeather(
        latitude: Double = SANTIAGO_LAT,
        longitude: Double = SANTIAGO_LON
    ): Result<CurrentWeather> = try {
        val current = api.getCurrentWeather(latitude, longitude).current
        val temperature = current?.temperature
        if (current == null || temperature == null) {
            Result.failure(ApiException("El servicio de clima no envió datos"))
        } else {
            val (description, emoji) = describe(current.weatherCode)
            Result.success(
                CurrentWeather(
                    temperature = temperature.roundToInt(),
                    feelsLike = (current.apparentTemperature ?: temperature).roundToInt(),
                    humidity = current.humidity ?: 0,
                    windSpeed = (current.windSpeed ?: 0.0).roundToInt(),
                    precipitation = current.precipitation ?: 0.0,
                    description = description,
                    emoji = emoji,
                    // "2026-12-01T13:15" -> "13:15"
                    updatedAt = current.time?.substringAfter('T').orEmpty()
                )
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: HttpException) {
        Result.failure(ApiException("El servicio de clima respondió con error (${e.code()})", e.code()))
    } catch (e: IOException) {
        Result.failure(ApiException("No se pudo consultar el clima. Revisa tu conexión a internet."))
    }

    companion object {
        // Santiago de Chile: ciudad de la sucursal Mall Plaza Sur
        const val SANTIAGO_LAT = -33.45
        const val SANTIAGO_LON = -70.66

        /** Traduce el código WMO de Open-Meteo a texto en español y un emoji. */
        fun describe(code: Int?): Pair<String, String> = when (code) {
            0 -> "Despejado" to "☀️"
            1, 2 -> "Parcialmente nublado" to "🌤️"
            3 -> "Nublado" to "☁️"
            45, 48 -> "Niebla" to "🌫️"
            51, 53, 55, 56, 57 -> "Llovizna" to "🌦️"
            61, 63, 65, 66, 67, 80, 81, 82 -> "Lluvia" to "🌧️"
            71, 73, 75, 77, 85, 86 -> "Nieve" to "❄️"
            95, 96, 99 -> "Tormenta" to "⛈️"
            else -> "Sin información" to "🌡️"
        }
    }
}
