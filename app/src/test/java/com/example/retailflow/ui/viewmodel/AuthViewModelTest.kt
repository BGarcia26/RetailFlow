package com.example.retailflow.ui.viewmodel

import com.example.retailflow.data.local.UserEntity
import com.example.retailflow.data.repository.UserRepository
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.Runs
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.io.File

/**
 * Login, registro y sesión. El UserRepository es un mock y el tiempo es virtual:
 * advanceUntilIdle() salta el delay(600) que muestra el indicador de carga.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest : FunSpec({

    val repo = mockk<UserRepository>()
    val dispatcher = StandardTestDispatcher()
    val user = UserEntity(id = 7, fullName = "Ana Pérez", email = "ana@rinconsur.com", passwordHash = "h", salt = "s")

    beforeTest { Dispatchers.setMain(dispatcher) }
    afterTest {
        Dispatchers.resetMain()
        clearAllMocks()
    }

    fun loginWith(vm: AuthViewModel, email: String, pass: String) {
        vm.onEmailChange(email)
        vm.onPassChange(pass)
    }

    fun fillRegister(vm: AuthViewModel, name: String, email: String, pass: String, confirm: String = pass) {
        vm.onRegisterNameChange(name)
        vm.onRegisterEmailChange(email)
        vm.onRegisterPassChange(pass)
        vm.onRegisterConfirmChange(confirm)
    }

    test("el botón de login se habilita solo con correo válido y contraseña") {
        val vm = AuthViewModel(repo)

        vm.onEmailChange("correo-malo")
        vm.loginState.value.emailError shouldNotBe null
        vm.loginState.value.canSubmit shouldBe false

        loginWith(vm, "ana@rinconsur.com", "")
        vm.loginState.value.canSubmit shouldBe false

        vm.onPassChange("Clave123")
        vm.loginState.value.canSubmit shouldBe true
    }

    test("login correcto marca loggedIn, limpia el formulario y abre la sesión") {
        runTest(dispatcher) {
            coEvery { repo.login("ana@rinconsur.com", "Clave123") } returns user
            every { repo.observeUser(7) } returns flowOf(user)
            val vm = AuthViewModel(repo)
            backgroundScope.launch { vm.currentUser.collect {} }

            loginWith(vm, "ana@rinconsur.com", "Clave123")
            vm.login()
            runCurrent() // la corrutina arranca y queda esperando el delay(600): se ve la carga
            vm.loginState.value.isSubmitting shouldBe true
            advanceUntilIdle()

            vm.loginState.value.loggedIn shouldBe true
            vm.loginState.value.pass shouldBe ""
            vm.currentUser.value shouldBe user

            vm.onLoginHandled()
            vm.loginState.value.loggedIn shouldBe false
        }
    }

    test("login con credenciales incorrectas muestra el error y permite reintentar") {
        runTest(dispatcher) {
            coEvery { repo.login(any(), any()) } returns null
            val vm = AuthViewModel(repo)

            loginWith(vm, "ana@rinconsur.com", "mala")
            vm.login()
            advanceUntilIdle()

            vm.loginState.value.authError shouldBe "Correo o contraseña incorrectos"
            vm.loginState.value.isSubmitting shouldBe false
            vm.loginState.value.canSubmit shouldBe true
        }
    }

    test("login con el formulario inválido no consulta el repositorio") {
        runTest(dispatcher) {
            val vm = AuthViewModel(repo)
            vm.login()
            advanceUntilIdle()
            coVerify(exactly = 0) { repo.login(any(), any()) }
        }
    }

    test("registro: valida en vivo y solo habilita el botón con todo correcto") {
        val vm = AuthViewModel(repo)

        fillRegister(vm, "Al", "ana@gmail.com", "corta", "otra")
        val s = vm.registerState.value
        s.nameError shouldNotBe null
        s.emailError shouldBe "Debe pertenecer al dominio @rinconsur.com"
        s.passError shouldNotBe null
        s.confirmError shouldBe "Las contraseñas no coinciden"
        s.canSubmit shouldBe false

        fillRegister(vm, "Ana Pérez", "ana@rinconsur.com", "Clave123")
        vm.registerState.value.canSubmit shouldBe true
        vm.registerState.value.strength shouldBe 3

        vm.clearRegisterForm()
        vm.registerState.value shouldBe RegisterUiState()
    }

    test("registro exitoso marca registered e inicia sesión con la cuenta nueva") {
        runTest(dispatcher) {
            coEvery { repo.register("Ana Pérez", "ana@rinconsur.com", "Clave123") } returns Result.success(7)
            every { repo.observeUser(7) } returns flowOf(user)
            val vm = AuthViewModel(repo)
            backgroundScope.launch { vm.currentUser.collect {} }

            fillRegister(vm, "Ana Pérez", "ana@rinconsur.com", "Clave123")
            vm.register()
            advanceUntilIdle()

            vm.registerState.value.registered shouldBe true
            vm.currentUser.value?.id shouldBe 7
        }
    }

    test("registro con correo repetido muestra el mensaje del repositorio") {
        runTest(dispatcher) {
            coEvery { repo.register(any(), any(), any()) } returns
                Result.failure(IllegalStateException("Ya existe una cuenta con ese correo"))
            val vm = AuthViewModel(repo)

            fillRegister(vm, "Ana Pérez", "ana@rinconsur.com", "Clave123")
            vm.register()
            advanceUntilIdle()

            vm.registerState.value.registerError shouldBe "Ya existe una cuenta con ese correo"
            vm.registerState.value.isSubmitting shouldBe false
            vm.registerState.value.canSubmit shouldBe true
        }
    }

    test("logout cierra la sesión") {
        runTest(dispatcher) {
            coEvery { repo.login(any(), any()) } returns user
            every { repo.observeUser(7) } returns flowOf(user)
            val vm = AuthViewModel(repo)
            backgroundScope.launch { vm.currentUser.collect {} }
            loginWith(vm, "ana@rinconsur.com", "Clave123")
            vm.login()
            advanceUntilIdle()

            vm.logout()
            advanceUntilIdle()

            vm.currentUser.value shouldBe null
        }
    }

    test("cambiar la foto guarda la ruta nueva y borra el archivo anterior") {
        runTest(dispatcher) {
            val oldPhoto = File.createTempFile("avatar_viejo", ".jpg")
            coEvery { repo.login(any(), any()) } returns user
            every { repo.observeUser(7) } returns flowOf(user)
            coEvery { repo.getPhotoPath(7) } returns oldPhoto.absolutePath
            coEvery { repo.updatePhoto(7, "/nueva.jpg") } just Runs
            val vm = AuthViewModel(repo)
            loginWith(vm, "ana@rinconsur.com", "Clave123")
            vm.login()
            advanceUntilIdle()

            vm.setProfilePhoto("/nueva.jpg")
            advanceUntilIdle()
            // deleteFile corre en Dispatchers.IO: se espera a que termine
            for (i in 1..50) if (oldPhoto.exists()) Thread.sleep(20)

            coVerify { repo.updatePhoto(7, "/nueva.jpg") }
            oldPhoto.exists() shouldBe false
        }
    }

    test("sin sesión iniciada no se puede cambiar la foto") {
        runTest(dispatcher) {
            val vm = AuthViewModel(repo)
            vm.setProfilePhoto("/nueva.jpg")
            advanceUntilIdle()
            coVerify(exactly = 0) { repo.updatePhoto(any(), any()) }
        }
    }
})
