import java.util.Properties
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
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
    // L'estrattore va nel pacchetto della release: estrai.bat ed estrai.sh lo lanciano (docs/28).
    implementation(project(":tools-extractor"))
    implementation(compose.desktop.currentOs)
}

// La versione della release di prova (docs/28).
val RELEASE_VERSION = "0.1.0"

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
        jvmArgs("-Dstdout.encoding=UTF-8", "--enable-native-access=ALL-UNNAMED")
        nativeDistributions {
            // Solo la cartella del programma (createDistributable), messa in uno zip da releaseZip: niente installatore.
            targetFormats(TargetFormat.AppImage)
            packageName = "PaganRebirth"
            packageVersion = RELEASE_VERSION
            description = "Pagan Rebirth: porting in Kotlin del motore di Ultima VIII"
            vendor = "MicheleLopsDev"
            licenseFile.set(rootProject.file("LICENSE"))
            // Il Java ridotto dentro il pacchetto: i moduli che usano la finestra e l'estrattore.
            modules("java.desktop", "java.logging", "java.naming", "java.xml", "jdk.unsupported")
        }
    }
}

// Lanciata da Gradle (configurazione "finestra") la finestra legge la cartella estratta del progetto; dal pacchetto,
// quella accanto al programma.
tasks.withType<JavaExec>().matching { it.name == "run" }.configureEach {
    systemProperty("u8.extracted.dir", extractedDir)
}

// La release di prova (docs/28): il pacchetto del sistema su cui si costruisce, gli script dell'estrattore, il
// LEGGIMI e le licenze, in desktop/build/release/PaganRebirth-<versione>-<sistema>.zip.
val osName: String = System.getProperty("os.name").lowercase().let { if ("win" in it) "windows" else if ("mac" in it) "mac" else "linux" }

tasks.register<Zip>("releaseZip") {
    group = "distribution"
    description = "Lo zip della release di prova per questo sistema"
    dependsOn("createDistributable")
    archiveFileName.set("PaganRebirth-$RELEASE_VERSION-$osName.zip")
    destinationDirectory.set(layout.buildDirectory.dir("release"))
    into("PaganRebirth") {
        from(layout.buildDirectory.dir("compose/binaries/main/app/PaganRebirth")) {
            // (Il lanciatore e gli aiutanti del Java ridotto restano eseguibili anche nello zip.)
            eachFile { if (file.canExecute()) permissions { unix("rwxr-xr-x") } }
        }
        from("release") {
            include(if (osName == "windows") "estrai.bat" else "estrai.sh")
            filePermissions { unix("rwxr-xr-x") }
        }
        from("release/LEGGIMI.txt")
        from(rootProject.files("LICENSE", "NOTICE.md"))
    }
}
