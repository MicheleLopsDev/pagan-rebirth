package io.github.michelelopsdev.paganrebirth.engine.render

import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.TypeFlags
import kotlin.test.Test
import kotlin.test.assertEquals

class WorldPainterTest {
    private val red = 0xFFFF0000.toInt()
    private val blue = 0xFF0000FF.toInt()

    // Due shape 2 x 2 di un colore, con l'aggancio nell'angolo in basso a destra, come gli sprite del gioco.
    private fun solid(color: Int) = SpriteSheet(2, 2, IntArray(4) { color }, listOf(SpriteFrame(0, 0, 2, 2, 1, 1)))
    private val sheets = mapOf(1 to solid(red), 2 to solid(blue))

    @Test
    fun `disegna nella vista con l'ordine della scena`() {
        // La shape 2 sta più avanti (x e y più grandi): si disegna dopo e copre la 1 dove si toccano.
        val items = listOf(MapItem(x = 64, y = 64, shape = 2), MapItem(x = 32, y = 32, shape = 1))
        val scene = MapScene(items, TypeFlags(ByteArray(3 * TypeFlags.RECORD_SIZE)), { sheets[it]?.frames.orEmpty() })
        val view = ScreenRect(-4, 0, 8, 20)
        val target = FrameBuffer(view.width, view.height)
        val drawn = WorldPainter(scene) { sheets[it] }.paint(view, target)
        assertEquals(2, drawn)
        fun at(x: Int, y: Int) = target.argb[(y - view.y) * view.width + (x - view.x)]
        // La 1 ha l'aggancio in (0, 8) sullo schermo, la 2 in (0, 16).
        assertEquals(red, at(0, 8))
        assertEquals(blue, at(-1, 15))
        assertEquals(WorldPainter.BACKGROUND, at(3, 3))
    }

    @Test
    fun `una voce a meta forza si mescola col fondo`() {
        val items = listOf(MapItem(x = 32, y = 32, shape = 1))
        val scene = MapScene(items, TypeFlags(ByteArray(3 * TypeFlags.RECORD_SIZE)), { sheets[it]?.frames.orEmpty() })
        val view = ScreenRect(-4, 0, 8, 20)
        val target = FrameBuffer(view.width, view.height)
        WorldPainter(scene, strength = { 128 }) { sheets[it] }.paint(view, target)
        val c = target.argb[(8 - view.y) * view.width + (0 - view.x)]
        assertEquals(127, c shr 16 and 0xFF) // (rosso a metà sul nero: 255 * 128 / 256)
        assertEquals(0, c and 0xFF)
    }
}
