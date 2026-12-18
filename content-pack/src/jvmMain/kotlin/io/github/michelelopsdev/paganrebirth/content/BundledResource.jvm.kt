package io.github.michelelopsdev.paganrebirth.content

internal actual fun readBundledText(name: String): String? =
    SupportedGame::class.java.classLoader.getResource(name)?.readText(Charsets.UTF_8)
