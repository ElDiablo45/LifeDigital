plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Clave de firma estable: fuera de git, nunca depende del user.home del
// daemon de Gradle (en CI la ruta llega por DBLIFE_KEYSTORE_PATH y el
// daemon/autogeneración de AGP creó una clave efímera en la v0.8.0).
// Si el fichero no existe (máquina nueva) no se declara ninguna config:
// debug autogenera su clave como hasta ahora y release queda sin firmar.
val claveEstablePath = System.getenv("DBLIFE_KEYSTORE_PATH")
    ?: "${System.getProperty("user.home")}/.android/debug.keystore"
val claveEstable = file(claveEstablePath).takeIf { it.exists() }

android {
    namespace = "com.dblife.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.dblife.app"
        minSdk = 26
        targetSdk = 36
        // En CI (release automática por tag) la versión viene del entorno:
        // VERSION_NAME = etiqueta sin la v, VERSION_CODE = 1000 + nº de run.
        // En local mandan estos valores por defecto.
        versionCode = System.getenv("VERSION_CODE")?.toIntOrNull() ?: 6
        versionName = System.getenv("VERSION_NAME") ?: "0.7.4"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (claveEstable != null) {
            create("estable") {
                storeFile = claveEstable
                storePassword = System.getenv("DBLIFE_KEYSTORE_PASSWORD") ?: "android"
                keyAlias = System.getenv("DBLIFE_KEY_ALIAS") ?: "androiddebugkey"
                keyPassword = System.getenv("DBLIFE_KEY_PASSWORD") ?: "android"
            }
        }
    }

    buildTypes {
        debug {
            if (claveEstable != null) {
                signingConfig = signingConfigs.getByName("estable")
            }
        }
        release {
            if (claveEstable != null) {
                signingConfig = signingConfigs.getByName("estable")
            }
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }
    buildFeatures {
        compose = true
    }
    testOptions {
        unitTests {
            // Necesario para Robolectric + Compose (recursos Android en tests JVM)
            isIncludeAndroidResources = true
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.health.connect.client)

    testImplementation(libs.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.test.core)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
