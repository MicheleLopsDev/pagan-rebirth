package io.github.michelelopsdev.paganrebirth.engine.data

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TypeFlagsTest {
    // Shape 0 vuota; shape 1 come l'Avatar del CD (22 60 20 52 10 01 01 fa).
    private val typeFlags = TypeFlags(ByteArray(8) + bytesOf(0x22, 0x60, 0x20, 0x52, 0x10, 0x01, 0x01, 0xFA))

    @Test
    fun `flag, famiglia e ingombro`() {
        val avatar = typeFlags[1]
        assertTrue(avatar.has(ShapeFlag.SOLID))
        assertTrue(avatar.has(ShapeFlag.BAG))
        assertFalse(avatar.has(ShapeFlag.TRANSL))
        assertEquals(ShapeFamily.CONTAINER, avatar.family)
        assertEquals(Footprint(64, 64, 40), avatar.dims())
        assertEquals(1, avatar.weight)
        assertEquals(250, avatar.volume)
    }

    @Test
    fun `i bit del byte 5 diventano EDITOR e OVER`() {
        val info = TypeFlags(bytesOf(0, 0, 0, 0, 0, 0x53, 0, 0))[0]
        assertTrue(info.has(ShapeFlag.EDITOR))
        assertTrue(info.has(ShapeFlag.OVER))
        assertEquals(3, info.animSpeed)
    }

    @Test
    fun `una shape specchiata scambia x e y`() {
        val info = TypeFlags(bytesOf(0, 0, 0x10, 0x23, 0, 0, 0, 0))[0]
        assertEquals(Footprint(32, 96, 16), info.footpad(flipped = false))
        assertEquals(Footprint(96, 32, 16), info.footpad(flipped = true))
    }

    @Test
    fun `una shape senza riga ha tutto a zero`() {
        assertEquals(2, typeFlags.count)
        assertEquals(ShapeInfo(), typeFlags[5000])
        assertContentEquals(ByteArray(8), typeFlags.raw(5000))
        assertContentEquals(bytesOf(0x22, 0x60, 0x20, 0x52, 0x10, 0x01, 0x01, 0xFA), typeFlags.raw(1))
    }
}
