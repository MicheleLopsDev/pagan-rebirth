package io.github.michelelopsdev.paganrebirth.engine.usecode

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class UsecodeStackTest {
    @Test
    fun overflowAndUnderflowAreErrors() {
        val s = UsecodeStack()
        assertFailsWith<UsecodeException> { s.pop2() }
        s.alloc(UsecodeStack.SIZE)
        assertFailsWith<UsecodeException> { s.push2(1) }
        assertContentEquals(ByteArray(4), s.read(-2, 4))
        assertContentEquals(ByteArray(4), s.read(UsecodeStack.SIZE - 1 + 10, 4))
        s.write(UsecodeStack.SIZE - 1, byteArrayOf(1, 2)) // il secondo byte cade fuori: niente danni
    }

    @Test
    fun callAndReturn() {
        val s = UsecodeStack()
        s.call(5, 0x20)
        assertEquals(Triple(5, 0x20, UsecodeStack.SIZE - 6), Triple(s.classId, s.ip, s.bp))
        assertTrue(s.ret())
    }

    @Test
    fun valuesAreLittleEndian() {
        val s = UsecodeStack()
        s.push4(0x12345678)
        assertEquals(0x5678, s.read2(s.sp))
        assertEquals(0x12345678, s.pop4())
        s.push2(0xBEEF)
        assertEquals(0xBEEF, s.pop2())
    }
}
