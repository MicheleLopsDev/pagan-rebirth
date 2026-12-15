package io.github.michelelopsdev.paganrebirth.engine.render

import kotlin.test.Test
import kotlin.test.assertEquals

class SpriteSheetTest {
    private val red = 0xFFFF0000.toInt()
    private val green = 0xFF00FF00.toInt()
    private val halfWhite = 0x80FFFFFF.toInt()

    // Atlante 4 x 1: fotogramma 0 = [rosso, trasparente, verde] in (0, 0), aggancio (1, 0); poi un pixel semitrasparente.
    private val sheet = SpriteSheet(
        4, 1, intArrayOf(red, 0, green, halfWhite),
        listOf(SpriteFrame(0, 0, 3, 1, 1, 0), SpriteFrame(3, 0, 1, 1, 0, 0), SpriteFrame(0, 0, 0, 0, 0, 0)),
    )

    private fun buffer() = FrameBuffer(5, 1).apply { fill(0xFF000000.toInt()) }

    @Test
    fun `opaco, trasparente e specchiato`() {
        val target = buffer()
        sheet.draw(0, 2, 0, flip = false, target)
        assertEquals(listOf(0xFF000000.toInt(), red, 0xFF000000.toInt(), green, 0xFF000000.toInt()), target.argb.toList())
        val flipped = buffer()
        sheet.draw(0, 2, 0, flip = true, flipped)
        // Specchiato attorno al pixel di aggancio: verde a sinistra, rosso a destra.
        assertEquals(listOf(0xFF000000.toInt(), green, 0xFF000000.toInt(), red, 0xFF000000.toInt()), flipped.argb.toList())
    }

    @Test
    fun `semitrasparente sopra ciò che c'è`() {
        val target = buffer()
        sheet.draw(1, 0, 0, flip = false, target)
        assertEquals(SpriteSheet.over(halfWhite, 0xFF000000.toInt()), target.argb[0])
        assertEquals(0xFF808080.toInt(), target.argb[0])
    }

    @Test
    fun `fuori dal buffer, fotogrammi vuoti o mancanti`() {
        val target = buffer()
        sheet.draw(0, 0, 0, flip = false, target)
        sheet.draw(0, 6, 0, flip = false, target)
        sheet.draw(0, 2, 5, flip = false, target)
        sheet.draw(2, 2, 0, flip = false, target)
        sheet.draw(9, 2, 0, flip = false, target)
        assertEquals(listOf(0xFF000000.toInt(), green, 0xFF000000.toInt(), 0xFF000000.toInt(), 0xFF000000.toInt()), target.argb.toList())
    }
}
