package io.github.michelelopsdev.paganrebirth.content

/** Impronta SHA-256 dei byte, in esadecimale minuscolo (64 caratteri). */
expect fun sha256Hex(bytes: ByteArray): String
