package io.github.michelelopsdev.paganrebirth.engine.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PaletteTest {
    @Test
    fun `i canali a 6 bit diventano a 8 bit`() {
        assertEquals(0, Palette.sixBitTo8(0))
        assertEquals(130, Palette.sixBitTo8(32))
        assertEquals(255, Palette.sixBitTo8(63))
        assertEquals(255, Palette.sixBitTo8(0xFF), "i due bit alti si ignorano")
    }

    @Test
    fun `i colori si leggono dopo i 4 byte di intestazione`() {
        val bytes = ByteArray(Palette.FILE_SIZE)
        bytes[4] = 63 // colore 0: rosso pieno
        bytes[4 + 3 * 255 + 2] = 32 // colore 255: blu a metà
        val palette = Palette.parse(bytes)
        assertEquals(0xFFFF0000.toInt(), palette[0])
        assertEquals(0xFF000082.toInt(), palette[255])
        assertEquals(0xFF000000.toInt(), palette[1])
    }

    @Test
    fun `una palette troppo corta è un errore`() {
        assertFailsWith<IllegalArgumentException> { Palette.parse(ByteArray(Palette.FILE_SIZE - 1)) }
    }
}
