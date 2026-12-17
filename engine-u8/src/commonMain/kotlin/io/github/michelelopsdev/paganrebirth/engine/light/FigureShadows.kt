// Porting di src/shadows.rs di PaganRebuild (scareglow23, GPL-3.0-or-later): le ombre delle figure.
package io.github.michelelopsdev.paganrebirth.engine.light

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.PaintMarks
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteSheet
import io.github.michelelopsdev.paganrebirth.engine.world.World
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * Da dove viene la luce a un'ora del giorno (docs/44). Le immagini dell'originale sono illuminate dall'alto a sinistra
 * dello schermo, cioè da ovest: il sole sta lì vicino, da sud-ovest la mattina a nord-ovest la sera, basso allora
 * (ombre lunghe) e alto a mezzogiorno; di notte una luna debole a ovest; all'alba e al tramonto si passa dall'uno
 * all'altra in un'ora. [across] e [down]: per ogni pixel di altezza, di quanto cade l'ombra sullo schermo; [dark]: quanto
 * è scura (0..1).
 */
class Sun(val across: Float, val down: Float, val dark: Float) {
    companion object {
        /** Quanto è più scura la terra in piena ombra, in pieno giorno. */
        const val DARK = 0.45f

        /** Un'unità di altezza in unità di x e y (le immagini sono viste da 30 gradi). */
        private const val Z_SCALE = 3.266f

        /** [hour]: l'ora del giorno, da 0 a 24. */
        fun at(hour: Float): Sun {
            val moon = Triple(270f, 60f, 0.4f)
            fun day(h: Float): Triple<Float, Float, Float> {
                val t = ((h - 6f) / 12f).coerceIn(0f, 1f)
                return Triple(225f + 90f * t, 45f + 27f * sin(t * PI.toFloat()), 1f)
            }
            val (a, b, k0) = when {
                hour >= 6f && hour < 18f -> Triple(day(hour), day(hour), 0f)
                hour >= 5f && hour < 6f -> Triple(moon, day(6f), hour - 5f)
                hour >= 18f && hour < 19f -> Triple(day(18f), moon, hour - 18f)
                else -> Triple(moon, moon, 0f)
            }
            val k = k0 * k0 * (3 - 2 * k0)
            fun mix(x: Float, y: Float) = x + (y - x) * k
            val bearing = mix(a.first, b.first)
            val height = mix(a.second, b.second)
            val dark = mix(a.third, b.third)
            // L'ombra va via dal sole (0 = nord, -y; 90 = est, +x).
            val out = Z_SCALE / tan(height * PI.toFloat() / 180f)
            val r = bearing * PI.toFloat() / 180f
            val wx = -sin(r) * out
            val wy = cos(r) * out
            return Sun((wx - wy) / 4f, 1f + (wx + wy) / 8f, DARK * dark)
        }
    }
}

/**
 * Le ombre delle figure (docs/44, opzione `ombre`): l'Avatar, le persone e le creature fanno un'ombra morbida a terra,
 * come vuole l'ora. Sull'immagine finita: ogni pixel disegnato di una figura si stende a terra, più lontano più è in
 * alto sopra i piedi (la sua riga più bassa), e la terra lì si scurisce. Solo dove la cima di quello che è disegnato
 * (dai segni del disegno) è all'altezza dove cade l'ombra: così l'ombra va dietro a quello che le sta davanti e non
 * scurisce mai il fianco di un muro o la figura stessa. Dove la terra lì è più alta o più bassa (un gradino), l'ombra ci
 * arriva più vicino o più lontano.
 */
object FigureShadows {
    private const val NEAR_Z = 8
    private const val NONE = Int.MIN_VALUE

    /** Chi fa ombra: le figure in piedi (non i morti), visibili. */
    private fun casts(it: MapItem) = it.npc != 0 && it.flags and ItemFlag.INVISIBLE == 0

    /**
     * Stende le ombre delle figure disegnate in [target] (segni [marks] del disegno): [sheet] dà i fotogrammi, [dead] chi
     * è morto, [underRoof] chi sta sotto un tetto (in casa niente sole). Quanti pixel ha scurito.
     */
    fun apply(target: FrameBuffer, marks: PaintMarks, world: World, sheet: (Int) -> SpriteSheet?, sun: Sun, dead: (Int) -> Boolean, underRoof: (MapItem) -> Boolean): Int {
        val w = target.width
        val h = target.height
        if (marks.ids.size != w * h || sun.dark <= 0.01f) return 0
        fun topAt(q: Int): Int {
            val m = marks.ids[q]
            if (m == 0) return NONE
            val e = world.entry(marks.items[m - 1].index)
            return if (e.traits.actor) NONE else e.z1
        }
        val shade = BooleanArray(w * h)
        var any = false
        for ((n, entry) in marks.items.withIndex()) {
            val it = entry.item
            val id = world.id(entry.index)
            if (!casts(it) || dead(id) || underRoof(it)) continue
            val f = sheet(it.shape)?.framePixels(it.frame) ?: continue
            val flipped = it.flags and ItemFlag.FLIPPED != 0
            val lowest = (f.height - 1 downTo 0).firstOrNull { r -> (0 until f.width).any { c -> f.at(c, r) ushr 24 != 0 } } ?: continue
            val sx = marks.originX[n]
            val top = marks.originY[n] - f.yoff
            for (row in 0..lowest) {
                val z = it.z + (lowest - row)
                for (col in 0 until f.width) {
                    if (f.at(col, row) ushr 24 == 0) continue
                    val x = if (flipped) sx + f.xoff - 1 - col else sx - f.xoff + col
                    val y = top + row
                    // Dove cade l'ombra sulla terra dove sta la figura; se lì la terra è più alta o più bassa, su quella.
                    var g = it.z
                    for (k in 0 until 3) {
                        val above = z - g
                        if (above < 0) break
                        val qx = x + (above * sun.across).roundToInt()
                        val qy = y + (above * sun.down).roundToInt()
                        if (qx !in 0 until w || qy !in 0 until h) break
                        val q = qy * w + qx
                        val t = topAt(q)
                        if (t == NONE) break
                        if (abs(t - g) <= NEAR_Z) {
                            shade[q] = true
                            any = true
                            break
                        }
                        g = t
                    }
                }
            }
        }
        if (!any) return 0
        // La terra sotto le ombre si scurisce, piano agli orli (la parte dei 3 x 3 pixel intorno che è in ombra).
        val out = target.argb.copyOf()
        var count = 0
        for (y in 0 until h) for (x in 0 until w) {
            var c = 0
            for (dy in -1..1) for (dx in -1..1) {
                val xx = x + dx
                val yy = y + dy
                if (xx in 0 until w && yy in 0 until h && shade[yy * w + xx]) c++
            }
            if (c == 0 || topAt(y * w + x) == NONE) continue
            val k = 1f - sun.dark * c / 9f
            val p = target.argb[y * w + x]
            fun ch(v: Int) = (v * k).toInt()
            out[y * w + x] = (p and 0xFF000000.toInt()) or (ch(p shr 16 and 0xFF) shl 16) or (ch(p shr 8 and 0xFF) shl 8) or ch(p and 0xFF)
            count++
        }
        out.copyInto(target.argb)
        return count
    }
}
