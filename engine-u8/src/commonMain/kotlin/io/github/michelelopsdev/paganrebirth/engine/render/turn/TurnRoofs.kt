// Porting di is_roof_piece, over_room, roofs, roof_model, tree_tops e ceilings di src/turnview.rs di PaganRebuild
// (scareglow23, GPL-3.0-or-later, attraverso il fork PaganRebuildIItalian); docs/32.
package io.github.michelelopsdev.paganrebirth.engine.render.turn

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFlag
import io.github.michelelopsdev.paganrebirth.engine.render.FramePixels
import io.github.michelelopsdev.paganrebirth.engine.render.MapScene
import io.github.michelelopsdev.paganrebirth.engine.render.SceneItem
import kotlin.math.abs

/**
 * Tetti spioventi interi, chiome sugli alberi e soffitti sopra le persone, per la vista girata. [framesOf] dà i
 * fotogrammi di una shape.
 */
internal class TurnRoofs(private val framesOf: (Int) -> List<FramePixels?>) {
    private val rooPiece = HashMap<Long, Boolean>()
    private val hollow = HashMap<List<Int>, Boolean>()
    private val roofModels = HashMap<List<Int>, Model.Cubes?>()

    private fun flipped(it: MapItem) = it.flags and ItemFlag.FLIPPED != 0

    /**
     * Un pezzo di tetto spiovente: segnato come tetto, piatto (senza altezza nei dati, un'immagine piatta): lo
     * spiovente è solo dipinto, con i colmi dagli angoli al mezzo.
     */
    private fun isRoofPiece(e: SceneItem): Boolean {
        if (!e.info.has(ShapeFlag.ROOF)) return false
        val pad = e.info.footpad(flipped(e.item))
        if (pad.z != 0 || pad.x < 32 || pad.y < 32) return false
        return rooPiece.getOrPut((e.item.shape.toLong() shl 16) or e.item.frame.toLong()) {
            // (Piatto anche sullo schermo: un tetto disegnato con altezza resta com'è.)
            val fh = framesOf(e.item.shape).getOrNull(e.item.frame)?.height
            val flat = fh != null && fh <= (pad.x + pad.y) / 8 + 2
            flat && !e.info.has(ShapeFlag.TRANSL) && pad.x >= 64 && pad.y >= 64
        }
    }

    /** Sotto un pezzo piatto c'è una stanza: il pavimento sotto il suo mezzo un piano più giù (non un tappeto, non il terreno). */
    private fun overRoom(scene: MapScene, e: SceneItem): Boolean {
        val it = e.item
        return hollow.getOrPut(listOf(e.index, it.x, it.y, it.z)) {
            val pad = e.info.footpad(flipped(it))
            val mx = it.x - pad.x / 2
            val my = it.y - pad.y / 2
            var floor: Int? = null
            for (o in scene.entries) {
                if (o.gone || o.item.z >= it.z || o.index == e.index || !o.info.has(ShapeFlag.LAND)) continue
                val op = o.info.footpad(flipped(o.item))
                if (mx < o.item.x && mx >= o.item.x - op.x && my < o.item.y && my >= o.item.y - op.y) {
                    floor = maxOf(floor ?: Int.MIN_VALUE, o.item.z + op.z)
                }
            }
            if (hollow.size > 20_000) hollow.clear()
            floor != null && floor <= it.z - ROOM_MIN
        }
    }

