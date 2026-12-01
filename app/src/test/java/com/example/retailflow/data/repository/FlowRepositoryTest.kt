package com.example.retailflow.data.repository

import androidx.room.withTransaction
import com.example.retailflow.data.local.AccessTotals
import com.example.retailflow.data.local.AppDatabase
import com.example.retailflow.data.local.FlowEntryEntity
import com.example.retailflow.data.local.HistoryDao
import com.example.retailflow.data.local.ShiftAccessEntity
import com.example.retailflow.data.remote.TestTurnos
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.mockk.Runs
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf

/**
 * FlowRepository coordina Room (DAO) y la nube (RemoteTurnoRepository).
 * Ambos son mocks; withTransaction se reemplaza para que ejecute el bloque directamente,
 * porque una transacción real necesita una base SQLite de Android.
 */
class FlowRepositoryTest : FunSpec({

    val db = mockk<AppDatabase>()
    val dao = mockk<HistoryDao>()
    val remote = mockk<RemoteTurnoRepository>()
    lateinit var repo: FlowRepository

    beforeTest {
        every { db.historyDao() } returns dao
        every { dao.getAllHistory() } returns flowOf(listOf(TestTurnos.shift(id = 1)))
        every { dao.getAllEntries() } returns flowOf(emptyList())
        every { dao.getAccessTotals() } returns flowOf(listOf(AccessTotals("Acceso 1 - Conexión Mall", 5, 2)))
        mockkStatic("androidx.room.RoomDatabaseKt")
        coEvery { db.withTransaction(any<suspend () -> Any>()) } coAnswers {
            secondArg<suspend () -> Any>().invoke()
        }
        repo = FlowRepository(db, remote)
    }

    afterTest {
        unmockkAll()
        clearAllMocks()
    }

    test("expone los Flows de Room sin transformarlos") {
        repo.history.first().single().id shouldBe 1
        repo.entries.first() shouldBe emptyList()
        repo.accessTotals.first().single().buyersCount shouldBe 2
    }

    test("las operaciones de registros delegan en el DAO") {
        val e = FlowEntryEntity(
            id = 1, accessName = "A", direction = "Entrada", ageGroup = "1 Adulto",
            companionType = "Solo", groupSize = 1, adultCount = 1, madePurchase = false, timestamp = "t"
        )
        coEvery { dao.insertEntry(e) } just Runs
        coEvery { dao.updateEntry(e) } just Runs
        coEvery { dao.deleteEntry(e) } just Runs
        coEvery { dao.repairDateLabels() } just Runs

        repo.addEntry(e)
        repo.updateEntry(e)
        repo.deleteEntry(e)
        repo.repairDateLabels()

        coVerify { dao.insertEntry(e); dao.updateEntry(e); dao.deleteEntry(e); dao.repairDateLabels() }
    }

    test("closeShift guarda el turno, sus estadísticas con el id nuevo y limpia el turno en curso") {
        val stats = slot<List<ShiftAccessEntity>>()
        coEvery { dao.insertRecord(any()) } returns 42L
        coEvery { dao.insertAccessStats(capture(stats)) } just Runs
        coEvery { dao.clearAllEntries() } just Runs

        val id = repo.closeShift(
            TestTurnos.shift(id = 0),
            listOf(ShiftAccessEntity(shiftId = 0, accessName = "Acceso 1 - Conexión Mall", totalPeople = 6, buyersCount = 2))
        )

        id shouldBe 42
        stats.captured.single().shiftId shouldBe 42
        coVerify { dao.clearAllEntries() }
    }

    test("backfillAccessStats estima las estadísticas de turnos antiguos") {
        val stats = slot<List<ShiftAccessEntity>>()
        val old = TestTurnos.shift(id = 3).copy(
            totalFlow = 4, buyersCount = 2, accessSummary = "Acceso 1: 3 pers. | Acceso 2: 1 pers."
        )
        coEvery { dao.getShiftsWithoutStats() } returns listOf(old)
        coEvery { dao.insertAccessStats(capture(stats)) } just Runs

        repo.backfillAccessStats()

        stats.captured shouldHaveSize 2
        stats.captured.all { it.shiftId == 3 } shouldBe true
        stats.captured.sumOf { it.buyersCount } shouldBe 2
    }

    test("backfillAccessStats no inserta nada si todos los turnos ya tienen estadísticas") {
        coEvery { dao.getShiftsWithoutStats() } returns emptyList()

        repo.backfillAccessStats()

        coVerify(exactly = 0) { dao.insertAccessStats(any()) }
    }

    test("uploadShift sube el turno y guarda el id del servidor en Room") {
        coEvery { dao.getHistoryById(1) } returns TestTurnos.shift(id = 1)
        coEvery { remote.create(any()) } returns Result.success(TestTurnos.response(77))
        coEvery { dao.setRemoteId(1, 77) } just Runs

        repo.uploadShift(1).isSuccess shouldBe true

        coVerify { dao.setRemoteId(1, 77) }
    }

    test("uploadShift falla si el turno no existe y no llama al servidor") {
        coEvery { dao.getHistoryById(9) } returns null

        repo.uploadShift(9).isFailure shouldBe true

        coVerify(exactly = 0) { remote.create(any()) }
    }

    test("si la subida falla, el turno sigue como solo local") {
        coEvery { dao.getHistoryById(1) } returns TestTurnos.shift(id = 1)
        coEvery { remote.create(any()) } returns Result.failure(ApiException("Sin conexión"))

        repo.uploadShift(1).isFailure shouldBe true

        coVerify(exactly = 0) { dao.setRemoteId(any(), any()) }
    }

    test("deleteFromCloud de un turno que nunca se subió no hace nada") {
        repo.deleteFromCloud(TestTurnos.shift(id = 1, remoteId = null)).isSuccess shouldBe true
        coVerify(exactly = 0) { remote.delete(any()) }
    }

    test("deleteFromCloud borra en el servidor y desvincula en Room") {
        coEvery { remote.delete(30) } returns Result.success(Unit)
        coEvery { dao.setRemoteId(3, null) } just Runs

        repo.deleteFromCloud(TestTurnos.shift(id = 3, remoteId = 30)).isSuccess shouldBe true

        coVerify { dao.setRemoteId(3, null) }
    }

    test("si el servidor ya no lo tenía (404) también se desvincula") {
        coEvery { remote.delete(30) } returns Result.failure(ApiException("No existe", 404))
        coEvery { dao.setRemoteId(3, null) } just Runs

        repo.deleteFromCloud(TestTurnos.shift(id = 3, remoteId = 30)).isSuccess shouldBe true

        coVerify { dao.setRemoteId(3, null) }
    }

    test("otro error al borrar se informa y el turno sigue vinculado") {
        coEvery { remote.delete(30) } returns Result.failure(ApiException("Sin conexión"))

        repo.deleteFromCloud(TestTurnos.shift(id = 3, remoteId = 30)).isFailure shouldBe true

        coVerify(exactly = 0) { dao.setRemoteId(any(), any()) }
    }

    test("getShift y getShiftStats leen de Room") {
        coEvery { dao.getHistoryById(4) } returns TestTurnos.shift(id = 4)
        coEvery { dao.getAccessStatsForShift(4) } returns emptyList()

        repo.getShift(4)?.id shouldBe 4
        repo.getShiftStats(4) shouldBe emptyList()
    }

    test("updateShift de un turno local reemplaza el turno y sus estadísticas sin llamar a la nube") {
        val stats = listOf(ShiftAccessEntity(shiftId = 4, accessName = "A", totalPeople = 3, buyersCount = 1))
        coEvery { dao.updateRecord(any()) } just Runs
        coEvery { dao.deleteAccessStatsForShift(4) } just Runs
        coEvery { dao.insertAccessStats(stats) } just Runs

        repo.updateShift(TestTurnos.shift(id = 4, remoteId = null), stats).isSuccess shouldBe true

        coVerify { dao.updateRecord(any()); dao.deleteAccessStatsForShift(4); dao.insertAccessStats(stats) }
        coVerify(exactly = 0) { remote.update(any(), any()) }
    }

    test("updateShift de un turno subido hace PUT conservando la observación de la nube") {
        coEvery { dao.updateRecord(any()) } just Runs
        coEvery { dao.deleteAccessStatsForShift(4) } just Runs
        coEvery { dao.insertAccessStats(any()) } just Runs
        coEvery { remote.getById(40) } returns Result.success(TestTurnos.response(40, notes = "Llovió"))
        coEvery { remote.update(40, any()) } returns Result.success(TestTurnos.response(40, notes = "Llovió"))

        repo.updateShift(TestTurnos.shift(id = 4, remoteId = 40), emptyList()).isSuccess shouldBe true

        coVerify { remote.update(40, match { it.notes == "Llovió" }) }
    }

    test("si no se puede leer la nube, el cambio local queda y se informa el error") {
        coEvery { dao.updateRecord(any()) } just Runs
        coEvery { dao.deleteAccessStatsForShift(4) } just Runs
        coEvery { dao.insertAccessStats(any()) } just Runs
        coEvery { remote.getById(40) } returns Result.failure(ApiException("Sin conexión"))

        repo.updateShift(TestTurnos.shift(id = 4, remoteId = 40), emptyList()).isFailure shouldBe true

        coVerify { dao.updateRecord(any()) }
        coVerify(exactly = 0) { remote.update(any(), any()) }
    }

    test("unlinkFromCloud deja el turno como solo local") {
        coEvery { dao.setRemoteId(5, null) } just Runs
        repo.unlinkFromCloud(5)
        coVerify { dao.setRemoteId(5, null) }
    }
})
