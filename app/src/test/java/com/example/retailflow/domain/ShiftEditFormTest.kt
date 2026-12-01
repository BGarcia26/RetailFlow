package com.example.retailflow.domain

import com.example.retailflow.data.local.ShiftAccessEntity
import com.example.retailflow.data.remote.TestTurnos
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain

/** Validaciones y recálculos del formulario "Editar turno" (lógica pura). */
class ShiftEditFormTest : FunSpec({

    // Turno guardado: 6 personas (Acceso 1), 2 compradores, 1 niño + 2 jóvenes + 3 adultos
    val shift = TestTurnos.shift(id = 4, remoteId = 40).copy(shiftTime = "Tarde (16:30 hrs)")
    val stats = listOf(ShiftAccessEntity(shiftId = 4, accessName = "Acceso 1 - Conexión Mall", totalPeople = 6, buyersCount = 2))

    fun base() = ShiftEditForm.fromShift(shift, stats)

    fun ShiftEditForm.withAccess(index: Int, people: String, buyers: String) =
        copy(accesses = accesses.mapIndexed { i, row -> if (i == index) row.copy(people = people, buyers = buyers) else row })

    test("se precarga con los datos del turno y es válido") {
        val form = base()

        form.date shouldBe "19/11/2026"
        form.slot shouldBe "Tarde"
        form.time shouldBe "16:30"
        form.accesses.size shouldBe 4
        form.accesses[0].people shouldBe "6"
        form.accesses[1].people shouldBe "0"
        form.totalPeople shouldBe 6
        form.isValid shouldBe true
    }

    test("de un horario de rango toma la hora de inicio") {
        ShiftEditForm.fromShift(shift.copy(shiftTime = "Mañana (09:00 - 14:00)"), stats).time shouldBe "09:00"
    }

    test("rechaza fechas con formato malo, inexistentes o futuras") {
        base().copy(date = "5/11/26").dateError shouldNotBe null
        base().copy(date = "31/02/2026").dateError shouldNotBe null
        base().copy(date = "01/01/2999").dateError shouldBe "La fecha no puede ser futura"
        base().copy(date = "05/11/2026").dateError shouldBe null
    }

    test("valida el turno y la hora") {
        base().copy(slot = "").slotError shouldNotBe null
        base().copy(time = "25:00").timeError shouldNotBe null
        base().copy(time = "9:30").timeError shouldNotBe null
        base().copy(time = "09:30").timeError shouldBe null
    }

    test("los compradores de un acceso no pueden superar a sus personas") {
        val form = base().withAccess(0, "6", "7")

        form.buyersError(form.accesses[0]) shouldBe "No puede superar a las personas"
        form.isValid shouldBe false
    }

    test("un número vacío o fuera de rango es un error") {
        base().countError("") shouldNotBe null
        base().countError("100000") shouldNotBe null
        base().countError("42") shouldBe null
        val form = base().withAccess(0, "", "0")
        form.buyersError(form.accesses[0]) shouldBe null // sin personas válidas no se compara
    }

    test("las edades deben sumar el total de personas") {
        val form = base().withAccess(0, "8", "2")

        form.totalPeople shouldBe 8
        form.ageSumError!! shouldContain "suman 6"
        form.copy(adult = "5").ageSumError shouldBe null
    }

    test("un turno sin personas o sin tipo de visita no es válido") {
        base().withAccess(0, "0", "0").totalError shouldNotBe null
        base().copy(solo = "0", couple = "0", group = "0").visitsError shouldNotBe null
    }

    test("toResult recalcula totales, porcentaje, etiquetas y estadísticas conservando los ids") {
        val form = base()
            .withAccess(0, "6", "3")
            .withAccess(2, "4", "1")
            .copy(date = "05/11/2026", slot = "Noche", time = "21:15", adult = "7")

        val (updated, newStats) = form.toResult(shift)

        updated.id shouldBe 4
        updated.remoteId shouldBe 40L
        updated.dateLabel shouldBe "05/11/2026 (Jueves)"
        updated.shiftTime shouldBe "Noche (21:15 hrs)"
        updated.totalFlow shouldBe 10
        updated.buyersCount shouldBe 4
        updated.transitOnlyPercentage shouldBe 60
        updated.adultCount shouldBe 7
        updated.accessSummary shouldBe "Acceso 1: 6 pers. | Acceso 3: 4 pers."
        newStats.size shouldBe 2 // los accesos en 0 no generan estadística
        newStats.all { it.shiftId == 4 } shouldBe true
    }

    test("toResult con errores no construye nada") {
        shouldThrow<IllegalArgumentException> { base().copy(time = "xx").toResult(shift) }
    }
})