    /**
     * Tetti spioventi: i pezzi che stanno accanto alla stessa altezza diventano un tetto solo, che sale con la
     * distanza dal bordo più vicino (colmo nel mezzo, displuvi agli angoli), coi colori delle immagini messe insieme
     * come nell'originale. Per posto nella scena: il tetto intero (per il suo pezzo più davanti) o null (gli altri).
     */
    fun roofs(scene: MapScene, drawn: List<Pair<SceneItem, Model?>>, maxZ: Int?, w: Int, h: Int): Map<Int, Model.Cubes?> {
        val out = HashMap<Int, Model.Cubes?>()
        val seeds = drawn.map { it.first }.filter { isRoofPiece(it) && overRoom(scene, it) }
        if (seeds.isEmpty()) return out
        val onScreen = drawn.mapTo(HashSet()) { it.first.index }
        val reach = 2 * w + 4 * h + 2048
        val mx = seeds[0].item.x
        val my = seeds[0].item.y
        val pieces = scene.entries.filter {
            !it.gone && abs(it.item.x - mx) <= reach && abs(it.item.y - my) <= reach && it.item.flags and ItemFlag.INVISIBLE == 0 &&
                (maxZ == null || it.item.z < maxZ) && isRoofPiece(it) && overRoom(scene, it)
        }
        // I pezzi che si toccano alla stessa altezza stanno insieme.
        val n = pieces.size
        val group = IntArray(n) { it }
        fun root(i0: Int): Int {
            var i = i0
            while (group[i] != i) {
                group[i] = group[group[i]]
                i = group[i]
            }
            return i
        }
        fun bounds(p: SceneItem): IntArray {
            val pad = p.info.footpad(flipped(p.item))
            return intArrayOf(p.item.x - pad.x, p.item.y - pad.y, p.item.x, p.item.y)
        }
        val boxes = pieces.map(::bounds)
        for (a in 0 until n) for (b in a + 1 until n) {
            if (pieces[a].item.z != pieces[b].item.z) continue
            val (ax0, ay0, ax1, ay1) = boxes[a]
            val (bx0, by0, bx1, by1) = boxes[b]
            if (ax0 <= bx1 && bx0 <= ax1 && ay0 <= by1 && by0 <= ay1) group[root(a)] = root(b)
        }
        val groups = LinkedHashMap<Int, MutableList<SceneItem>>()
        for (i in 0 until n) groups.getOrPut(root(i)) { ArrayList() } += pieces[i]
        for (members in groups.values) {
            if (members.none { it.index in onScreen }) continue
            // Il pezzo più davanti porta il tetto. (Tra quelli disegnati: nel riferimento è il più davanti di tutti, e
            // quando era fuori dalla vista il tetto spariva, per esempio girata di un quarto.)
            val anchor = members.filter { it.index in onScreen }.maxWith(compareBy<SceneItem>({ it.item.x + it.item.y }, { it.index }))
            val key = listOf(anchor.index) + members.flatMap { listOf(it.index, it.item.x, it.item.y, it.item.z, it.item.shape, it.item.frame, it.item.flags and ItemFlag.FLIPPED) }
            if (roofModels.size > 400) roofModels.clear()
            val model = roofModels.getOrPut(key) { roofModel(members, anchor.item) } ?: continue
            for (m in members) out[m.index] = if (m.index == anchor.index) model else null
        }
        return out
    }

