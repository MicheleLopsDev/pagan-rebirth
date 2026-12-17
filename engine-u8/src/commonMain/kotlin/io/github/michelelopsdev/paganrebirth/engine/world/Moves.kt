// Porting di try_move_air, try_move, try_walk, frame_step, step_from, anim_fits, anim_trial e shift_to di crates/u8engine/src/world/collision.rs:
// gli spostamenti di un fotogramma di un'azione.
package io.github.michelelopsdev.paganrebirth.engine.world

import io.github.michelelopsdev.paganrebirth.engine.data.AnimFrame

/** Un punto del mondo (x, y, z). */
data class Point(val x: Int, val y: Int, val z: Int)

/** Di quanto sale o scende al massimo un passo: scale, non tavoli (WALK_STEP del fork). */
const val WALK_STEP = 8

/**
 * Dove finisce [id] spostato di ([dx], [dy], [dz]) nell'aria, tutto o niente; null se qualcosa di solido è in mezzo
 * (quello in cui è già dentro non conta).
 */
fun World.tryMoveAir(id: Int, dx: Int, dy: Int, dz: Int): Point? {
    val idx = index(id) ?: return null
    val a = entries[idx]
    val now = a.bounds()
    val z = maxOf(a.item.z + dz, 0)
    val to = now.shifted(dx, dy, z - a.item.z)
    val blocked = near(to.x0, to.y0, to.x1, to.y1).filter { it != idx }.map { entries[it] }
        .filter { it.present() && it.traits.solid && !it.marker() }
        .any { it.bounds().overlaps(to) && !it.bounds().overlaps(now) }
    return if (blocked) null else Point(to.x1, to.y1, z)
}

/** Lo scudo di fuoco e il campo di fuoco acceso: fanno male a chi ci entra (docs/39, `flames_to_avoid` di PaganRebuild). */
private fun WorldEntry.flame() = item.shape == FIRE_SHIELD || (item.shape == FIRE_FIELD && item.frame <= 9)
private const val FIRE_SHIELD = 569
private const val FIRE_FIELD = 400

/**
 * Con [World.avoidFlames], il passo di [id] (non l'Avatar) da [from] a [to] lo porta dentro una fiamma in cui non era
 * già? Allora non si fa, come per un ostacolo: le strade girano intorno, chi è dentro può uscire.
 */
fun World.intoFlames(id: Int, from: Point, to: Point): Boolean {
    if (!avoidFlames || id == World.AVATAR) return false
    val idx = index(id) ?: return false
    val a = entries[idx]
    val start = a.bounds().shifted(from.x - a.item.x, from.y - a.item.y, from.z - a.item.z)
    val end = start.shifted(to.x - from.x, to.y - from.y, to.z - from.z)
    return near(end.x0, end.y0, end.x1, end.y1).filter { it != idx }.map { entries[it] }
        .any { it.present() && it.flame() && it.bounds().overlaps(end) && !it.bounds().overlaps(start) }
}

/** Un passo di ([dx], [dy]): sale fino a [WALK_STEP], scende quanto vuole. Null se è bloccato o non c'è dove stare. */
fun World.tryMove(id: Int, dx: Int, dy: Int): Point? {
    val it = get(id) ?: return null
    return stepFrom(id, Point(it.x, it.y, it.z), dx, dy, true, WALK_STEP, Int.MAX_VALUE)
}

/** Un passo camminando: sale o scende al massimo di [WALK_STEP]. */
fun World.tryWalk(id: Int, dx: Int, dy: Int): Point? {
    val it = get(id) ?: return null
    return stepFrom(id, Point(it.x, it.y, it.z), dx, dy, true, WALK_STEP, WALK_STEP)
}

/**
 * Dove porta [id] da [from] il fotogramma [f] di un'azione verso [dir]: a terra cammina (sale e scende), altrimenti
 * si muove nell'aria. Con [actors] falso gli altri personaggi non bloccano. Null se non ci va.
 */
fun World.frameStep(id: Int, from: Point, f: AnimFrame, dir: Int, actors: Boolean): Point? {
    val fwd = 4 * f.ddir
    val dx = Geom.DIRS[dir].first * fwd
    val dy = Geom.DIRS[dir].second * fwd
    if (f.has(AnimFrame.ON_GROUND)) {
        if (fwd == 0) return from
        val p = stepFrom(id, from, dx, dy, actors, WALK_STEP, WALK_STEP) ?: return null
        return p.takeUnless { intoFlames(id, from, p) }
    }
    val idx = index(id) ?: return null
    val a = entries[idx]
    val start = a.bounds().shifted(from.x - a.item.x, from.y - a.item.y, from.z - a.item.z)
    val z = maxOf(from.z + f.dz, 0)
    val to = start.shifted(dx, dy, z - from.z)
    val blocked = near(to.x0, to.y0, to.x1, to.y1).filter { it != idx }.map { entries[it] }
        .filter { it.present() && it.traits.solid && !it.marker() && (actors || !it.traits.actor) }
        .any { it.bounds().overlaps(to) && !it.bounds().overlaps(start) }
    return if (blocked || intoFlames(id, from, Point(to.x1, to.y1, z))) null else Point(to.x1, to.y1, z)
}

