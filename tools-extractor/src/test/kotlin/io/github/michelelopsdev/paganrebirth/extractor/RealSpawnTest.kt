package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.FADE_IN_TICKS
import io.github.michelelopsdev.paganrebirth.engine.game.fadeIn
import io.github.michelelopsdev.paganrebirth.engine.game.hatchMonster
import io.github.michelelopsdev.paganrebirth.engine.game.receiveHit
import io.github.michelelopsdev.paganrebirth.engine.world.Dmg
import io.github.michelelopsdev.paganrebirth.engine.world.Monsters
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.contents
import io.github.michelelopsdev.paganrebirth.engine.world.inCombat
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Mostri dalle uova sul gioco vero, vicino all'Avatar sulla mappa 3 (docs/24, blocco 2h-3): il mostro giusto in un
 * posto libero, la messa via, il bottino, lo scheletro che si rialza. Senza u8.game.dir i test non fanno nulla.
 */
class RealSpawnTest {
    private fun start(): GameTick? {
        val game = ExtractedForTests.game ?: return null
        return GameTick(game.world(OPENING_MAP), game.stats(), game.usecode!!, newGame = false, source = game.worldSource)
            .also { g -> g.weapons = game.weapons; repeat(5) { g.step() } }
    }

    /** Un uovo di mostri (non sulla mappa) per [shape] con [activity], poco lontano dall'Avatar. */
    private fun GameTick.egg(shape: Int, activity: Int, dx: Int = 256): MapItem {
        val a = world.get(AVATAR)!!
        return MapItem(x = a.x + dx, y = a.y, z = a.z, shape = 1, quality = shape, mapnum = activity)
    }

    @Test
    fun `l uovo fa uscire il mostro giusto in un posto libero`() {
        val g = start() ?: return
        val id = assertNotNull(g.hatchMonster(g.egg(SKELETON, 1)))
        assertTrue(id in 2 until 255)
        val it = g.world.get(id)!!
        assertEquals(SKELETON, it.shape)
        assertTrue(it.flags and ItemFlag.FAST_ONLY != 0)
        val m = Monsters[SKELETON]!!
        assertTrue(g.stats[id]!!.hp in m.hp.first..m.hp.second)
        assertEquals(m.alignment and 0xF, g.stats[id]!!.alignment)
        assertTrue(g.world.inCombat(id))
        val second = assertNotNull(g.hatchMonster(g.egg(SKELETON, 2, dx = 512)))
        assertTrue(second != id)
    }

    @Test
    fun `con l opzione il mostro compare piano, senza di colpo`() {
        val g = start() ?: return
        assertNull(g.fadeIn(assertNotNull(g.hatchMonster(g.egg(SKELETON, 2)))))
        g.monsterFade = true
        val id = assertNotNull(g.hatchMonster(g.egg(SKELETON, 2, dx = 512)))
        val first = assertNotNull(g.fadeIn(id))
        repeat(FADE_IN_TICKS / 2) { g.step() }
        assertTrue(assertNotNull(g.fadeIn(id)) > first)
        repeat(FADE_IN_TICKS) { g.step() }
        assertNull(g.fadeIn(id))
    }

    @Test
    fun `dentro l Avatar non esce niente`() {
        val g = start() ?: return
        assertNull(g.hatchMonster(g.egg(SKELETON, 2, dx = 0)))
    }

    @Test
    fun `lasciata la mappa il mostro e messo via e il posto torna libero`() {
        val g = start() ?: return
        val id = assertNotNull(g.hatchMonster(g.egg(SKELETON, 2)))
        g.putAway(id)
        assertTrue(g.world.isVoid(id))
        assertFalse(g.world.inCombat(id))
        assertEquals(id, g.hatchMonster(g.egg(SKELETON, 2)))
    }

    @Test
    fun `lo scheletro ucciso si rialza, bruciato no`() {
        val g = start() ?: return
        val a = assertNotNull(g.hatchMonster(g.egg(SKELETON, 2)))
        val b = assertNotNull(g.hatchMonster(g.egg(SKELETON, 2, dx = 512)))
        g.receiveHit(a, AVATAR, 2, 255, Dmg.PIERCE)
        g.receiveHit(b, AVATAR, 2, 255, Dmg.PIERCE or Dmg.FIRE)
        assertTrue(g.stats[a]!!.dead && g.stats[b]!!.dead)
        repeat(25 * 30 + 5) { g.step() }
        assertFalse(g.stats[a]!!.dead)
        assertTrue(g.world.inCombat(a))
        assertTrue(g.stats[b]!!.dead)
    }

    @Test
    fun `la guardia uccisa lascia qualcosa, prima o poi`() {
        val g = start() ?: return
        val left = (0 until 20).sumOf { k ->
            val id = g.hatchMonster(g.egg(GUARD, 2, dx = 256 + 64 * (k % 4))) ?: return@sumOf 0
            g.receiveHit(id, AVATAR, 2, 255, Dmg.PIERCE)
            g.world.contents(id).size.also { g.putAway(id) }
        }
        assertTrue(left > 0)
    }

    private companion object {
        const val SKELETON = 119
        const val GUARD = 574
    }
}
