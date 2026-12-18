package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.game.GUIDE_ARRIVED
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.Guide
import io.github.michelelopsdev.paganrebirth.engine.game.guideSearch
import io.github.michelelopsdev.paganrebirth.engine.game.guideStep
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.measureTime

/** La guida sulla mappa (docs/54) sulla mappa 3: la strada verso il pontile, a pezzi, e l'arrivo. */
class RealGuideTest {
    private fun start(): GameTick? {
        val game = ExtractedForTests.game ?: return null
        return GameTick(game.world(OPENING_MAP), game.stats(), game.usecode!!, newGame = false, source = game.worldSource)
            .also { g -> repeat(5) { g.step() } }
    }

    private fun GameTick.gapTo(x: Int, y: Int): Int = world.get(AVATAR)!!.let { maxOf(abs(it.x - x), abs(it.y - y)) }

    @Test
    fun `la strada va verso il posto scelto`() {
        val g = start() ?: return
        val guide = Guide(OPENING_MAP, LANDING.first, LANDING.second, "Pontile")
        val before = g.gapTo(guide.x, guide.y)
        val took = measureTime { g.guideSearch(guide) }
        println("guida: ${guide.way.size} punti in $took, intera=${guide.complete}, da $before")
        assertTrue(guide.way.isNotEmpty(), "una strada c'è")
        val end = guide.way.last()
        assertTrue(maxOf(abs(end.x - guide.x), abs(end.y - guide.y)) < before, "la strada si avvicina al posto")
    }

    @Test
    fun `camminando sulla strada si arriva`() {
        val g = start() ?: return
        val guide = Guide(OPENING_MAP, LANDING.first, LANDING.second, "Pontile")
        var arrived = false
        var hops = 0
        // (L'Avatar va da un punto all'altro della strada come se ci camminasse: spostato a mano.)
        while (!arrived && hops < 150) {
            arrived = g.guideStep(guide)
            val next = guide.way.getOrNull(minOf(6, guide.way.size - 1)) ?: break
            val av = g.world.get(AVATAR)!!
            g.world.set(AVATAR, av.copy(x = next.x, y = next.y, z = next.z))
            repeat(SEARCH_TICKS) { g.step() }
            hops++
        }
        arrived = arrived || g.guideStep(guide)
        println("guida: arrivato=$arrived in $hops salti, a ${g.gapTo(guide.x, guide.y)}")
        assertTrue(arrived, "seguendo la strada si arriva al pontile")
        assertTrue(g.gapTo(guide.x, guide.y) <= GUIDE_ARRIVED)
    }

    @Test
    fun `su un'altra mappa la guida non fa niente`() {
        val g = start() ?: return
        val guide = Guide(41, 14896, 2880, "Biblioteca")
        assertFalse(g.guideStep(guide))
        assertTrue(guide.way.isEmpty())
    }

    private companion object {
        val LANDING = 11732 to 5844 // (il pontile delle esecuzioni: l'Avatar parte dal pontile)
        const val SEARCH_TICKS = 31
    }
}
