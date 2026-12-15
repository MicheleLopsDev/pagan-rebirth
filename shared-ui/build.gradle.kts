import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Interfaccia condivisa tra la versione PC e, nella fase 4, l'app Android. Per ora solo la destinazione JVM.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

kotlin {
    jvm {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":content-pack"))
            // api perché WorldScreen è una funzione @Composable usata dalle app.
            api(libs.compose.runtime)
            implementation(libs.compose.foundation)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}
