// Porting di una parte di src/mapfix.rs di PaganRebuild (scareglow23, GPL-3.0-or-later): gli errori dei dati dell'originale.
package io.github.michelelopsdev.paganrebirth.engine.world

import io.github.michelelopsdev.paganrebirth.engine.data.ItemWithContents
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.WorldLayers

/**
 * Le correzioni delle mappe (docs/34, opzione `correzioni_mappe`), fatte quando una mappa si carica:
 * - grotte sotto il vulcano (mappa 62): accanto al lago di lava mancano cinque pezzi del pavimento del corridoio (un
 *   buco nel vuoto) e uno sta 32 più in là;
 * - Catacombe Superiori (mappa 50): nei modelli di due corridoi sopra la lava (stesi dal gioco quando arrivano in
 *   vista) il pavimento laterale sta a 48 invece che a 8, e steso resta appeso in aria.
 *
 * E, durante il gioco ([wiped]): nella mappa 50, dopo aver parlato con i morti, l'uovo che rifà la stanza lascia senza
 * pavimento la fila prima del suo primo pezzo.
 */
object MapFixes {
    private const val CAVES = 62
    private const val CAVE_FLOOR = 301

    /** I pezzi che mancano: x, y, z, fotogramma. */
    private val CAVE_MISSING = listOf(
        listOf(15743, 6015, 48, 2), listOf(15871, 6015, 48, 6), listOf(15871, 6143, 48, 2),
        listOf(15999, 6143, 48, 0), listOf(16127, 6143, 48, 1),
    )

    /** Il pezzo spostato: da, a. */
    private val CAVE_MOVED = Triple(15967, 6015, 48) to Triple(15999, 6015, 48)

    const val CATACOMBS = 50
    private const val FLOOR = 556

    /** I blocchi (512 di lato) dei modelli dei due corridoi, prima e dopo il terremoto. */
    private val PATTERNS = setOf(29696 to 20480, 29696 to 19456, 29696 to 22528, 29696 to 21504)
    private const val CHUNK = 0x7E00
    private const val WRONG = 48
    private const val RIGHT = 8

    /** Il pavimento che stende l'uovo, il suo primo pezzo, e la fila prima che lascia scoperta (x di ogni pezzo, y, z). */
    private const val WIPE_FLOOR = 349
    private val WIPE_FIRST = Triple(16992, 1504, 48)
    private val WIPE_GAP_X = listOf(17023, 17151, 17279, 17407)
    private const val WIPE_GAP_Y = 1407
    private const val WIPE_GAP_Z = 48

    /** La mappa [layers] con le sue correzioni (le altre mappe restano come sono). */
    fun fix(layers: WorldLayers): WorldLayers {
        val fixed = when (layers.map) {
            CAVES -> caves(layers.fixed)
            CATACOMBS -> catacombs(layers.fixed)
            else -> return layers
        }
        return WorldLayers(layers.map, fixed, layers.movable, layers.actors, layers.carried, layers.plainFixed, layers.lastAnims)
    }

    private fun caves(items: List<ItemWithContents>): List<ItemWithContents> {
        val out = items.toMutableList()
        fun at(x: Int, y: Int, z: Int) = out.indexOfFirst { it.item.shape == CAVE_FLOOR && it.item.x == x && it.item.y == y && it.item.z == z }
        val (from, to) = CAVE_MOVED
        val i = at(from.first, from.second, from.third)
        if (i >= 0 && at(to.first, to.second, to.third) < 0) {
            out[i] = out[i].copy(item = out[i].item.copy(x = to.first, y = to.second, z = to.third))
        }
        // (I pezzi nuovi come gli altri del pavimento: stessi flag.)
        val like = out.firstOrNull { it.item.shape == CAVE_FLOOR }?.item ?: MapItem(shape = CAVE_FLOOR)
        for ((x, y, z, frame) in CAVE_MISSING) {
            if (at(x, y, z) < 0) out += ItemWithContents(like.copy(x = x, y = y, z = z, frame = frame))
        }
        return out
    }

    private fun catacombs(items: List<ItemWithContents>): List<ItemWithContents> = items.map {
        val t = it.item
        val inPattern = (t.x and CHUNK to (t.y and CHUNK)) in PATTERNS
        if (t.shape == FLOOR && t.z == WRONG && inPattern) it.copy(item = t.copy(z = RIGHT)) else it
    }

    /**
     * Nella mappa 50: se l'uovo ha steso il suo pavimento (c'è il primo pezzo) e la fila prima manca, la si stende
     * (fotogrammi 12-15). Restituisce quanti pezzi ha messo. Guarda solo le poche cose lì.
     */
    fun wiped(world: World): Int {
        if (world.map != CATACOMBS) return 0
        fun there(x: Int, y: Int, z: Int) = world.area(x, y, 4).any { id ->
            world.get(id)?.let { it.shape == WIPE_FLOOR && it.x == x && it.y == y && it.z == z } == true
        }
        if (!there(WIPE_FIRST.first, WIPE_FIRST.second, WIPE_FIRST.third)) return 0
        var added = 0
        val like = world.area(WIPE_FIRST.first, WIPE_FIRST.second, 4).firstNotNullOfOrNull { id -> world.get(id)?.takeIf { it.shape == WIPE_FLOOR } }
            ?: return 0
        WIPE_GAP_X.forEachIndexed { k, x ->
            if (!there(x, WIPE_GAP_Y, WIPE_GAP_Z)) {
                world.add(like.copy(x = x, y = WIPE_GAP_Y, z = WIPE_GAP_Z, frame = 12 + k % 4), onMap = true)
                added++
            }
        }
        return added
    }
}
