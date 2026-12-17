package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.usecode.Request
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Le palle di fuoco di TonysBalls sul gioco vero, all'inizio della partita sulla mappa 3 (docs/25, blocco 2i-2).
 * Senza u8.game.dir i test non fanno nulla.
 */
class RealFireballTest {
    private fun start(): GameTick? {
        val game = ExtractedForTests.game ?: return null
        return GameTick(game.world(OPENING_MAP), game.stats(), game.usecode!!, newGame = false, source = game.worldSource)
            .also { g -> repeat(5) { g.step() } }
    }

    private fun GameTick.count(shape: Int) = world.objects().count { world.get(it)?.shape == shape }

    @Test
    fun `una palla calda con la scia insegue l Avatar e lo brucia`() {
        val g = start() ?: return
        val a = g.world.get(AVATAR)!!
        val hp = g.stats[AVATAR]!!.hp
        g.vm.requests += Request.Fireball(1, 2, Triple(a.x + 200, a.y, a.z))
        g.step()
        assertEquals(1, g.count(260), "la palla")
        assertEquals(5, g.count(261), "la scia di cinque fiamme")
        var burnt = false
        repeat(300) {
            g.step()
            burnt = burnt || g.stats[AVATAR]!!.hp < hp
        }
        assertTrue(burnt || g.count(260) == 0, "ha bruciato l'Avatar, o è scoppiata contro qualcosa")
        assertEquals(0, g.count(260) + g.count(261), "dopo lo scoppio non resta niente")
    }
}
