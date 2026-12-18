rootProject.name = "pagan-rebirth"

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    // Scarica da solo il JDK richiesto da un modulo, se sul PC manca.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

// Android (:app) arriva nella fase 4.
include(":engine-u8")
include(":content-pack")
include(":tools-extractor")
include(":shared-ui")
include(":desktop")
include(":android-app")
