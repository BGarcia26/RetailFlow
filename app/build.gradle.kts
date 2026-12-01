import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    id("kotlin-kapt")
    // Cobertura de los tests unitarios (viene con Gradle, no es una dependencia externa)
    jacoco
}

// Datos de la llave de firma: se leen de keystore.properties (raíz del proyecto) para no escribirlos aquí
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "com.example.retailflow"

    // Firma del APK de release con la llave keystore/retailflow-release.jks
    signingConfigs {
        create("release") {
            if (keystoreProperties.containsKey("storeFile")) {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.retailflow"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // URL del backend: se cambia en gradle.properties (retailflow.apiBaseUrl), sin tocar el código.
        // Por defecto apunta al PC desde el emulador (10.0.2.2 es el "localhost" del computador).
        val apiBaseUrl = (project.findProperty("retailflow.apiBaseUrl") as String?) ?: "http://10.0.2.2:8080/"
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
    }

    buildTypes {
        debug {
            // Registra qué líneas ejecutan los tests unitarios (lo usa jacocoLogicReport)
            enableUnitTestCoverage = true
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // Los tests unitarios corren sobre JUnit 5 (JUnit Platform), que es el motor que usa Kotest
    testOptions {
        unitTests.all { it.useJUnitPlatform() }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.8.3")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    kapt("androidx.room:room-compiler:2.6.1")

    // Retrofit: cliente HTTP declarativo; Gson convierte JSON <-> data classes
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")

    // Tests unitarios: JUnit 5 + Kotest (estilo de specs) + MockK (mocks para Kotlin)
    testImplementation("org.junit.jupiter:junit-jupiter:5.10.3")
    testImplementation("io.kotest:kotest-runner-junit5:5.9.1")
    testImplementation("io.kotest:kotest-assertions-core:5.9.1")
    testImplementation("io.mockk:mockk:1.13.12")
    // Servidor HTTP falso para probar ApiService y RetrofitClient sin internet
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    // Permite probar ViewModels que usan viewModelScope (Dispatchers.Main)
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
}

// ---------- Cobertura de la lógica (pauta: al menos 80 %) ----------
// Mide solo la lógica: ViewModels, Repositories, capa remota (Retrofit), domain y util.
// Las pantallas Compose, Room generado y BuildConfig no son lógica de negocio y quedan fuera.
// ImageUtils se excluye porque usa Bitmap/ContentResolver, que solo existen en un dispositivo.
// Uso: ./gradlew :app:jacocoLogicReport  ->  app/build/reports/jacoco/jacocoLogicReport/html/index.html
val logicClasses = listOf(
    "com/example/retailflow/ui/viewmodel/**",
    "com/example/retailflow/data/repository/**",
    "com/example/retailflow/data/remote/**",
    "com/example/retailflow/domain/**",
    "com/example/retailflow/util/**"
)
val excludedClasses = listOf("com/example/retailflow/util/ImageUtils*")

val coverageClassDirs = fileTree(layout.buildDirectory.dir("tmp/kotlin-classes/debug")) {
    include(logicClasses)
    exclude(excludedClasses)
}
val coverageExecData = layout.buildDirectory.file(
    "outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec"
)

tasks.register<JacocoReport>("jacocoLogicReport") {
    group = "verification"
    description = "Reporte de cobertura de la lógica con los tests unitarios"
    dependsOn("testDebugUnitTest")
    classDirectories.setFrom(coverageClassDirs)
    sourceDirectories.setFrom(files("src/main/java"))
    executionData.setFrom(coverageExecData)
    reports {
        html.required.set(true)
        xml.required.set(true)
    }
}

// Falla el build si la cobertura de líneas de la lógica baja del 80 %
tasks.register<JacocoCoverageVerification>("jacocoLogicVerification") {
    group = "verification"
    description = "Exige al menos 80 % de cobertura de líneas en la lógica"
    dependsOn("jacocoLogicReport")
    classDirectories.setFrom(coverageClassDirs)
    sourceDirectories.setFrom(files("src/main/java"))
    executionData.setFrom(coverageExecData)
    violationRules {
        rule {
            limit {
                counter = "LINE"
                minimum = "0.80".toBigDecimal()
            }
        }
    }
}