package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.canPickUp
import io.github.michelelopsdev.paganrebirth.engine.game.inReach
import io.github.michelelopsdev.paganrebirth.engine.game.usable
import io.github.michelelopsdev.paganrebirth.engine.game.useThing
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.root
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Le cose a portata dei comandi moderni (docs/49) vicino all'Avatar sulla mappa 3: vicine, e "usa" prende quelle da prendere. */
class RealReachTest {
    private fun start(): GameTick? {
        val game = ExtractedForTests.game ?: return null
        return GameTick(game.world(OPENING_MAP), game.stats(), game.usecode!!, newGame = false, source = game.worldSource)
            .also { g -> g.weapons = game.weapons; repeat(5) { g.step() } }
    }

    @Test
    fun `le cose a portata sono vicine e usa prende quelle da prendere`() {
        val g = start() ?: return
        val near = g.inReach(true)
        assertTrue(near.isNotEmpty(), "qualcosa a portata")
        val a = g.world.get(AVATAR)!!
        for (id in near) {
            val it = g.world.get(id)!!
            assertTrue(maxOf(abs(it.x - a.x), abs(it.y - a.y)) <= 320 + 256, "vicina: $id")
        }
        assertTrue(g.inReach(false).all { it in near }, "quelle da usare sono anche fra tutte")
        val take = near.firstOrNull { !g.usable(it) && g.canPickUp(it) == null } ?: return
        assertNull(g.useThing(take))
        assertEquals(AVATAR, g.world.root(take), "presa nello zaino")
    }
}
