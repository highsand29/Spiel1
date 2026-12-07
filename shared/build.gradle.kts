import org.jetbrains.kotlin.gradle.dsl.JvmTarget

/**
 * Gemeinsamer Code für Android und iPhone: Spiellogik, Grafik und Menüs (Compose Multiplatform).
 * Nur Sound, Speichern und ein paar Kleinigkeiten sind je Plattform eigen (androidMain / iosMain).
 */
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.library")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

kotlin {
    androidTarget {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    // Web-Version (läuft im Browser, z. B. Safari auf dem iPhone)
    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs {
        outputModuleName.set("neonhop")
        browser {
            commonWebpackConfig { outputFileName = "neonhop.js" }
        }
        binaries.executable()
    }

    sourceSets {
        commonMain.dependencies {
            implementation("org.jetbrains.compose.runtime:runtime:1.9.3")
            implementation("org.jetbrains.compose.foundation:foundation:1.9.3")
            implementation("org.jetbrains.compose.ui:ui:1.9.3")
            implementation("org.jetbrains.compose.material3:material3:1.9.0")
            implementation("org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose:2.9.6")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
        }
        androidMain.dependencies {
            implementation("androidx.activity:activity-compose:1.11.0")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
        }
    }
}

android {
    namespace = "de.spiel1.neonhop.shared"
    compileSdk = 36
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// Das Spiel zeichnet alles im Code und nutzt keine Compose-Ressourcen-Dateien.
// Der Ressourcen-Abgleich für Xcode wird deshalb nicht gebraucht (und scheitert ohne Ressourcen).
tasks.matching { it.name == "syncComposeResourcesForIos" }.configureEach { enabled = false }
