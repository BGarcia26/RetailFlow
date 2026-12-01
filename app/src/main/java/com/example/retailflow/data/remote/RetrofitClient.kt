package com.example.retailflow.data.remote

import com.example.retailflow.BuildConfig
import com.example.retailflow.data.remote.weather.WeatherApi
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Único lugar donde se configura Retrofit: URL base, conversor JSON y tiempos de espera.
 * Es un object para que toda la app comparta una sola instancia (crear Retrofit es costoso).
 */
object RetrofitClient {

    /** Viene de gradle.properties (retailflow.apiBaseUrl). Retrofit exige que termine en "/". */
    val BASE_URL: String = BuildConfig.API_BASE_URL

    // Render "duerme" el servicio gratis: la primera petición puede tardar cerca de un minuto
    // en despertarlo, por eso los tiempos son más largos que los 10 s por defecto.
    internal val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    /** Se recibe la URL por parámetro para poder apuntar a un servidor falso en los tests. */
    fun create(baseUrl: String = BASE_URL): ApiService =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)

    // by lazy: no se construye hasta la primera petición
    val api: ApiService by lazy { create() }

    // ---------- API externa (Open-Meteo) ----------

    /** Segunda URL base: un servicio de terceros, separado de nuestro backend. */
    const val WEATHER_BASE_URL = "https://api.open-meteo.com/"

    fun createWeather(baseUrl: String = WEATHER_BASE_URL): WeatherApi =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(WeatherApi::class.java)

    val weatherApi: WeatherApi by lazy { createWeather() }
}
