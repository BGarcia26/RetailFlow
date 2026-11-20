package com.example.retailflow.ui.viewmodel

import com.example.retailflow.data.remote.TestTurnos
import com.example.retailflow.data.repository.ApiException
import com.example.retailflow.data.repository.FlowRepository
import com.example.retailflow.data.repository.RemoteTurnoRepository
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.Runs
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

/**
 * viewModelScope usa Dispatchers.Main, que no existe fuera de Android:
 * se reemplaza por un dispatcher de pruebas que ejecuta las corrutinas al instante.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CloudViewModelTest : FunSpec({

    val flowRepo = mockk<FlowRepository>()
    val remote = mockk<RemoteTurnoRepository>()
    lateinit var viewModel: CloudViewModel

    beforeTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = CloudViewModel(flowRepo, remote)
    }

    afterTest {
        Dispatchers.resetMain()
        clearAllMocks()
    }

    test("loadCloudList muestra la lista que devuelve el servidor") {
        coEvery { remote.getAll() } returns Result.success(listOf(TestTurnos.response(1), TestTurnos.response(2)))

        viewModel.loadCloudList()

        val state = viewModel.listState.value
        state.shouldBeInstanceOf<CloudListState.Success>()
        state.turnos.size shouldBe 2
    }

    test("loadCloudList muestra el mensaje de error si falla") {
        coEvery { remote.getAll() } returns Result.failure(ApiException("No se pudo conectar con el servidor"))

        viewModel.loadCloudList()

        viewModel.listState.value shouldBe CloudListState.Error("No se pudo conectar con el servidor")
    }

    test("upload sube el turno y muestra el id asignado por el servidor") {
        coEvery { flowRepo.uploadShift(1) } returns Result.success(TestTurnos.response(10))

        viewModel.upload(TestTurnos.shift(id = 1))

        viewModel.detail.value.remote?.id shouldBe 10L
        viewModel.detail.value.message!! shouldContain "#10"
    }

    test("saveNotes hace PUT con la observación nueva sobre el id remoto") {
        val shift = TestTurnos.shift(id = 1, remoteId = 10)
        coEvery { remote.update(10, any()) } returns Result.success(TestTurnos.response(10, notes = "Poco flujo"))

        viewModel.saveNotes(shift, "Poco flujo")

        coVerify { remote.update(10, match { it.notes == "Poco flujo" }) }
        viewModel.detail.value.remote?.notes shouldBe "Poco flujo"
    }

    test("si el turno ya no existe en la nube (404) se desvincula en Room") {
        val shift = TestTurnos.shift(id = 3, remoteId = 30)
        coEvery { remote.getById(30) } returns Result.failure(ApiException("No existe", 404))
        coEvery { flowRepo.unlinkFromCloud(3) } just Runs

        viewModel.loadDetail(shift)

        coVerify { flowRepo.unlinkFromCloud(3) }
        viewModel.detail.value.isError shouldBe true
    }

    test("un error al borrar conserva el estado y muestra el mensaje") {
        val shift = TestTurnos.shift(id = 4, remoteId = 40)
        coEvery { flowRepo.deleteFromCloud(shift) } returns Result.failure(ApiException("Sin conexión"))

        viewModel.deleteFromCloud(shift)

        viewModel.detail.value.isLoading shouldBe false
        viewModel.detail.value.message shouldBe "Sin conexión"
    }
})
