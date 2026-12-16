// Porting di Camera di crates/u8engine/src/camera.rs (lo scuotimento dei terremoti arriva con le funzioni della palette).
package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.world.World
import kotlin.math.floor

/** Un punto del mondo (x, y, z). */
typealias WorldAt = Triple<Int, Int, Int>

/**
 * Dove guarda la vista del gioco: segue una cosa (di solito l'Avatar), o resta ferma, o scivola dove la porta una
 * scena (Camera::setCenterOn e Camera::scrollTo degli script). La finestra si centra su [focus].
 */
class GameCamera {
    private var follow: Int? = World.AVATAR

    /** Dove guarda quando non segue niente (altezza degli occhi compresa). */
    private var at: WorldAt = WorldAt(0, 0, 0)
    private var glide: Glide? = null

    private class Glide(val pid: Int, val from: WorldAt, val to: WorldAt, var tick: Int = 0)

    /** Il punto su cui centrarsi; null se segue qualcosa che non è su questa mappa. */
    fun focus(world: World): WorldAt? {
        val id = follow
        if (id == null || glide != null) return at
        val it = world.get(id) ?: return null
        // Una cosa messa nell'origine della mappa (il corpo dell'Avatar annegato) lascia la vista dov'era.
        if (it.x == 0 && it.y == 0 && it.z == 0) return at
        return WorldAt(it.x - BACK, it.y - BACK, it.z + EYE)
    }

    /** Quello che segue, se non sta scivolando né è fermo. */
    fun following(): Int? = follow.takeIf { glide == null }

    /** Segue [id], o (null) resta dove guarda adesso. Restituisce il processo di una scivolata interrotta. */
    fun setCenterOn(world: World, id: Int?): Int? {
        focus(world)?.let { at = it }
        follow = id
        return glide?.pid.also { glide = null }
    }

    /** Scivola fino a [to]; il processo [pid] finisce all'arrivo. Restituisce quello di una scivolata sostituita. */
    fun scrollTo(world: World, pid: Int, to: WorldAt): Int? {
        val from = focus(world) ?: to
        follow = null
        return glide?.pid.also { glide = Glide(pid, from, to) }
    }

    /** Guarda subito [to] e ci resta. Restituisce il processo di una scivolata interrotta. */
    fun moveTo(to: WorldAt): Int? {
        follow = null
        at = to
        return glide?.pid.also { glide = null }
    }

    /** Un tick del gioco. Restituisce il processo di una scivolata appena arrivata. */
    fun tick(world: World): Int? {
        if (glide == null && follow != null) at = focus(world) ?: at // (tenuto per quando sparisce)
        val g = glide ?: return null
        g.tick++
        var t = minOf(g.tick, SCROLL_TICKS).toFloat() / SCROLL_TICKS
        t = t * t * (3f - 2f * t) // parte e arriva piano
        fun lerp(a: Int, b: Int) = a + roundHalfAway((b - a).toFloat() * t)
        at = WorldAt(lerp(g.from.first, g.to.first), lerp(g.from.second, g.to.second), lerp(g.from.third, g.to.third))
        if (g.tick < SCROLL_TICKS) return null
        glide = null
        return g.pid
    }

    /** Di nuovo sull'Avatar (una mappa nuova, una partita caricata). */
    fun reset(): Int? {
        follow = World.AVATAR
        return glide?.pid.also { glide = null }
    }

    companion object {
        /** I tick di una scivolata degli script (poco meno di un secondo). */
        const val SCROLL_TICKS = 25

        /** Quanto sopra la base di una cosa guarda la telecamera. */
        const val EYE = 20

        /** Quanto indietro in x e y guarda (CAMERA.C Camera::position: metà del piede dell'Avatar). */
        const val BACK = 8

        /** Arrotonda come `f32::round` di Rust: le metà lontano da zero. */
        internal fun roundHalfAway(v: Float): Int {
            val d = v.toDouble() // (in Double la somma con 0,5 non arrotonda)
            return if (d >= 0.0) floor(d + 0.5).toInt() else -floor(-d + 0.5).toInt()
        }
    }
}
