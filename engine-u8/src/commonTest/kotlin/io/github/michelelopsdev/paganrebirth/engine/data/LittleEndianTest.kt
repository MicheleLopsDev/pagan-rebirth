package io.github.michelelopsdev.paganrebirth.engine.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LittleEndianTest {
    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    @Test
    fun `un u16 si legge con il byte basso prima`() {
        assertEquals(0x1234, bytes(0x34, 0x12).readUInt16(0))
    }

    @Test
    fun `FF FF è 65535 senza segno e -1 con il segno`() {
        assertEquals(65535, bytes(0xFF, 0xFF).readUInt16(0))
        assertEquals(-1, bytes(0xFF, 0xFF).readInt16(0))
    }

    @Test
    fun `un u24 usa tre byte`() {
        assertEquals(0xABCDEF, bytes(0xEF, 0xCD, 0xAB, 0x99).readUInt24(0))
    }

    @Test
    fun `un u32 con il bit alto acceso resta positivo`() {
        assertEquals(0xFFFFFFFFL, bytes(0xFF, 0xFF, 0xFF, 0xFF).readUInt32(0))
    }

    @Test
    fun `un u32 troppo grande per un Int non passa come posizione`() {
        assertFailsWith<IllegalArgumentException> { bytes(0, 0, 0, 0x80).readUInt32AsInt(0) }
    }
}