    /** Un tetto spiovente in cubetti, rispetto ad [anchor]. */
    private fun roofModel(members: List<SceneItem>, anchor: MapItem): Model.Cubes? {
        val xy = TurnModels.XY
        val x0 = members.minOf { it.item.x - it.info.footpad(flipped(it.item)).x }
        val y0 = members.minOf { it.item.y - it.info.footpad(flipped(it.item)).y }
        val x1 = members.maxOf { it.item.x }
        val y1 = members.maxOf { it.item.y }
        val z = anchor.z
        val nx = (x1 - x0) / xy
        val ny = (y1 - y0) / xy
        if (nx <= 0 || ny <= 0 || nx * ny > 200_000) return null
        val inside = BooleanArray(nx * ny)
        for (p in members) {
            val pad = p.info.footpad(flipped(p.item))
            for (ky in maxOf((p.item.y - pad.y - y0) / xy, 0) until minOf((p.item.y - y0) / xy, ny)) {
                for (kx in maxOf((p.item.x - pad.x - x0) / xy, 0) until minOf((p.item.x - x0) / xy, nx)) inside[ky * nx + kx] = true
            }
        }
        fun isIn(kx: Int, ky: Int) = kx >= 0 && ky >= 0 && kx < nx && ky < ny && inside[ky * nx + kx]
        // Quante celle fino al bordo più vicino, dritto.
        val dist = IntArray(nx * ny)
        for (ky in 0 until ny) for (kx in 0 until nx) {
            if (!isIn(kx, ky)) continue
            fun steps(dx: Int, dy: Int): Int {
                var t = 1
                while (isIn(kx + dx * t, ky + dy * t)) t++
                return t
            }
            dist[ky * nx + kx] = minOf(minOf(steps(1, 0), steps(-1, 0)), minOf(steps(0, 1), steps(0, -1)))
        }
        // Le immagini messe insieme: il colore in un punto del mondo come lo mostra l'originale (davanti l'ultimo disegnato).
        val order = members.sortedByDescending { it.item.x + it.item.y }
        fun colourAt(px: Int, py: Int, pz: Int): Int? {
            for (p in order) {
                val it = p.item
                val f = framesOf(it.shape).getOrNull(it.frame) ?: return null
                val rx = px - it.x
                val ry = py - it.y
                val sx = (rx - ry).floorDiv(4)
                val sy = (rx + ry).floorDiv(8) - (pz - it.z)
                val i = TurnModels.framePixel(f, flipped(it), sx, sy)
                if (i >= 0 && f.argb[i] ushr 24 != 0) return f.argb[i]
            }
            return null
        }
        fun height(d: Int) = Xform.away(((d - 0.5f) * xy * ROOF_SLOPE).toDouble())
        fun hgt(kx: Int, ky: Int) = if (isIn(kx, ky)) height(dist[ky * nx + kx]) else 0
        val around = (0..3).flatMap { TurnModels.ring(it) }
        val dx = ArrayList<Int>()
        val dy = ArrayList<Int>()
        val dz = ArrayList<Int>()
        val colours = ArrayList<Int>()
        for (ky in 0 until ny) for (kx in 0 until nx) {
            if (!isIn(kx, ky)) continue
            val hh = maxOf(hgt(kx, ky), 0)
            val cx = x0 + kx * xy + xy / 2
            val cy = y0 + ky * xy + xy / 2
            // (Il dipinto visto da sopra: dove cade il punto sul pezzo piatto.)
            var colour: Int? = null
            for ((ax, ay) in around) {
                colour = colourAt(cx + ax * 4, cy + ay * 4, z)
                if (colour != null) break
            }
            if (colour == null) continue
            // Giù fino al vicino più basso (niente buchi dove è ripido; la gronda ai bordi).
            val low = minOf(minOf(minOf(hgt(kx + 1, ky), hgt(kx - 1, ky)), minOf(hgt(kx, ky + 1), hgt(kx, ky - 1))), hh)
            for (h in maxOf(low, 0)..hh) {
                dx += x0 + kx * xy - anchor.x
                dy += y0 + ky * xy - anchor.y
                dz += h
                colours += colour
            }
        }
        return Model.Cubes(dx.toIntArray(), dy.toIntArray(), dz.toIntArray(), colours.toIntArray())
    }

