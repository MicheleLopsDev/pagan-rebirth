// Porting della parte dei pentacoli di src/puzzles.rs di PaganRebuild (scareglow23, GPL-3.0-or-later).
package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.fits
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * I pentacoli più comodi (docs/40): stando vicino a un pentacolo l'Avatar ne raggiunge tutto ([pentacleReaches],
 * opzione `pentacolo_portata`); sul pentacolo piccolo degli stregoni candele, reagenti e fuoco vanno al loro posto
 * ([pentacleSpot], opzione `pentacolo_posto`).
 */
object Pentacle {
    /** Il pentacolo (shape) e il fotogramma di quello piccolo degli stregoni. */
    const val SHAPE = 124
    const val SMALL = 4
    const val CANDLE = 454
    const val REAGENT = 398
    const val FOCUS = 397

    /** Le cinque punte, dalla posizione del pentacolo: dove vanno le candele. */
    val POINTS = listOf(-70 to -70, -41 to -201, -167 to -266, -266 to -167, -201 to -41)

    /** Il centro (il pentacolo è largo 288): dove va il fuoco. */
    val MIDDLE = -144 to -144

    /** Un reagente conta per una candela fino a questa distanza. */
    const val REAGENT_REACH = 48

    /** Così vicino a un pentacolo l'Avatar lo raggiunge tutto. */
    const val NEAR = 128

    /** Una candela conta per una punta fino a questa distanza. */
    const val CANDLE_SLACK = 24
}

private fun chess(a: Pair<Int, Int>, b: Pair<Int, Int>) = maxOf(abs(a.first - b.first), abs(a.second - b.second))

/** Quanto distano in pianta le scatole di [a] e [b] (0 se si toccano). */
private fun World.gapXy(a: Int, b: Int): Int {
    val p = index(a)?.let { entry(it).bounds() } ?: return Int.MAX_VALUE
    val q = index(b)?.let { entry(it).bounds() } ?: return Int.MAX_VALUE
    return maxOf(q.x0 - p.x1, p.x0 - q.x1, q.y0 - p.y1, p.y0 - q.y1, 0)
}

/**
 * Con l'opzione, una cosa in (x, y, z) sta su un pentacolo (anche quello grande di quattro pezzi) vicino al quale sta
 * l'Avatar? Allora la raggiunge da lì.
 */
fun GameTick.pentacleReaches(x: Int, y: Int, z: Int): Boolean {
    if (!pentacleReach) return false
    val av = world.get(World.AVATAR) ?: return false
    val d = world.shapes.typeFlags[Pentacle.SHAPE].dims()
    val pents = world.area(x, y, 640).mapNotNull { id -> world.get(id)?.takeIf { it.shape == Pentacle.SHAPE }?.let { id to it } }
    // (Anche un po' oltre il bordo: una candela su una punta sporge.)
    fun on(p: io.github.michelelopsdev.paganrebirth.engine.data.MapItem) =
        x > p.x - d.x - 32 && x <= p.x + 32 && y > p.y - d.y - 32 && y <= p.y + 32 && abs(z - p.z) <= 24
    return pents.filter { on(it.second) }.any { (pid, p) ->
        abs(av.z - p.z) <= 24 && pents.any { (qid, q) -> q.z == p.z && world.gapXy(pid, qid) == 0 && world.gapXy(World.AVATAR, qid) <= Pentacle.NEAR }
    }
}

/**
 * Con l'opzione, dove va davvero [id] posato in (x, y, z) su un pentacolo piccolo: una candela vicino a una punta sulla
 * punta (o nel posto libero più vicino che conta ancora, senza allontanarsi dai reagenti lì), un reagente sulla
 * candela di una punta davanti a lei verso il centro, il fuoco nel centro. Null: resta dove è stato posato.
 */
fun GameTick.pentacleSpot(id: Int, x: Int, y: Int, z: Int): Triple<Int, Int, Int>? {
    if (!pentacleSnap) return null
    val it = world.get(id) ?: return null
    if (it.shape != Pentacle.CANDLE && it.shape != Pentacle.REAGENT && it.shape != Pentacle.FOCUS) return null
    // (Il punto di un reagente posato sulla candela è in cima alla candela: un po' più in alto.)
    val pent = world.area(x, y, 400).mapNotNull { world.get(it) }.firstOrNull { p ->
        p.shape == Pentacle.SHAPE && p.frame == Pentacle.SMALL && x - p.x in -330..40 && y - p.y in -330..40 && abs(z - p.z) <= 32
    } ?: return null
    fun point(k: Int) = (pent.x + Pentacle.POINTS[k].first) to (pent.y + Pentacle.POINTS[k].second)
    val at = point((0 until 5).minBy { chess(point(it), x to y) })
    fun others(shape: Int) = world.area(pent.x - 144, pent.y - 144, 320).filter { o -> o != id }.mapNotNull { world.get(it) }
        .filter { o -> o.shape == shape && abs(o.z - pent.z) <= 8 }
    fun onPoint(c: io.github.michelelopsdev.paganrebirth.engine.data.MapItem) = (0 until 5).any { k -> chess(point(k), c.x to c.y) <= Pentacle.CANDLE_SLACK }
    val tries: List<Pair<Int, Int>> = when (it.shape) {
        Pentacle.CANDLE -> {
            // (Una punta che ha già la candela la tiene.)
            if (chess(at, x to y) > 48 || others(Pentacle.CANDLE).any { c -> chess(c.x to c.y, at) <= Pentacle.CANDLE_SLACK }) return null
            val reagents = others(Pentacle.REAGENT).map { r -> r.x to r.y }.filter { r -> chess(r, at) <= Pentacle.REAGENT_REACH }
            (-3..3).flatMap { i -> (-3..3).map { j -> 8 * i to 8 * j } }
                .sortedWith(compareBy({ (dx, dy) -> maxOf(abs(dx), abs(dy)) }, { (dx, dy) -> abs(dx) + abs(dy) }))
                .map { (dx, dy) -> (at.first + dx) to (at.second + dy) }
                .filter { c -> reagents.all { r -> chess(r, c) <= Pentacle.REAGENT_REACH } }
        }
        Pentacle.REAGENT -> {
            // Solo sulla candela di una punta: proprio davanti, verso il centro, se no un po' di lato.
            val c = others(Pentacle.CANDLE).firstOrNull { c -> onPoint(c) && abs(c.x - x) < 32 && abs(c.y - y) < 32 } ?: return null
            val middle = (pent.x + Pentacle.MIDDLE.first) to (pent.y + Pentacle.MIDDLE.second)
            val toward = atan2((middle.second - c.y).toDouble(), (middle.first - c.x).toDouble())
            listOf(0.0, 22.5, -22.5, 45.0, -45.0, 67.5, -67.5, 90.0, -90.0).map { deg ->
                val a = toward + deg * kotlin.math.PI / 180
                val scale = 32.0 / maxOf(abs(cos(a)), abs(sin(a)))
                (c.x + (cos(a) * scale).roundToInt()) to (c.y + (sin(a) * scale).roundToInt())
            }
        }
        else -> {
            // (Il fuoco solo nel centro, da qualunque punto del pentacolo.)
            val d = world.shapes.typeFlags[it.shape].dims()
            listOf((pent.x + Pentacle.MIDDLE.first + d.x / 2) to (pent.y + Pentacle.MIDDLE.second + d.y / 2))
        }
    }
    return tries.firstOrNull { (px, py) -> world.fits(id, px, py, pent.z) }?.let { (px, py) -> Triple(px, py, pent.z) }
}
