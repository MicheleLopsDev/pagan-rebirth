// Gli ordini del giocatore col mouse, comandi moderni (docs/48): come controls.rs di PaganRebuild (scareglow23, GPL-3.0-or-later).
package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.data.ActorAction
import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeEvent
import io.github.michelelopsdev.paganrebirth.engine.world.Geom
import io.github.michelelopsdev.paganrebirth.engine.world.Pathfinder
import io.github.michelelopsdev.paganrebirth.engine.world.Point
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import kotlin.math.abs

/**
 * Dove il giocatore ha mandato l'Avatar con un clic: la meta [goal], la cosa da usare arrivato ([use], null: solo
 * camminare), i punti della strada e il prossimo, i tick senza muoversi e se la strada è già stata rifatta.
 */
class Order internal constructor(val goal: Point, val use: Int?, internal var points: List<Point>) {
    internal var next = 0
    internal var still = 0
    internal var last: Point? = null
    internal var replanned = false
}

/** Quanto arriva l'Avatar a usare una cosa, fra le impronte, e in altezza (come l'originale per prendere). */
const val USE_REACH = 128
const val USE_HEIGHT = 64

/** Un punto della strada è raggiunto entro tanto; tick fermo prima di rifare la strada (o rinunciare). */
private const val CLOSE = 16
private const val STUCK_TICKS = 30

/** Usare [id] fa qualcosa: il suo script ha l'evento "usa" (o è un corpo da frugare). */
fun GameTick.usable(id: Int): Boolean {
    if (id != AVATAR && stats[id]?.dead == true) return true
    return vm.hasEvent(id, UsecodeEvent.USE)
}

/** [id] è a portata di mano dell'Avatar: in un contenitore o indossato, o vicino abbastanza (fra le impronte). */
fun GameTick.atHand(id: Int): Boolean {
    val it = world.get(id) ?: return false
    if (it.flags and ItemFlag.CONTAINED != 0) return true
    val a = world.index(AVATAR)?.let { world.entry(it).bounds() } ?: return false
    val b = world.index(id)?.let { world.entry(it).bounds() } ?: return false
    val gap = maxOf(b.x0 - a.x1, a.x0 - b.x1, b.y0 - a.y1, a.y0 - b.y1, 0)
    return gap <= USE_REACH && abs(b.z0 - a.z0) <= USE_HEIGHT
}

/** Il giocatore può dare ordini adesso: c'è l'Avatar, vivo, e nessuna scena lo tiene fermo. */
fun GameTick.mayOrder(): Boolean = avatar != null && !avatarDead && !inStasis()

/** Manda l'Avatar a [goal] a piedi, e arrivato usa [use] (se c'è). False se non c'è strada o ora non si può. */
fun GameTick.orderWalk(goal: Point, use: Int? = null): Boolean {
    order = null
    if (!mayOrder()) return false
    val points = routeTo(goal, use) ?: return false
    order = Order(goal, use, points)
    return true
}

/** Un clic su [id] (comandi moderni): la usa se è a portata (o se non si usa), se no ci va e la usa arrivato. */
fun GameTick.orderUse(id: Int): Boolean {
    order = null
    if (atHand(id) || !usable(id)) {
        trigger(id, UsecodeEvent.USE)
        return true
    }
    val it = world.get(id) ?: return false
    return orderWalk(Point(it.x, it.y, it.z), id)
}

/** Il giocatore guida di nuovo: l'Avatar smette di andare dove era stato mandato. */
fun GameTick.cancelOrder() {
    order = null
}

private fun GameTick.routeTo(goal: Point, use: Int?): List<Point>? {
    // (Verso una cosa basta arrivarle accanto; verso un punto, lì.)
    val reach = if (use != null) USE_REACH / 2 else CLOSE
    return Pathfinder.find(world, AVATAR, ActorAction.WALK, goal.x to goal.y, reach, false)?.points
}

/**
 * Quello che l'ordine dice all'Avatar in questo tick (null: niente, l'ordine è finito): la direzione del prossimo
 * punto della strada, come una freccia tenuta. Arrivato usa la cosa, se ce n'è una.
 */
internal fun GameTick.orderInput(): AvatarInput? {
    val o = order ?: return null
    val me = world.get(AVATAR) ?: return null.also { order = null }
    if (o.use != null && atHand(o.use)) {
        order = null
        trigger(o.use, UsecodeEvent.USE)
        return null
    }
    val here = Point(me.x, me.y, me.z)
    while (o.next < o.points.size && near(here, o.points[o.next])) o.next++
    if (o.next >= o.points.size) {
        order = null
        return null
    }
    // (Fermo troppo a lungo: si rifà la strada una volta, poi si rinuncia.)
    o.still = if (here == o.last) o.still + 1 else 0
    o.last = here
    if (o.still > STUCK_TICKS) {
        val again = if (o.replanned) null else routeTo(o.goal, o.use)
        if (again == null) {
            order = null
            return null
        }
        o.points = again
        o.next = 0
        o.still = 0
        o.replanned = true
    }
    val to = o.points[o.next]
    return AvatarInput(dir = Geom.dirTowards(to.x - me.x, to.y - me.y))
}

private fun near(a: Point, b: Point) = maxOf(abs(a.x - b.x), abs(a.y - b.y)) <= CLOSE
