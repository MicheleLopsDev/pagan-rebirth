package io.github.michelelopsdev.paganrebirth.content.world

import io.github.michelelopsdev.paganrebirth.content.graphics.FakeGame.flexOf
import io.github.michelelopsdev.paganrebirth.content.graphics.FakeGame.shapeOf
import io.github.michelelopsdev.paganrebirth.content.graphics.FakeGame.solidFrame
import io.github.michelelopsdev.paganrebirth.engine.data.GameFiles
import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.Palette
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class MapRendererTest {
    // Palette: l'indice 5 rosso pieno, il 6 verde pieno.
    private val palette = ByteArray(Palette.FILE_SIZE).also {
        it[4 + 5 * 3] = 63
        it[4 + 6 * 3 + 1] = 63
    }
    private val red = Palette.argb(255, 0, 0)
    private val green = Palette.argb(0, 255, 0)

    // Shape 1: 4 x 2 pixel rossi con l'aggancio in alto a sinistra; shape 2: 1 x 1 verde, 2 a sinistra e 2 sotto l'aggancio.
    private val shapes = flexOf(null, shapeOf(solidFrame(4, 2, 5)), shapeOf(solidFrame(1, 1, 6, xoff = 2, yoff = -2)))

    private fun game(vararg maps: ByteArray?) = GameFiles(
        mapOf(
            "STATIC/U8PAL.PAL" to palette,
            "STATIC/TYPEFLAG.DAT" to ByteArray(8 * 3),
            "STATIC/U8SHAPES.FLX" to shapes,
            "STATIC/FIXED.DAT" to flexOf(*maps),
            "STATIC/GLOB.FLX" to flexOf(),
        ),
    )

    @Test
    fun `una mappa con un oggetto ha la misura del suo fotogramma`() {
        val map = MapItem(shape = 1).toRecord()
        val image = assertIs<MapDrawing.Image>(MapRenderer(game(null, map)).render(1))
        assertEquals(4 to 2, image.width to image.height)
        assertEquals(1, image.drawn)
        assertTrue(image.argb.all { it == red })
    }

    @Test
    fun `un oggetto specchiato si disegna dall'altra parte dell'aggancio`() {
        // Shape 2 dritta starebbe a x -2; specchiata sta a x 2, nella riga 2, sotto la shape 1 (x 0..3, righe 0..1).
        val items = MapItem(shape = 1).toRecord() + MapItem(shape = 2, flags = ItemFlag.FLIPPED).toRecord()
        val image = assertIs<MapDrawing.Image>(MapRenderer(game(null, items)).render(1))
        assertEquals(4 to 3, image.width to image.height)
        assertEquals(green, image.argb[2 * 4 + 2])
        assertEquals(MapRenderer.BACKGROUND, image.argb[2 * 4 + 1])
    }

    @Test
    fun `una mappa vuota o inesistente non dà un'immagine`() {
        val renderer = MapRenderer(game(null))
        assertEquals(MapDrawing.Empty, renderer.render(0))
        assertEquals(MapDrawing.Missing(5, 1), renderer.render(5))
    }

    @Test
    fun `un colore semitrasparente si mescola a quello sotto`() {
        val half = Palette.argb(255, 0, 0, alpha = 128)
        assertEquals(Palette.argb(128, 0, 127), MapRenderer.over(half, Palette.argb(0, 0, 255)))
        assertEquals(red, MapRenderer.over(red, green))
    }
}
