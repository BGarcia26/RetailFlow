package com.example.retailflow.ui.viewmodel

import com.example.retailflow.data.local.HistoryEntity
import com.example.retailflow.data.local.ShiftAccessEntity
import com.example.retailflow.data.remote.TestTurnos
import com.example.retailflow.data.repository.ApiException
import com.example.retailflow.data.repository.FlowRepository
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class EditShiftViewModelTest : FunSpec({

    val repo = mockk<FlowRepository>()
    val stats = listOf(ShiftAccessEntity(shiftId = 4, accessName = "Acceso 1 - Conexión Mall", totalPeople = 6, buyersCount = 2))

    beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    afterTest {
        Dispatchers.resetMain()
        clearAllMocks()
    }

    fun loaded(remoteId: Long?): EditShiftViewModel {
        val shift = TestTurnos.shift(id = 4, remoteId = remoteId).copy(shiftTime = "Tarde (16:30 hrs)")
        coEvery { repo.getShift(4) } returns shift
        coEvery { repo.getShiftStats(4) } returns stats
        return EditShiftViewModel(repo).also { it.load(4) }
    }

    test("carga el turno en el formulario") {
        val vm = loaded(remoteId = null)

        vm.state.value.isLoading shouldBe false
        vm.state.value.form?.totalPeople shouldBe 6
    }

    test("si el turno no existe lo indica") {
        coEvery { repo.getShift(9) } returns null
        val vm = EditShiftViewModel(repo)

        vm.load(9)

        vm.state.value.notFound shouldBe true
    }

    test("no vuelve a cargar el mismo turno (ej: al girar la pantalla)") {
        val vm = loaded(remoteId = null)
        vm.load(4)
        coVerify(exactly = 1) { repo.getShift(4) }
    }

    test("editar un acceso actualiza el total en vivo") {
        val vm = loaded(remoteId = null)

        vm.onAccessChange(1, people = "3")
        vm.onAccessChange(1, buyers = "1")

        vm.state.value.form?.totalPeople shouldBe 9
        vm.state.value.form?.totalBuyers shouldBe 3
    }

    test("guardar un turno local lo actualiza en Room y avisa") {
        val vm = loaded(remoteId = null)
        val saved = slot<HistoryEntity>()
        coEvery { repo.updateShift(capture(saved), any()) } returns Result.success(Unit)

        vm.onChange { it.copy(slot = "Noche") }
        vm.save()

        saved.captured.shiftTime shouldBe "Noche (16:30 hrs)"
        vm.state.value.saved shouldBe true
        vm.state.value.resultMessage shouldBe "Turno actualizado"

        vm.onSavedHandled()
        vm.state.value.saved shouldBe false
    }

    test("guardar un turno subido informa que la nube también se actualizó") {
        val vm = loaded(remoteId = 40)
        coEvery { repo.updateShift(any(), any()) } returns Result.success(Unit)

        vm.save()

        vm.state.value.resultMessage shouldBe "Turno actualizado en el teléfono y en la nube"
    }

    test("si la nube falla el cambio local queda guardado y se explica") {
        val vm = loaded(remoteId = 40)
        coEvery { repo.updateShift(any(), any()) } returns Result.failure(ApiException("Sin conexión"))

        vm.save()

        vm.state.value.saved shouldBe true
        vm.state.value.resultMessage!! shouldContain "No se pudo actualizar la nube: Sin conexión"
    }

    test("con el formulario inválido no se guarda nada") {
        val vm = loaded(remoteId = null)
        vm.onChange { it.copy(time = "99:99") }

        vm.save()

        coVerify(exactly = 0) { repo.updateShift(any(), any()) }
        vm.state.value.saved shouldBe false
    }

    test("digits deja solo números y máximo 5 cifras") {
        EditShiftViewModel.digits("12a3-456789") shouldBe "12345"
    }
})
