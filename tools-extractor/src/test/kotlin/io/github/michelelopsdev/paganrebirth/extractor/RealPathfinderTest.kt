package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.data.ActorAction
import io.github.michelelopsdev.paganrebirth.engine.world.Pathfinder
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import io.github.michelelopsdev.paganrebirth.content.sha256Hex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * La ricerca della strada sul mondo vero (docs/21, blocco 2e-3a): le strade di tutti i personaggi delle mappe 3 e 40
 * verso mete fisse uguali a quelle del fork, e qualche caso da guardare a occhio. Senza u8.game.dir non fa nulla.
 */
class RealPathfinderTest {
    /** Le strade come le scrive il programma di confronto del fork (`route_find`, solo nel container). */
    private fun routes(map: Int, world: World): List<String> {
        val lines = mutableListOf<String>()
        for (id in 1 until 256) {
            val it = world.get(id)?.takeIf { !world.isVoid(id) } ?: continue
            for ((gx, gy, reach) in GOALS) {
                for (actors in listOf(false, true)) {
                    val goal = it.x + gx to it.y + gy
                    val r = Pathfinder.find(world, id, ActorAction.WALK, goal, reach, actors)
                    val s = r?.let { route ->
                        route.steps.joinToString(" ") { "${it.dir}:${it.frames}" } + " -> ${route.end.x},${route.end.y},${route.end.z}"
                    } ?: "none"
                    lines += "$map $id ${goal.first} ${goal.second} $reach $actors $s"
                }
            }
        }
        return lines
    }

    @Test
    fun `le strade sono uguali a quelle del fork`() {
        val game = ExtractedForTests.game ?: return
        val lines = listOf(3, 40).flatMap { routes(it, game.world(it)) }
        assertEquals(432, lines.size, "12 mete, con e senza personaggi, per i 18 personaggi delle due mappe")
        val text = lines.joinToString("") { "$it\n" }
        assertEquals(FORK_ROUTES_SHA256, sha256Hex(text.encodeToByteArray()), "prima riga: ${lines.first()}")
    }

    @Test
    fun `una strada in piano, una meta esatta che non si raggiunge`() {
        val game = ExtractedForTests.game ?: return
        val world = game.world(3)
        val me = world.get(1)!!
        // L'Avatar sulla spiaggia: 256 a sud sono due passi di camminata.
        val south = assertNotNull(Pathfinder.find(world, 1, ActorAction.WALK, me.x to me.y + 256, 32, false))
        assertTrue(south.steps.all { it.dir == 4 }, "dritto a sud: ${south.steps}")
        assertTrue(kotlin.math.abs(south.end.y - (me.y + 256)) <= 32, "arrivato: ${south.end}")
        // Proprio il punto 64 a est, senza margine: nessun passo o pezzo di passo ci arriva esatto, e non si cammina
        // a metà strada (come ScummVM).
        assertNull(Pathfinder.find(world, 1, ActorAction.WALK, me.x + 64 to me.y, 0, false))
    }

    @Test
    fun `gli altri personaggi bloccano solo se lo si chiede`() {
        val game = ExtractedForTests.game ?: return
        val world = game.world(3)
        val me = world.get(1)!!
        // Un altro personaggio messo proprio sulla strada a sud dell'Avatar.
        val other = (2 until 256).first { id -> world.get(id)?.let { !world.isVoid(id) } == true }
        world.putActor(world.get(other)!!.copy(x = me.x, y = me.y + 128, z = me.z))
        val ignoring = assertNotNull(Pathfinder.find(world, 1, ActorAction.WALK, me.x to me.y + 256, 32, false))
        assertTrue(ignoring.steps.all { it.dir == 4 }, "senza contare gli altri passa dritto: ${ignoring.steps}")
        val around = Pathfinder.find(world, 1, ActorAction.WALK, me.x to me.y + 256, 32, true)
        assertTrue(around == null || around.steps.any { it.dir != 4 }, "contando gli altri gira intorno: ${around?.steps}")
    }

    private companion object {
        /** Le mete: (di quanto in x, di quanto in y, quanto vicino). */
        val GOALS = listOf(
            Triple(256, 0, 32), Triple(0, 256, 32), Triple(-512, -512, 32), Triple(1024, 384, 64), Triple(-160, 96, 16),
            Triple(4000, 0, 32), Triple(128, -64, 16), Triple(-300, 0, 32), Triple(0, -700, 32), Triple(600, 600, 48),
            Triple(-96, -96, 8), Triple(64, 0, 0),
        )

        /** L'impronta delle 432 righe del fork (open-ultima8-italian 0.8.11, `path::find`). */
        const val FORK_ROUTES_SHA256 = "1f4a1850ae2298123768e7fb648f423d6c39dee60e9003c52f3bc628bf7d5a67"
    }
}
