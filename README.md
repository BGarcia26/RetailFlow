# 🛒 RetailFlow - Sistema de Monitoreo y Análisis de Flujo en Retail

**RetailFlow** es una aplicación móvil nativa para Android diseñada para la toma de muestras, análisis demográfico y control de tránsito de personas en accesos de tiendas y centros comerciales.

Permite a los supervisores de tienda registrar en tiempo real ingresos por rango etario, sentido de circulación, acompañamiento y conversión de compra, consolidando la información en una base de datos local SQLite mediante **Room**, sincronizando los turnos cerrados con un **microservicio propio en Spring Boot** y mostrando el clima actual desde una **API externa**, ambos mediante **Retrofit**.

| Repositorio | Contenido |
|---|---|
| [BGarcia26/RetailFlow](https://github.com/BGarcia26/RetailFlow) | App móvil (Kotlin + Jetpack Compose) |
| [BGarcia26/RetailFlow-backend](https://github.com/BGarcia26/RetailFlow-backend) | Microservicio de turnos (Spring Boot + PostgreSQL), desplegado en Render |

---

## 1. 📛 Nombre del proyecto

**RetailFlow** - Monitoreo de flujo de personas y conversión de compra para la sucursal Mall Plaza Sur (Rincón Sur).

---

## 2. 👥 Integrantes

| Integrante | GitHub |
|---|---|
| Benjamín García | [@BGarcia26](https://github.com/BGarcia26) |
| Nicolás Lara | [@NicoLara28](https://github.com/NicoLara28) |

---

## 3. 📱 Funcionalidades

1. **🔐 Autenticación (`LoginScreen`):**
   * Validación en vivo del formato del correo mediante `AuthViewModel` e inmutabilidad con `LoginUiState`.
   * Verifica las credenciales contra Room y muestra un error si no coinciden. Las cuentas se crean en la app: no hay un usuario de ejemplo precargado.
2. **📝 Crear cuenta (`RegisterScreen`):**
   * Nombre, correo corporativo `@rinconsur.com`, contraseña (mínimo 8 caracteres, una mayúscula y un número) y confirmación, con errores en vivo e indicador animado de seguridad.
   * La contraseña se guarda como hash SHA-256 con salt, nunca en texto plano.
3. **🔑 Recuperar contraseña (`RecoverPasswordScreen`):**
   * Valida el dominio corporativo y simula el envío del código con una corrutina (no se envía ningún correo real).
4. **📊 Dashboard (`DashboardScreen`):**
   * **Clima actual en Santiago** desde la API externa Open-Meteo (temperatura, sensación térmica, humedad y viento), con botón para actualizar. Sirve de contexto: la lluvia o el calor cambian el flujo de personas.
   * Vista consolidada por punto de acceso (*Conexión Mall, Estacionamiento, Calle Externa, Pasarela Metro*) con el porcentaje de compradores vs. tránsito.
   * Datos reales: suma de **todos los turnos cerrados** (tabla `shift_access_stats`) más el turno en curso.
5. **⏱️ Consola de Muestreo (`CaptureScreen`):**
   * Temporizador asíncrono controlado con corrutinas (`delay`).
   * Captura en 1-Tap por grupo etario (*Niños, Jóvenes, Adultos, Seniors*) y tipo de visita (*Solo, Pareja, Grupo*), con vibración al guardar.
6. **📈 Bitácora y Demografía (`DemographicsScreen`):**
   * Métricas detalladas del turno en curso con opción de borrado o edición.
   * Editar un registro (`EditEntryDialog`) recalcula edad, tipo de visita y tamaño del grupo. Borrarlo ofrece "Deshacer".
7. **📜 Historial y Detalles (`HistoryScreen` / `ShiftDetailScreen`):**
   * Cierre de turno con confirmación. Se guarda primero en Room y luego se sube al microservicio. Si no hay conexión el turno no se pierde: queda "📱 Solo en el teléfono" y se puede subir después.
   * **Editar un turno ya cerrado (`EditShiftScreen`):** fecha, horario, personas y compradores por acceso, edades y tipo de visita. El total se calcula desde los accesos, las edades deben sumar ese total y los compradores no pueden superar a las personas de su acceso. Se recalculan el % de tránsito, el resumen por acceso y las estadísticas del Dashboard. Si el turno está en la nube, también se actualiza allá (PUT) conservando su observación.
   * Tarjeta **Nube** en el detalle: subir (POST), ver la observación (GET), editarla (PUT) y eliminar la copia del servidor (DELETE).
   * Compartir el reporte de un turno con `Intent.ACTION_SEND`.
8. **☁️ Turnos en la Nube (`CloudShiftsScreen`):**
   * Lista lo que hay en el microservicio (GET), con estados de carga, error con "Reintentar" y lista vacía.
9. **👤 Perfil y foto (`ProfileScreen`):**
   * Foto desde la cámara (`TakePicture` + `FileProvider`) o la galería (`PickVisualMedia`), sin permisos peligrosos.

**Tecnologías:** Kotlin, Jetpack Compose, Material 3, MVVM con repositorios, Room (SQLite, versión 7), Retrofit 2 + Gson, corrutinas + StateFlow, Navigation Compose. Tests con JUnit 5, Kotest, MockK y MockWebServer.

---

## 4. 🔗 Endpoints utilizados

### Microservicio propio (Spring Boot) - [RetailFlow-backend](https://github.com/BGarcia26/RetailFlow-backend)

URL base en producción (Render): `https://retailflow-api-7kxw.onrender.com/`

| Método | Endpoint | Uso en la app |
|---|---|---|
| GET | `/api/turnos` | Pantalla "Turnos en la nube" |
| GET | `/api/turnos/{id}` | Tarjeta Nube del detalle (lee la observación) |
| POST | `/api/turnos` | Al cerrar un turno o con "Subir a la nube" |
| PUT | `/api/turnos/{id}` | "Editar" la observación o editar un turno cerrado que ya estaba en la nube |
| DELETE | `/api/turnos/{id}` | "Eliminar" la copia de la nube |
| GET | `/api/health` | Comprobar que el servicio está activo (y despertarlo) |

### API externa - [Open-Meteo](https://open-meteo.com) (gratuita, sin clave)

| Método | Endpoint | Uso en la app |
|---|---|---|
| GET | `https://api.open-meteo.com/v1/forecast?latitude=-33.45&longitude=-70.66&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m&timezone=America/Santiago` | Tarjeta "Clima en Santiago" del Dashboard |

La API externa usa su propia instancia de Retrofit y su propio repositorio: no lee ni escribe en Room ni en el microservicio.

### Dónde está cada pieza de Retrofit

| Pieza | Archivo |
|---|---|
| Permiso de internet | `app/src/main/AndroidManifest.xml` |
| Dependencias | `app/build.gradle.kts` (`retrofit` y `converter-gson` 2.11.0) |
| Métodos HTTP del microservicio | `data/remote/ApiService.kt` |
| Métodos HTTP de la API externa | `data/remote/weather/WeatherApi.kt` |
| URLs base | `data/remote/RetrofitClient.kt` (la del microservicio se cambia en `gradle.properties`) |
| Repositorios | `data/repository/RemoteTurnoRepository.kt`, `WeatherRepository.kt`, `FlowRepository.kt` |

---

## 5. ▶️ Pasos para ejecutar

### Requisitos
* Android Studio con un emulador o un teléfono con Android 7.0 (API 24) o superior.
* Gradle debe ejecutarse con **JDK 17 o 21** (Kotlin 2.0.21 no reconoce JDK 25). En Android Studio: *Settings → Build Tools → Gradle → Gradle JDK*.

### Opción A: instalar el APK firmado
```bash
adb install apk/RetailFlow-release.apk
```

### Opción B: ejecutar desde el código
1. Clonar el repositorio y abrirlo en Android Studio.
2. Esperar la sincronización de Gradle y pulsar **Run ▶**.
3. En la app, crear una cuenta desde **"Crear cuenta"** (correo `@rinconsur.com`).

### Backend
* Ya está desplegado en Render. El plan gratuito lo suspende tras unos 15 minutos sin uso: antes de usar la app abrir `https://retailflow-api-7kxw.onrender.com/api/health` y esperar `{"status":"ok"}` (puede tardar cerca de un minuto).
* Para usarlo en el PC, ver el README de [RetailFlow-backend](https://github.com/BGarcia26/RetailFlow-backend) y cambiar en `gradle.properties`: `retailflow.apiBaseUrl=http://10.0.2.2:8080/`.

### Tests y cobertura
```bash
./gradlew :app:testDebugUnitTest
```
```bash
./gradlew :app:jacocoLogicVerification
```
El segundo comando corre los tests, genera el reporte en `app/build/reports/jacoco/jacocoLogicReport/html/index.html` y **falla si la cobertura de la lógica baja del 80 %**.

**Resultado:** 124 tests, todos pasan. Cobertura de la lógica (ViewModels, Repositories, capa remota, domain y util): **98,1 % de líneas**, 92,8 % de instrucciones y 79,7 % de ramas. Las pantallas Compose quedan fuera de la medición; también `ImageUtils`, que solo funciona en un dispositivo.

| Test | Herramientas | Qué comprueba |
|---|---|---|
| `AuthViewModelTest` | Kotest + MockK + coroutines-test | Login, registro, validaciones, sesión y foto de perfil |
| `HistoryViewModelTest` | Kotest + MockK + coroutines-test | Captura, edición, borrado, temporizador y cierre de turno con subida a la nube |
| `EditShiftViewModelTest`, `ShiftEditFormTest` | Kotest + MockK | Editar un turno cerrado: validaciones, recálculos y guardado en Room y la nube |
| `CloudViewModelTest`, `WeatherViewModelTest` | Kotest + MockK | Estados de la nube y del clima |
| `FlowRepositoryTest`, `UserRepositoryTest` | Kotest + MockK | Room + nube, transacciones, registro y login |
| `RemoteTurnoRepositoryTest`, `WeatherRepositoryTest` | Kotest + MockK | Éxitos, errores HTTP y falta de conexión |
| `ApiServiceTest`, `WeatherApiTest`, `RetrofitClientTest` | Kotest + MockWebServer | Método, ruta, parámetros y JSON de cada petición |
| `ValidatorsTest`, `FlowCalculationsTest`, ... | JUnit 5 | Lógica pura de la app |

---

## 6. 🔏 APK firmado y llave .jks

| Archivo | Descripción |
|---|---|
| `apk/RetailFlow-release.apk` | APK de release firmado |
| `keystore/retailflow-release.jks` | Llave de firma (PKCS12, RSA 2048, alias `retailflow`, válida hasta 2054) |
| `keystore.properties` | Ruta, alias y contraseñas de la llave |
| `app/build.gradle.kts` | `signingConfigs.release`, que lee `keystore.properties` |

Para generar de nuevo el APK firmado:
```bash
./gradlew :app:assembleRelease
```
Queda en `app/build/outputs/apk/release/app-release.apk`.

> La pauta pide entregar la llave en el repositorio. En un proyecto real, el `.jks` y sus contraseñas **nunca** se suben a GitHub.

Verificación de la llave y de la firma del APK (salida real de `keytool` y `apksigner`):

![APK firmado y llave .jks](docs/firma-apk.png)

---

## 📁 Estructura del Proyecto

```text
com.example.retailflow/
├── data/
│   ├── AccessZones.kt       # Lista única de accesos
│   ├── local/               # Entidades Room, DAOs y AppDatabase (SQLite)
│   ├── remote/              # Retrofit: ApiService, RetrofitClient, DTOs y mapper
│   │   └── weather/         # API externa Open-Meteo: WeatherApi y DTOs
│   └── repository/          # FlowRepository, RemoteTurnoRepository, UserRepository, WeatherRepository
├── domain/                  # AccessStatsCalculator, ShiftSummarizer, ShiftEditForm
├── navigation/              # AppNavGraph (NavHost y transiciones) y Route
├── ui/
│   ├── components/          # Barras, CloudSyncCard, WeatherCard, EditEntryDialog, UserAvatar, ...
│   ├── screens/             # Pantallas Composable
│   ├── theme/               # Colores, tipografía y tema Material 3
│   └── viewmodel/           # AuthViewModel, HistoryViewModel, CloudViewModel, WeatherViewModel, EditShiftViewModel y AppViewModelFactory
├── util/                    # Validators, PasswordHasher, FlowCalculations, ShiftReport, ImageUtils
└── MainActivity.kt          # Punto de entrada: Scaffold y barras
```
