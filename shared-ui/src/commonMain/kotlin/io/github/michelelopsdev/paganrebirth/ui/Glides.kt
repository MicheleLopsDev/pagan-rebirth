package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.world.World
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Il movimento morbido (docs/47): le figure scivolano dalla posizione di prima a quella nuova nel tempo di un passo
 * invece di saltarci. Le posizioni vere restano del motore; qui c'è solo dove si disegnano. Tempi in millisecondi.
 */
class Glides {
    private class Glide(
        var fromX: Float, var fromY: Float, var fromZ: Float,
        var toX: Int, var toY: Int, var toZ: Int,
        var start: Long, var length: Long, var lastStep: Long,
    ) {
        fun k(now: Long): Float = if (length <= 0) 1f else ((now - start).toFloat() / length).coerceIn(0f, 1f)
        fun x(now: Long) = fromX + (toX - fromX) * k(now)
        fun y(now: Long) = fromY + (toY - fromY) * k(now)
        fun z(now: Long) = fromZ + (toZ - fromZ) * k(now)
    }

    private val all = HashMap<Int, Glide>()

    /** Le figure di [world] dopo i tick: chi ha cambiato posto comincia a scivolare da dove si vede adesso. */
    fun note(world: World, now: Long) {
        val seen = HashSet<Int>()
        for (id in 1 until FIGURES) {
            val i = world.index(id) ?: continue
            val e = world.entry(i)
            if (!e.present() || !e.traits.actor) continue
            seen += id
            val it = e.item
            move(id, it.x, it.y, it.z, now)
        }
        all.keys.retainAll(seen)
    }

    /** La figura [id] è adesso in ([x], [y], [z]). */
    fun move(id: Int, x: Int, y: Int, z: Int, now: Long) {
        val g = all[id]
        if (g == null) {
            all[id] = Glide(x.toFloat(), y.toFloat(), z.toFloat(), x, y, z, now, 0, now)
            return
        }
        if (g.toX == x && g.toY == y && g.toZ == z) return
        val jump = maxOf(abs(x - g.toX), abs(y - g.toY), abs(z - g.toZ))
        if (jump >= FAR) {
            g.fromX = x.toFloat(); g.fromY = y.toFloat(); g.fromZ = z.toFloat()
            g.length = 0
        } else {
            val sx = g.x(now)
            val sy = g.y(now)
            val sz = g.z(now)
            g.fromX = sx; g.fromY = sy; g.fromZ = sz
            g.length = (now - g.lastStep).coerceIn(SHORTEST, LONGEST)
        }
        g.toX = x; g.toY = y; g.toZ = z
        g.start = now
        g.lastStep = now
    }

    /** Dove si vede la figura [id] sullo schermo del gioco (pixel interi), se scivola; null se no. */
    fun shownScreen(id: Int, now: Long): Pair<Int, Int>? {
        val g = all[id]?.takeIf { it.k(now) < 1f } ?: return null
        val x = g.x(now)
        val y = g.y(now)
        return ((x - y) / 4f).roundToInt() to ((x + y) / 8f - g.z(now)).roundToInt()
    }

    /** Di quanti pixel spostare il disegno della figura [id] adesso (null: niente). */
    fun offset(id: Int, now: Long): Pair<Int, Int>? {
        val g = all[id] ?: return null
        val (sx, sy) = shownScreen(id, now) ?: return null
        val rx = (g.toX - g.toY) / 4f
        val ry = (g.toX + g.toY) / 8f - g.toZ
        val dx = sx - rx.roundToInt()
        val dy = sy - ry.roundToInt()
        return if (dx == 0 && dy == 0) null else dx to dy
    }

    /** Non c'è nessuna figura (niente da spostare). */
    val isEmpty: Boolean get() = all.isEmpty()

    /** Qualcuno sta scivolando (la vista va ridisegnata). */
    fun active(now: Long): Boolean = all.values.any { it.k(now) < 1f }

    /** Dimentica tutto (cambio di mappa, caricamento, opzione spenta). */
    fun clear() = all.clear()

    companion object {
        /** Le figure sono le voci con numero sotto questo (persone e creature). */
        const val FIGURES = 256

        /** Oltre questo spostamento (unità del mondo) non si scivola: è un teletrasporto. */
        const val FAR = 200

        /** La durata di uno scivolamento, in millisecondi: fra un tick e un passo lento. */
        const val SHORTEST = 33L
        const val LONGEST = 150L
    }
}
