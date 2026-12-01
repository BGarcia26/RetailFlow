package com.example.retailflow.domain

import com.example.retailflow.data.AccessZones
import com.example.retailflow.data.local.HistoryEntity
import com.example.retailflow.data.local.ShiftAccessEntity
import com.example.retailflow.util.FlowCalculations
import java.text.SimpleDateFormat
import java.util.Date

/** Personas y compradores de un acceso, tal como se escriben en el formulario (texto). */
data class AccessRow(val accessName: String, val people: String, val buyers: String)

/**
 * Formulario para EDITAR un turno ya cerrado. Lógica pura (sin Android): se prueba con JUnit.
 *
 * Para que el historial siga siendo coherente, el total NO se escribe a mano:
 *  - total de personas = suma de las personas por acceso
 *  - las edades deben sumar ese mismo total
 *  - compradores de cada acceso <= personas de ese acceso
 *  - el % de tránsito, el resumen por acceso y las estadísticas del Dashboard se recalculan
 */
data class ShiftEditForm(
    val date: String,
    val slot: String,
    val time: String,
    val accesses: List<AccessRow>,
    val child: String,
    val young: String,
    val adult: String,
    val senior: String,
    val solo: String,
    val couple: String,
    val group: String
) {
    // ---------- Valores ya convertidos a número (null = texto inválido) ----------
    private fun parse(text: String): Int? = text.trim().toIntOrNull()?.takeIf { it in 0..MAX_COUNT }

    val totalPeople: Int get() = accesses.sumOf { parse(it.people) ?: 0 }
    val totalBuyers: Int get() = accesses.sumOf { parse(it.buyers) ?: 0 }
    val ageTotal: Int get() = listOf(child, young, adult, senior).sumOf { parse(it) ?: 0 }

    // ---------- Errores por campo (null = válido) ----------
    val dateError: String?
        get() = when {
            parseDate(date) == null -> "Usa el formato dd/MM/aaaa (ej: 05/11/2026)"
            parseDate(date)!!.after(Date()) -> "La fecha no puede ser futura"
            else -> null
        }

    val slotError: String? get() = if (slot in SLOTS) null else "Elige Mañana, Tarde o Noche"

    val timeError: String? get() = if (TIME_REGEX.matches(time.trim())) null else "Usa el formato HH:mm (ej: 16:30)"

    fun countError(text: String): String? =
        if (parse(text) == null) "Número entre 0 y $MAX_COUNT" else null

    fun buyersError(row: AccessRow): String? {
        countError(row.buyers)?.let { return it }
        val people = parse(row.people) ?: return null
        return if (parse(row.buyers)!! > people) "No puede superar a las personas" else null
    }

    /** Errores que dependen de varios campos a la vez; se muestran bajo cada sección. */
    val totalError: String? get() = if (totalPeople == 0) "El turno debe tener al menos 1 persona" else null

    val ageSumError: String?
        get() = if (ageTotal != totalPeople) "Las edades suman $ageTotal y el total es $totalPeople" else null

    val visitsError: String?
        get() = if (listOf(solo, couple, group).sumOf { parse(it) ?: 0 } == 0 && totalPeople > 0) {
            "Indica al menos un tipo de visita"
        } else null

    val isValid: Boolean
        get() {
            val numbers = accesses.flatMap { listOf(it.people, it.buyers) } +
                listOf(child, young, adult, senior, solo, couple, group)
            return dateError == null && slotError == null && timeError == null &&
                numbers.all { countError(it) == null } &&
                accesses.all { buyersError(it) == null } &&
                totalError == null && ageSumError == null && visitsError == null
        }

    /**
     * Construye el turno editado y sus estadísticas por acceso. Conserva el id local
     * y el remoteId: así Room actualiza la MISMA fila y la nube el MISMO turno.
     */
    fun toResult(original: HistoryEntity): Pair<HistoryEntity, List<ShiftAccessEntity>> {
        require(isValid) { "El formulario tiene errores" }
        val stats = accesses
            .map { ShiftAccessEntity(shiftId = original.id, accessName = it.accessName, totalPeople = parse(it.people)!!, buyersCount = parse(it.buyers)!!) }
            .filter { it.totalPeople > 0 }
        val summary = stats.joinToString(" | ") {
            "${it.accessName.substringBefore(" -")}: ${it.totalPeople} pers."
        }
        val updated = original.copy(
            dateLabel = dateLabel(parseDate(date)!!),
            shiftTime = "$slot (${time.trim()} hrs)",
            totalFlow = totalPeople,
            buyersCount = totalBuyers,
            transitOnlyPercentage = FlowCalculations.percent(totalPeople - totalBuyers, totalPeople),
            childCount = parse(child)!!,
            youngCount = parse(young)!!,
            adultCount = parse(adult)!!,
            seniorCount = parse(senior)!!,
            soloCount = parse(solo)!!,
            coupleCount = parse(couple)!!,
            groupCount = parse(group)!!,
            accessSummary = summary
        )
        return updated to stats
    }

    companion object {
        const val MAX_COUNT = 99_999
        val SLOTS = listOf("Mañana", "Tarde", "Noche")
        private val TIME_REGEX = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")
        private val TIME_IN_TEXT = Regex("([01]\\d|2[0-3]):[0-5]\\d")

        /** Precarga el formulario con el turno guardado y sus estadísticas por acceso. */
        fun fromShift(shift: HistoryEntity, stats: List<ShiftAccessEntity>): ShiftEditForm =
            ShiftEditForm(
                date = shift.dateLabel.substringBefore(" ").trim(),
                slot = SLOTS.firstOrNull { shift.shiftTime.startsWith(it) } ?: "",
                // "Tarde (16:30 hrs)" -> "16:30"; "Mañana (09:00 - 14:00)" -> "09:00"
                time = TIME_IN_TEXT.find(shift.shiftTime)?.value ?: "",
                accesses = AccessZones.all.map { zone ->
                    val s = stats.firstOrNull { it.accessName == zone.name }
                    AccessRow(zone.name, (s?.totalPeople ?: 0).toString(), (s?.buyersCount ?: 0).toString())
                },
                child = shift.childCount.toString(),
                young = shift.youngCount.toString(),
                adult = shift.adultCount.toString(),
                senior = shift.seniorCount.toString(),
                solo = shift.soloCount.toString(),
                couple = shift.coupleCount.toString(),
                group = shift.groupCount.toString()
            )

        // Fecha estricta: "31/02/2026" no se acepta como "03/03/2026"
        private fun parseDate(text: String): Date? = runCatching {
            if (!Regex("^\\d{2}/\\d{2}/\\d{4}$").matches(text.trim())) return null
            SimpleDateFormat("dd/MM/yyyy", FlowCalculations.APP_LOCALE).apply { isLenient = false }.parse(text.trim())
        }.getOrNull()

        // Mismo formato que al cerrar un turno: "05/11/2026 (Jueves)"
        private fun dateLabel(date: Date): String {
            val formatted = SimpleDateFormat("dd/MM/yyyy", FlowCalculations.APP_LOCALE).format(date)
            val day = SimpleDateFormat("EEEE", FlowCalculations.APP_LOCALE).format(date)
                .replaceFirstChar { it.uppercase(FlowCalculations.APP_LOCALE) }
            return "$formatted ($day)"
        }
    }
}
