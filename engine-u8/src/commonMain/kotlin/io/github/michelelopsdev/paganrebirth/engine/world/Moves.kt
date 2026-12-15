// Porting di try_move_air, try_move, try_walk, frame_step e step_from di crates/u8engine/src/world/collision.rs:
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
        return if (fwd == 0) from else stepFrom(id, from, dx, dy, actors, WALK_STEP, WALK_STEP)
    }
    val idx = index(id) ?: return null
    val a = entries[idx]
    val start = a.bounds().shifted(from.x - a.item.x, from.y - a.item.y, from.z - a.item.z)
    val z = maxOf(from.z + f.dz, 0)
    val to = start.shifted(dx, dy, z - from.z)
    val blocked = near(to.x0, to.y0, to.x1, to.y1).filter { it != idx }.map { entries[it] }
        .filter { it.present() && it.traits.solid && !it.marker() && (actors || !it.traits.actor) }
        .any { it.bounds().overlaps(to) && !it.bounds().overlaps(start) }
    return if (blocked) null else Point(to.x1, to.y1, z)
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
    fun carries(p: WorldEntry) = p.traits.land || p.z1 <= from.z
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
