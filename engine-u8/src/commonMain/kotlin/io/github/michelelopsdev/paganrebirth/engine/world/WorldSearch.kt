// Porting di crates/u8engine/src/world/search.rs.
package io.github.michelelopsdev.paganrebirth.engine.world

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem

/*
 * Le ricerche `loop` degli script sulla mappa, come CurrentMap di ScummVM: una zona intorno a un punto, o quello che sta
 * sopra (o sotto) una cosa. I risultati vengono blocco per blocco (512 unità: righe, poi colonne) e dentro un blocco
 * nell'ordine della sua lista: le cose caricate nell'ordine di caricamento, quelle messe sulla mappa dopo in testa
 * (quelle usa e getta e solo-area-veloce in fondo). Gli script che prendono la prima trovata dipendono da quest'ordine.
 */

private const val CHUNK = 512

/** Il blocco di una cosa: (riga, colonna). */
internal fun chunk(it: MapItem): Pair<Int, Int> = it.y.floorDiv(CHUNK) to it.x.floorDiv(CHUNK)

/** La voce [index] torna nella lista del suo blocco: in testa, o in fondo se usa e getta o solo-area-veloce. */
internal fun World.requeue(index: Int, item: MapItem) {
    entries[index].seq = if (item.flags and (ItemFlag.DISPOSABLE or ItemFlag.FAST_ONLY) != 0) ++seqBack else --seqFront
}

/** Le cose della mappa (non nel vuoto, non dentro qualcosa), nell'ordine delle liste dei blocchi. */
private fun World.ordered(found: Sequence<Int>): List<Int> = found
    .filter { entries[it].present() && entries[it].parent == null }
    .toSortedSet()
    .sortedWith(compareBy({ chunk(entries[it].item).first }, { chunk(entries[it].item).second }, { entries[it].seq }))
    .map { ids[it] }

/**
 * areaSearch di ScummVM: le cose il cui angolo sta entro [range] da (x, y), allargando indietro di [back] (x, y);
 * con [recurse] anche tutto quello che c'è dentro ognuna, subito dopo di lei.
 */
fun World.searchArea(x: Int, y: Int, range: Int, back: Pair<Int, Int> = 0 to 0, recurse: Boolean = false): List<Int> {
    val x0 = x - back.first - range
    val y0 = y - back.second - range
    val x1 = x + range
    val y1 = y + range
    val found = ordered(near(x0, y0, x1, y1).filter { i ->
        val e = entries[i]
        e.item.x in x0..x1 && e.item.y in y0..y1 && (e.fast || !e.glob)
    })
    if (!recurse) return found
    return buildList {
        fun allInside(id: Int) {
            for (c in contents(id)) {
                add(c)
                allInside(c)
            }
        }
        for (id in found) {
            add(id)
            allInside(id)
        }
    }
}

/**
 * surfaceSearch di ScummVM: le cose sopra l'impronta di [id] con la base alla sua cima ([above]), o con la cima alla
 * sua base ([below]). Per [id] vale dove sta il suo contenitore più esterno. Con [recurse] anche quello che sta sopra
 * (o sotto) quelle, se non sono alla sua stessa altezza (ognuna subito prima di quella su cui sta).
 */
fun World.searchSurface(id: Int, above: Boolean, below: Boolean, recurse: Boolean = false): List<Int> {
    val out = mutableListOf<Int>()
    fun into(id: Int, above: Boolean, below: Boolean) {
        val i = index(id) ?: return
        val me = absBox(id) ?: return
        val near = near(me.x0, me.y0, me.x1, me.y1).filter { k ->
            val o = entries[k].bounds()
            k != i && o.overlapsXy(me) && ((above && o.z0 == me.z1) || (below && o.z1 == me.z0))
        }
        for (o in ordered(near)) {
            val ob = absBox(o) ?: continue
            if (recurse && above && ob.z0 == me.z1 && ob.z1 != me.z1) into(o, true, false)
            if (recurse && below && ob.z1 == me.z0 && ob.z0 != me.z0) into(o, false, true)
            out += o
        }
    }
    into(id, above, below)
    return out
}

