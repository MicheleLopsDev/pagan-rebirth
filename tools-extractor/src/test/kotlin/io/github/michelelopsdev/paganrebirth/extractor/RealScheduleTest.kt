package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.usecode.Request
import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeEvent
import io.github.michelelopsdev.paganrebirth.engine.world.World
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Orari e girovagare sul gioco vero (docs/22, blocco 2f-3): in una partita salvata `schedule` non parte subito ma allo
 * scoccare dell'ora, per tutti, anche per chi sta sulle altre mappe; chi girovaga si muove intorno a dove era.
 * Senza u8.game.dir i test non fanno nulla.
 */
class RealScheduleTest {
    private fun start(clock: Int, lines: MutableList<String>): GameTick? {
        val game = ExtractedForTests.game ?: return null
        return GameTick(
            game.world(OPENING_MAP), game.stats(), game.usecode!!, trace = { lines += it }, newGame = false,
            startClock = clock, source = game.worldSource,
        )
    }

    private fun scheduled(lines: List<String>) = lines.filter { it.startsWith("E ") && it.split(' ')[2] == "${UsecodeEvent.SCHEDULE}" }
        .map { it.split(' ')[1].toInt() }

    @Test
    fun `allo scoccare dell ora parte schedule per tutti anche sulle altre mappe`() {
        val lines = mutableListOf<String>()
        val hour = 60 * GameTick.TICKS_PER_MINUTE
        val g = start(GameTick.NEW_GAME_CLOCK + hour - 3, lines) ?: return
        repeat(2) { g.step() }
        assertEquals(emptyList(), scheduled(lines))
        repeat(2) { g.step() }
        val ids = scheduled(lines)
        assertTrue(ids.size > 20, "solo ${ids.size}")
        assertTrue(World.AVATAR in ids)
        assertTrue(ids.any { g.world.get(it) == null }, "nessuno da un'altra mappa")
    }

    @Test
    fun `chi girovaga si muove`() {
        val lines = mutableListOf<String>()
        val g = start(GameTick.NEW_GAME_CLOCK, lines) ?: return
        repeat(2) { g.step() }
        val id = (2 until 256).first { g.world.isFast(it) && g.stats[it]?.dead != true && g.world.get(it) != null }
        val before = g.world.get(id)!!
        g.vm.requests += Request.Loiter(id)
        var moved = false
        repeat(600) {
            if (g.vm.requests.none { it is Request.Loiter && it.id == id } && id !in g.loiters) g.vm.requests += Request.Loiter(id)
            g.step()
            val now = g.world.get(id)!!
            if (now.x != before.x || now.y != before.y) moved = true
        }
        assertTrue(moved, "$id fermo")
    }
}
