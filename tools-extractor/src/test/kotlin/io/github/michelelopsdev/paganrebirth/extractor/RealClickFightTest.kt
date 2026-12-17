package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.game.AvatarInput
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.attackable
import io.github.michelelopsdev.paganrebirth.engine.game.nearestFoe
import io.github.michelelopsdev.paganrebirth.engine.game.orderFight
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.inCombat
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import io.github.michelelopsdev.paganrebirth.engine.world.setTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Il combattimento a clic (comandi moderni, docs/50) sulla mappa 3: una guardia contro l'Avatar si attacca con un clic. */
class RealClickFightTest {
    private fun start(): GameTick? {
        val game = ExtractedForTests.game ?: return null
        return GameTick(game.world(OPENING_MAP), game.stats(), game.usecode!!, newGame = false, source = game.worldSource)
            .also { g -> g.weapons = game.weapons; repeat(5) { g.step() } }
    }

    /** Due persone feribili (dalla seconda): la prima fatta guardia contro l'Avatar a [far], la seconda tranquilla. */
    private fun GameTick.foeAndQuiet(far: Int): Pair<Int, Int> {
        val (foe, quiet) = (2 until 256).filter { id ->
            world.get(id) != null && !world.isVoid(id) && stats[id]?.let { !it.dead && !it.immortal && !it.invincible } == true
        }.drop(1).take(2) // (la prima persona ha uno script di combattimento che fa partire una scena)
        val av = world.get(AVATAR)!!
        world.set(foe, world.get(foe)!!.copy(shape = GUARD, frame = 0, x = av.x + far, y = av.y + far, z = av.z))
        stats[foe] = stats[foe]!!.copy(hp = 60, dex = 20)
        world.setFast(foe, true)
        world.setTarget(foe, AVATAR)
        step()
        return foe to quiet
    }

    @Test
    fun `si attacca il nemico e non chi e tranquillo`() {
        val g = start() ?: return
        val (foe, quiet) = g.foeAndQuiet(128)
        assertTrue(g.attackable(foe), "la guardia combatte contro l'Avatar")
        assertFalse(g.attackable(quiet), "chi è tranquillo no")
        assertTrue(g.attackable(quiet, anyone = true), "con l'arma in mano chiunque")
        assertFalse(g.attackable(AVATAR, anyone = true))
        assertEquals(foe, g.nearestFoe())
    }

    @Test
    fun `dopo il clic estrae l'arma si avvicina e colpisce`() {
        val g = start() ?: return
        val (foe, _) = g.foeAndQuiet(192)
        assertTrue(g.orderFight(foe))
        var ticks = 0
        while (g.stats[foe]!!.hp >= 60 && g.clickFight != null && ticks < 600) {
            g.step()
            ticks++
        }
        assertTrue(g.world.inCombat(AVATAR), "in guardia")
        assertTrue(g.stats[foe]!!.hp < 60, "colpita dopo $ticks tick")
    }

    @Test
    fun `in guardia va incontro a chi sta fermo e lo colpisce`() {
        val g = start() ?: return
        val (_, quiet) = g.foeAndQuiet(600)
        val av = g.world.get(AVATAR)!!
        g.world.set(quiet, g.world.get(quiet)!!.copy(x = av.x + 192, y = av.y, z = av.z))
        g.world.setFast(quiet, true)
        val hp = g.stats[quiet]!!.hp
        assertTrue(g.orderFight(quiet))
        var ticks = 0
        while (g.stats[quiet]!!.hp >= hp && g.clickFight != null && ticks < 600) {
            g.step()
            ticks++
        }
        assertTrue(g.world.get(AVATAR)!!.x > av.x + 64, "l'Avatar si è avvicinato: da ${av.x} a ${g.world.get(AVATAR)!!.x}")
        assertTrue(g.stats[quiet]!!.hp < hp, "colpito dopo $ticks tick")
    }

    @Test
    fun `un comando del giocatore ferma l'attacco`() {
        val g = start() ?: return
        val (foe, _) = g.foeAndQuiet(192)
        assertTrue(g.orderFight(foe))
        g.step()
        assertNotNull(g.clickFight)
        g.step(AvatarInput(dir = 2))
        assertNull(g.clickFight, "una freccia ferma l'attacco")
    }

    private companion object {
        const val GUARD = 574
    }
}