    /**
     * Per ogni chioma tra le cose disegnate: il tronco su cui sta. Un albero è un tronco con una o due chiome posate
     * accanto, dove le loro immagini cadono sul tronco nella vista originale; i lampioni lo stesso (le lampade sul
     * palo). Il tronco è il pezzo la cui cima arriva alla chioma e il cui mezzo e cima l'immagine copre, il più
     * vicino al mezzo dell'immagine.
     */
    fun treeTops(drawn: List<Pair<SceneItem, Model?>>): Map<Int, SceneItem> {
        val out = HashMap<Int, SceneItem>()
        fun hung(shape: Int) = HUNG.any { it.first == shape }
        val tops = drawn.map { it.first }.filter { hung(it.item.shape) }
        for (e in tops) {
            val it = e.item
            val shapeFrames = framesOf(it.shape)
            val pic = TurnModels.standIn(shapeFrames, it.frame, e.info) ?: continue
            val f = shapeFrames.getOrNull(pic) ?: continue
            // Le colonne dell'immagine nella vista originale, e le righe.
            val ax = (it.x - it.y) / 4
            val left = if (flipped(it)) ax + f.xoff - f.width else ax - f.xoff
            val right = if (flipped(it)) ax + f.xoff else ax - f.xoff + f.width
            val mid = (left + right) / 2
            val upper = (it.x + it.y) / 8 - it.z - f.yoff
            val lower = upper + f.height
            var best: Pair<Int, SceneItem>? = null
            for ((t, _) in drawn) {
                if (!HUNG.contains(it.shape to t.item.shape)) continue
                val pad = t.info.footpad(flipped(t.item))
                val cx = t.item.x - pad.x / 2
                val cy = t.item.y - pad.y / 2
                val tx = (cx - cy) / 4
                val ty = (cx + cy) / 8 - t.item.z - pad.z
                val fits = t.item.z < it.z && t.item.z + pad.z >= it.z - 32 && tx > left + 8 && tx < right - 8 && ty >= upper && ty <= lower + 16
                if (!fits) continue
                val score = abs(tx - mid) + abs(t.item.z + pad.z - it.z)
                if (best == null || score < best.first) best = score to t
            }
            best?.let { out[e.index] = it.second }
        }
        // I pezzi di lato di una chioma (accanto al tronco) stanno sul tronco del pezzo vicino alla stessa altezza.
        val sides = HashMap<Int, SceneItem>()
        for (e in tops) {
            if (e.index in out) continue
            var best: Pair<Int, Int>? = null
            for (t in tops) {
                if (t.item.shape != e.item.shape || t.index !in out || abs(t.item.z - e.item.z) > 16) continue
                val far = maxOf(abs(t.item.x - e.item.x), abs(t.item.y - e.item.y))
                if (far > 256) continue
                if (best == null || far < best.first || (far == best.first && t.index < best.second)) best = far to t.index
            }
            best?.let { sides[e.index] = out.getValue(it.second) }
        }
        out.putAll(sides)
        return out
    }

    /**
     * Le persone sotto un pavimento o un tetto (un soldato nella sala sotto il tetto del palazzo): l'altezza del più
     * basso sopra ognuna. Le loro immagini arrivano più in alto della scatola (un'alabarda); girata spunterebbe dal tetto.
     */
    fun ceilings(drawn: List<Pair<SceneItem, Model?>>): Map<Int, Int> {
        val found = HashMap<Int, Int>()
        for ((e, _) in drawn) {
            if (e.item.npc == 0) continue
            val pad = e.info.footpad(flipped(e.item))
            val mx = e.item.x - pad.x / 2
            val my = e.item.y - pad.y / 2
            var lowest: Int? = null
            for ((o, m) in drawn) {
                val op = o.info.footpad(flipped(o.item))
                if (m is Model.Cubes && !o.info.has(ShapeFlag.TRANSL) && o.item.z >= e.item.z + pad.z &&
                    mx in (o.item.x - op.x) until o.item.x && my in (o.item.y - op.y) until o.item.y
                ) lowest = minOf(lowest ?: Int.MAX_VALUE, o.item.z)
            }
            lowest?.let { found[e.index] = it }
        }
        return found
    }

    companion object {
        /** Quanto deve stare sotto un pezzo di tetto un pavimento perché sotto ci sia una stanza. */
        const val ROOM_MIN = 32

        /** Quanto sono ripidi i tetti (altezza per distanza dalla gronda). */
        const val ROOF_SLOPE = 0.25f

        /** (chioma, su cosa sta): 57 le chiome scure a pezzi, 199 quella chiara intera, sui tronchi 56; 690 lampade sui pali 67. */
        val HUNG = listOf(57 to 56, 199 to 56, 690 to 67)
    }
}
