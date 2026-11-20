# 🛒 RetailFlow - Sistema de Monitoreo y Análisis de Flujo en Retail

**RetailFlow** es una aplicación móvil nativa para Android diseñada para la toma de muestras, análisis demográfico y control de tránsito de personas en accesos de tiendas y centros comerciales. 

Permite a los supervisores de tienda registrar en tiempo real ingresos por rango etario, sentido de circulación, acompañamiento y conversión de compra, consolidando la información en una base de datos local SQLite mediante **Room** y sincronizando los turnos cerrados con un **backend Spring Boot** mediante **Retrofit**.

---

## 🛠️ Tecnologías y Arquitectura

La aplicación está desarrollada siguiendo las buenas prácticas recomendadas por Google para el desarrollo nativo en Android:

* **Lenguaje:** Kotlin
* **UI Framework:** Jetpack Compose (Declarativo)
* **Arquitectura:** MVVM (Model-View-ViewModel) con capa de repositorios
* **Persistencia Local:** Room Database (SQLite), versión 7 con migraciones `MIGRATION_4_5`, `MIGRATION_5_6` y `MIGRATION_6_7`
* **Conexión a la nube:** Retrofit 2 + Gson contra la API REST de [RetailFlow-backend](../RetailFlow-backend) (Spring Boot, desplegable en Render)
* **Asincronía:** Corrutinas de Kotlin + StateFlow
* **Navegación:** Navigation Component con `NavHost` y rutas tipadas (`Route`)
* **Diseño:** Material Design 3
* **Tests:** JUnit 5, Kotest, MockK y MockWebServer

---

## 📱 Pantallas y Funcionalidades

1. **🔐 Autenticación (`LoginScreen`):**
   * Validación en vivo del formato del correo mediante `AuthViewModel` e inmutabilidad con `LoginUiState`.
   * Verifica las credenciales contra Room y muestra un error si no coinciden. Las cuentas se crean en la app: no hay un usuario de ejemplo precargado.
2. **📝 Crear cuenta (`RegisterScreen`):**
   * Nombre, correo corporativo `@rinconsur.com`, contraseña (mínimo 8 caracteres, una mayúscula y un número) y confirmación, con errores en vivo e indicador animado de seguridad.
   * La contraseña se guarda como hash SHA-256 con salt, nunca en texto plano.
3. **🔑 Recuperar contraseña (`RecoverPasswordScreen`):**
   * Valida el dominio corporativo y simula el envío del código con una corrutina (no se envía ningún correo real).
4. **📊 Dashboard (`DashboardScreen`):**
   * Vista consolidada por punto de acceso (*Conexión Mall, Estacionamiento, Calle Externa, Pasarela Metro*).
   * Cálculo en vivo de porcentaje de compradores vs. tránsito.
   * Datos reales: suma de **todos los turnos cerrados** (tabla `shift_access_stats`, personas y compradores por acceso) más el turno en curso. Ya no usa cifras base inventadas.
   * La app parte sin datos de ejemplo. Los turnos cerrados antes de la versión 6 de la BD reparten los compradores por acceso de forma estimada (proporcional); los turnos nuevos guardan el valor exacto.
5. **⏱️ Consola de Muestreo (`CaptureScreen`):**
   * Temporizador asíncrono controlado con corrutinas (`delay`).
   * Captura en 1-Tap por grupo etario (*Niños, Jóvenes, Adultos, Seniors*) y tipo de visita (*Solo, Pareja, Grupo*), con vibración al guardar.
6. **📈 Bitácora y Demografía (`DemographicsScreen`):**
   * Métricas detalladas del turno en curso con opción de borrado o edición.
   * Editar un registro (`EditEntryDialog`) recalcula edad, tipo de visita y tamaño del grupo. Borrarlo ofrece "Deshacer".
7. **📜 Historial y Detalles (`HistoryScreen` / `ShiftDetailScreen`):**
   * Cierre de turno con confirmación y almacenamiento persistente de históricos.
   * Al cerrar un turno se guarda primero en Room y luego se sube a la nube. Si no hay conexión el turno no se pierde: queda "📱 Solo en el teléfono" y se puede subir después.
   * Compartir el reporte de un turno con `Intent.ACTION_SEND`.
   * Tarjeta **Nube** en el detalle: subir (POST), ver la observación (GET), editarla (PUT) y eliminar la copia del servidor (DELETE).
8. **☁️ Turnos en la Nube (`CloudShiftsScreen`):**
   * Lista lo que hay en el servidor (GET), con estados de carga, error con "Reintentar" y lista vacía.