/** La scatola di [id] dove sta il suo contenitore più esterno (getLocationAbsolute di ScummVM con la sua impronta). */
fun World.absBox(id: Int): Bounds? {
    val i = index(id) ?: return null
    val r = index(root(id)) ?: return null
    val b = entries[i].bounds()
    val at = entries[r].item
    return Bounds(at.x - (b.x1 - b.x0), at.y - (b.y1 - b.y0), at.z, at.x, at.y, at.z + (b.z1 - b.z0))
}

/** Item::getRange di ScummVM (U8): lo spazio tra due scatole, con la strana scelta dell'originale su quale riportare. */
fun World.rangeBetween(a: Int, b: Int): Int? {
    val p = absBox(a) ?: return null
    val q = absBox(b) ?: return null
    var r = 0
    if (p.x0 - q.x1 > r) r = p.y0 - q.y1
    if (q.x0 - p.x1 > r) r = p.x0 - q.x1
    if (p.y0 - q.y1 > r) r = q.x0 - p.x1
    if (q.y0 - p.y1 > r) r = q.y0 - p.y1
    return r
}

/**
 * Item::canReach di ITEM.C: [other] (o chi lo tiene) tocca [id], oppure è entro [range] dalla sua scatola e in linea
 * libera: da angolo ad angolo a un'altezza comune, altrimenti dalla parte alta del centro di [id] al centro di [other].
 */
fun World.canReach(id: Int, other: Int, range: Int): Boolean {
    val target = root(other)
    val a = absBox(id) ?: return false
    val b = absBox(target) ?: return false
    // Lo tocca, di faccia, di spigolo o d'angolo (Item::touches): una targa sulla faccia di un pilastro.
    fun meets(a0: Int, a1: Int, b0: Int, b1: Int) = (a0 <= b1 && b0 <= a1) to (a0 == b1 || b0 == a1)
    val axes = listOf(meets(a.x0, a.x1, b.x0, b.x1), meets(a.y0, a.y1, b.y0, b.y1), meets(a.z0, a.z1, b.z0, b.z1))
    if (axes.all { it.first } && axes.any { it.second }) return true
    if (a.x0 - b.x1 > range || b.x0 - a.x1 > range || a.y0 - b.y1 > range || b.y0 - a.y1 > range) return false
    val me = listOf(id, root(id))
    val dx = a.x1 - a.x0
    val dy = a.y1 - a.y0
    val dz = a.z1 - a.z0
    val ox = b.x1 - b.x0
    val oy = b.y1 - b.y0
    val oz = b.z1 - b.z0
    var fromZ = a.z0
    var toZ = b.z0
    if (fromZ < toZ && fromZ + dz > toZ) fromZ = toZ else if (fromZ < toZ + oz) toZ = fromZ
    if (clearLine(Triple(a.x1, a.y1, fromZ), Triple(b.x1, b.y1, toZ), me, target)) return true
    val from = Triple(a.x1 - dx / 2, a.y1 - dy / 2, a.z0 + if (dz > 16) dz - 8 else 0)
    val to = Triple(b.x1 - ox / 2, b.y1 - oy / 2, b.z0 + oz / 2)
    return clearLine(from, to, me, target)
}

/**
 * Niente di solido sulla strada di un punto da [from] a [to] (isClear di MOTRAK.C senza shape), lasciando fuori [me] e
 * [other]. Un punto si ferma solo dentro qualcosa: strettamente tra i lati, dalla base alla cima esclusa.
 */
private fun World.clearLine(from: Triple<Int, Int, Int>, to: Triple<Int, Int, Int>, me: List<Int>, other: Int): Boolean {
    val dx = to.first - from.first
    val dy = to.second - from.second
    val dz = to.third - from.third
    val steps = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy), kotlin.math.abs(dz), 1)
    for (k in 0..steps) {
        val px = from.first + dx * k / steps
        val py = from.second + dy * k / steps
        val pz = from.third + dz * k / steps
        for (j in near(px, py, px, py)) {
            val e = entries[j]
            val id = ids[j]
            val b = e.bounds()
            val inside = b.x0 < px && px < b.x1 && b.y0 < py && py < b.y1 && b.z0 <= pz && pz < b.z1
            if (inside && e.present() && e.traits.solid && !e.marker() && id != other && id !in me) return false
        }
    }
    return true
}
