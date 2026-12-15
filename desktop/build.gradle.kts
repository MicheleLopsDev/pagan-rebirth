import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Punto di ingresso per il PC: contiene solo la finestra, la vista sta in :shared-ui.
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(project(":shared-ui"))
    implementation(compose.desktop.currentOs)
}

// La cartella estratta: u8.extracted.dir di local.properties, altrimenti games/u8/estratto (quella di "estrai tutto").
val extractedDir: String = run {
    val localProperties = rootProject.file("local.properties")
    val properties = Properties()
    if (localProperties.exists()) localProperties.inputStream().use { properties.load(it) }
    rootProject.file(properties.getProperty("u8.extracted.dir") ?: "games/u8/estratto").absolutePath
}

compose.desktop {
    application {
        mainClass = "io.github.michelelopsdev.paganrebirth.desktop.MainKt"
        // --enable-native-access: Skiko (la grafica di Compose) usa codice nativo, e senza Java 24+ stampa un avviso.
        jvmArgs("-Du8.extracted.dir=$extractedDir", "-Dstdout.encoding=UTF-8", "--enable-native-access=ALL-UNNAMED")
    }
}
