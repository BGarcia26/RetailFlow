package com.example.retailflow.data.remote

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class TurnoMapperTest : FunSpec({

    test("copia los datos del turno de Room al request") {
        val request = TestTurnos.shift().toRequest("Lluvia")

        request.dateLabel shouldBe "19/11/2026 (Jueves)"
        request.totalFlow shouldBe 6
        request.buyersCount shouldBe 2
        request.groupCount shouldBe 1
        request.accessSummary shouldBe "Acceso 1: 6 pers."
        request.notes shouldBe "Lluvia"
    }

    test("una observación en blanco viaja como null y se recortan los espacios") {
        TestTurnos.shift().toRequest("   ").notes shouldBe null
        TestTurnos.shift().toRequest(null).notes shouldBe null
        TestTurnos.shift().toRequest("  Poco flujo ").notes shouldBe "Poco flujo"
    }
})
