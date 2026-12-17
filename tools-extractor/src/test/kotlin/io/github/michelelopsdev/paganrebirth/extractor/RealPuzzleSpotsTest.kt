package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.PuzzleSpots
import io.github.michelelopsdev.paganrebirth.engine.game.flag
import io.github.michelelopsdev.paganrebirth.engine.game.glowingSpots
import io.github.michelelopsdev.paganrebirth.engine.game.moveAvatar
import io.github.michelelopsdev.paganrebirth.engine.game.puzzleSpot
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.addInside
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * I punti dei rompicapi sul gioco vero (docs/40, blocco 28-1): l'incavo della necropoli (mappa 50) è un punto finché il
 * terremoto non c'è stato, brilla solo col Teschio dei Terremoti addosso, spento niente. Senza u8.game.dir non fa nulla.
 */
class RealPuzzleSpotsTest {
    private fun start(): GameTick? {
        val game = ExtractedForTests.game ?: return null
        val g = GameTick(game.world(OPENING_MAP), game.stats(), game.usecode!!, newGame = false, source = game.worldSource)
        val s = PuzzleSpots.SPOTS.single()
        g.moveAvatar(s.map, Triple(s.x + 96, s.y + 96, s.z), null)
        return g
    }

    private fun GameTick.hollow(): Int {
        val s = PuzzleSpots.SPOTS.single()
        return world.area(s.x, s.y, 1).first { world.get(it)?.shape == s.shape }
    }

    @Test
    fun `l incavo e un punto, brilla col teschio, non dopo il terremoto`() {
        val g = start() ?: return
        val hollow = g.hollow()
        assertNull(g.puzzleSpot(hollow), "spento niente")
        g.puzzleSpots = true
        assertEquals("Incavo a forma di teschio", assertNotNull(g.puzzleSpot(hollow)).italian)
        assertTrue(g.glowingSpots().isEmpty(), "senza il teschio non brilla")
        assertEquals(50, g.world.map)
        g.world.addInside(MapItem(shape = PuzzleSpots.SKULL_OF_QUAKES), AVATAR)
        assertEquals(listOf(hollow), g.glowingSpots().map { it.first })
        // Dopo il terremoto niente.
        val quake = g.vm.usecode.globals.first { it.name == "postEarthQuake" }
        g.vm.globals.setBits(quake.offset, quake.size, 1)
        assertEquals(1, g.flag("postEarthQuake"))
        assertNull(g.puzzleSpot(hollow))
        assertTrue(g.glowingSpots().isEmpty())
    }
}
