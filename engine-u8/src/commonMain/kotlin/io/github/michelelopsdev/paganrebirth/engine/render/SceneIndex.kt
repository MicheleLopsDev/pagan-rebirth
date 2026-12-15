// Porting dell'indice per celle di Painter (sync, cells) di crates/u8render/src/painter.rs.
package io.github.michelelopsdev.paganrebirth.engine.render

/**
 * Un indice dello schermo a celle di [CELL] pixel: per ogni cella, gli oggetti il cui sprite la tocca.
 * Così a ogni immagine si guardano solo gli oggetti vicini alla vista, non tutta la mappa.
 */
class SceneIndex(rects: List<ScreenRect?>) {
    private val cells = HashMap<Long, MutableList<Int>>()

    init {
        rects.forEachIndexed { i, rect -> if (rect != null) add(i, rect) }
    }

    /** Mette l'oggetto [i] nelle celle che [rect] tocca. */
    fun add(i: Int, rect: ScreenRect) = forCells(rect) { key -> cells.getOrPut(key) { mutableListOf() } += i }

    /** Toglie l'oggetto [i] dalle celle che [rect] tocca (il rettangolo con cui era stato messo). */
    fun remove(i: Int, rect: ScreenRect) = forCells(rect) { key -> cells[key]?.remove(i) }

    /** Gli oggetti che possono toccare [view], senza doppioni, in ordine di posizione nella lista di partenza. */
    fun within(view: ScreenRect): List<Int> {
        val found = HashSet<Int>()
        forCells(view) { key -> cells[key]?.let(found::addAll) }
        return found.sorted()
    }

    private inline fun forCells(rect: ScreenRect, action: (Long) -> Unit) {
        val x0 = rect.x.floorDiv(CELL)
        val y0 = rect.y.floorDiv(CELL)
        val x1 = rect.right.floorDiv(CELL)
        val y1 = rect.bottom.floorDiv(CELL)
        for (x in x0..x1) for (y in y0..y1) action((x.toLong() shl 32) or (y.toLong() and 0xFFFFFFFFL))
    }

    companion object {
        /** Lato di una cella, in pixel del gioco, come nel fork. */
        const val CELL = 128
    }
}
