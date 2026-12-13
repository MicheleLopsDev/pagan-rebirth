package io.github.michelelopsdev.paganrebirth.content.graphics

import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFrame
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AtlasPackerTest {
    private fun frame(width: Int, height: Int) = ShapeFrame(width, height, 0, 0, ByteArray(width * height), BooleanArray(width * height))

    @Test
    fun `i fotogrammi vanno in fila con un pixel di distanza`() {
        val layout = AtlasPacker.pack(listOf(frame(10, 5), frame(4, 8)))
        assertEquals(listOf(AtlasSlot(0, 0), AtlasSlot(11, 0)), layout.slots)
        assertEquals(15, layout.width)
        assertEquals(8, layout.height)
    }

    @Test
    fun `a capo quando la riga è piena`() {
        val layout = AtlasPacker.pack(listOf(frame(600, 5), frame(600, 7)))
        assertEquals(AtlasSlot(0, 6), layout.slots[1])
        assertEquals(600, layout.width)
        assertEquals(13, layout.height)
    }

    @Test
    fun `un fotogramma più largo del massimo allarga l'atlante`() {
        val layout = AtlasPacker.pack(listOf(frame(1500, 2)))
        assertEquals(1500, layout.width)
    }

    @Test
    fun `i fotogrammi vuoti non hanno posto`() {
        val layout = AtlasPacker.pack(listOf(ShapeFrame.empty(), frame(3, 3)))
        assertNull(layout.slots[0])
        assertEquals(AtlasSlot(0, 0), layout.slots[1])
        assertTrue(AtlasPacker.pack(listOf(ShapeFrame.empty())).isEmpty)
    }

    @Test
    fun `i rettangoli non si sovrappongono e stanno dentro l'atlante`() {
        val random = Random(12)
        val frames = List(300) { frame(random.nextInt(1, 210), random.nextInt(1, 180)) }
        val layout = AtlasPacker.pack(frames)
        val rects = frames.indices.map { i -> layout.slots[i]!!.let { listOf(it.x, it.y, it.x + frames[i].width, it.y + frames[i].height) } }
        for (r in rects) assertTrue(r[0] >= 0 && r[1] >= 0 && r[2] <= layout.width && r[3] <= layout.height)
        for (a in rects.indices) for (b in a + 1 until rects.size) {
            val (p, q) = rects[a] to rects[b]
            assertTrue(p[2] <= q[0] || q[2] <= p[0] || p[3] <= q[1] || q[3] <= p[1], "$a e $b si sovrappongono")
        }
    }
}
