package com.example.retailflow.data.remote

import com.example.retailflow.data.local.HistoryEntity

/** Datos de prueba compartidos por los tests de la capa remota. */
object TestTurnos {

    fun json(id: Long, notes: String? = "Lluvia") = """
        {"id":$id,"dateLabel":"19/11/2026 (Jueves)","shiftTime":"Tarde (16:30 hrs)",
         "totalFlow":6,"buyersCount":2,"transitOnlyPercentage":67,
         "childCount":1,"youngCount":2,"adultCount":3,"seniorCount":0,
         "soloCount":1,"coupleCount":1,"groupCount":1,
         "accessSummary":"Acceso 1: 6 pers.","notes":${notes?.let { "\"$it\"" } ?: "null"},
         "createdAt":"2026-11-19T19:30:00Z"}
    """.trimIndent()

    fun response(id: Long, notes: String? = "Lluvia") = TurnoResponse(
        id = id, dateLabel = "19/11/2026 (Jueves)", shiftTime = "Tarde (16:30 hrs)",
        totalFlow = 6, buyersCount = 2, transitOnlyPercentage = 67,
        childCount = 1, youngCount = 2, adultCount = 3, seniorCount = 0,
        soloCount = 1, coupleCount = 1, groupCount = 1,
        accessSummary = "Acceso 1: 6 pers.", notes = notes, createdAt = "2026-11-19T19:30:00Z"
    )

    fun shift(id: Int = 1, remoteId: Long? = null) = HistoryEntity(
        id = id, dateLabel = "19/11/2026 (Jueves)", shiftTime = "Tarde (16:30 hrs)",
        totalFlow = 6, buyersCount = 2, transitOnlyPercentage = 67,
        childCount = 1, youngCount = 2, adultCount = 3, seniorCount = 0,
        soloCount = 1, coupleCount = 1, groupCount = 1,
        accessSummary = "Acceso 1: 6 pers.", remoteId = remoteId
    )
}
