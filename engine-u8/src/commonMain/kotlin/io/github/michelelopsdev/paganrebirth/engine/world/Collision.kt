// Porting della parte "domande" di crates/u8engine/src/world/collision.rs: ci sta, cosa c'è sotto, c'è posto.
// Gli spostamenti (sweep, shift_to, step_from, anim_trial, ascend) arrivano con il passo 2.4.
package io.github.michelelopsdev.paganrebirth.engine.world

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFlag

/** Le flag di canExistAt (MOTRAK.H): può stare sulla terra, sull'acqua, non gli serve niente sotto, può cadere fino a 9. */
object Exist {
    const val LAND = 0x01
    const val SEA = 0x02
    const val FLOATS = 0x04
    const val DROPS = 0x08
}

/** Gli angoli di un'impronta che poggiano sulla terra ([landSupport]). */
object Corner {
    const val NE = 1
    const val SE = 2
    const val SW = 4
    const val NW = 8

    /** Due angoli opposti: sta in piedi. */
    fun supported(c: Int) = c and (NW or SE) == NW or SE || c and (NE or SW) == NE or SW

    /** Solo i due angoli di un lato (est, ovest, nord o sud). */
    fun oneSide(c: Int) = c != 0 && listOf(NE or SE, SW or NW, NE or NW, SE or SW).any { c and it.inv() == 0 }
}

/**
 * Gli angoli dell'impronta di [id] con la base in (x, y, z) che poggiano su qualcosa di solido e di terra
 * (ItemSupport::figureInfo di GRAVITY.C). L'impronta si dimezza in x e y; ogni cosa sotto segna gli angoli che
 * raggiunge. Contano solo le cime alla base; con [near] anche fino a 9 più in basso, purché una sia alla base.
 * All'altezza 0 è per terra: tutti.
 */
fun World.landSupport(id: Int, x: Int, y: Int, z: Int, near: Boolean): Int {
    if (z <= 0) return Corner.NE or Corner.SE or Corner.SW or Corner.NW
    val i = index(id) ?: return 0
    val me = entries[i].item
    val pad = shapes.typeFlags[me.shape].footpad(me.flags and ItemFlag.FLIPPED != 0)
    val x0 = x - pad.x + 1
    val y0 = y - pad.y + 1
    val mx = (x0 + x) shr 1
    val my = (y0 + y) shr 1
    val mx2 = (x0 + x + 1) shr 1
    val my2 = (y0 + y + 1) shr 1
    var c = 0
    var touching = false
    val low = if (near) z - 9 else z
    for (j in near(x0 - 1, y0 - 1, x, y)) {
        if (j == i) continue
        val p = entries[j]
        val b = p.bounds()
        if (!p.present() || p.marker() || !(p.traits.solid && p.traits.land) || b.z1 !in low..z) continue
        if (b.x1 < x0 || b.y1 < y0 || b.x0 >= x || b.y0 >= y) continue
        touching = touching || b.z1 == z
        val w = b.x0 < mx
        val e = b.x1 >= mx2
        val n = b.y0 < my
        val s = b.y1 >= my2
        if (w && n) c = c or Corner.NW
        if (w && s) c = c or Corner.SW
        if (e && n) c = c or Corner.NE
        if (e && s) c = c or Corner.SE
    }
    return if (touching) c else 0
}

/** [id] ci starebbe con la base a (x, y, z): niente di solido in mezzo, qualcosa su cui poggiare? */
fun World.fits(id: Int, x: Int, y: Int, z: Int): Boolean {
    val i = index(id) ?: return false
    val (blocked, resting) = room(entries[i].item.shape, x, y, z, i)
    return !blocked && resting
}

/** C'è posto per [id] con la base a (x, y, z) (niente di solido in mezzo, che poggi o no)? */
fun World.roomFor(id: Int, x: Int, y: Int, z: Int): Boolean = index(id)?.let { !room(entries[it].item.shape, x, y, z, it).first } == true

/** C'è posto per una cosa di [shape] con la base a (x, y, z)? Solo le cose solide hanno bisogno di posto (isValidPosition di ScummVM). */
fun World.clearAt(shape: Int, x: Int, y: Int, z: Int): Boolean =
    !shapes.typeFlags[shape].has(ShapeFlag.SOLID) || !room(shape, x, y, z, null).first

/**
 * canExistAt dell'originale (MOTRAK.C, il controllo dell'appoggio in MOTCHECK.ASM): posto per una cosa di [shape] a
 * (x, y, z), lasciando fuori [mover]; e se [flags] non ha [Exist.FLOATS], qualcosa su cui poggiare.
 */
fun World.canExistAt(shape: Int, x: Int, y: Int, z: Int, flags: Int, mover: Int?): Boolean {
    val skip = mover?.let { index(it) }
    val solid = shapes.typeFlags[shape].has(ShapeFlag.SOLID)
    if (solid && room(shape, x, y, z, skip).first) return false
    return flags and Exist.FLOATS != 0 || bearing(shape, x, y, z, flags, skip) != null
}

/**
 * Cosa regge una cosa di [shape] con la base a (x, y, z): quanto sotto la base sta la cima più vicina (0, o fino a 9
 * con [Exist.DROPS]) di qualcosa di solido sotto l'impronta con una superficie adatta (terra, acqua, secondo le flag).
 * Null: niente la regge, oppure c'è una superficie dove non può stare.
 */
