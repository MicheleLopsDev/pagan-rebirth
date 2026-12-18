import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Interfaccia condivisa tra la versione PC e, nella fase 4, l'app Android. Per ora solo la destinazione JVM.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

kotlin {
    jvm {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    // Android (sessione 42, docs/57).
    android {
        namespace = "io.github.michelelopsdev.paganrebirth.ui"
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
            api(project(":content-pack"))
            // api perché WorldScreen è una funzione @Composable usata dalle app.
            api(libs.compose.runtime)
            implementation(libs.compose.foundation)
            // Il tasto Indietro di Android (docs/58), che con targetSdk 36 non arriva più come tasto.
            implementation(libs.compose.backhandler)
        }
        jvmMain.dependencies {
            // I pad sul PC (docs/27): GLFW di LWJGL, con i file nativi di Windows, Linux e Mac.
            implementation(libs.lwjgl)
            implementation(libs.lwjgl.glfw)
            for (os in listOf("natives-windows", "natives-linux", "natives-macos", "natives-macos-arm64")) {
                runtimeOnly("org.lwjgl:lwjgl:${libs.versions.lwjgl.get()}:$os")
                runtimeOnly("org.lwjgl:lwjgl-glfw:${libs.versions.lwjgl.get()}:$os")
            }
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
        jvmTest.dependencies {
            // Skia con il file nativo del sistema dove girano i test (CrtTest, docs/29).
            implementation(compose.desktop.currentOs)
        }
    }
}
