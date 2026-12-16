package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import io.github.michelelopsdev.paganrebirth.engine.world.setTarget
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Chi è in guardia combatte da solo sul gioco vero, vicino all'Avatar sulla mappa 3 (docs/24, blocco 2h-2): si avvicina
 * alla preda e la colpisce finché una delle due cade. Senza u8.game.dir i test non fanno nulla.
 */
class RealFightTest {
    private fun start(): GameTick? {
        val game = ExtractedForTests.game ?: return null
        return GameTick(game.world(OPENING_MAP), game.stats(), game.usecode!!, newGame = false, source = game.worldSource)
            .also { g -> g.weapons = game.weapons; repeat(5) { g.step() } }
    }

    /** Due persone feribili, fatte guardie (che sanno colpire), messe vicino all'Avatar a [apart] l'una dall'altra. */
    private fun GameTick.duel(apart: Int): Pair<Int, Int> {
        val (a, b) = (2 until 256).filter { id ->
            world.get(id) != null && !world.isVoid(id) && stats[id]?.let { !it.dead && !it.immortal && !it.invincible } == true
        }.take(2)
        val av = world.get(AVATAR)!!
        world.set(a, world.get(a)!!.copy(shape = GUARD, frame = 0, x = av.x + 128, y = av.y + 128, z = av.z))
        world.set(b, world.get(b)!!.copy(shape = GUARD, frame = 0, x = av.x + 128 + apart, y = av.y + 128, z = av.z))
        stats[a] = stats[a]!!.copy(hp = 12, dex = 20)
        stats[b] = stats[b]!!.copy(hp = 12, dex = 20)
        world.setFast(a, true)
        world.setFast(b, true)
        world.setTarget(a, b)
        world.setTarget(b, a)
        return a to b
    }

    private fun GameTick.apart(a: Int, b: Int): Int = abs(world.get(a)!!.x - world.get(b)!!.x)

    @Test
    fun `chi combatte si avvicina alla preda`() {
        val g = start() ?: return
        val (a, b) = g.duel(apart = 384)
        val before = g.apart(a, b)
        repeat(150) { g.step() }
        assertTrue(g.apart(a, b) < before, "da $before a ${g.apart(a, b)}")
    }

    @Test
    fun `due guardie si colpiscono finche una cade`() {
        val g = start() ?: return
        val (a, b) = g.duel(apart = 96)
        var ticks = 0
        while (ticks < 3000 && g.stats[a]!!.dead.not() && g.stats[b]!!.dead.not()) {
            g.step()
            ticks++
        }
        assertTrue(g.stats[a]!!.dead || g.stats[b]!!.dead, "dopo $ticks tick: ${g.stats[a]!!.hp} e ${g.stats[b]!!.hp}")
    }

    private companion object {
        const val GUARD = 574
    }
}
