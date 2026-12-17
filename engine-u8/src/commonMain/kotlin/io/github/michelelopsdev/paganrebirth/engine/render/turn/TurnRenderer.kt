// Porting di render, visible, add_board, paint_bands, Projection, DrawList, Band e fill_gaps di src/turnview.rs di
// PaganRebuild (scareglow23, GPL-3.0-or-later, attraverso il fork PaganRebuildIItalian); docs/32.
package io.github.michelelopsdev.paganrebirth.engine.render.turn

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFlag
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.FramePixels
import io.github.michelelopsdev.paganrebirth.engine.render.MapScene
import io.github.michelelopsdev.paganrebirth.engine.render.PaintMarks
import io.github.michelelopsdev.paganrebirth.engine.render.SceneItem
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteSheet
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Disegna il mondo con la vista girata (docs/32): muri, pavimenti e mobili in cubetti, il resto in piedi, le persone
 * col fotogramma della direzione girata. [sprites] dà l'atlante di una shape (la cache è di chi chiama); le righe
 * dell'immagine si dividono in [parts] bande disegnate con [inBands] (sul PC su tutti i core).
 */
class TurnRenderer(
    private val sprites: (Int) -> SpriteSheet?,
    private val parts: Int = 1,
    private val inBands: (Int, (Int) -> Unit) -> Unit = { n, job -> for (i in 0 until n) job(i) },
) {
    /** I fotogrammi di ogni shape (presi una volta), se è in otto direzioni, i modelli costruiti. */
    private val frames = HashMap<Int, List<FramePixels?>>()
    private val eight = HashMap<Int, Boolean>()
    private val models = HashMap<Long, Model?>()
    private val inner = HashMap<Pair<Model.Cubes, Int>, Model.Cubes>()

    /** I cubetti dei modelli già messi sullo schermo a questo angolo (uguali per ogni immagine allo stesso angolo). */
    private var placedAngle = Float.NaN
    private val placed = HashMap<Pair<Model.Cubes, Boolean>, Placed>()

    /** Per pixel dell'ultima immagine: profondità, la cosa disegnata (posto nei segni + 1) e quella dietro. */
    private var depth = FloatArray(0)
    private var ids = IntArray(0)
    private var behind = IntArray(0)
    private var mixed = IntArray(0)

    /** Tetti interi, chiome e soffitti. */
    private val roofs = TurnRoofs(::framesOf)

    /** Quanti tetti interi e quante chiome sui tronchi c'erano nell'ultima immagine (per le prove). */
    var lastRoofs = 0
        private set
    var lastCrowns = 0
        private set

    /** Il colore ARGB del nero della palette (il nero tra le ossa); lo dà chi chiama. */
    var black: Int = 0xFF000000.toInt()

    /** Dimentica i fotogrammi e i modelli di [shape] (le sue immagini sono cambiate: l'Avatar vestito, docs/46). */
    fun forget(shape: Int) {
        frames.remove(shape)
        models.keys.removeAll { it shr 20 == shape.toLong() }
        inner.clear()
        placed.clear()
    }

    private fun framesOf(shape: Int): List<FramePixels?> = frames.getOrPut(shape) {
        val sheet = sprites(shape) ?: return@getOrPut emptyList()
        sheet.frames.indices.map { sheet.framePixels(it) }
    }

    private fun model(it: SceneItem): Model? {
        val flipped = it.item.flags and ItemFlag.FLIPPED != 0
        val key = (it.item.shape.toLong() shl 20) or (it.item.frame.toLong() shl 1) or (if (flipped) 1L else 0L)
        return models.getOrPut(key) { TurnModels.build(framesOf(it.item.shape), it.info, it.item.frame, flipped, black) }
    }

    /**
     * Disegna in [target] la [scene] vista come dice [xf]. [maxZ]: lo spaccato (sopra quell'altezza solo quello che
     * si disegna sempre); [person]: il fotogramma (e se specchiato) di una persona vista dal lato girato, null per le
     * cose; [marks]: dove scrivere per ogni pixel la cosa disegnata, per i clic e le luci.
     */
    fun render(target: FrameBuffer, xf: Xform, scene: MapScene, maxZ: Int?, person: (SceneItem, Int) -> Pair<Int, Boolean>?, marks: PaintMarks) {
        val w = target.width
        val h = target.height
        val n = w * h
        target.fill(0xFF000000.toInt())
        if (depth.size != n) {
            depth = FloatArray(n)
            behind = IntArray(n)
            mixed = IntArray(n)
        }
        depth.fill(-Float.MAX_VALUE)
        behind.fill(0)
        mixed.fill(0)
        ids = marks.start(n)
        val proj = Proj(xf)
        val quarter = xf.quarter
        // (Un cubetto copre 2 x 3 pixel visto dritto, 3 x 3 di sbieco.)
        val slant = abs((xf.angle / 90f) % 1f) > 0.01f
        if (placedAngle != xf.angle || placed.size > 3000) {
            placed.clear()
            placedAngle = xf.angle
        }
        val list = DrawList()
        val drawn = visible(proj, scene, maxZ, w, h)
        // I blocchi di pavimento accostati: i lati con cui si toccano non si vedono mai (metà dei cubetti del pavimento).
        val slabs = HashSet<List<Int>>()
        for ((it, m) in drawn) slab(it, m)?.let { (xd, yd, zd) -> slabs += listOf(it.item.x, it.item.y, it.item.z + zd, xd, yd) }
        val ceilings = roofs.ceilings(drawn)
        val wholeRoofs = roofs.roofs(scene, drawn, maxZ, w, h)
        // (Le chiome degli alberi stanno sui loro tronchi.)
        val crowns = roofs.treeTops(drawn)
        lastRoofs = wholeRoofs.values.count { it != null }
        lastCrowns = crowns.size
        for ((it, m0) in drawn) {
            // Un tetto spiovente: si disegna intero col suo primo pezzo.
            val m = if (it.index in wholeRoofs) (wholeRoofs[it.index] ?: continue) else m0
            crowns[it.index]?.let { trunk ->
                addCrown(list, it, trunk, proj, quarter, marks)
                continue
            }
            var model = m
            val s = slab(it, m)
            if (s != null && model is Model.Cubes) {
                val (xd, yd, zd) = s
                val top = it.item.z + zd
                fun has(x: Int, y: Int) = listOf(x, y, top, xd, yd) in slabs
                val sides = (if (has(it.item.x + xd, it.item.y)) 1 else 0) or (if (has(it.item.x - xd, it.item.y)) 2 else 0) or
                    (if (has(it.item.x, it.item.y + yd)) 4 else 0) or (if (has(it.item.x, it.item.y - yd)) 8 else 0)
                if (sides != 0) model = inner.getOrPut(model to sides) { TurnModels.inner(model, sides, xd, yd) }
            }
            if (model is Model.Cubes) addCubes(list, model, it, proj, marks)
            else addBoard(list, it, model as Model.Upright?, proj, quarter, person, marks, ceilings[it.index]?.let { c -> c - it.item.z } ?: Int.MAX_VALUE)
        }
        // I cubetti dei modelli visti per la prima volta a questo angolo, messi sullo schermo e tenuti.
        for ((slot, key) in list.pending) {
            val p = place(key.first, key.second, proj, slanted = slant)
            placed[key] = p
            list.cubes[slot] = p
        }
        paintBands(target, list, slant)
        fillGaps(target) { id -> marks.items.getOrNull(id - 1)?.item?.npc?.let { it != 0 } == true }
    }

    /** Un blocco di pavimento in cubetti: le sue misure. */
    private fun slab(it: SceneItem, m: Model?): Triple<Int, Int, Int>? {
        val pad = it.info.footpad(it.item.flags and ItemFlag.FLIPPED != 0)
        return if (it.info.has(ShapeFlag.LAND) && !it.info.has(ShapeFlag.TRANSL) && pad.z <= 8 && m is Model.Cubes) Triple(pad.x, pad.y, pad.z) else null
    }

    /** Le cose abbastanza vicine alla vista da disegnare, col loro modello (null per le persone). */
    private fun visible(proj: Proj, scene: MapScene, maxZ: Int?, w: Int, h: Int): List<Pair<SceneItem, Model?>> {
        val reach = 2 * w + 4 * h + 2048
        val out = ArrayList<Pair<SceneItem, Model?>>()
        for (it in scene.entries) {
            val item = it.item
            if (!it.shown || abs(item.x - proj.xf.camX) > reach || abs(item.y - proj.xf.camY) > reach) continue
            if (maxZ != null && item.z >= maxZ && !it.info.has(ShapeFlag.DRAW)) continue
            val actor = item.npc != 0
            val model = if (actor) null else (model(it) ?: continue)
            // Fin dove può arrivare la cosa dalla sua posizione sullo schermo.
            val (ax, ay, _) = proj.point(item.x, item.y, item.z)
            val pad = it.info.footpad(item.flags and ItemFlag.FLIPPED != 0)
            val margin = ((pad.x + pad.y) / 4 + pad.z + 64).toFloat() + if (model is Model.Cubes) 0f else 160f
            if (ax < -margin || ax > w + margin || ay < -margin || ay > h + margin) continue
            out += it to model
        }
        return out
    }

    /** Una cosa in cubetti: i cubetti del modello vanno sullo schermo una volta per tutte le cose che lo usano. */
    private fun addCubes(list: DrawList, model: Model.Cubes, it: SceneItem, proj: Proj, marks: PaintMarks) {
        val trans = it.info.has(ShapeFlag.TRANSL)
        val key = model to trans
        val slot = list.slots.getOrPut(key) {
            val known = placed[key]
            if (known == null) list.pending += list.cubes.size to key
            list.cubes += known ?: Placed.EMPTY
            list.cubes.size - 1
        }
        val (ax, ay, ad) = proj.point(it.item.x, it.item.y, it.item.z)
        val id = marks.add(it, ax.toInt(), ay.toInt())
        list.jobs += Job.Cubes(slot, ax, ay, ad, id, trans)
    }

    /**
     * Una cosa in piedi (una persona, un albero, una lampada): le persone girano con la vista, le cose in otto
     * direzioni prendono il fotogramma girato, il resto si specchia un quarto sì e uno no.
     */
    private fun addBoard(list: DrawList, it: SceneItem, model: Model.Upright?, proj: Proj, quarter: Int, person: (SceneItem, Int) -> Pair<Int, Boolean>?, marks: PaintMarks, top: Int) {
        val item = it.item
        val flipped = item.flags and ItemFlag.FLIPPED != 0
        val shapeFrames = framesOf(item.shape)
        val (frame, mirror) = if (item.npc != 0) {
            person(it, quarter) ?: (item.frame to flipped)
        } else {
            val isEight = eight.getOrPut(item.shape) { TurnModels.turnsWithView(shapeFrames) }
            TurnModels.turnedFrame(isEight, item.frame, flipped, quarter)?.let { it to false } ?: (item.frame to (flipped xor (quarter % 2 == 1)))
        }
        val pad = it.info.footpad(flipped)
        val (offX, offY) = if (model != null) model.offsetX to model.offsetY else TurnModels.boardOffset(pad.x, pad.y)
        val middle = model?.middle
        // Dove sta il grosso dell'immagine nel mondo: di fianco al mezzo della scatola quanto lo è sullo schermo
        // (una lampada appesa al muro). Quel punto gira col mondo.
        val side = middle?.let { Xform.away((offX + it).toDouble()) } ?: 0
        val px = item.x - pad.x / 2 + 2 * side
        val py = item.y - pad.y / 2 - 2 * side
        val (fx, fy, _) = proj.point(px, py, item.z)
        // La figura sta vicina quanto il davanti della scatola: il terreno davanti al mezzo non deve coprire i piedi.
        var base = -Float.MAX_VALUE
        for ((a, b) in listOf(0 to 0, pad.x to 0, 0 to pad.y, pad.x to pad.y)) base = maxOf(base, proj.point(item.x - a, item.y - b, item.z).third)
        // Il grosso dell'immagine va su quel punto; specchiata (un quarto sì e uno no) attorno a lui.
        val ox = when {
            middle != null && quarter % 2 == 1 -> Xform.away((fx + middle).toDouble()) + 1
            middle != null -> Xform.away((fx - middle).toDouble())
            else -> Xform.away(fx.toDouble()) + offX
        }
        val oy = Xform.away(fy.toDouble()) + offY
        val foot = Xform.away(fy.toDouble())
        val pic = TurnModels.standIn(shapeFrames, frame, it.info) ?: return
        val f = shapeFrames.getOrNull(pic) ?: return
        val id = marks.add(it, ox, oy)
        list.jobs += Job.Board(f, ox, oy, mirror, base, foot, top, 0f, id, it.info.has(ShapeFlag.TRANSL))
    }

    /**
     * Una chioma: la sua immagine in piedi sopra il mezzo del tronco, accanto a lui quanto lo è nella vista originale
     * (specchiata con lui un quarto sì e uno no), vicina quanto il tronco.
     */
    private fun addCrown(list: DrawList, it: SceneItem, trunk: SceneItem, proj: Proj, quarter: Int, marks: PaintMarks) {
        val item = it.item
        val shapeFrames = framesOf(item.shape)
        val pic = TurnModels.standIn(shapeFrames, item.frame, it.info) ?: return
        val f = shapeFrames.getOrNull(pic) ?: return
        val odd = quarter % 2 == 1
        val t = trunk.item
        val pad = trunk.info.footpad(t.flags and ItemFlag.FLIPPED != 0)
        val cx = t.x - pad.x / 2
        val cy = t.y - pad.y / 2
        // Dove l'immagine della chioma sta accanto al mezzo del tronco sullo schermo originale.
        val dx = ((item.x - item.y) - (cx - cy)).toFloat() / 4f
        val dy = ((item.x + item.y) - (cx + cy)).toFloat() / 8f - (item.z - t.z)
        val (fx, fy, _) = proj.point(cx, cy, t.z)
        val ox = if (odd) Xform.away((fx - dx).toDouble()) + 1 else Xform.away((fx + dx).toDouble())
        val oy = Xform.away((fy + dy).toDouble())
        var base = -Float.MAX_VALUE
        for ((a, b) in listOf(0 to 0, pad.x to 0, 0 to pad.y, pad.x to pad.y)) base = maxOf(base, proj.point(t.x - a, t.y - b, t.z).third)
        val foot = Xform.away(fy.toDouble())
        val mirror = (item.flags and ItemFlag.FLIPPED != 0) xor odd
        val id = marks.add(it, ox, oy)
        list.jobs += Job.Board(f, ox, oy, mirror, base, foot, Int.MAX_VALUE, 0f, id, it.info.has(ShapeFlag.TRANSL))
    }

    /** I cubetti di un modello sullo schermo rispetto alla cosa; per righe se la vista è su un quarto. */
    private fun place(model: Model.Cubes, trans: Boolean, proj: Proj, slanted: Boolean): Placed {
        val n = model.size
        val sx = FloatArray(n)
        val sy = FloatArray(n)
        val d = FloatArray(n)
        val half = TurnModels.XY / 2f
        for (i in 0 until n) {
            proj.offset(model.dx[i] + half, model.dy[i] + half, model.dz[i] + TurnModels.Z / 2f, i, sx, sy, d)
        }
        val order = (0 until n).toMutableList()
        val sorted = !slanted
        if (sorted) order.sortWith { a, b -> sy[a].compareTo(sy[b]) }
        val p = Placed(
            FloatArray(n) { sx[order[it]] }, FloatArray(n) { sy[order[it]] }, FloatArray(n) { d[order[it]] },
            IntArray(n) { model.colour[order[it]] }, sorted,
        )
        if (n > 0) {
            p.lo = p.sy.min() - 2f
            p.hi = p.sy.max() + 4f
            p.left = p.sx.min() - 2f
            p.right = p.sx.max() + 4f
            p.nearest = p.d.max()
        }
        return p
    }

    /** Esegue la lista del disegno, a bande di righe una accanto all'altra. */
    private fun paintBands(target: FrameBuffer, list: DrawList, slant: Boolean) {
        val w = target.width
        val h = target.height
        val bands = maxOf(1, minOf(parts, h))
        val band = maxOf((h + bands - 1) / bands, 1)
        // Le cose solide più vicine prima: così molto di quello che sta dietro risulta nascosto tutto insieme.
        val jobs = list.jobs
        fun near(j: Job) = when (j) {
            is Job.Cubes -> j.ad + list.cubes[j.slot].nearest
            is Job.Board -> j.base + 10_000f
        }
        val nearFirst = jobs.indices.sortedByDescending { near(jobs[it]) }
        inBands(bands) { b ->
            val y0 = b * band
            val y1 = minOf(y0 + band, h)
            if (y0 >= y1) return@inBands
            val painter = Band(y0, y1, w, target.argb, depth, ids, behind, mixed)
            // Le cose traslucide (il bagliore di una lampada sul pavimento) vanno sopra, dopo tutte le solide.
            for (trans in listOf(false, true)) {
                val order = if (trans) jobs.indices.toList() else nearFirst
                for (i in order) {
                    val job = jobs[i]
                    if (job.trans != trans) continue
                    when (job) {
                        is Job.Cubes -> {
                            val c = list.cubes[job.slot]
                            if (!trans && painter.hidden(job.ax + c.left, job.ay + c.lo, job.ax + c.right, job.ay + c.hi, job.ad + c.nearest)) continue
                            painter.cubes(c, job.ax, job.ay, job.ad, job.id, trans, slant)
                        }
                        is Job.Board -> painter.board(job)
                    }
                }
            }
        }
    }

    /** I cubetti di un modello sullo schermo (rispetto alla cosa) con le righe e le colonne che toccano. */
    internal class Placed(val sx: FloatArray, val sy: FloatArray, val d: FloatArray, val colour: IntArray, val sorted: Boolean) {
        var lo = 0f
        var hi = 0f
        var left = 0f
        var right = 0f
        var nearest = 0f

        companion object {
            val EMPTY = Placed(FloatArray(0), FloatArray(0), FloatArray(0), IntArray(0), true)
        }
    }

    private sealed interface Job {
        val trans: Boolean

        class Cubes(val slot: Int, val ax: Float, val ay: Float, val ad: Float, val id: Int, override val trans: Boolean) : Job
        class Board(
            val f: FramePixels, val ox: Int, val oy: Int, val mirror: Boolean, val base: Float, val foot: Int, val top: Int,
            val bias: Float, val id: Int, override val trans: Boolean,
        ) : Job
    }

    private class DrawList {
        val jobs = ArrayList<Job>()
        val cubes = ArrayList<Placed>()
        val slots = HashMap<Pair<Model.Cubes, Boolean>, Int>()
        val pending = ArrayList<Pair<Int, Pair<Model.Cubes, Boolean>>>()
    }

    /** La proiezione girata di una vista. */
    private class Proj(val xf: Xform) {
        private val radians = xf.angle * (kotlin.math.PI.toFloat() / 180f)
        private val s = sin(radians)
        private val c = cos(radians)

        /** Dove uno spostamento nel mondo sposta l'immagine e di quanto si avvicina (uguale dappertutto). */
        fun offset(x: Float, y: Float, z: Float, i: Int, sx: FloatArray, sy: FloatArray, d: FloatArray) {
            val rx = c * x - s * y
            val ry = s * x + c * y
            sx[i] = (rx - ry) / 4f
            sy[i] = (rx + ry) / 8f - z
            d[i] = rx + ry + 8f * z
        }

        /** Un punto del mondo nella vista (nella griglia dei pixel del mondo) e la sua profondità. */
        fun point(x: Int, y: Int, z: Int): Triple<Float, Float, Float> {
            val (px, py) = xf.projected(x.toDouble(), y.toDouble(), z.toDouble())
            val dx = (x - xf.camX).toFloat()
            val dy = (y - xf.camY).toFloat()
            val rx = c * dx - s * dy
            val ry = s * dx + c * dy
            val d = rx + ry + 8f * (z - xf.camZ).toFloat()
            return Triple((px - xf.originX).toFloat(), (py - xf.originY).toFloat(), d)
        }
    }

    /** Una banda di righe dell'immagine (righe y0 fino a y1), disegnata da un thread. */
    private class Band(
        val y0: Int, val y1: Int, val w: Int,
        val pixels: IntArray, val depth: FloatArray, val ids: IntArray, val behind: IntArray, val mixed: IntArray,
    ) {
        private fun at(px: Int, py: Int): Int = if (px >= 0 && py >= y0 && px < w && py < y1) py * w + px else -1

        /** Tutto nel rettangolo è già più vicino di [d] (e disegnato)? */
        fun hidden(x0: Float, ya0: Float, x1: Float, ya1: Float, d: Float): Boolean {
            val xa = maxOf(floor(x0).toInt(), 0)
            val xb = minOf(ceil(x1).toInt(), w)
            val ya = maxOf(floor(ya0).toInt(), y0)
            val yb = minOf(ceil(ya1).toInt(), y1)
            if (xa >= xb || ya >= yb) return true
            for (yy in ya until yb) {
                val row = yy * w
                for (x in xa until xb) if (depth[row + x] <= d) return false
            }
            return true
        }

        /** Un pixel solido, se non c'è niente di più vicino. */
        private fun plot(px: Int, py: Int, d: Float, colour: Int, id: Int) {
            val p = at(px, py)
            if (p < 0) return
            put(p, d, colour, id)
        }

        private fun put(p: Int, d: Float, colour: Int, id: Int) {
            if (d > depth[p]) {
                if (ids[p] != id) behind[p] = ids[p]
                depth[p] = d
                ids[p] = id
                pixels[p] = colour
            } else if (ids[p] != id && behind[p] == 0) {
                behind[p] = id
            }
        }

        /**
         * Un pixel traslucido mescolato sopra quello che c'è, come nell'originale; conta come visto anche un po' dietro
         * il terreno che illumina, e ogni pixel si mescola una volta sola per cosa.
         */
        private fun mix(px: Int, py: Int, d: Float, c: Int, id: Int) {
            val p = at(px, py)
            if (p < 0 || mixed[p] == id || d + 48f < depth[p]) return
            mixed[p] = id
            pixels[p] = if (c ushr 24 == 255) c else SpriteSheet.over(c, pixels[p])
        }

        /** I cubetti di un modello messo in ([ax], [ay]) con profondità [ad]. */
        fun cubes(c: Placed, ax: Float, ay: Float, ad: Float, id: Int, trans: Boolean, slant: Boolean) {
            if (ay + c.hi < y0 || ay + c.lo >= y1) return
            val cw = if (slant) 3 else 2
            val ch = 3
            // (I cubetti in ordine di riga: solo quelli che arrivano a questa banda.)
            var first = 0
            var last = c.sy.size
            if (c.sorted) {
                first = partition(c.sy, y0 - ay - ch - 1f)
                last = partition(c.sy, y1 - ay + 2f)
            }
            for (i in first until maxOf(last, first)) {
                val py = floor(ay + c.sy[i]).toInt() - 1
                if (py + ch <= y0 || py >= y1) continue
                val px = floor(ax + c.sx[i]).toInt() - 1
                val d = ad + c.d[i]
                val colour = c.colour[i]
                if (!trans || colour ushr 24 == 255) {
                    // (Il caso comune, solido: dritto nella banda; anche i colori non mescolati di una cosa traslucida.)
                    val xa = maxOf(px, 0)
                    val xb = minOf(px + cw, w)
                    for (yy in maxOf(py, y0) until minOf(py + ch, y1)) {
                        val row = yy * w
                        for (xx in xa until xb) put(row + xx, d, colour, id)
                    }
                    continue
                }
                // (Il bagliore dell'originale è a puntini: un pixel sì e uno no.)
                for (yy in py until py + ch) for (xx in px until px + cw) if ((xx + yy) and 1 == 0) mix(xx, yy, d, colour, id)
            }
        }

        /** Un'immagine in piedi col punto di aggancio in (ox, oy). */
        fun board(j: Job.Board) {
            val f = j.f
            val topRow = j.oy - f.yoff
            if (topRow + f.height <= y0 || topRow >= y1) return
            // Niente sopra il soffitto (top sopra il piede).
            val first = if (j.top == Int.MAX_VALUE) 0 else maxOf(j.foot - j.top - topRow, 0)
            for (row in maxOf(y0 - topRow, first) until minOf(y1 - topRow, f.height)) {
                val py = topRow + row
                // Più in alto sull'immagine è più in alto nel mondo; quello che scende sotto la scatola sta davanti.
                val d = j.base + 8f * abs(j.foot - py) + j.bias
                for (col in 0 until f.width) {
                    val c = f.argb[row * f.width + col]
                    if (c ushr 24 == 0) continue
                    val px = if (j.mirror) j.ox + f.xoff - 1 - col else j.ox - f.xoff + col
                    if (j.trans) mix(px, py, d, c, j.id) else plot(px, py, d, c, j.id)
                }
            }
        }

        /** Il primo posto di [v] (in ordine) che non è minore di [x]. */
        private fun partition(v: FloatArray, x: Float): Int {
            var lo = 0
            var hi = v.size
            while (lo < hi) {
                val mid = (lo + hi) ushr 1
                if (v[mid] < x) lo = mid + 1 else hi = mid
            }
            return lo
        }
    }

    /**
     * Dove l'originale non disegnava niente (sotto una passerella, il fianco di un rialzo visto solo dall'altra
     * parte) la vista girata ha dei buchi: un buco con qualcosa sopra e sotto si riempie in ombra, con la grana di
     * quello che sta sotto specchiata in su; gli spazi aperti (oltre il bordo della mappa) restano. [person]: se la
     * cosa (per numero nei segni) è una persona.
     */
    private fun fillGaps(target: FrameBuffer, person: (Int) -> Boolean) {
        val w = target.width
        val h = target.height
        val px = target.argb
        for (x in 0 until w) {
            var y = 0
            while (y < h) {
                if (ids[y * w + x] != 0) {
                    y++
                    continue
                }
                val start = y
                while (y < h && ids[y * w + x] == 0) y++
                if (start == 0 || y >= h || y - start > MOST_GAP) continue
                val above = px[(start - 1) * w + x]
                val tint = sideTint(target, x, start)
                val len = y - start
                for (yy in start until y) {
                    // Il pixel tanto sotto il buco quanto questo è sopra il suo piede.
                    val mirror = y + (y - 1 - yy)
                    val id = if (mirror < h) ids[mirror * w + x] else 0
                    val source = when {
                        id == 0 -> above
                        person(id) -> beside(px, w, x, mirror, person) ?: above
                        else -> px[mirror * w + x]
                    }
                    val k = 40 + 25 * (yy - start) / maxOf(len, 1)
                    px[yy * w + x] = shade(source, k, tint)
                }
            }
        }
    }

    /** (Dove sotto sta una persona si specchia il terreno accanto: l'Avatar sembrava guardare fuori dal muro.) */
    private fun beside(px: IntArray, w: Int, x: Int, row: Int, person: (Int) -> Boolean): Int? {
        for (d in 1 until 48) for (xx in intArrayOf(x - d, x + d)) {
            if (xx < 0 || xx >= w) continue
            val id = ids[row * w + xx]
            if (id != 0 && !person(id)) return px[row * w + xx]
        }
        return null
    }

    /** Il colore (per 100 della luminosità) del fianco mai disegnato sotto la riga [start]: quello dei pixel sopra, o terra sotto l'erba. */
    private fun sideTint(target: FrameBuffer, x: Int, start: Int): IntArray {
        val w = target.width
        var r = 0
        var g = 0
        var b = 0
        for (yy in maxOf(start - 4, 0) until start) {
            val i = yy * w + x
            if (ids[i] != 0) {
                val c = target.argb[i]
                r += c shr 16 and 0xFF
                g += c shr 8 and 0xFF
                b += c and 0xFF
            }
        }
        val luma = (30 * r + 59 * g + 11 * b) / 100
        if (luma == 0 || (g * 10 > r * 11 && g * 10 > b * 11)) return EARTH
        fun t(c: Int) = minOf(c * 100 / luma, 160)
        return intArrayOf(t(r), t(g), t(b))
    }

    /** Solo la luminosità di [c], nel colore [tint], più scuro con [k] basso (sotto la sporgenza). */
    private fun shade(c: Int, k: Int, tint: IntArray): Int {
        val luma = (30 * (c shr 16 and 0xFF) + 59 * (c shr 8 and 0xFF) + 11 * (c and 0xFF)) / 100
        fun ch(t: Int) = minOf(luma * t / 100 * k / 100, 255)
        return (0xFF shl 24) or (ch(tint[0]) shl 16) or (ch(tint[1]) shl 8) or ch(tint[2])
    }

    private companion object {
        const val MOST_GAP = 64

        /** Il colore che prendono i fianchi mai disegnati (per 100 della luminosità). */
        val EARTH = intArrayOf(118, 98, 72)
    }
}
