import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

// Strumenti da riga di comando per il PC: verifica della copia, estrazione delle risorse, testi.
plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(project(":engine-u8"))
    implementation(project(":content-pack"))
    testImplementation(libs.kotlin.test)
}

application {
    mainClass.set("io.github.michelelopsdev.paganrebirth.extractor.MainKt")
}

tasks.named<JavaExec>("run") {
    // I percorsi passati con --args si leggono dalla cartella del progetto, non da quella del modulo.
    workingDir = rootDir
    // Lanciato da Gradle su Windows, senza queste opzioni l'output perde le lettere accentate.
    jvmArgs("-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8")
}

// Il test sulla copia vera del gioco legge la cartella da local.properties, che non va su git.
tasks.named<Test>("test") {
    val localProperties = rootProject.file("local.properties")
    if (localProperties.exists()) {
        val properties = Properties()
        localProperties.inputStream().use { properties.load(it) }
        properties.getProperty("u8.game.dir")?.let { path ->
            systemProperty("u8.game.dir", rootProject.file(path).absolutePath)
        }
    }
}
