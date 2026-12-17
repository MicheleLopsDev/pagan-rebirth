// Porting di Xform, TurnView (angolo e giro) e unturn_dir di src/turnview.rs di PaganRebuild (scareglow23,
// GPL-3.0-or-later, attraverso il fork PaganRebuildIItalian); docs/32.
package io.github.michelelopsdev.paganrebirth.engine.render.turn

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.abs
import kotlin.math.sin

/**
 * Da dove guarda la vista e quanto è girata: [camX], [camY], [camZ] il punto del mondo in mezzo alla vista,
 * [angle] il giro in gradi (0 come l'originale), [width] x [height] la vista.
 */
data class Xform(val camX: Int, val camY: Int, val camZ: Int, val angle: Float, val width: Int, val height: Int) {
    val turned: Boolean get() = angle != 0f

    private val radians = angle * (PI.toFloat() / 180f)
    private val s = sin(radians).toDouble()
    private val c = cos(radians).toDouble()

    /** L'angolo della vista in alto a sinistra nell'immagine non girata (come la mette il disegno di sempre). */
    val cornerX: Int get() = (camX - camY).floorDiv(4) - width / 2
    val cornerY: Int get() = (camX + camY).floorDiv(8) - camZ - height / 2

    /** Dalla posizione nel mondo alla posizione nella vista. */
    fun toScreen(x: Int, y: Int, z: Int): Pair<Int, Int> {
        if (!turned) {
            // (x e y divisi a parte, come li disegna il disegno di sempre: con (x - y) / 4 il punto era un pixel
            // fuori quando la camera stava a x < y.)
            return ((x).floorDiv(4) - (y).floorDiv(4) - cornerX) to ((x).floorDiv(8) + (y).floorDiv(8) - z - cornerY)
        }
        val (sx, sy) = projected(x.toDouble(), y.toDouble(), z.toDouble())
        return floor(sx - originX).toInt() to floor(sy - originY).toInt()
    }

    /** Il punto del mondo (x, y) all'altezza [z] che si vede nella posizione (sx, sy) della vista. */
    fun toWorld(sx: Int, sy: Int, z: Int): Pair<Int, Int> {
        if (!turned) {
            val ax = sx + cornerX
            val ay = sy + cornerY
            return (2 * ax + 4 * (ay + z)) to (4 * (ay + z) - 2 * ax)
        }
        val u = sx + originX
        val v = sy + originY + z
        val rx = 2.0 * u + 4.0 * v
        val ry = 4.0 * v - 2.0 * u
        // (Il giro all'indietro.)
        return away(c * rx + s * ry) to away(-s * rx + c * ry)
    }

    /** Dove cade un punto del mondo, girato, prima di mettere la vista al suo posto (pixel, dall'origine del mondo). */
    fun projected(x: Double, y: Double, z: Double): Pair<Double, Double> {
        val rx = c * x - s * y
        val ry = s * x + c * y
        return ((rx - ry) / 4.0) to ((rx + ry) / 8.0 - z)
    }

    /**
     * Lo spostamento che mette la camera in mezzo alla vista: pixel interi, così mentre la vista scorre ogni
     * cubetto tiene il suo posto nella griglia dei pixel (se no tremolerebbero, ognuno arrotondato a un altro momento).
     */
    val originX: Double
    val originY: Double

    init {
        val (px, py) = projected(camX.toDouble(), camY.toDouble(), camZ.toDouble())
        originX = floor(px) - width / 2
        originY = floor(py) - height / 2
    }

    /** Il quarto di giro più vicino (0-3). */
    val quarter: Int get() = away((angle / 90f).toDouble()).mod(4)

    companion object {
        /** Arrotondato al più vicino, a metà lontano dallo zero (come round del Rust). */
        fun away(d: Double): Int = (if (d < 0) -floor(abs(d) + 0.5) else floor(d + 0.5)).toInt()

        /** Una direzione voluta sullo schermo (0-7, in senso orario) come direzione nel mondo, con la vista girata di [quarter]. */
        fun unturnDir(dir: Int, quarter: Int): Int = (dir - 2 * quarter).mod(8)

        /** Una direzione nel mondo come si vede sullo schermo con la vista girata di [quarter]. */
        fun turnDir(dir: Int, quarter: Int): Int = (dir + 2 * quarter).mod(8)
    }
}

/**
 * Il giro della vista: a che quarto deve andare e il giro in corso, piano all'inizio e alla fine. Il tempo è in
 * millisecondi, dato da fuori (così si prova senza aspettare).
 */
class TurnView {
    /** I quarti di giro a cui va la vista (dopo [settle] 0-3). */
    var target = 0
        private set

    /** Il giro in corso: da che angolo, da quando (millisecondi). */
    private var fromAngle = 0f
    private var startMs = -1L

    /** Per le prove e le schermate: un angolo fermo. */
    var fixed: Float? = null

    /** L'angolo da disegnare adesso, in gradi. */
    fun angle(nowMs: Long): Float {
        fixed?.let { return it }
        val goal = 90f * target
        if (startMs < 0) return goal
        val t = ((nowMs - startMs).toFloat() / TURN_MS).coerceIn(0f, 1f)
        // (Piano all'inizio e alla fine.)
        val e = t * t * (3f - 2f * t)
        return fromAngle + (goal - fromAngle) * e
    }

    /** Il quarto di giro più vicino all'angolo di adesso (0-3). */
    fun quarter(nowMs: Long): Int = Xform.away((angle(nowMs) / 90f).toDouble()).mod(4)

    /** Sta girando? */
    fun turning(nowMs: Long): Boolean = startMs >= 0 && nowMs - startMs < TURN_MS

    /** Chiude un giro finito (l'angolo resta su un quarto). */
    fun settle(nowMs: Long) {
        if (startMs >= 0 && !turning(nowMs)) {
            startMs = -1L
            target = (target).mod(4)
        }
    }

    /** Comincia a girare di un quarto: +1 in senso orario, -1 al contrario. */
    fun turn(by: Int, nowMs: Long) {
        fromAngle = angle(nowMs)
        target += by
        startMs = nowMs
    }

    /** Subito al lato originale. */
    fun reset() {
        target = 0
        startMs = -1L
    }

    companion object {
        /** Quanto dura un quarto di giro (millisecondi). */
        const val TURN_MS = 450L
    }
}
