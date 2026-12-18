import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

// Riconoscimento della copia del gioco e, più avanti, catalogo delle risorse e traduzioni.
// Kotlin puro: per ora solo la destinazione JVM; quella Android si aggiunge alla fase 4.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvm {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    // Android (sessione 42, docs/57).
    android {
        namespace = "io.github.michelelopsdev.paganrebirth.content"
        compileSdk = libs.versions.android.compile.sdk.get().toInt()
        minSdk = libs.versions.android.min.sdk.get().toInt()
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }

    sourceSets {
        // Il codice che usa solo Java (file, thread, SHA-256) vale per il PC e per Android: sta in jvmShared.
        val jvmShared by creating { dependsOn(commonMain.get()) }
        jvmMain.get().dependsOn(jvmShared)
        androidMain.get().dependsOn(jvmShared)
        commonMain.dependencies {
            api(project(":engine-u8"))
            // api: GraphicsJson.json e le classi @Serializable fanno parte dell'interfaccia del modulo.
            api(libs.kotlinx.serialization.json)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}

// Il test sulla copia vera del gioco legge la cartella da local.properties, che non va su git.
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
