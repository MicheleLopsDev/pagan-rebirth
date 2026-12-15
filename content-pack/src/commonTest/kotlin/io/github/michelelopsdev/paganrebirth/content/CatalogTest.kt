package io.github.michelelopsdev.paganrebirth.content

import io.github.michelelopsdev.paganrebirth.content.graphics.MemoryOutput
import kotlin.test.Test
import kotlin.test.assertEquals

class CatalogTest {
    @Test
    fun `passa i file all'uscita vera e li mette in catalogo`() {
        val memory = MemoryOutput()
        val output = CatalogOutput(memory)
        output.writeText("b.json", "{}")
        output.writeBytes("a/1.wav", byteArrayOf(1, 2, 3))
        output.writePng("c.png", 1, 1, intArrayOf(0))
        output.writeText("b.json", "{ }")
        assertEquals("{ }", memory.texts["b.json"])
        assertEquals(listOf("a/1.wav", "b.json", "c.png"), output.paths)

        val disk = mapOf("a/1.wav" to byteArrayOf(1, 2, 3), "b.json" to "{ }".encodeToByteArray(), "c.png" to ByteArray(10))
        val catalog = output.catalog("u8-212-en-cd") { disk.getValue(it) }
        assertEquals("u8-212-en-cd", catalog.game)
        assertEquals(3, catalog.fileCount)
        assertEquals(16L, catalog.totalBytes)
        assertEquals(CatalogOutput.EXTRACTOR_VERSION, catalog.extractorVersion)
        assertEquals(CatalogFileJson("a/1.wav", 3, sha256Hex(byteArrayOf(1, 2, 3))), catalog.files.first())
    }

    @Test
    fun `senza file il catalogo è vuoto`() {
        val catalog = CatalogOutput(MemoryOutput()).catalog(null) { error("niente da leggere") }
        assertEquals(null, catalog.game)
        assertEquals(0, catalog.fileCount)
        assertEquals(0L, catalog.totalBytes)
    }
}
