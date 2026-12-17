package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.world.MapFixes
import io.github.michelelopsdev.paganrebirth.engine.world.World
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Le correzioni delle mappe (docs/34, blocco 22-1) sui dati veri: nelle grotte del vulcano i pezzi mancanti ci sono e
 * quello spostato è al suo posto; nelle catacombe il pavimento laterale dei modelli è a 8; la fila dopo l'uovo si
 * stende. Senza u8.game.dir i test non fanno nulla.
 */
class RealMapFixesTest {
    private fun World.has(shape: Int, x: Int, y: Int, z: Int) =
        area(x, y, 4).any { id -> get(id)?.let { it.shape == shape && it.x == x && it.y == y && it.z == z } == true }

    @Test
    fun `nelle grotte del vulcano il buco nel pavimento si chiude`() {
        val game = ExtractedForTests.game ?: return
        game.mapFixes = false
        val before = game.world(62)
        assertTrue(!before.has(301, 15743, 6015, 48) && before.has(301, 15967, 6015, 48), "nei dati il buco c'è")
        game.mapFixes = true
        try {
            val w = game.world(62)
            for ((x, y) in listOf(15743 to 6015, 15871 to 6015, 15871 to 6143, 15999 to 6143, 16127 to 6143, 15999 to 6015)) {
                assertTrue(w.has(301, x, y, 48), "pavimento in $x, $y")
            }
            assertTrue(!w.has(301, 15967, 6015, 48), "il pezzo spostato non resta dov'era")
            val layers = MapFixes.fix(game.worldLayers(62))
            assertEquals(layers.fixed.size, MapFixes.fix(layers).fixed.size, "due volte non aggiunge niente")
        } finally {
            game.mapFixes = false
        }
    }

    @Test
    fun `nelle catacombe il pavimento dei corridoi sta a terra e la fila dopo l'uovo si stende`() {
        val game = ExtractedForTests.game ?: return
        val patterns = setOf(29696 to 20480, 29696 to 19456, 29696 to 22528, 29696 to 21504)
        fun high(items: List<MapItem>) = items.count { it.shape == 556 && it.z == 48 && (it.x and 0x7E00 to (it.y and 0x7E00)) in patterns }
        val raw = game.worldLayers(50)
        assertEquals(32, high(raw.fixed.map { it.item }), "nei dati 32 pezzi stanno a 48")
        assertEquals(0, high(MapFixes.fix(raw).fixed.map { it.item }))
        // L'uovo stende il primo pezzo: la fila prima arriva una volta sola.
        val w = World.build(MapFixes.fix(raw), game.worldShapes)
        assertEquals(0, MapFixes.wiped(w), "prima dell'uovo niente")
        w.add(MapItem(x = 16992, y = 1504, z = 48, shape = 349, frame = 12), onMap = true)
        assertEquals(4, MapFixes.wiped(w))
        assertTrue(w.has(349, 17023, 1407, 48) && w.has(349, 17407, 1407, 48))
        assertEquals(0, MapFixes.wiped(w), "una volta sola")
    }
}
