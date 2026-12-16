package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.data.ActorAction
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.Recovery
import io.github.michelelopsdev.paganrebirth.engine.game.receiveHit
import io.github.michelelopsdev.paganrebirth.engine.game.swingTarget
import io.github.michelelopsdev.paganrebirth.engine.usecode.Request
import io.github.michelelopsdev.paganrebirth.engine.world.Dmg
import io.github.michelelopsdev.paganrebirth.engine.world.Geom
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.inCombat
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import io.github.michelelopsdev.paganrebirth.engine.world.lastAnim
import io.github.michelelopsdev.paganrebirth.engine.world.target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Colpi, ferite, morte, chiamata d'aiuto, crescita, cura e fame sul gioco vero, all'inizio della partita sulla mappa 3
 * (docs/24, blocco 2h-1). Senza u8.game.dir i test non fanno nulla.
 */
class RealCombatTest {
    private fun start(): GameTick? {
        val game = ExtractedForTests.game ?: return null
        return GameTick(game.world(OPENING_MAP), game.stats(), game.usecode!!, newGame = false, source = game.worldSource)
            .also { g -> g.weapons = game.weapons; repeat(5) { g.step() } }
    }

    /** Le persone vive e feribili sulla mappa (non l'Avatar), dalla più vicina all'Avatar. */
    private fun GameTick.people(): List<Int> {
        val a = world.get(AVATAR)!!
        return (2 until 256).filter { id ->
            world.get(id) != null && !world.isVoid(id) && stats[id]?.let { !it.dead && it.hp > 0 && !it.immortal && !it.invincible } == true
        }.sortedBy { id -> world.get(id)!!.let { maxOf(kotlin.math.abs(it.x - a.x), kotlin.math.abs(it.y - a.y)) } }
    }

    /** Mette [id] subito a est dell'Avatar, alla sua altezza. */
    private fun GameTick.besideAvatar(id: Int) {
        val a = world.get(AVATAR)!!
        world.set(id, world.get(id)!!.copy(x = a.x + 64, y = a.y, z = a.z))
    }

    @Test
    fun `un colpo perforante toglie tutto il danno e fa rispondere`() {
        val g = start() ?: return
        val id = g.people().first()
        val before = g.stats[id]!!.hp
        g.receiveHit(id, AVATAR, 2, 3, Dmg.PIERCE)
        assertEquals(before - 3, g.stats[id]!!.hp)
        assertTrue(g.world.inCombat(id))
        assertEquals(AVATAR, g.world.target(id).now)
    }

    @Test
    fun `chi si difende con la magia non sente la lama`() {
        val g = start() ?: return
        val id = g.people().first()
        g.world.set(id, g.world.get(id)!!.copy(shape = 411)) // il fantasma
        val before = g.stats[id]!!.hp
        g.receiveHit(id, AVATAR, 2, 10, Dmg.BLADE)
        assertEquals(before, g.stats[id]!!.hp)
    }

    @Test
    fun `un colpo mortale uccide, ma non chi e immortale o resiste una volta`() {
        val g = start() ?: return
        val (a, b, c) = g.people().take(3)
        g.receiveHit(a, AVATAR, 2, 255, Dmg.PIERCE)
        assertTrue(g.stats[a]!!.dead)
        assertTrue(g.stats[a]!!.animLock)
        assertEquals(0, g.stats[a]!!.hp)
        assertFalse(g.world.inCombat(a))
        assertEquals(ActorAction.DIE, g.world.lastAnim(a))

        g.stats[b] = g.stats[b]!!.copy(immortal = true)
        g.receiveHit(b, AVATAR, 2, 255, Dmg.PIERCE)
        assertFalse(g.stats[b]!!.dead)

        g.stats[c] = g.stats[c]!!.copy(withstandDeath = true, hp = 5)
        g.receiveHit(c, AVATAR, 2, 255, Dmg.PIERCE)
        assertFalse(g.stats[c]!!.dead)
        assertEquals(g.stats[c]!!.maxHp(), g.stats[c]!!.hp)
        assertFalse(g.stats[c]!!.withstandDeath)
    }

    @Test
    fun `chi e colpito chiama aiuto dalla sua parte`() {
        val g = start() ?: return
        val kids = setOf(574, 707, 708, 835, 836)
        val pair = g.people().filter { g.world.get(it)!!.shape !in kids }.let { list ->
            list.firstNotNullOfOrNull { x -> list.firstOrNull { y -> y != x && g.stats[y]!!.alignment == g.stats[x]!!.alignment }?.let { x to it } }
        } ?: return
        val (struck, helper) = pair
        val s = g.world.get(struck)!!
        g.world.set(helper, g.world.get(helper)!!.copy(x = s.x + 64, y = s.y, z = s.z))
        g.receiveHit(struck, AVATAR, 2, 1, Dmg.PIERCE)
        assertEquals(AVATAR, g.world.target(helper).now)
        assertTrue(g.world.inCombat(helper))
    }

    @Test
    fun `il colpo arriva alla persona davanti`() {
        val g = start() ?: return
        val id = g.people().first()
        g.besideAvatar(id)
        val east = Geom.DIRS.indexOf(1 to 0)
        assertEquals(id, g.swingTarget(AVATAR, east, 1))
        assertTrue(g.swingTarget(AVATAR, (east + 4) % 8, 1) != id)
    }

    @Test
    fun `una caduta ferisce l Avatar e lo butta a terra`() {
        val g = start() ?: return
        val before = g.stats[AVATAR]!!.hp
        g.receiveHit(AVATAR, 0, 0, 3, Dmg.FALLING or Dmg.PIERCE)
        assertEquals(before - 3, g.stats[AVATAR]!!.hp)
        assertTrue(g.avatar!!.busy())
    }

    @Test
    fun `l uso fa crescere la forza`() {
        val g = start() ?: return
        val before = g.stats[AVATAR]!!.str
        if (before >= 25) return
        g.vm.requests += Request.Grow(0, 650)
        g.step()
        assertEquals(before + 1, g.stats[AVATAR]!!.str)
    }

    @Test
    fun `un punto di vita al minuto, mana a meta minuto, fame e cibo`() {
        val g = start() ?: return
        val s = g.stats[AVATAR]!!
        g.stats[AVATAR] = s.copy(hp = s.maxHp() - 10, mana = s.maxMana() - 1)
        g.recovery = Recovery(ticks = 899, hunger = 40)
        g.step()
        assertEquals(s.maxMana(), g.stats[AVATAR]!!.mana)
        g.recovery = Recovery(ticks = 1799, hunger = 40)
        g.step()
        assertEquals(s.maxHp() - 9, g.stats[AVATAR]!!.hp)
        assertEquals(41, g.recovery.hunger)
        g.vm.requests += Request.Feed(21)
        g.step()
        assertEquals(20, g.recovery.hunger)
        assertEquals(s.maxHp() - 9 + (10 - 5), g.stats[AVATAR]!!.hp)
    }
}
