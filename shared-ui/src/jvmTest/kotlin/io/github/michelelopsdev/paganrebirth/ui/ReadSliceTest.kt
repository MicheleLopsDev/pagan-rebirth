package io.github.michelelopsdev.paganrebirth.ui

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/** La lettura a pezzi del MIDI per `MediaPlayer` su Android (docs/59). */
class ReadSliceTest {
    @Test
    fun `inizio, meta, fine e oltre`() {
        val src = ByteArray(10) { it.toByte() }
        val dst = ByteArray(6)
        assertEquals(4, readSlice(src, 0, dst, 2, 4))
        assertContentEquals(byteArrayOf(0, 0, 0, 1, 2, 3), dst)
        assertEquals(2, readSlice(src, 8, dst, 0, 6), "alla fine ne restano due")
        assertEquals(8, dst[0].toInt())
        assertEquals(-1, readSlice(src, 10, dst, 0, 6), "oltre la fine")
        assertEquals(0, readSlice(src, 3, dst, 0, 0))
    }
}