private fun World.bearing(shape: Int, x: Int, y: Int, z: Int, flags: Int, skip: Int?): Int? {
    val bad = (if (flags and Exist.LAND != 0) 0 else ShapeFlag.LAND) or (if (flags and Exist.SEA != 0) 0 else ShapeFlag.SEA)
    val me = skip?.let { entries[it].item }
    val flipped = me != null && me.shape == shape && me.flags and ItemFlag.FLIPPED != 0
    val pad = shapes.typeFlags[shape].footpad(flipped)
    val b = Bounds(x - pad.x, y - pad.y, z, x, y, z)
    val gap = if (flags and Exist.DROPS != 0) 9 else 0
    var held: Int? = null
    var refused = false
    for (j in near(b.x0, b.y0, b.x1, b.y1)) {
        if (j == skip) continue
        val p = entries[j]
        if (!p.present() || p.marker() || p.z1 !in z - gap..z || !p.bounds().overlapsXy(b)) continue
        val f = shapes.typeFlags[p.item.shape].flags
        refused = refused || f and bad != 0
        if (f and ShapeFlag.SOLID != 0 && f and (ShapeFlag.LAND or ShapeFlag.SEA) and bad.inv() != 0) {
            held = minOf(held ?: (z - p.z1), z - p.z1)
        }
    }
    return held?.takeIf { !refused }
}

/** C'è posto per una cosa di [shape] con la base a (x, y, z), niente di solido lì (can_create di MOTRAK.C), [skip] escluso? */
fun World.freeAt(shape: Int, x: Int, y: Int, z: Int, skip: Int): Boolean = !room(shape, x, y, z, index(skip)).first

/** (Qualcosa di solido in mezzo, qualcosa su cui poggiare) per [shape] a (x, y, z), lasciando fuori la voce [skip]. */
internal fun World.room(shape: Int, x: Int, y: Int, z: Int, skip: Int?): Pair<Boolean, Boolean> {
    val me = skip?.let { entries[it].item }
    val flipped = me != null && me.shape == shape && me.flags and ItemFlag.FLIPPED != 0
    val pad = shapes.typeFlags[shape].footpad(flipped)
    val to = Bounds(x - pad.x, y - pad.y, z, x, y, z + maxOf(pad.z, 1))
    val near = near(to.x0, to.y0, to.x1, to.y1).filter { it != skip }.map { entries[it] }
        .filter { it.physical() && it.bounds().overlapsXy(to) }.toList()
    val blocked = near.any { it.traits.solid && it.z1 > to.z0 && it.item.z < to.z1 }
    val resting = near.any { it.underfoot() && it.z1 == z }
    return blocked to resting
}

/** [id] sta su qualcosa: una cima esattamente ai suoi piedi sotto di lui (o il suolo, a 0)? */
fun World.onATop(id: Int): Boolean {
    val i = index(id) ?: return false
    val a = entries[i].bounds()
    return a.z0 <= 0 || near(a.x0, a.y0, a.x1, a.y1).filter { it != i }.map { entries[it] }
        .any { it.physical() && it.underfoot() && it.bounds().overlapsXy(a) && it.z1 == a.z0 }
}

/** L'altezza a cui atterra [id]: la superficie più alta sotto di lui non più di un gradino sopra i suoi piedi. */
fun World.floorUnder(id: Int): Int? {
    val i = index(id) ?: return null
    val a = entries[i].bounds()
    return near(a.x0, a.y0, a.x1, a.y1).filter { it != i }.map { entries[it] }
        .filter { it.physical() && it.underfoot() && it.bounds().overlapsXy(a) }
        .map { it.z1 }.filter { it <= a.z0 + World.STEP }.maxOrNull()
}

/** C'è qualcosa su cui scendere sotto [id] spostato di (dx, dy) (qualunque profondità)? Non oltre il bordo della mappa. */
fun World.groundBelow(id: Int, dx: Int, dy: Int): Boolean {
    val i = index(id) ?: return false
    val a = entries[i].bounds().shifted(dx, dy, 0)
    return near(a.x0, a.y0, a.x1, a.y1).filter { it != i }.map { entries[it] }
        .any { it.physical() && it.underfoot() && it.bounds().overlapsXy(a) && it.z1 <= a.z0 + World.STEP }
}

/**
 * Il tetto sopra [id], come lo trova la telecamera dell'originale (find_new_roof di CAMERA.C): la sua scatola fatta
 * salire da dove sta fino a z 250, e il primo pezzo di tetto incontrato (la sua base). Contano solo i tetti.
 */
fun World.ceiling(id: Int): Int? {
    val me = index(id)?.let { entries[it].bounds() } ?: return null
    val height = me.z1 - me.z0
    return near(me.x0, me.y0, me.x1, me.y1).map { entries[it] }
        .filter { it.present() && it.traits.roof && it.bounds().overlapsXy(me) && it.item.z >= me.z1 && it.item.z < 250 + height }
        .map { it.item.z }.minOrNull()
}

/** [a] e [b] (o ciò in cui stanno) sono allo stesso piano, senza un tetto in mezzo? */
fun World.sameFloor(a: Int, b: Int): Boolean {
    val ra = root(a)
    val rb = root(b)
    val p = get(ra) ?: return true
    val q = get(rb) ?: return true
    val (low, high) = if (p.z <= q.z) ra to q.z else rb to p.z
    return ceiling(low)?.let { it <= high } != true
}

/** Le cose che toccano [id]: si sovrappongono, o stanno con la cima ai suoi piedi (non le uova). */
fun World.contacts(id: Int): List<Int> {
    val i = index(id)?.takeIf { entries[it].present() && entries[it].parent == null } ?: return emptyList()
    val b = entries[i].bounds()
    return near(b.x0, b.y0, b.x1, b.y1).filter { k ->
        val e = entries[k]
        val o = e.bounds()
        k != i && e.present() && !e.traits.egg && o.overlapsXy(b) && (o.overlaps(b) || o.z1 == b.z0)
    }.toSortedSet().map { ids[it] }
}
