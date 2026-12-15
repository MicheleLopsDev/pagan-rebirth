package io.github.michelelopsdev.paganrebirth.engine.render

import kotlin.test.Test
import kotlin.test.assertEquals

class TextPainterTest {
    private val white = 0xFFFFFFFF.toInt()
    private val grey = 0xFF969696.toInt()
    private val black = 0xFF000000.toInt()

    @Test
    fun `una scritta con il bordo scuro`() {
        val target = FrameBuffer(5, 5).also { it.fill(grey) }
        val image = FrameBuffer(1, 1).also { it.argb[0] = white }
        TextPainter.draw(target, image, 2, 2, outlined = true)
        fun at(x: Int, y: Int) = target.argb[y * 5 + x]
        assertEquals(white, at(2, 2))
        assertEquals(listOf(black, black, black, black), listOf(at(1, 2), at(3, 2), at(2, 1), at(2, 3)))
        assertEquals(grey, at(1, 1), "gli angoli restano")
        TextPainter.draw(target, image, 4, 4)
        assertEquals(white, at(4, 4))
    }

    @Test
    fun `scurire un rettangolo, anche oltre i bordi`() {
        val target = FrameBuffer(3, 3).also { it.fill(grey) }
        TextPainter.shade(target, -2, -2, 4, 4)
        assertEquals(0xFF323232.toInt(), target.argb[0])
        assertEquals(0xFF323232.toInt(), target.argb[4])
        assertEquals(grey, target.argb[2])
    }
}
