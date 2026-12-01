package com.example.retailflow.data.repository

import com.example.retailflow.data.local.UserDao
import com.example.retailflow.data.local.UserEntity
import com.example.retailflow.util.PasswordHasher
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
import io.mockk.slot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf

/** Registro, login y foto de perfil contra un UserDao simulado. */
class UserRepositoryTest : FunSpec({

    val dao = mockk<UserDao>()
    val repo = UserRepository(dao)

    afterTest { clearAllMocks() }

    test("register guarda el correo en minúsculas y la contraseña como hash, nunca en texto plano") {
        val saved = slot<UserEntity>()
        coEvery { dao.findByEmail("ana@rinconsur.com") } returns null
        coEvery { dao.insert(capture(saved)) } returns 3L

        val result = repo.register("  Ana Pérez ", " Ana@RinconSur.com ", "Clave123")

        result.getOrNull() shouldBe 3
        saved.captured.email shouldBe "ana@rinconsur.com"
        saved.captured.fullName shouldBe "Ana Pérez"
        saved.captured.passwordHash shouldNotBe "Clave123"
        PasswordHasher.verify("Clave123", saved.captured.salt, saved.captured.passwordHash) shouldBe true
    }

    test("register rechaza un correo ya registrado") {
        coEvery { dao.findByEmail("ana@rinconsur.com") } returns
            UserEntity(id = 1, fullName = "Ana", email = "ana@rinconsur.com", passwordHash = "h", salt = "s")

        repo.register("Ana", "ana@rinconsur.com", "Clave123").exceptionOrNull()?.message shouldBe
            "Ya existe una cuenta con ese correo"
        coVerify(exactly = 0) { dao.insert(any()) }
    }

    test("si la base falla al insertar se devuelve un error legible") {
        coEvery { dao.findByEmail(any()) } returns null
        coEvery { dao.insert(any()) } throws RuntimeException("UNIQUE constraint failed")

        repo.register("Ana", "ana@rinconsur.com", "Clave123").exceptionOrNull()?.message shouldBe
            "No se pudo crear la cuenta. Intenta nuevamente"
    }

    test("login devuelve el usuario solo si la contraseña coincide") {
        val salt = PasswordHasher.newSalt()
        val user = UserEntity(
            id = 1, fullName = "Ana", email = "ana@rinconsur.com",
            passwordHash = PasswordHasher.hash("Clave123", salt), salt = salt
        )
        coEvery { dao.findByEmail("ana@rinconsur.com") } returns user

        repo.login(" ANA@rinconsur.com ", "Clave123") shouldBe user
        repo.login("ana@rinconsur.com", "otra") shouldBe null
    }

    test("login con un correo que no existe devuelve null") {
        coEvery { dao.findByEmail(any()) } returns null
        repo.login("nadie@rinconsur.com", "Clave123") shouldBe null
    }

    test("lectura y actualización de la foto de perfil delegan en el DAO") {
        val user = UserEntity(id = 2, fullName = "B", email = "b@rinconsur.com", passwordHash = "h", salt = "s")
        every { dao.observeById(2) } returns flowOf(user)
        coEvery { dao.getPhotoPath(2) } returns "/foto.jpg"
        coEvery { dao.updatePhoto(2, "/nueva.jpg") } just Runs

        repo.observeUser(2).first() shouldBe user
        repo.getPhotoPath(2) shouldBe "/foto.jpg"
        repo.updatePhoto(2, "/nueva.jpg")

        coVerify { dao.updatePhoto(2, "/nueva.jpg") }
    }
})
