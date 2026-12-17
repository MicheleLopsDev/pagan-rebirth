package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.usecode.Request
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Esplosioni sul gioco vero, all'inizio della partita sulla mappa 3 (docs/25, blocco 2i-1). Senza u8.game.dir i test
 * non fanno nulla.
 */
class RealExplodeTest {
    private fun start(): GameTick? {
        val game = ExtractedForTests.game ?: return null
        return GameTick(game.world(OPENING_MAP), game.stats(), game.usecode!!, newGame = false, source = game.worldSource)
            .also { g -> repeat(5) { g.step() } }
    }

    /** La prima persona viva e feribile sulla mappa, messa a [dx] a est dell'Avatar. */
    private fun GameTick.personAt(dx: Int): Int {
        val a = world.get(AVATAR)!!
        val id = (2 until 256).first { id ->
            world.get(id) != null && !world.isVoid(id) && stats[id]?.let { !it.dead && it.hp > 20 && !it.immortal && !it.invincible } == true
        }
        world.set(id, world.get(id)!!.copy(x = a.x + dx, y = a.y, z = a.z))
        return id
    }

    /** Una cosa che esplode quando è colpita (TYPEFLAG byte 5, 0x20), messa a [dx] a ovest dell'Avatar. */
    private fun GameTick.bombAt(dx: Int): Int {
        val a = world.get(AVATAR)!!
        val flags = ExtractedForTests.game!!.typeFlags
        val shape = (0 until 2048).first { (flags.raw(it).getOrElse(5) { 0 }.toInt() and 0x20) != 0 }
        return world.add(MapItem(x = a.x - dx, y = a.y, z = a.z, shape = shape), onMap = true)
    }

    @Test
    fun `lo scoppio colpisce chi e vicino e non chi e lontano`() {
        val g = start() ?: return
        val near = g.personAt(96)
        val bomb = g.bombAt(0).also { g.world.set(it, g.world.get(it)!!.copy(x = g.world.get(near)!!.x - 64)) }
        val far = (2 until 256).first { id ->
            id != near && g.world.get(id) != null && !g.world.isVoid(id) && g.stats[id]?.let { !it.dead && it.hp > 0 } == true &&
                g.world.get(id)!!.let { kotlin.math.abs(it.x - g.world.get(bomb)!!.x) > 1000 || kotlin.math.abs(it.y - g.world.get(bomb)!!.y) > 1000 }
        }
        val (nearHp, farHp) = g.stats[near]!!.hp to g.stats[far]!!.hp
        g.vm.requests += Request.Explode(bomb, true)
        g.step()
        assertNull(g.world.get(bomb), "la cosa è sparita")
        assertTrue(g.stats[near]!!.hp < nearHp, "chi è vicino è ferito")
        assertEquals(farHp, g.stats[far]!!.hp, "chi è lontano no")
    }

    @Test
    fun `lo scoppio si vede e la cosa resta se non va distrutta`() {
        val g = start() ?: return
        val bomb = g.bombAt(64)
        g.vm.requests += Request.Explode(bomb, false)
        g.step()
        assertTrue(g.world.get(bomb) != null, "la cosa resta")
        assertTrue(g.world.objects().any { g.world.get(it)?.shape == 578 }, "lo scoppio (shape 578) si vede")
    }
}
