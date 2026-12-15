package io.github.michelelopsdev.paganrebirth.engine.usecode

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class GlobalFlagsTest {
    @Test
    fun bitsCrossBytes() {
        val g = GlobalFlags(4)
        g.setBits(6, 4, 0b1011)
        assertEquals(0b1011, g.bits(6, 4))
        assertEquals(0b11000000.toByte(), g.bytes[0])
        assertEquals(0b10.toByte(), g.bytes[1])
        g.setBits(7, 1, 0)
        assertEquals(0b1001, g.bits(6, 4))
    }

    @Test
    fun outsideTheBlockReadsZeroAndWritesNothing() {
        val g = GlobalFlags(2, byteArrayOf(1, 2, 3))
        assertContentEquals(byteArrayOf(1, 2, 0), g.read(0, 3))
        g.write(1, byteArrayOf(9, 9))
        assertContentEquals(byteArrayOf(1, 9), g.bytes)
        g.setBits(100, 8, 0xFF)
        assertEquals(0, g.bits(100, 8))
    }
}
