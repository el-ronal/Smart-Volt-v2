import java.net.URI

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)

    alias(libs.plugins.ksp) // agregar
    alias(libs.plugins.room) // aplicar aquí el alias del plugin
}

val apiConfigurada = providers.gradleProperty("smartVoltApiUrl").orNull?.trim()?.trimEnd('/')?.let { url ->
    URI(url).also {
        require(
            it.host != null && it.userInfo == null && it.query == null && it.fragment == null &&
                    (it.scheme == "https" || it.scheme == "http" && it.host in listOf("10.0.2.2", "127.0.0.1"))
        ) { "smartVoltApiUrl debe usar HTTPS o una dirección HTTP local del emulador." }
    }
}

android {
    namespace = "com.example.smartvolt"
    compileSdk {
        version = release(37)
    }

    // --- BLOQUE OBLIGATORIO PARA EL PLUGIN DE ROOM ---
    room {
        schemaDirectory("$projectDir/schemas")
    }
    defaultConfig {
        applicationId = "com.example.smartvolt"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        val apiRelease = apiConfigurada?.takeIf { it.scheme == "https" }?.toASCIIString()
        buildConfigField("String", "ASISTENCIA_API_URL", "\"${apiRelease?.plus("/") ?: ""}\"")
    }

    buildTypes {
        debug {
            val apiDebug = apiConfigurada?.toASCIIString() ?: "http://10.0.2.2:8080"
            buildConfigField("String", "ASISTENCIA_API_URL", "\"$apiDebug/\"")
        }
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}


dependencies {
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.gson)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx) // Soporte para Corrutinas y Flow con Room
    ksp(libs.room.compiler)       // Procesador de anotaciones usando KSP
    // --- VIEWMODEL PARA COMPOSE ---
    implementation(libs.compose.viewmodel) // Permite usar 'viewModel()' en Compose
    // --- ICONOS EXTENDIDOS DE MATERIAL ---
    implementation(libs.compose.icons.extended)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.navigation.compose)
}