/**
 * [tryMove] come se [id] fosse in [from], salendo al massimo di [up] e scendendo al massimo di [down]. Nessuno sale
 * su quello che non è terra: come il passo dell'originale (MOTRAK.C tryMove) scavalca una cosa bassa e scende sul
 * pavimento dentro di lei. Con [actors] falso gli altri personaggi non bloccano.
 */
fun World.stepFrom(id: Int, from: Point, dx: Int, dy: Int, actors: Boolean, up: Int, down: Int): Point? {
    val idx = index(id) ?: return null
    val a = entries[idx]
    val h = a.z1 - a.item.z
    val start = a.bounds().shifted(from.x - a.item.x, from.y - a.item.y, from.z - a.item.z)
    val to = start.shifted(dx, dy, 0)
    val around = near(to.x0, to.y0, to.x1, to.y1).filter { it != idx }.map { entries[it] }
        .filter { it.physical() && (actors || !it.traits.actor) && it.bounds().overlapsXy(to) }.toList()
    val classic = classic && id == World.AVATAR
    fun carries(p: WorldEntry) = p.traits.land || (!classic && p.z1 <= from.z)
    val floor = around.filter { it.underfoot() && carries(it) }.map { it.z1 }.filter { it <= from.z + up }.maxOrNull() ?: return null
    // Quello in cui è già dentro (una porta che gli si è aperta addosso) non lo tiene lì: come ScummVM.
    fun solidIn(p: WorldEntry, z: Int) = p.traits.solid && p.z1 > z && p.item.z < z + maxOf(h, 8) && !p.bounds().overlaps(start)
    val raised = from.z + up
    val roomUp = floor >= raised - 9 && around.none { solidIn(it, raised) }
    fun over(p: WorldEntry) = !carries(p) && p.z1 <= raised && roomUp
    val lowest = if (down == Int.MAX_VALUE) Int.MIN_VALUE else from.z - down
    val blocked = floor < lowest || around.any { solidIn(it, floor) && !over(it) }
    return if (blocked) null else Point(to.x1, to.y1, floor)
}

/**
 * Potrebbe [id] fare [action] verso [dir] da dove sta, con ogni spostamento dei fotogrammi libero (ANIM.DAT: salita e
 * 4 volte il passo avanti) e qualcosa su cui stare alla fine? Dove finisce, se sì (tryAnim di ScummVM; le arrampicate
 * provano così ogni altezza).
 */
fun World.animFits(id: Int, action: Int, dir: Int): Point? {
    val i = index(id) ?: return null
    val at = animTrial(id, action, dir, false) ?: return null
    return at.takeIf { room(entries[i].item.shape, it.x, it.y, it.z, i).second }
}

/**
 * [animFits] senza chiedere qualcosa su cui stare alla fine: dove finisce se nessun fotogramma trova ostacoli. Con
 * [moving], come si muove l'originale (MOTRAK.C): quello in cui parte non conta e conta tutta l'altezza che un
 * fotogramma attraversa; se no ogni fotogramma si prova dove finisce.
 */
fun World.animTrial(id: Int, action: Int, dir: Int, moving: Boolean): Point? {
    val i = index(id) ?: return null
    val it = entries[i].item
    val frames = shapes.anim(it.shape, action)?.frames?.getOrNull(dir) ?: return null
    val b = entries[i].bounds()
    val inside = if (moving) near(b.x0, b.y0, b.x1, b.y1).filter { j -> j != i && entries[j].bounds().overlaps(b) }.toList() else emptyList()
    var at = Point(it.x, it.y, it.z)
    for (f in frames) {
        val fwd = 4 * f.ddir
        val q = Point(at.x + Geom.DIRS[dir].first * fwd, at.y + Geom.DIRS[dir].second * fwd, at.z + f.dz)
        val blocked = if (moving) blocker(it.shape, Triple(q.x, q.y, q.z), at.z, i, inside) != null else room(it.shape, q.x, q.y, q.z, i).first
        if (blocked) return null
        at = q
    }
    return at
}

/**
 * Dove finisce uno spostamento di lato di [id] da [from] a [to] (sullo stesso piano), come lo prova l'originale prima
 * di un passo (initialize di ANIMPRIM.C, tryMove di MOTRAK.C sulla terra, senza salire): uno spostamento dritto, che
 * si ferma su qualunque cosa solida incontri (non quella in cui sta già), sulla terra alla sua altezza o fino a 9 più
 * in basso, dove si posa se c'è posto. Null: non ci va.
 */
fun World.shiftTo(id: Int, from: Point, to: Point): Point? {
    val i = index(id) ?: return null
    val e = entries[i]
    val b = e.bounds().shifted(from.x - e.item.x, from.y - e.item.y, from.z - e.item.z)
    val inside = near(b.x0, b.y0, b.x1, b.y1).filter { j -> j != i && entries[j].bounds().overlaps(b) }.toList()
    val n = maxOf(kotlin.math.abs(to.x - from.x), kotlin.math.abs(to.y - from.y), 1)
    fun at(k: Int) = Triple(from.x + (to.x - from.x) * k / n, from.y + (to.y - from.y) * k / n, from.z)
    if ((1..n).any { k -> blocker(e.item.shape, at(k), from.z, i, inside) != null }) return null
    val gap = bearing(e.item.shape, to.x, to.y, to.z, Exist.LAND or Exist.DROPS, i) ?: return null
    val low = Point(to.x, to.y, to.z - gap)
    return if (gap > 0 && !room(e.item.shape, low.x, low.y, low.z, i).first) low else to
}
