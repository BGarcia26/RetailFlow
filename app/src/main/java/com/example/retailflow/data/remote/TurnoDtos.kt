package com.example.retailflow.data.remote

/**
 * Modelos del JSON que se intercambia con el backend. Gson los convierte automáticamente
 * porque los nombres de las propiedades coinciden con las claves del JSON.
 */

/** Lo que la app envía en POST y PUT. El servidor calcula el id y el % de tránsito. */
data class TurnoRequest(
    val dateLabel: String,
    val shiftTime: String,
    val totalFlow: Int,
    val buyersCount: Int,
    val childCount: Int,
    val youngCount: Int,
    val adultCount: Int,
    val seniorCount: Int,
    val soloCount: Int,
    val coupleCount: Int,
    val groupCount: Int,
    val accessSummary: String?,
    val notes: String?
)

/**
 * Lo que devuelve el servidor. Los textos son nullables: Gson no respeta la nulabilidad de Kotlin
 * y, si el JSON trae null, la app fallaría más adelante en vez de aquí.
 */
data class TurnoResponse(
    val id: Long,
    val dateLabel: String?,
    val shiftTime: String?,
    val totalFlow: Int,
    val buyersCount: Int,
    val transitOnlyPercentage: Int,
    val childCount: Int,
    val youngCount: Int,
    val adultCount: Int,
    val seniorCount: Int,
    val soloCount: Int,
    val coupleCount: Int,
    val groupCount: Int,
    val accessSummary: String?,
    val notes: String?,
    val createdAt: String?
)

/** Cuerpo de los errores 400/404 del backend: { "error": "..." }. */
data class ApiError(val error: String?)
