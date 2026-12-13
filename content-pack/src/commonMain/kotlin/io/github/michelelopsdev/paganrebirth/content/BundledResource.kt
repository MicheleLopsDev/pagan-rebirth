package io.github.michelelopsdev.paganrebirth.content

/** Il testo di un file delle risorse del modulo (src/commonMain/resources), o null se non c'è. */
internal expect fun readBundledText(name: String): String?
