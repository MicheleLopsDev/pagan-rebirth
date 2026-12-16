package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.sha256Hex
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.usecode.Request
import io.github.michelelopsdev.paganrebirth.engine.world.FastArea
import io.github.michelelopsdev.paganrebirth.engine.world.Point
import io.github.michelelopsdev.paganrebirth.engine.world.Walk
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.isActing
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import io.github.michelelopsdev.paganrebirth.engine.world.tickActing
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Le camminate sul mondo vero (docs/21, blocco 2e-3b): tutti i personaggi delle mappe 3 e 40 camminano uno dopo
 * l'altro verso mete fisse, come le chiedono gli script (il modo dell'originale), lungo la strada del pathfinder e
 * verso un altro personaggio, con le azioni che fanno; tutto uguale al fork. Senza u8.game.dir non fa nulla.
 */
class RealWalkTest {
    /** Le righe come le scrive il programma di confronto del fork (`walk_check`, solo nel container). */
    private fun walks(map: Int, world: World): List<String> {
        val lines = mutableListOf<String>()
        val fast = FastArea()
        val ids = (1 until 256).filter { world.get(it) != null && !world.isVoid(it) }
        for ((n, id) in ids.withIndex()) {
            val other = ids[(n + 1) % ids.size]
            for (mode in 0 until 3) {
                for ((g, goal) in GOALS.withIndex()) {
                    if (mode == 2 && g > 0) break
                    val it = world.get(id) ?: continue
                    fast.update(world, it.x to it.y)
                    val to = Point(it.x + goal.first, it.y + goal.second, it.z)
                    val (w, what) = when (mode) {
                        0 -> Walk.script(world, 0, id, to, null) to "to ${to.x},${to.y},${to.z}"
                        1 -> Walk.route(0, id, to, 0) to "route ${to.x},${to.y},${to.z}"
                        else -> {
                            val t = world.get(other)!!
                            Walk.script(world, 0, id, Point(t.x, t.y, t.z), other) to "item $other"
                        }
                    }
                    var result: Boolean? = null
                    var ticks = 0
                    while (ticks < 600 && result == null) {
                        world.tickActing()
                        result = w.step(world)
                        ticks++
                    }
                    var rest = 0
                    while (world.isActing(id) && rest < 120) {
                        world.tickActing()
                        rest++
                    }
                    val e = world.get(id)!!
                    val r = when (result) {
                        true -> "arrived"
                        false -> "gave-up"
                        null -> "walking"
                    }
                    lines += "$map $id $what $r $ticks $rest ${e.x},${e.y},${e.z} ${e.frame} ${w.dir}"
                }
            }
        }
        return lines
    }

    @Test
    fun `le camminate sono uguali a quelle del fork`() {
        val game = ExtractedForTests.game ?: return
        val lines = listOf(3, 40).flatMap { walks(it, game.world(it)) }
        assertEquals(234, lines.size, "13 camminate per ognuno dei 18 personaggi")
        assertTrue(lines.count { " arrived " in it } > 100, "la maggior parte arriva")
        val text = lines.joinToString("") { "$it\n" }
        assertEquals(FORK_WALKS_SHA256, sha256Hex(text.encodeToByteArray()), "prime righe: ${lines.take(3)}")
    }

    @Test
    fun `una camminata chiesta da uno script fa camminare il personaggio nel tick`() {
        val game = ExtractedForTests.game ?: return
        val g = GameTick(game.world(3), game.stats(), game.usecode!!, newGame = false)
        g.step() // (il primo tick: l'area attiva intorno all'Avatar)
        val id = 2
        val from = g.world.get(id)!!
        // Il processo che aspetta, come quello di pathfindToPoint.
        val pid = g.vm.spawnExternal(id, 0)
        g.vm.requests += Request.Walk(pid, id, Triple(from.x + 256, from.y, from.z), null)
        var ticks = 0
        while (g.vm.alive(pid) && ticks < 600) {
            g.step()
            g.vm.events.clear()
            ticks++
        }
        val to = g.world.get(id)!!
        assertTrue(!g.vm.alive(pid), "lo script è andato avanti dopo $ticks tick")
        assertTrue(g.walks.isEmpty(), "la camminata è finita")
        assertTrue(kotlin.math.abs(to.x - (from.x + 256)) <= 64 && kotlin.math.abs(to.y - from.y) <= 64, "arrivato vicino alla meta: ${to.x}, ${to.y}")
    }

    private companion object {
        /** Le mete delle camminate verso un punto: di quanto in x e in y. */
        val GOALS = listOf(256 to 0, 0 to 300, -400 to -200, 500 to 500, -128 to 64, 0 to -900)

        /** L'impronta delle 234 righe del fork (open-ultima8-italian 0.8.11, `npc::Walk`). */
        const val FORK_WALKS_SHA256 = "c31eee9827594f2da73b5235daad2a196cc6ff77ba0585742e1c0fcecf0f7e62"
    }
}
