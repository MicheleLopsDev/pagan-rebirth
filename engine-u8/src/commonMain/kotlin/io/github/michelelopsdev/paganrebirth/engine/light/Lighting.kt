// Porting di fields, apply, Seen e dim_factor di src/lighting.rs di PaganRebuild (scareglow23, GPL-3.0-or-later,
// attraverso il fork PaganRebuildIItalian); docs/31.
package io.github.michelelopsdev.paganrebirth.engine.light

import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFlag
import io.github.michelelopsdev.paganrebirth.engine.data.TypeFlags
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.PaintMarks
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/**
 * L'illuminazione sull'immagine finita del mondo (docs/31): scurisce alla luce generale e schiarisce intorno alle
 * luci, nel loro colore. Le luci si sommano su una griglia di un punto ogni [CELL] pixel, una per altezza di luce; i
 * pixel in mezzo mescolano i quattro punti intorno. Se una luce cade su un pixel (la sua altezza) si decide per ogni
 * pixel, con [PaintMarks]: le cose che fanno luce tengono i loro colori.
 *
 * [parts] e [inBands] dividono le righe a bande, anche su più core (come [io.github.michelelopsdev.paganrebirth.engine.render.Xbr]).
 */
class Lighting(
    private val typeFlags: TypeFlags,
    private val parts: Int = 1,
    private val inBands: (Int, (Int) -> Unit) -> Unit = { n, job -> for (k in 0 until n) job(k) },
) {
    /**
     * Le ombre delle pareti (blocco 19-3): i muri di [walls], intorno a ogni luce ([sights], per posto nella lista delle
     * luci), dove sta sullo schermo il punto 0, 0, 0 del mondo ([anchorX], [anchorY]: la griglia resta ferma nel mondo
     * mentre la vista scorre) e come un pixel della vista va nel mondo a un'altezza ([toWorld]).
     */
    class Shadows(
        val walls: Walls,
        val sights: List<Sight?>,
        val anchorX: Int,
        val anchorY: Int,
        val toWorld: (Int, Int, Int) -> Pair<Int, Int>,
    )

    /** I punti della griglia che una luce raggiunge (1) o no (0), nel suo pezzo di griglia. */
    private class Lit(val gx0: Int, val gy0: Int, val w: Int, val h: Int, val v: ByteArray) {
        fun at(gx: Int, gy: Int): Float {
            val x = gx - gx0
            val y = gy - gy0
            return if (x < 0 || y < 0 || x >= w || y >= h) 1f else v[y * w + x].toFloat()
        }
    }

    /**
     * Illumina [target] con la luce generale di [look] (e la tabella [unlit] dei pixel non raggiunti) e le [lights];
     * [marks] dice cosa c'è a ogni pixel (null: tutto come terreno senza altezza). Con [rooms] (per id del pixel,
     * [Walls.IN_HOUSE] o no) le cose nelle stanze della casa dove sta l'Avatar prendono la luce [inner] (tabella
     * [innerUnlit]); con [shadows] le pareti fanno ombra.
     */
    fun apply(
        target: FrameBuffer, lights: List<Light>, look: Look, unlit: ByteArray, marks: PaintMarks?,
        rooms: ByteArray? = null, inner: Look? = null, innerUnlit: ByteArray? = null, shadows: Shadows? = null,
    ) {
        val w = target.width
        val h = target.height
        val px = target.argb
        val ids = marks?.ids?.takeIf { it.size == w * h }
        val inside = if (rooms != null && inner != null && innerUnlit != null) rooms else null
        val seens = seens(marks, inside)
        val unlits = arrayOf(unlit, innerUnlit ?: unlit)
        if (lights.isEmpty()) {
            darken(px, unlits, ids, seens)
            return
        }
        val dims = arrayOf(dims(look), inner?.let(::dims) ?: dims(look))
        val lamps = floatArrayOf(look.lamp, inner?.lamp ?: look.lamp)
        // La griglia si muove con il mondo: il pixel x sta a x + dx nella griglia.
        val dx = if (shadows != null) (-shadows.anchorX).mod(CELL) else 0
        val dy = if (shadows != null) (-shadows.anchorY).mod(CELL) else 0
        val moved = lights.map { it.copy(x = it.x + dx, y = it.y + dy) }
        val tw = (w + dx) / CELL + 2
        val th = (h + dy) / CELL + 2
        val lit: List<Lit?> = if (shadows != null && marks != null && ids != null) litPoints(moved, shadows, marks, w, h, dx, dy, tw, th) else emptyList()
        // I quadrati della griglia con un angolo nell'ombra di qualche luce e non tutti gli angoli sulla stessa cosa:
        // lì ogni pixel prende solo i punti sulla cosa che mostra (se no attorno alle porte si vedeva una riga di luce).
        fun on(gx: Int, gy: Int): Int {
            val sx = gx * CELL - dx
            val sy = gy * CELL - dy
            return if (ids == null || sx < 0 || sy < 0 || sx >= w || sy >= h) 0 else ids[sy * w + sx]
        }
        val edge = shadowSquares(lit, tw, th)
        if (edge != null) for (k in edge.indices) if (edge[k]) {
            val gx = k % tw
            val gy = k / tw
            val first = on(gx, gy)
            edge[k] = on(gx + 1, gy) != first || on(gx, gy + 1) != first || on(gx + 1, gy + 1) != first
        }
        val fields = fields(moved, w + dx, h + dy) { n, gx, gy -> lit.getOrNull(n)?.at(gx, gy) ?: 1f }
        val band = (h + parts - 1) / parts
        inBands(parts) { part ->
            val y0 = part * band
            val y1 = minOf(h, y0 + band)
            val rowVals = Array(fields.size) { FloatArray(fields[it].gw * 3) }
            val active = IntArray(fields.size)
            var activeCount = 0
            val l = FloatArray(3)
            val wts = FloatArray(4)
            for (y in y0 until y1) {
                val uy = y + dy
                activeCount = 0
                for (fi in fields.indices) {
                    val f = fields[fi]
                    val fy0 = f.gy0 * CELL
                    val fy1 = (f.gy0 + f.gh - 1) * CELL
                    if (uy < fy0 || uy >= fy1) continue
                    val gy = (uy - fy0) / CELL
                    val fy = ((uy - fy0) % CELL).toFloat() / CELL
                    val above = gy * f.gw * 3
                    val below = (gy + 1) * f.gw * 3
                    val rv = rowVals[fi]
                    for (k in 0 until f.gw * 3) rv[k] = f.values[above + k] + (f.values[below + k] - f.values[above + k]) * fy
                    active[activeCount++] = fi
                }
                for (x in 0 until w) {
                    val i = y * w + x
                    val id = ids?.get(i) ?: 0
                    val seen = seens[id]
                    val c = px[i]
                    // Quello che fa luce tiene i suoi colori (della lava solo quello che brilla).
                    if (seen.ownLight && (!seen.lava || LightFinder.glows(c))) continue
                    val room = if (seen.inHouse) 1 else 0
                    val pixelZ = seen.zAt(x, y)
                    l[0] = 0f; l[1] = 0f; l[2] = 0f
                    val ux = x + dx
                    val cgx = ux / CELL
                    val cgy = uy / CELL
                    // Vicino al bordo di un'ombra: il peso dei quattro punti intorno, solo quelli sulla stessa cosa.
                    var own = false
                    if (edge != null && edge.getOrElse(cgy * tw + cgx) { false }) {
                        val fx = (ux % CELL).toFloat() / CELL
                        val fy = (uy % CELL).toFloat() / CELL
                        wts[0] = (1 - fx) * (1 - fy); wts[1] = fx * (1 - fy); wts[2] = (1 - fx) * fy; wts[3] = fx * fy
                        if (on(cgx, cgy) != id) wts[0] = 0f
                        if (on(cgx + 1, cgy) != id) wts[1] = 0f
                        if (on(cgx, cgy + 1) != id) wts[2] = 0f
                        if (on(cgx + 1, cgy + 1) != id) wts[3] = 0f
                        val sum = wts[0] + wts[1] + wts[2] + wts[3]
                        if (sum > 0f) {
                            for (k in 0 until 4) wts[k] /= sum
                            own = true
                        }
                    }
                    for (a in 0 until activeCount) {
                        val fi = active[a]
                        val f = fields[fi]
                        val fx0 = f.gx0 * CELL
                        val fx1 = (f.gx0 + f.gw - 1) * CELL
                        if (ux < fx0 || ux >= fx1) continue
                        val share = seen.share(f, pixelZ)
                        if (share < 0f) continue
                        val gx = (ux - fx0) / CELL
                        if (own) {
                            val gyl = (uy - f.gy0 * CELL) / CELL
                            val base = (gyl * f.gw + gx) * 3
                            val down = f.gw * 3
                            for (n in 0 until 3) {
                                l[n] += (f.values[base + n] * wts[0] + f.values[base + 3 + n] * wts[1] +
                                    f.values[base + down + n] * wts[2] + f.values[base + down + 3 + n] * wts[3]) * share
                            }
                            continue
                        }
                        val fx = ((ux - fx0) % CELL).toFloat() / CELL
                        val rv = rowVals[fi]
                        for (n in 0 until 3) {
                            val va = rv[gx * 3 + n]
                            val vb = rv[gx * 3 + 3 + n]
                            l[n] += (va + (vb - va) * fx) * share
                        }
                    }
                    val r = (c shr 16) and 0xFF
                    val g = (c shr 8) and 0xFF
                    val b = c and 0xFF
                    val luma = (77 * r + 151 * g + 28 * b) shr 8
                    if (l[0] == 0f && l[1] == 0f && l[2] == 0f) {
                        val un = unlits[room]
                        val t = luma * 768
                        px[i] = (c and ALPHA) or ((un[t + r].toInt() and 0xFF) shl 16) or
                            ((un[t + 256 + g].toInt() and 0xFF) shl 8) or (un[t + 512 + b].toInt() and 0xFF)
                        continue
                    }
                    // Dove tante luci si incontrano (un campo di lava) la luce non cresce senza fine.
                    val lamp = lamps[room]
                    for (n in 0 until 3) l[n] *= lamp
                    val most = maxOf(l[0], maxOf(l[1], l[2]))
                    if (most > ADDED) for (n in 0 until 3) l[n] *= ADDED / most
                    val dim = dims[room]
                    val nr = minOf((r * minOf(dim[luma] + l[0], Sky.MOST) + 255f * TINT * l[0]).toInt(), 255)
                    val ng = minOf((g * minOf(dim[256 + luma] + l[1], Sky.MOST) + 255f * TINT * l[1]).toInt(), 255)
                    val nb = minOf((b * minOf(dim[512 + luma] + l[2], Sky.MOST) + 255f * TINT * l[2]).toInt(), 255)
                    px[i] = (c and ALPHA) or (nr shl 16) or (ng shl 8) or nb
                }
            }
        }
    }

    /** Per ogni luce con muri intorno: i punti della griglia nel suo raggio che raggiunge (senza cache, a ogni immagine). */
    private fun litPoints(
        lights: List<Light>, shadows: Shadows, marks: PaintMarks, w: Int, h: Int, dx: Int, dy: Int, tw: Int, th: Int,
    ): List<Lit?> {
        // Solo i punti nel raggio di una luce con muri: lì conta cosa si vede.
        val wanted = BooleanArray(tw * th)
        val reaches = lights.mapIndexed { n, l ->
            if (shadows.sights.getOrNull(n) == null) return@mapIndexed null
            val half = l.radius / 2
            val gx0 = maxOf(floor((l.x - l.radius) / CELL).toInt(), 0)
            val gx1 = minOf(ceil((l.x + l.radius) / CELL).toInt(), tw - 1)
            val gy0 = maxOf(floor((l.y - half) / CELL).toInt(), 0)
            val gy1 = minOf(ceil((l.y + half) / CELL).toInt(), th - 1)
            if (gx1 < gx0 || gy1 < gy0) return@mapIndexed null
            for (gy in gy0..gy1) for (gx in gx0..gx1) wanted[gy * tw + gx] = true
            intArrayOf(gx0, gy0, gx1, gy1)
        }
        if (reaches.all { it == null }) return emptyList()
        val targets = shadows.walls.targets(marks, w, h, CELL, dx, dy, wanted, shadows.toWorld)
        val out = arrayOfNulls<Lit>(lights.size)
        val jobs = reaches.indices.filter { reaches[it] != null }
        inBands(jobs.size) { j ->
            val n = jobs[j]
            val (gx0, gy0, gx1, gy1) = reaches[n]!!.let { listOf(it[0], it[1], it[2], it[3]) }
            val sight = shadows.sights[n]!!
            val lw = gx1 - gx0 + 1
            val lh = gy1 - gy0 + 1
            val v = ByteArray(lw * lh) { 1 }
            for (gy in gy0..gy1) for (gx in gx0..gx1) {
                val t = targets[gy * tw + gx] ?: continue
                if (!sight.sees(t)) v[(gy - gy0) * lw + gx - gx0] = 0
            }
            out[n] = Lit(gx0, gy0, lw, lh, v)
        }
        return out.toList()
    }

    /** I quadrati della griglia con un angolo nell'ombra di qualche luce (null senza ombre). */
    private fun shadowSquares(lit: List<Lit?>, tw: Int, th: Int): BooleanArray? {
        if (lit.isEmpty()) return null
        val squares = BooleanArray(tw * th)
        for (v in lit) {
            v ?: continue
            for (k in v.v.indices) {
                if (v.v[k].toInt() != 0) continue
                val gx = v.gx0 + k % v.w
                val gy = v.gy0 + k / v.w
                for ((x, y) in listOf(gx to gy, gx - 1 to gy, gx to gy - 1, gx - 1 to gy - 1)) {
                    if (x >= 0 && y >= 0 && x < tw && y < th) squares[y * tw + x] = true
                }
            }
        }
        return squares
    }

    /** Solo la luce generale (nessuna luce vicino): ogni pixel dalla tabella, tranne quello che fa luce da sé. */
    private fun darken(px: IntArray, unlits: Array<ByteArray>, ids: IntArray?, seens: Array<Seen>) {
        for (i in px.indices) {
            val c = px[i]
            val seen = seens[ids?.get(i) ?: 0]
            if (seen.ownLight && (!seen.lava || LightFinder.glows(c))) continue
            val un = unlits[if (seen.inHouse) 1 else 0]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val t = ((77 * r + 151 * g + 28 * b) shr 8) * 768
            px[i] = (c and ALPHA) or ((un[t + r].toInt() and 0xFF) shl 16) or
                ((un[t + 256 + g].toInt() and 0xFF) shl 8) or (un[t + 512 + b].toInt() and 0xFF)
        }
    }

    /** Per ogni id dei pixel (0 niente, poi posto in [PaintMarks.items] + 1) quello che serve della cosa. */
    private fun seens(marks: PaintMarks?, rooms: ByteArray?): Array<Seen> {
        val n = marks?.items?.size ?: 0
        return Array(n + 1) { if (it == 0) Seen.NOTHING else seenOf(it, marks, rooms?.getOrNull(it) == Walls.IN_HOUSE) }
    }

    /** Quello che serve della cosa al pixel: [id] è il posto in [PaintMarks.items] + 1. */
    private fun seenOf(id: Int, marks: PaintMarks?, inHouse: Boolean): Seen {
        val entry = marks?.items?.getOrNull(id - 1) ?: return Seen.NOTHING
        val it = entry.item
        val si = typeFlags[it.shape]
        return Seen(
            ownLight = LightFinder.lightOf(it.shape, it.frame) != null,
            lava = LightFinder.isLava(it.shape),
            foot = it.z,
            top = it.z + si.z * 8,
            roof = si.has(ShapeFlag.ROOF),
            originX = marks.originX[id - 1],
            originY = marks.originY[id - 1],
            inHouse = inHouse,
        )
    }

    /** Quello che si sa della cosa vista a un pixel. [foot] e [top] in [Int.MIN_VALUE]: niente (terreno senza altezza). */
    private class Seen(
        val ownLight: Boolean,
        val lava: Boolean,
        val foot: Int,
        val top: Int,
        val roof: Boolean,
        val originX: Int,
        val originY: Int,
        val inHouse: Boolean = false,
    ) {
        val known get() = foot != Int.MIN_VALUE

        /**
         * Quanto è alto nel mondo il pixel (x, y): una cosa alta sale dal piede, e un pixel più in alto del piede sotto
         * di lui è più alto di tanto. Il piede corre indietro dal suo angolo davanti mezzo pixel in su per pixel di lato.
         */
        fun zAt(x: Int, y: Int): Int =
            if (!known) Int.MIN_VALUE else foot + (originY - abs(x - originX) / 2 - y).coerceIn(0, maxOf(0, top - foot))

        /**
         * Quanta luce del campo [f] cade su un pixel di questa cosa all'altezza [pixelZ]; negativo: niente. Non su
         * quello che sta sopra la luce o molto sotto, e su un tetto solo da una luce alta come lui.
         */
        fun share(f: Field, pixelZ: Int): Float {
            if (!known) return 1f
            val floorByFlatLight = f.soft && top == foot && foot <= f.z
            if (top < f.z - BELOW || (roof && foot >= f.z && !floorByFlatLight)) return -1f
            if (foot < f.floor && top <= f.floor) return -1f
            if (f.soft) {
                val above = pixelZ - (f.top - LightFinder.FLAT_REACH) - SOFT_FULL
                if (above >= SOFT_FADE) return -1f
                return minOf(1f - maxOf(above, 0).toFloat() / SOFT_FADE, 1f)
            }
            return if (foot < f.top) 1f else -1f
        }

        companion object {
            val NOTHING = Seen(false, false, Int.MIN_VALUE, Int.MIN_VALUE, false, 0, 0)
        }
    }

    /** Le luci di un'altezza sommate nella griglia: primo punto ([gx0], [gy0]) e misure in punti; tre valori per punto. */
    class Field(val z: Int, val top: Int, val soft: Boolean, val floor: Int, val gx0: Int, val gy0: Int, val gw: Int, val gh: Int, val values: FloatArray)

    /** Le luci raggruppate per altezza, ognuna sommata nella sua griglia. */
    private fun fields(lights: List<Light>, w: Int, h: Int, shade: (Int, Int, Int) -> Float): List<Field> {
        val groups = LinkedHashMap<List<Any>, MutableList<Pair<Int, Light>>>()
        lights.forEachIndexed { n, l -> groups.getOrPut(listOf(l.z, l.top, l.soft, l.floor)) { ArrayList() } += n to l }
        return groups.values.mapNotNull { ls ->
            var x0 = Float.MAX_VALUE; var y0 = Float.MAX_VALUE; var x1 = -Float.MAX_VALUE; var y1 = -Float.MAX_VALUE
            for ((_, l) in ls) {
                x0 = minOf(x0, l.x - l.radius); x1 = maxOf(x1, l.x + l.radius)
                y0 = minOf(y0, l.y - l.radius / 2); y1 = maxOf(y1, l.y + l.radius / 2)
            }
            val gx0 = maxOf(maxOf(x0, 0f).toInt() / CELL, 0)
            val gy0 = maxOf(maxOf(y0, 0f).toInt() / CELL, 0)
            val gx1 = (minOf(x1, w.toFloat()).toInt() + CELL) / CELL + 1
            val gy1 = (minOf(y1, h.toFloat()).toInt() + CELL) / CELL + 1
            val gw = gx1 - gx0 + 1
            val gh = gy1 - gy0 + 1
            if (gw <= 1 || gh <= 1) return@mapNotNull null
            val values = FloatArray(gw * gh * 3)
            val first = ls[0].second
            val soft = first.soft
            for ((n, l) in ls) {
                val rr = l.radius * l.radius
                val half = l.radius / 2
                val px0 = floor((l.x - l.radius) / CELL).toInt()
                val px1 = ceil((l.x + l.radius) / CELL).toInt()
                val py0 = floor((l.y - half) / CELL).toInt()
                val py1 = ceil((l.y + half) / CELL).toInt()
                for (gy in maxOf(py0, gy0)..minOf(py1, gy0 + gh - 1)) {
                    val dy = 2f * (gy * CELL - l.y)
                    val row = (gy - gy0) * gw
                    for (gx in maxOf(px0, gx0)..minOf(px1, gx0 + gw - 1)) {
                        val dx = gx * CELL - l.x
                        val d2 = (dx * dx + dy * dy) / rr
                        if (d2 >= 1f) continue
                        val f = (if (soft) (1f - d2).let { it * it * it } else (1f - d2) * (1f - 0.4f * d2)) * shade(n, gx, gy)
                        if (f <= 0f) continue
                        val p = (row + gx - gx0) * 3
                        for (c in 0 until 3) values[p + c] += f * l.rgb[c]
                    }
                }
            }
            Field(first.z, first.top, soft, first.floor, gx0, gy0, gw, gh, values)
        }
    }

    /** Quanto la luce generale tiene di ogni colore per ogni luminosità: indice colore * 256 + luma. */
    private fun dims(look: Look): FloatArray = FloatArray(3 * 256) { Sky.dimFactor(look.ambient[it / 256], it % 256) }

    companion object {
        /** Un punto della griglia ogni tanti pixel. */
        const val CELL = 4

        /** Quanto una luce aggiunge anche del suo colore (la pietra vicino alla lava diventa arancio). */
        const val TINT = 0.12f

        /** Al massimo quanta luce sommano le luci (nel colore più forte). */
        const val ADDED = 1f

        /** Una luce cade su quello che arriva almeno fino a tanto sotto di lei. */
        const val BELOW = 104

        /** Una luce piatta sfuma con l'altezza sopra il suo terreno: piena fino a [SOFT_FULL], sparita dopo altri [SOFT_FADE]. */
        const val SOFT_FULL = 16
        const val SOFT_FADE = 120

        private const val ALPHA = 0xFF000000.toInt()
    }
}
