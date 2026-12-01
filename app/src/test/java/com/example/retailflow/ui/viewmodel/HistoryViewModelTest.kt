package com.example.retailflow.ui.viewmodel

import com.example.retailflow.data.local.AccessTotals
import com.example.retailflow.data.local.FlowEntryEntity
import com.example.retailflow.data.remote.TestTurnos
import com.example.retailflow.data.repository.ApiException
import com.example.retailflow.data.repository.FlowRepository
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.mockk.Runs
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

/** Captura, edición, borrado, temporizador y cierre de turno, con el FlowRepository simulado. */
@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest : FunSpec({

    val repo = mockk<FlowRepository>()
    val dispatcher = StandardTestDispatcher()
    val entries = MutableStateFlow<List<FlowEntryEntity>>(emptyList())

    fun entry(id: Int, size: Int, buyer: Boolean) = FlowEntryEntity(
        id = id, accessName = "Acceso 1 - Conexión Mall", direction = "Entrada", ageGroup = "x",
        companionType = "Solo", groupSize = size, adultCount = size, madePurchase = buyer, timestamp = "10:00:00"
    )

    beforeTest {
        Dispatchers.setMain(dispatcher)
        entries.value = emptyList()
        every { repo.history } returns flowOf(listOf(TestTurnos.shift(id = 1)))
        every { repo.entries } returns entries
        every { repo.accessTotals } returns flowOf(listOf(AccessTotals("Acceso 1 - Conexión Mall", 10, 4)))
        coEvery { repo.repairDateLabels() } just Runs
        coEvery { repo.backfillAccessStats() } just Runs
    }

    afterTest {
        Dispatchers.resetMain()
        clearAllMocks()
    }

    test("al crearse repara fechas y completa estadísticas, y expone los datos de Room") {
        runTest(dispatcher) {
            val vm = HistoryViewModel(repo)
            backgroundScope.launch { vm.historyList.collect {} }
            backgroundScope.launch { vm.accessTotals.collect {} }
            advanceUntilIdle()

            coVerify { repo.repairDateLabels() }
            coVerify { repo.backfillAccessStats() }
            vm.historyList.value.single().id shouldBe 1
            vm.accessTotals.value.single().totalPeople shouldBe 10
        }
    }

    test("registerGroupFlow guarda el grupo con tipo de visita y resumen de edades calculados") {
        runTest(dispatcher) {
            val saved = slot<FlowEntryEntity>()
            coEvery { repo.addEntry(capture(saved)) } just Runs
            val vm = HistoryViewModel(repo)

            vm.registerGroupFlow("Acceso 2 - Estacionamiento", "Salida", 1, 0, 2, 0, madePurchase = true)
            advanceUntilIdle()

            saved.captured.groupSize shouldBe 3
            saved.captured.companionType shouldBe "Grupo/Familia"
            saved.captured.ageGroup shouldBe "2 Adultos, 1 Niño"
            saved.captured.madePurchase shouldBe true
        }
    }

    test("registerGroupFlow con 0 personas no guarda nada") {
        runTest(dispatcher) {
            val vm = HistoryViewModel(repo)
            vm.registerGroupFlow("Acceso 1 - Conexión Mall", "Entrada", 0, 0, 0, 0, madePurchase = false)
            advanceUntilIdle()
            coVerify(exactly = 0) { repo.addEntry(any()) }
        }
    }

    test("updateEntry recalcula los campos derivados y conserva el id") {
        runTest(dispatcher) {
            val updated = slot<FlowEntryEntity>()
            coEvery { repo.updateEntry(capture(updated)) } just Runs
            val vm = HistoryViewModel(repo)

            vm.updateEntry(entry(5, 1, false), "Acceso 3 - Calle Externa", "Salida", 0, 2, 0, 0, madePurchase = true)
            advanceUntilIdle()

            updated.captured.id shouldBe 5
            updated.captured.companionType shouldBe "Pareja"
            updated.captured.ageGroup shouldBe "2 Jóvenes"
            updated.captured.accessName shouldBe "Acceso 3 - Calle Externa"

            vm.updateEntry(entry(5, 1, false), "x", "y", 0, 0, 0, 0, madePurchase = true)
            advanceUntilIdle()
            coVerify(exactly = 1) { repo.updateEntry(any()) }
        }
    }

    test("deleteEntry borra y restoreEntry lo vuelve a insertar (Deshacer)") {
        runTest(dispatcher) {
            coEvery { repo.deleteEntry(any()) } just Runs
            coEvery { repo.addEntry(any()) } just Runs
            val vm = HistoryViewModel(repo)
            val e = entry(9, 2, true)

            vm.deleteEntry(e)
            vm.restoreEntry(e)
            advanceUntilIdle()

            coVerify { repo.deleteEntry(e) }
            coVerify { repo.addEntry(e) }
        }
    }

    test("el temporizador suma un segundo por segundo y se detiene al apagarlo") {
        runTest(dispatcher) {
            val vm = HistoryViewModel(repo)
            vm.toggleSamplingTimer()
            vm.isSamplingActive.value shouldBe true

            advanceTimeBy(3_500)
            vm.timerSeconds.value shouldBe 3

            vm.toggleSamplingTimer()
            advanceTimeBy(5_000)
            vm.isSamplingActive.value shouldBe false
            vm.timerSeconds.value shouldBe 3
        }
    }

    test("cerrar turno guarda en Room, lo sube y avisa que quedó en la nube") {
        runTest(dispatcher) {
            entries.value = listOf(entry(1, 2, true), entry(2, 1, false))
            coEvery { repo.closeShift(any(), any()) } returns 11
            coEvery { repo.uploadShift(11) } returns Result.success(TestTurnos.response(4))
            val vm = HistoryViewModel(repo)
            backgroundScope.launch { vm.entriesList.collect {} }
            runCurrent()

            vm.toggleSamplingTimer()
            vm.closeShiftAndSaveToHistory()
            advanceUntilIdle()

            coVerify { repo.closeShift(match { it.totalFlow == 3 && it.buyersCount == 2 }, any()) }
            vm.syncMessage.value shouldBe "☁️ Turno guardado y subido a la nube"
            vm.isSamplingActive.value shouldBe false
            vm.timerSeconds.value shouldBe 0

            vm.clearSyncMessage()
            vm.syncMessage.value shouldBe null
        }
    }

    test("si no se puede subir, el turno queda en el teléfono y se explica por qué") {
        runTest(dispatcher) {
            entries.value = listOf(entry(1, 2, true))
            coEvery { repo.closeShift(any(), any()) } returns 12
            coEvery { repo.uploadShift(12) } returns Result.failure(ApiException("No se pudo conectar con el servidor"))
            val vm = HistoryViewModel(repo)
            backgroundScope.launch { vm.entriesList.collect {} }
            runCurrent()

            vm.closeShiftAndSaveToHistory()
            advanceUntilIdle()

            vm.syncMessage.value!! shouldContain "Turno guardado en el teléfono"
            vm.syncMessage.value!! shouldContain "No se pudo conectar"
        }
    }

    test("cerrar un turno sin registros no hace nada") {
        runTest(dispatcher) {
            val vm = HistoryViewModel(repo)
            backgroundScope.launch { vm.entriesList.collect {} }
            runCurrent()

            vm.closeShiftAndSaveToHistory()
            advanceUntilIdle()

            coVerify(exactly = 0) { repo.closeShift(any(), any()) }
        }
    }
})
