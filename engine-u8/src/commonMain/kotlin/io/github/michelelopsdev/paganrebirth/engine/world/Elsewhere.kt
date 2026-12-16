// Porting della parte "altre mappe" di crates/u8engine/src/game.rs (visited) e di WorldHost.others (usecode/host.rs).
package io.github.michelelopsdev.paganrebirth.engine.world

import io.github.michelelopsdev.paganrebirth.engine.data.Contained
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem

/** Da dove vengono le mappe che non sono ancora state costruite, e le persone come sono nel salvataggio. */
interface WorldSource {
    /** Il mondo della mappa [map] come lo dà il salvataggio. */
    fun world(map: Int): World

    /** La persona [id] come è salvata: la sua mappa e il suo record (null se non c'è). */
    fun actor(id: Int): Pair<Int, MapItem>?

    /** La riga della persona [id] nel salvataggio anche se è a (0, 0) (null se la riga è vuota). */
    fun savedRow(id: Int): Pair<Int, MapItem>? = actor(id)

    /** Quello che portano le persone, dalla cache degli oggetti del salvataggio. */
    fun carried(): List<Contained>

    /** L'ultima azione salvata di [id] (NPCDATA), se c'è. */
    fun lastAnim(id: Int): Int?
}

/**
 * Le altre mappe: quelle visitate restano come le si è lasciate (le porte aperte restano aperte), e quelle costruite
 * soltanto (per trovare l'arrivo di un teletrasporto, o perché uno script ha spostato qualcuno che ci sta). Gli script
 * vedono e cambiano anche le persone che stanno lì. In ordine di mappa, così chi cerca trova sempre la stessa.
 */
class Elsewhere(val source: WorldSource) {
    val visited = sortedMapOf<Int, World>()

    /** La mappa [map], costruita adesso se non c'era. */
    fun built(map: Int): World = visited.getOrPut(map) { source.world(map) }

    /** L'altra mappa dove sta la persona [id] (sulla mappa invece che nel suo vuoto, se tutte e due). */
    fun whereIs(id: Int): Int? {
        if (id !in 2 until World.FIRST_ITEM) return null
        return visited.entries.filter { it.value.get(id) != null }.minByOrNull { if (it.value.isVoid(id)) 1 else 0 }?.key
    }
}
