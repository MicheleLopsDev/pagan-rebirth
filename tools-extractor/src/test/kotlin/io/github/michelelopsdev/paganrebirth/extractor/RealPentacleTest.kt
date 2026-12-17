package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.Pentacle
import io.github.michelelopsdev.paganrebirth.engine.game.moveAvatar
import io.github.michelelopsdev.paganrebirth.engine.game.pentacleReaches
import io.github.michelelopsdev.paganrebirth.engine.game.pentacleSpot
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Il pentacolo piccolo della mappa 41 (docs/40, blocco 28-2): la candela va sulla punta, il reagente davanti alla candela,
 * il fuoco nel centro; stando vicino si raggiunge la punta lontana; con le opzioni spente no. Senza u8.game.dir non fa
 * nulla.
 */
class RealPentacleTest {
    private class Setup(val g: GameTick, val pent: MapItem)

    private fun start(): Setup? {
        val game = ExtractedForTests.game ?: return null
        val g = GameTick(game.world(OPENING_MAP), game.stats(), game.usecode!!, newGame = false, source = game.worldSource)
        assertTrue(g.moveAvatar(MAP, Triple(PENT.first + 96, PENT.second - 64, 0), null), "l'Avatar non va accanto al pentacolo")
        val pent = g.world.area(PENT.first, PENT.second, 1).mapNotNull { g.world.get(it) }.first { it.shape == Pentacle.SHAPE }
        return Setup(g, pent)
    }

    private fun Setup.point(k: Int) = (pent.x + Pentacle.POINTS[k].first) to (pent.y + Pentacle.POINTS[k].second)

    /** Una cosa di [shape] messa sulla mappa lontano dal pentacolo (come se il giocatore la tenesse). */
    private fun Setup.thing(shape: Int) = g.world.add(MapItem(x = pent.x + 600, y = pent.y + 600, z = pent.z, shape = shape), onMap = true)

    @Test
    fun `candela sulla punta, reagente davanti, fuoco nel centro`() {
        val s = start() ?: return
        val g = s.g
        val candle = s.thing(Pentacle.CANDLE)
        val p = s.point(0)
        assertNull(g.pentacleSpot(candle, p.first + 30, p.second + 10, s.pent.z), "spenta niente")
        g.pentacleSnap = true
        val c = assertNotNull(g.pentacleSpot(candle, p.first + 30, p.second + 10, s.pent.z))
        assertTrue(maxOf(abs(c.first - p.first), abs(c.second - p.second)) <= Pentacle.CANDLE_SLACK, "candela in $c, punta $p")
        g.world.set(candle, g.world.get(candle)!!.copy(x = c.first, y = c.second, z = c.third))
        // Una seconda candela sulla stessa punta resta dove la si posa.
        assertNull(g.pentacleSpot(s.thing(Pentacle.CANDLE), p.first + 10, p.second + 10, s.pent.z))
        val r = assertNotNull(g.pentacleSpot(s.thing(Pentacle.REAGENT), c.first + 4, c.second + 4, s.pent.z + 16))
        val middle = (s.pent.x + Pentacle.MIDDLE.first) to (s.pent.y + Pentacle.MIDDLE.second)
        fun far(a: Pair<Int, Int>) = abs(a.first - middle.first) + abs(a.second - middle.second)
        assertTrue(far(r.first to r.second) < far(c.first to c.second), "il reagente va verso il centro")
        val focus = s.thing(Pentacle.FOCUS)
        val f = assertNotNull(g.pentacleSpot(focus, s.point(2).first + 20, s.point(2).second + 20, s.pent.z))
        assertTrue(maxOf(abs(f.first - middle.first), abs(f.second - middle.second)) <= 32, "il fuoco nel centro: $f")
    }

    @Test
    fun `vicino al pentacolo la punta lontana e a portata`() {
        val s = start() ?: return
        val far = s.point(2)
        assertFalse(s.g.pentacleReaches(far.first, far.second, s.pent.z), "spenta no")
        s.g.pentacleReach = true
        assertTrue(s.g.pentacleReaches(far.first, far.second, s.pent.z))
        assertFalse(s.g.pentacleReaches(far.first + 2000, far.second, s.pent.z), "fuori dal pentacolo no")
        assertEquals(MAP, s.g.world.map)
    }

    private companion object {
        const val MAP = 41
        val PENT = 19711 to 6751
    }
}