9. **👤 Perfil y foto (`ProfileScreen`):**
   * Foto desde la cámara (`TakePicture` + `FileProvider`) o la galería (`PickVisualMedia`), sin permisos peligrosos.
   * La imagen se reduce, se corrige su rotación EXIF y se guarda en `filesDir/avatars`; la ruta queda en Room y la foto anterior se borra.

---

## ☁️ Conexión con el backend (Retrofit)

| Pieza | Dónde | Qué hace |
|---|---|---|
| Permiso de internet | `AndroidManifest.xml` | `android.permission.INTERNET`, y `network_security_config.xml` permite HTTP solo hacia el PC (`10.0.2.2`) |
| Dependencias | `app/build.gradle.kts` | `retrofit` y `converter-gson` 2.11.0 |
| `ApiService` | `data/remote/ApiService.kt` | Los métodos HTTP: `GET`, `POST`, `PUT` y `DELETE` sobre `api/turnos` |
| `RetrofitClient` | `data/remote/RetrofitClient.kt` | URL base, conversor Gson y tiempos de espera |
| `RemoteTurnoRepository` | `data/repository/` | Envuelve la API y traduce errores (sin red, 404, 500) a mensajes en español |

La **URL base** se cambia en `gradle.properties`, sin tocar el código:

```properties
# Backend en el PC, visto desde el emulador
retailflow.apiBaseUrl=http://10.0.2.2:8080/
# Backend en Render
retailflow.apiBaseUrl=https://<tu-servicio>.onrender.com/
```

Room sigue siendo la base principal: la app funciona sin internet y la nube es una copia.
Cada turno guarda en `remoteId` el id que le asignó el servidor (`null` = todavía no se sube).

---

## 📁 Estructura del Proyecto

```text
com.example.retailflow/
├── data/
│   ├── AccessZones.kt       # Lista única de accesos
│   ├── local/               # Entidades Room, DAOs y AppDatabase (SQLite)
│   │   ├── AppDatabase.kt
│   │   ├── FlowEntryEntity.kt
│   │   ├── HistoryDao.kt
│   │   ├── HistoryEntity.kt
│   │   ├── ShiftAccessEntity.kt
│   │   ├── UserDao.kt
│   │   └── UserEntity.kt
│   ├── remote/              # Retrofit: ApiService, RetrofitClient, DTOs y mapper
│   └── repository/          # Única puerta a los datos para los ViewModels
│       ├── FlowRepository.kt
│       ├── RemoteTurnoRepository.kt
│       └── UserRepository.kt
├── domain/
│   ├── AccessStatsCalculator.kt
│   └── ShiftSummarizer.kt   # Convierte los registros en vivo en un turno del historial
├── navigation/
│   ├── AppNavGraph.kt       # NavHost completo y transiciones animadas
│   └── Route.kt             # Rutas centralizadas con Sealed Classes
├── ui/
│   ├── components/          # Barras, AgeCounterRow, AppearAnimated, CloudSyncCard, ConversionBar, EditEntryDialog, UserAvatar
│   ├── screens/             # Pantallas Composable (Login, Register, Dashboard, Capture, Cloud, etc.)
│   ├── theme/               # Paleta de colores, tipografía y tema Material 3
│   └── viewmodel/           # AuthViewModel, HistoryViewModel, CloudViewModel y AppViewModelFactory
├── util/                    # Validators, PasswordHasher, FlowCalculations, ShiftReport, ImageUtils
└── MainActivity.kt          # Punto de entrada: Scaffold y barras
```

---

## ▶️ Compilar y probar

Gradle debe ejecutarse con **JDK 17 o 21**. Kotlin 2.0.21 no reconoce JDK 25, que es el que trae la versión actual de Android Studio.

```bash
./gradlew :app:assembleDebug
```

```bash
./gradlew :app:testDebugUnitTest
```

Los tests corren sobre **JUnit 5**:

| Test | Herramientas | Qué comprueba |
|---|---|---|
| `ApiServiceTest` | Kotest + MockWebServer | Método, ruta y JSON de cada petición, y la lectura de la respuesta |
| `RetrofitClientTest` | Kotest + MockWebServer | URL base, tiempos de espera y armado de rutas |
| `RemoteTurnoRepositoryTest` | Kotest + MockK | Éxitos, errores 404/500 y falta de conexión |
| `CloudViewModelTest` | Kotest + MockK + coroutines-test | Estados de la lista y acciones de la tarjeta Nube |
| `TurnoMapperTest` | Kotest | Conversión de un turno de Room al JSON del backend |
| `ValidatorsTest`, `FlowCalculationsTest`, ... | JUnit 5 | Lógica pura de la app |
