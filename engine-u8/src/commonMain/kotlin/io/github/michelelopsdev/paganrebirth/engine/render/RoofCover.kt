// Porting di Hidden di crates/u8render/src/painter.rs (Zbuffer di OCCLUDE.C).
package io.github.michelelopsdev.paganrebirth.engine.render

import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFlag
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeInfo

/**
 * Cosa nasconde il tetto: il terreno in celle da 32 unità come lo si vede lungo la vista
 * (un punto (x, y, z) sta nella cella ((x - 4z) shr 5, (y - 4z) shr 5)); ogni cella tiene l'altezza
 * della base della cosa fissa e occludente più alta che la copre per intero. Una cosa le cui celle
 * hanno tutte un'altezza sopra la sua base non si disegna: è sotto un tetto, vista da fuori.
 *
 * [items] sono gli oggetti sulla mappa con le loro proprietà. Con [maxZ] (lo spaccato dentro un edificio)
 * le cose più alte, a parte quelle con DRAW, non contano; senza [roofs] i tetti non contano.
 */
class RoofCover(items: List<Pair<MapItem, ShapeInfo>>, private val maxZ: Int? = null, private val roofs: Boolean = true) {
    private val cells = HashMap<Long, Int>()

    init {
        for ((item, info) in items) {
            if (!info.has(ShapeFlag.OCCL) || !underCut(item, info) || !info.has(ShapeFlag.FIXED)) continue
            val (xd, yd, zd) = ownSize(info)
            val x1 = item.x - 4 * item.z - 4 * zd
            val y1 = item.y - 4 * item.z - 4 * zd
            for (cx in ((x1 - xd) shr 5) + 1..((x1 + 1) shr 5) - 1) {
                for (cy in ((y1 - yd) shr 5) + 1..((y1 + 1) shr 5) - 1) {
                    val key = key(cx, cy)
                    cells[key] = maxOf(cells[key] ?: 0, item.z)
                }
            }
        }
    }

    /** L'oggetto si disegna con questo spaccato? (I tetti tolti, o più in alto dello spaccato senza DRAW.) */
    fun underCut(item: MapItem, info: ShapeInfo): Boolean =
        !(info.has(ShapeFlag.ROOF) && !roofs) && !(maxZ != null && item.z > maxZ && !info.has(ShapeFlag.DRAW))

    /** Ogni cella sotto l'oggetto (almeno una) ha un'altezza sopra la sua base? */
    fun hides(item: MapItem, info: ShapeInfo): Boolean {
        val (xd, yd, zd) = ownSize(info)
        val x = item.x - 4 * item.z
        val y = item.y - 4 * item.z
        val xs = ((x - 4 * zd - xd + 1) shr 5)..(x shr 5)
        val ys = ((y - 4 * zd - yd + 1) shr 5)..(y shr 5)
        if (xs.isEmpty() || ys.isEmpty()) return false
        for (cx in xs) {
            for (cy in ys) {
                val height = cells[key(cx, cy)] ?: return false
                if (height <= item.z) return false
            }
        }
        return true
    }

    /** La misura del tipo (x e y non girati per una cosa specchiata; una z di 0 conta 1 se non è FIXED). */
    private fun ownSize(info: ShapeInfo): Triple<Int, Int, Int> {
        val d = info.dims()
        return Triple(d.x, d.y, if (d.z == 0 && !info.has(ShapeFlag.FIXED)) 1 else d.z)
    }

    private fun key(cx: Int, cy: Int): Long = (cx.toLong() shl 32) or (cy.toLong() and 0xFFFFFFFFL)
}
