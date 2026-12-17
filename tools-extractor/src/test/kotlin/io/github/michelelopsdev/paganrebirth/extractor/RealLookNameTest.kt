package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.noteworthy
import io.github.michelelopsdev.paganrebirth.engine.usecode.lookName
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Il nome di quello che c'è sotto il puntatore (docs/36, blocco 24-1), sul gioco vero nella casa di Devon. */
class RealLookNameTest {
    private fun start(): GameTick? {
        val game = ExtractedForTests.game ?: return null
        return GameTick(game.world(OPENING_MAP), game.stats(), game.usecode!!, newGame = false, source = game.worldSource)
            .also { g -> repeat(5) { g.step() } }
    }

    private fun GameTick.near(range: Int = 600): List<Int> =
        world.get(AVATAR)!!.let { a -> world.area(a.x, a.y, range).filter { it >= 2 && it != AVATAR } }

    @Test
    fun `le cose della casa hanno un nome e dopo la prova tutto e come prima`() {
        val g = start() ?: return
        val vm = g.vm
        val globals = vm.globals.bytes.copyOf()
        val heap = vm.heapSize()
        val running = vm.running()
        val events = vm.events.size
        val names = g.near().associateWith { vm.lookName(it) }.filterValues { it != null }
        println("nomi: ${names.values.distinct().take(20)}")
        assertTrue(names.size >= 5, "almeno cinque cose con un nome: $names")
        assertTrue(globals.contentEquals(vm.globals.bytes), "globali uguali")
        assertEquals(heap, vm.heapSize(), "heap uguale")
        assertEquals(running, vm.running(), "processi uguali")
        assertEquals(events, vm.events.size, "nessuna frase in coda")
        assertEquals(0, vm.errors, "nessun errore contato")
    }

    @Test
    fun `l'Avatar e il pavimento non meritano il contorno, chi si prende si`() {
        val g = start() ?: return
        assertFalse(g.noteworthy(AVATAR))
        val near = g.near()
        assertTrue(near.any { g.noteworthy(it) }, "qualcosa da usare o prendere")
        assertTrue(near.any { !g.noteworthy(it) }, "e pavimento o muri senza contorno")
    }
}
