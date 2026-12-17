package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.PathReveal
import io.github.michelelopsdev.paganrebirth.engine.game.applyExtra
import io.github.michelelopsdev.paganrebirth.engine.game.extra
import io.github.michelelopsdev.paganrebirth.engine.game.pathLanding
import io.github.michelelopsdev.paganrebirth.engine.game.throwTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Il sentiero invisibile sul piano della terra (mappa 47, docs/39, blocco 27-3): una cosa sotto una mattonella sale sopra
 * e la mostra con le vicine; il lancio mira alla mattonella; le mattonelle mostrate passano dal file accanto al
 * salvataggio. Senza u8.game.dir non fa nulla.
 */
class RealPathRevealTest {
    private fun start(): GameTick? {
        val game = ExtractedForTests.game ?: return null
        return GameTick(game.world(MAP), game.stats(), game.usecode!!, newGame = false, source = game.worldSource)
    }

    /** Una mattonella del sentiero della mappa. */
    private fun GameTick.tile(): Int = (256 until 65536).first { world.get(it)?.shape == PathReveal.TILE_SHAPE }

    /** Una chiave messa sotto la mattonella [tile], dentro la lava. */
    private fun GameTick.keyUnder(tile: Int): Int {
        val t = world.get(tile)!!
        return world.add(MapItem(x = t.x - 40, y = t.y - 40, z = t.z - 16, shape = KEY), true)
    }

    @Test
    fun `una cosa sotto una mattonella sale sopra e mostra il pezzo di sentiero`() {
        val g = start() ?: return
        g.pathReveal = true
        val tile = g.tile()
        val key = g.keyUnder(tile)
        assertEquals(tile, g.pathLanding(key))
        assertTrue(g.world.get(key)!!.z >= g.world.get(tile)!!.z)
        val shown = assertNotNull(g.revealedPath[MAP])
        assertTrue(tile in shown)
        assertTrue(shown.size > 1, "le vicine non si sono mostrate")
    }

    @Test
    fun `spenta non succede niente`() {
        val g = start() ?: return
        val tile = g.tile()
        val key = g.keyUnder(tile)
        assertNull(g.pathLanding(key))
        assertTrue(g.revealedPath.isEmpty())
    }

    @Test
    fun `il lancio verso la lava mira alla mattonella`() {
        val g = start() ?: return
        val t = g.world.get(g.tile())!!
        assertEquals(0, g.throwTarget(t.x - 10, t.y - 10, 0))
        g.pathReveal = true
        assertEquals(t.z, g.throwTarget(t.x - 10, t.y - 10, 0))
    }

    @Test
    fun `le mattonelle mostrate passano dal file accanto al salvataggio`() {
        val g = start() ?: return
        g.pathReveal = true
        val tile = g.tile()
        g.pathLanding(g.keyUnder(tile))
        val text = g.extra(PRINT)
        assertTrue(text.contains("path $MAP $tile "))
        val h = start()!!
        assertTrue(h.applyExtra(text, PRINT))
        assertEquals(g.revealedPath[MAP]!!.keys, h.revealedPath[MAP]!!.keys)
    }

    private companion object {
        const val MAP = 47
        const val KEY = 82
        const val PRINT = 1234L
    }
}
