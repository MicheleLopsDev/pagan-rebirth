package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent
import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeEvent
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import io.github.michelelopsdev.paganrebirth.engine.world.setTarget
import io.github.michelelopsdev.paganrebirth.engine.world.target
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Nemici attenti e tregua nei dialoghi (docs/33, blocco 21-3) sul gioco vero, vicino all'Avatar sulla mappa 3, finita
 * la scena d'inizio: una guardia in guardia lontana 900 trova l'Avatar solo con i nemici attenti; mentre l'Avatar parla
 * con qualcuno, con la tregua chi lo ha per preda non si avvicina. Senza u8.game.dir i test non fanno nulla.
 */
class RealTruceTest {
    private fun start(): GameTick? {
        val game = ExtractedForTests.game ?: return null
        val g = GameTick(game.world(OPENING_MAP), game.stats(), game.usecode!!, newGame = false, source = game.worldSource)
        g.weapons = game.weapons
        // La scena d'inizio fino in fondo (frasi lette, prima risposta a ogni domanda).
        var n = 0
        while (n < 5000 && (n < 300 || g.inStasis() || g.vm.running() > 0)) {
            g.play(answer = true)
            n++
        }
        return g
    }

    /** Un tick; le frasi si danno per lette, le domande hanno la prima risposta solo con [answer]. */
    private fun GameTick.play(answer: Boolean) {
        step()
        for (e in vm.events) when (e) {
            is UiEvent.Bark -> vm.finish(e.pid, 0)
            is UiEvent.Ask -> if (answer) vm.answer(e.pid, e.options, 0)
            else -> Unit
        }
        vm.events.removeAll { it is UiEvent.Bark || answer && it is UiEvent.Ask }
    }

    /** La seconda persona feribile della mappa (la prima ha uno script d'ingresso in guardia che fa partire una scena), fatta guardia nemica dell'Avatar a ([dx], [dy]) da lui. */
    private fun GameTick.guard(dx: Int, dy: Int): Int {
        val id = (2 until 256).filter { id ->
            world.get(id) != null && !world.isVoid(id) && stats[id]?.let { !it.dead && !it.immortal && !it.invincible } == true
        }[1]
        val av = world.get(AVATAR)!!
        world.set(id, world.get(id)!!.copy(shape = GUARD, frame = 0, x = av.x + dx, y = av.y + dy, z = av.z))
        val side = stats[AVATAR]!!.alignment.takeIf { it != 0 } ?: 1
        stats[AVATAR] = stats[AVATAR]!!.copy(alignment = side)
        stats[id] = stats[id]!!.copy(hp = 30, dex = 20, enemies = side)
        world.setFast(id, true)
        return id
    }

    private fun GameTick.gap(id: Int): Int =
        world.get(id)!!.let { maxOf(abs(it.x - world.get(AVATAR)!!.x), abs(it.y - world.get(AVATAR)!!.y)) }

    @Test
    fun `con i nemici attenti una guardia lontana trova l'Avatar`() {
        for (far in listOf(false, true)) {
            val g = start() ?: return
            g.noticeFar = far
            val id = g.guard(900, 900)
            g.world.setTarget(id, 0)
            var n = 0
            while (n < 60 && g.world.target(id).now == 0) {
                g.play(answer = true)
                n++
            }
            assertTrue(g.world.isFast(id), "la guardia è nell'area veloce")
            assertEquals(far, g.world.target(id).now == AVATAR, "nemici attenti $far: preda ${g.world.target(id).now} dopo $n tick")
        }
    }

    @Test
    fun `con la tregua chi ha l'Avatar per preda non si avvicina mentre si parla`() {
        for (truce in listOf(true, false)) {
            val g = start() ?: return
            g.talkTruce = truce
            val id = g.guard(320, 320)
            g.world.setTarget(id, AVATAR)
            // Qualcuno con cui parlare: la prima persona (non la guardia) con cui il doppio clic apre una domanda.
            val talk = (2 until 256).firstOrNull { other ->
                other != id && g.world.get(other) != null && !g.world.isVoid(other) && g.trigger(other, UsecodeEvent.USE) != null &&
                    (0 until 60).any { g.play(answer = false); g.vm.events.any { it is UiEvent.Ask } }
            }
            assertTrue(talk != null && g.talking(), "un dialogo aperto")
            val before = g.gap(id)
            repeat(60) { g.play(answer = false) }
            assertTrue(g.talking(), "si parla ancora")
            if (truce) assertTrue(g.gap(id) >= before, "con la tregua resta lontana: da $before a ${g.gap(id)}")
            else assertTrue(g.gap(id) < before, "senza tregua si avvicina: da $before a ${g.gap(id)}")
        }
    }

    private companion object {
        const val GUARD = 574
    }
}
