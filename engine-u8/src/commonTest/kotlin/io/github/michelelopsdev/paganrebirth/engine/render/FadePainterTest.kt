package io.github.michelelopsdev.paganrebirth.engine.render

import io.github.michelelopsdev.paganrebirth.engine.usecode.Fade
import kotlin.test.Test
import kotlin.test.assertEquals

/** I colori del gioco sul buffer. */
class FadePainterTest {
    private fun buffer(vararg px: Int) = FrameBuffer(1, px.size).also { px.copyInto(it.argb) }

    @Test
    fun `la matrice identita non cambia niente, il nero spegne tutto`() {
        val b = buffer(0xFF123456.toInt())
        FadePainter.apply(b, Fade.IDENTITY)
        assertEquals(0xFF123456.toInt(), b.argb[0])
        FadePainter.apply(b, Fade.BLACK)
        assertEquals(0xFF000000.toInt(), b.argb[0])
    }

    @Test
    fun `il bianco del lampo accende tutto e il grigio pesa i canali`() {
        val b = buffer(0xFF102030.toInt())
        FadePainter.apply(b, Fade.solid(255, 255, 255, 0))
        assertEquals(0xFFFFFFFF.toInt(), b.argb[0])
        val g = buffer(0xFFFF0000.toInt())
        FadePainter.apply(g, Fade.transform(1))
        // 3/8 del rosso su tutti e tre i canali.
        assertEquals(0xFF5F5F5F.toInt(), g.argb[0])
    }

    @Test
    fun `capovolto le righe vanno al contrario`() {
        val b = buffer(1, 2, 3, 4)
        FadePainter.invert(b, 0x8000)
        assertEquals(listOf(4, 3, 2, 1), b.argb.toList())
    }
}
