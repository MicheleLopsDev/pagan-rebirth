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

// Interfaccia (:shared-ui, :desktop) e Android (:app) arrivano quando c'è qualcosa da mostrare.
include(":engine-u8")
include(":content-pack")
include(":tools-extractor")
