import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

// Il motore in Kotlin puro: niente Android, niente Compose, niente file system diretto.
// Per ora solo la destinazione JVM; quella Android si aggiunge alla fase 4.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
}

kotlin {
    jvm {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    // Android (sessione 42, docs/57).
    android {
        namespace = "io.github.michelelopsdev.paganrebirth.engine"
        compileSdk = libs.versions.android.compile.sdk.get().toInt()
        minSdk = libs.versions.android.min.sdk.get().toInt()
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }

    sourceSets {
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}

// I test sulla copia vera del gioco leggono la cartella da local.properties, che non va su git.
tasks.named<Test>("jvmTest") {
    val localProperties = rootProject.file("local.properties")
    if (localProperties.exists()) {
        val properties = Properties()
        localProperties.inputStream().use { properties.load(it) }
        properties.getProperty("u8.game.dir")?.let { path ->
            systemProperty("u8.game.dir", rootProject.file(path).absolutePath)
        }
    }
}
