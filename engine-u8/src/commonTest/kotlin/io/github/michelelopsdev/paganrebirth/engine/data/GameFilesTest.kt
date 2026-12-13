package io.github.michelelopsdev.paganrebirth.engine.data

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GameFilesTest {
    private val files = GameFiles(mapOf("static/u8pal.pal" to byteArrayOf(1, 2), "U8.EXE" to byteArrayOf(3)))

    @Test
    fun `un file si trova senza badare alle maiuscole, anche nelle cartelle`() {
        assertTrue(files.has("STATIC/U8PAL.PAL"))
        assertContentEquals(byteArrayOf(1, 2), files.read("Static/U8Pal.pal"))
    }

    @Test
    fun `la barra rovesciata di Windows vale come la barra`() {
        assertTrue(files.has("STATIC\\U8PAL.PAL"))
    }

    @Test
    fun `un file che non c'è non si trova`() {
        assertFalse(files.has("STATIC/U8SHAPES.FLX"))
        assertNull(files.read("STATIC/U8SHAPES.FLX"))
    }

    @Test
    fun `i percorsi restano come sono arrivati`() {
        assertEquals(listOf("U8.EXE", "static/u8pal.pal"), files.paths())
    }
}
