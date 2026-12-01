package com.example.retailflow.data.remote

import com.example.retailflow.data.local.HistoryEntity

/** Convierte un turno de Room al JSON que espera el backend. */
fun HistoryEntity.toRequest(notes: String? = null) = TurnoRequest(
    dateLabel = dateLabel,
    shiftTime = shiftTime,
    totalFlow = totalFlow,
    buyersCount = buyersCount,
    childCount = childCount,
    youngCount = youngCount,
    adultCount = adultCount,
    seniorCount = seniorCount,
    soloCount = soloCount,
    coupleCount = coupleCount,
    groupCount = groupCount,
    accessSummary = accessSummary,
    // Una observación vacía viaja como null: así el servidor no guarda "" en vez de "sin observación"
    notes = notes?.trim()?.takeIf { it.isNotEmpty() }
)
