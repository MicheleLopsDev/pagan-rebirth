import java.util.Properties

// L'app Android (sessione 42, docs/57): solo l'attività, la vista sta in :shared-ui. L'APK si installa copiandolo sul
// telefono; i dati del gioco non sono nel repository e nelle release non ci sono.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

// La versione dell'app, come quella della release per PC (docs/28).
val APP_VERSION = "0.1.0"

// La chiave per firmare l'APK: da local.properties (android.keystore, android.keystore.password, android.key.alias,
// android.key.password), mai nel repository. Senza, si firma con la chiave di debug di Android Studio.
val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

android {
    namespace = "io.github.michelelopsdev.paganrebirth.android"
    compileSdk = libs.versions.android.compile.sdk.get().toInt()

    defaultConfig {
        applicationId = "io.github.michelelopsdev.paganrebirth"
        minSdk = libs.versions.android.min.sdk.get().toInt()
        targetSdk = libs.versions.android.compile.sdk.get().toInt()
        versionCode = 1
        versionName = APP_VERSION
    }

    signingConfigs {
        val store = localProperties.getProperty("android.keystore")
        if (store != null) {
            create("release") {
                storeFile = rootProject.file(store)
                storePassword = localProperties.getProperty("android.keystore.password")
                keyAlias = localProperties.getProperty("android.key.alias")
                keyPassword = localProperties.getProperty("android.key.password")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

base {
    archivesName.set("pagan-rebirth-$APP_VERSION")
}

dependencies {
    implementation(project(":shared-ui"))
    implementation(libs.androidx.activity.compose)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlin.test.junit)
}
