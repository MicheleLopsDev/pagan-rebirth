package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.game.AvatarInput
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.atHand
import io.github.michelelopsdev.paganrebirth.engine.game.orderWalk
import io.github.michelelopsdev.paganrebirth.engine.world.Geom
import io.github.michelelopsdev.paganrebirth.engine.world.Point
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** L'Avatar mandato col clic (comandi moderni, docs/48) sulla mappa 3: ci arriva, una freccia lo ferma. */
class RealOrdersTest {
    private fun start(): GameTick? {
        val game = ExtractedForTests.game ?: return null
        return GameTick(game.world(OPENING_MAP), game.stats(), game.usecode!!, newGame = false, source = game.worldSource)
            .also { g -> g.weapons = game.weapons; repeat(5) { g.step() } }
    }

    /** Un punto a circa [far] dall'Avatar dove si arriva a piedi. */
    private fun GameTick.goal(far: Int): Point? {
        val a = world.get(AVATAR)!!
        for ((dx, dy) in Geom.DIRS) {
            val p = Point(a.x + dx * far, a.y + dy * far, a.z)
            if (orderWalk(p)) return p
        }
        return null
    }

    @Test
    fun `mandato verso un punto ci arriva e una freccia lo ferma`() {
        val g = start() ?: return
        val p = assertNotNull(g.goal(160), "un punto raggiungibile")
        assertNotNull(g.order)
        var ticks = 0
        while (g.order != null && ticks < 600) {
            g.step()
            ticks++
        }
        assertNull(g.order, "l'ordine è finito")
        val a = g.world.get(AVATAR)!!
        assertTrue(maxOf(abs(a.x - p.x), abs(a.y - p.y)) <= 48, "arrivato vicino: ${a.x},${a.y} invece di ${p.x},${p.y}")
        assertTrue(g.atHand(AVATAR))

        assertNotNull(g.goal(160))
        g.step()
        g.step(AvatarInput(dir = 2))
        assertNull(g.order, "una freccia ferma l'ordine")
    }
}
