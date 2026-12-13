// I plugin si dichiarano qui una sola volta, così tutti i moduli usano le stesse versioni.
plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
