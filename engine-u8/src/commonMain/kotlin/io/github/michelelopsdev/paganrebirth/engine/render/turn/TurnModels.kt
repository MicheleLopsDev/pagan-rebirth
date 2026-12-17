// Porting di build_model, Grid, stand_in, one_colour, frame_pixel, board_offset, upright_model, black_between,
// turns_with_view, turned_frame e inner_model di src/turnview.rs di PaganRebuild (scareglow23, GPL-3.0-or-later,
// attraverso il fork PaganRebuildIItalian); docs/32.
package io.github.michelelopsdev.paganrebirth.engine.render.turn

import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFlag
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeInfo
import io.github.michelelopsdev.paganrebirth.engine.render.FramePixels
import kotlin.math.abs

/** Come si disegna una cosa con la vista girata. */
sealed interface Model {
    /**
     * I cubetti sulla superficie della scatola della cosa, rispetto alla sua posizione (l'angolo lontano della
     * scatola, in basso): spostamento in x, y, z e colore ARGB, uno per posto negli array.
     */
    class Cubes(val dx: IntArray, val dy: IntArray, val dz: IntArray, val colour: IntArray) : Model {
        val size: Int get() = dx.size
    }

    /**
     * Un'immagine piatta in piedi in mezzo alla scatola: [offsetX], [offsetY] dove sta il suo punto di aggancio
     * rispetto al mezzo del fondo della scatola, sullo schermo; [middle] la colonna media dei suoi pixel rispetto
     * al punto di aggancio (da che parte sta il grosso).
     */
    data class Upright(val offsetX: Int, val offsetY: Int, val middle: Float) : Model
}

/** I modelli della vista girata: come diventa una cosa disegnata da un lato solo vista dagli altri tre. */
object TurnModels {
    /** Il lato di un cubetto nel mondo (x e y; z): un'unità di altezza è una riga di pixel dell'immagine. */
    const val XY = 4
    const val Z = 1

    /** Le cose che non sono muri fanno cubetti solo se la scatola copre questa parte dell'immagine ... */
    private const val MIN_COVER = 0.9f

    /** ... e almeno questa parte della scatola è disegnata. */
    private const val MIN_FILL = 0.85f

    /**
     * Il modello del fotogramma [frame] di una shape ([frames] i suoi fotogrammi, [info] le sue proprietà), specchiato
     * se [flipped]; [black] il colore dell'indice 0 della palette. Null se il fotogramma non c'è.
     */
    fun build(frames: List<FramePixels?>, info: ShapeInfo, frame: Int, flipped: Boolean, black: Int): Model? {
        val f = frames.getOrNull(standIn(frames, frame, info) ?: return null) ?: return null
        val pad = info.footpad(flipped)
        val (xd, yd, zd) = Triple(pad.x, pad.y, pad.z)
        val land = info.has(ShapeFlag.LAND)
        val occl = info.has(ShapeFlag.OCCL)
        // I pavimenti lasciano fuori i bordi (li copre la mattonella dopo): lì si usa il pixel disegnato più vicino.
        val reach = if (zd == 0 || land) 3 else 0
        // Ossa e macerie per terra sono dipinte con nero tra i pezzi; in cubetti quel nero diventava una lastra scura.
        val debris = land && !occl && !info.has(ShapeFlag.ROOF) && zd in 1..8 && blackBetween(f, black)
        val (grid, covered) = Grid.sample(f, flipped, xd, yd, zd, reach, if (debris) black else null)
        var opaqueCount = 0
        var hitCount = 0
        var insideCount = 0
        for (i in f.argb.indices) {
            val drawn = f.argb[i] ushr 24 != 0
            if (drawn) opaqueCount++
            if (drawn && covered[i]) hitCount++
            if (covered[i]) insideCount++
        }
        val opaque = maxOf(opaqueCount, 1).toFloat()
        val hit = hitCount.toFloat()
        val inside = maxOf(insideCount, 1).toFloat()
        // Muri e pavimenti fanno buoni cubetti, il resto solo se riempie la sua scatola.
        val boxy = hit >= MIN_COVER * opaque && hit >= MIN_FILL * inside
        // I mobili su cui si posano le cose (tavoli, panche, letti) stanno nella loro scatola, gambe comprese.
        val furniture = land && zd <= 24 && hit >= MIN_COVER * opaque
        return if (occl || zd == 0 || (land && zd <= 8) || furniture || boxy) grid.cubes(xd, yd, land) else upright(f, flipped, xd, yd)
    }

    /**
     * Il fotogramma da mostrare girato al posto di [frame]: lui stesso, ma per uno tutto di un colore (i pezzi di
     * roccia neri che coprono quello che sta oltre, fatti per essere visti solo davanti) la roccia di un altro
     * fotogramma grande più o meno uguale. Solo per le cose alte: il terreno nero è il buio oltre la mappa.
     */
    fun standIn(frames: List<FramePixels?>, frame: Int, info: ShapeInfo): Int? {
        if (frame !in frames.indices) return null
        val f = frames[frame] ?: return frame
        if (info.z * 8 < 24 || !oneColour(f)) return frame
        fun off(o: FramePixels) = abs(o.width - f.width) + abs(o.height - f.height)
        var best = -1
        var bestOff = Int.MAX_VALUE
        for ((i, o) in frames.withIndex()) {
            if (o == null || off(o) > 8 || oneColour(o)) continue
            if (off(o) < bestOff) {
                bestOff = off(o)
                best = i
            }
        }
        return if (best >= 0) best else frame
    }

    /** Un'immagine tutta di un colore (salvo pochi pixel)? */
    fun oneColour(f: FramePixels): Boolean {
        var first = 0
        var same = 0
        var all = 0
        for (c in f.argb) {
            if (c ushr 24 == 0) continue
            if (all == 0) first = c
            all++
            if (c == first) same++
        }
        return all >= 64 && same * 100 >= all * 98
    }

    /** Il pixel (colonna, riga) di un fotogramma in una posizione rispetto al suo punto di aggancio, se ci cade dentro. */
    internal fun framePixel(f: FramePixels, flipped: Boolean, sx: Int, sy: Int): Int {
        val col = if (flipped) f.xoff - 1 - sx else sx + f.xoff
        val row = sy + f.yoff
        return if (col >= 0 && row >= 0 && col < f.width && row < f.height) row * f.width + col else -1
    }

    /** Dove sta il punto di aggancio di un'immagine rispetto al mezzo del fondo di una scatola [xd] x [yd], sullo schermo. */
    fun boardOffset(xd: Int, yd: Int): Pair<Int, Int> {
        val fx = -xd / 2
        val fy = -yd / 2
        return -(fx - fy).floorDiv(4) to -(fx + fy).floorDiv(8)
    }

    /** Una cosa disegnata come immagine piatta in piedi. */
    private fun upright(f: FramePixels, flipped: Boolean, xd: Int, yd: Int): Model {
        var sum = 0L
        var count = 0L
        for (row in 0 until f.height) for (col in 0 until f.width) {
            if (f.argb[row * f.width + col] ushr 24 != 0) {
                sum += if (flipped) f.xoff - 1 - col else col - f.xoff
                count++
            }
        }
        val middle = if (count > 0) sum.toFloat() / count.toFloat() else 0f
        val (ox, oy) = boardOffset(xd, yd)
        return Model.Upright(ox, oy, middle)
    }

    /**
     * Un'immagine di qualcosa per terra dipinta con nero tra i pezzi (ossa, macerie): un quinto o più nero, e un
     * decimo di quel nero dentro l'immagine e non sul bordo, oppure metà nera (un mucchio di teschi nella sua ombra).
     */
    fun blackBetween(f: FramePixels, black: Int): Boolean {
        fun drawn(c: Int, r: Int) = f.at(c, r) ushr 24 != 0
        var all = 0
        var dark = 0
        var inner = 0
        for (r in 0 until f.height) for (c in 0 until f.width) {
            val p = f.argb[r * f.width + c]
            if (p ushr 24 == 0) continue
            if (p == black) {
                dark++
                if (drawn(c - 1, r) && drawn(c + 1, r) && drawn(c, r - 1) && drawn(c, r + 1)) inner++
            }
            all++
        }
        return all > 0 && dark * 5 >= all && (inner * 10 >= dark || dark * 2 >= all)
    }

    /**
     * I fotogrammi della shape sono una cosa vista da otto direzioni, uno dopo l'altro (le sedie)? Otto fotogrammi,
     * dove ognuno di 1, 2, 3 è 7, 6, 5 specchiato.
     */
    fun turnsWithView(frames: List<FramePixels?>): Boolean {
        if (frames.size != 8) return false
        for (k in 1 until 4) {
            val a = frames[k] ?: return false
            val b = frames[8 - k] ?: return false
            if (a.width != b.width || a.height != b.height || a.width == 0) return false
            // I pixel disegnati dell'uno e dell'altro specchiato, e quanti hanno lo stesso colore (varianti di una
            // cosa con lo stesso contorno, una mattonella, cambiano colore).
            var both = 0
            var either = 0
            var same = 0
            for (row in 0 until a.height) for (col in 0 until a.width) {
                val ca = a.argb[row * a.width + col]
                val cb = b.argb[row * b.width + b.width - 1 - col]
                val pa = ca ushr 24 != 0
                val pb = cb ushr 24 != 0
                if (pa && pb) both++
                if (pa || pb) either++
                if (pa && ca == cb) same++
            }
            if (!(either > 0 && both * 10 >= either * 8 && same * 10 >= both * 6)) return false
        }
        return true
    }

    /**
     * Il fotogramma di una cosa disegnata in otto direzioni ([eight]) vista con la vista girata di [quarter]
     * (null per le altre cose). Un fotogramma specchiato è quello della direzione specchiata.
     */
    fun turnedFrame(eight: Boolean, frame: Int, flipped: Boolean, quarter: Int): Int? {
        if (frame >= 8 || !eight) return null
        val f = if (flipped) (8 - frame) % 8 else frame
        return (f + 2 * quarter).mod(8)
    }

    /**
     * Un blocco di pavimento senza i lati con cui tocca un altro blocco della stessa altezza ([sides]: bit 1 verso
     * +x, 2 verso -x, 4 verso +y, 8 verso -y): di quei lati resta solo la cima.
     */
    fun inner(m: Model.Cubes, sides: Int, xd: Int, yd: Int): Model.Cubes {
        val nx = xd / XY
        val ny = yd / XY
        // La cima di ogni colonna (il terreno non è sempre piano).
        val tops = HashMap<Long, Int>()
        for (i in 0 until m.size) {
            val k = column(m.dx[i], m.dy[i])
            tops[k] = maxOf(tops[k] ?: m.dz[i], m.dz[i])
        }
        val kept = ArrayList<Int>()
        for (i in 0 until m.size) {
            val kx = (m.dx[i] + xd) / XY
            val ky = (m.dy[i] + yd) / XY
            val covered = (kx == nx - 1 && sides and 1 != 0) || (kx == 0 && sides and 2 != 0) ||
                (ky == ny - 1 && sides and 4 != 0) || (ky == 0 && sides and 8 != 0)
            val open = (kx == nx - 1 && sides and 1 == 0) || (kx == 0 && sides and 2 == 0) ||
                (ky == ny - 1 && sides and 4 == 0) || (ky == 0 && sides and 8 == 0)
            if (!covered || open || tops[column(m.dx[i], m.dy[i])] == m.dz[i]) kept += i
        }
        return Model.Cubes(
            IntArray(kept.size) { m.dx[kept[it]] }, IntArray(kept.size) { m.dy[kept[it]] },
            IntArray(kept.size) { m.dz[kept[it]] }, IntArray(kept.size) { m.colour[kept[it]] },
        )
    }

    private fun column(dx: Int, dy: Int): Long = (dx.toLong() shl 32) or (dy.toLong() and 0xFFFFFFFFL)

    /** Gli spostamenti a distanza [r] intorno a un punto (r = 0: il punto stesso), nell'ordine del Rust. */
    internal fun ring(r: Int): List<Pair<Int, Int>> {
        if (r == 0) return listOf(0 to 0)
        val out = ArrayList<Pair<Int, Int>>()
        for (a in -r..r) for (b in -r..r) if (maxOf(abs(a), abs(b)) == r) out += a to b
        return out
    }
}

/** La scatola di una cosa divisa in cubetti, ognuno col colore del pixel su cui cade (0: vuoto). */
internal class Grid(val nx: Int, val ny: Int, val nz: Int) {
    val cells = IntArray(nx * ny * nz)

    fun index(kx: Int, ky: Int, kz: Int): Int = (kz * ny + ky) * nx + kx

    fun filled(kx: Int, ky: Int, kz: Int): Boolean =
        kx >= 0 && ky >= 0 && kz >= 0 && kx < nx && ky < ny && kz < nz && cells[index(kx, ky, kz)] != 0

    /** Il cubetto stesso si vedeva nell'immagine originale? Niente della cosa gli sta davanti, verso chi guarda. */
    fun seen(kx: Int, ky: Int, kz: Int): Boolean {
        for (t in 1..maxOf(nx, ny)) {
            if (filled(kx + t, ky + t, kz + t / 2) || filled(kx + t, ky + t, kz + (t + 1) / 2)) return false
        }
        return true
    }

    /**
     * Il colore di un cubetto su un lato dietro, mai disegnato: come il davanti visto in uno specchio (il cubetto
     * più esterno della stessa fila che si vedeva).
     */
    fun mirrored(kx: Int, ky: Int, kz: Int): Int? {
        val north = !filled(kx, ky - 1, kz)
        val west = !filled(kx - 1, ky, kz) && (!north || kx * ny <= ky * nx)
        val i = when {
            west -> {
                val mx = (nx - 1 downTo kx + 1).firstOrNull { filled(it, ky, kz) && seen(it, ky, kz) } ?: return null
                index(mx, ky, kz)
            }
            north -> {
                val my = (ny - 1 downTo ky + 1).firstOrNull { filled(kx, it, kz) && seen(kx, it, kz) } ?: return null
                index(kx, my, kz)
            }
            else -> return null
        }
        return cells[i].takeIf { it != 0 }
    }

    /** Il cubetto più alto di una colonna. */
    fun top(kx: Int, ky: Int): Int? = (nz - 1 downTo 0).firstOrNull { filled(kx, ky, it) }

    /** Il modello dei cubetti: solo quelli sulla superficie si possono vedere. [land]: un blocco su cui si cammina. */
    fun cubes(xd: Int, yd: Int, land: Boolean): Model.Cubes {
        val dx = ArrayList<Int>()
        val dy = ArrayList<Int>()
        val dz = ArrayList<Int>()
        val colours = ArrayList<Int>()
        for (kz in 0 until nz) for (ky in 0 until ny) for (kx in 0 until nx) {
            var colour = cells[index(kx, ky, kz)]
            if (colour == 0) continue
            // (Aperto solo sotto: la vista guarda sempre in giù, il sotto di un pavimento non si vede.)
            val outside = !filled(kx + 1, ky, kz) || !filled(kx - 1, ky, kz) || !filled(kx, ky + 1, kz) ||
                !filled(kx, ky - 1, kz) || !filled(kx, ky, kz + 1)
            if (!outside) continue
            if (!seen(kx, ky, kz)) colour = mirrored(kx, ky, kz) ?: colour
            // I bordi della cima di un blocco di pavimento: le immagini hanno lì un bordo chiaro, che il blocco dopo
            // copriva; girati facevano una griglia di righe chiare. Il colore della cima più all'interno.
            val t = top(kx, ky)
            if (t == kz && land && kz > 0 && xd >= 64 && yd >= 64 && (kx <= 1 || ky <= 1 || kx >= nx - 2 || ky >= ny - 2)) {
                fun inward(k: Int, n: Int) = if (k <= 1) minOf(2, n - 1) else if (k >= n - 2) maxOf(n - 3, 0) else k
                val ix = inward(kx, nx)
                val iy = inward(ky, ny)
                if (top(ix, iy) == kz) cells[index(ix, iy, kz)].takeIf { it != 0 }?.let { colour = it }
            }
            dx += kx * TurnModels.XY - xd
            dy += ky * TurnModels.XY - yd
            dz += kz * TurnModels.Z
            colours += colour
        }
        return Model.Cubes(dx.toIntArray(), dy.toIntArray(), dz.toIntArray(), colours.toIntArray())
    }

    companion object {
        private val NEAR = arrayOf(0 to 0, 1 to 0, 0 to 1, 1 to 1, 0 to 2, 1 to 2, 0 to -1, 1 to -1)

        /**
         * Divide in cubetti la scatola [xd] x [yd] x [zd] e prende per ognuno il colore del fotogramma; dà anche quali
         * pixel del fotogramma i cubetti coprono. [reach]: quanto lontano cercare un pixel disegnato intorno a quello
         * del cubetto; [skip]: un colore da non prendere (il nero tra le ossa).
         */
        fun sample(f: FramePixels, flipped: Boolean, xd: Int, yd: Int, zd: Int, reach: Int, skip: Int?): Pair<Grid, BooleanArray> {
            val covered = BooleanArray(maxOf(f.width * f.height, 0))
            val grid = Grid(maxOf(xd / TurnModels.XY, 1), maxOf(yd / TurnModels.XY, 1), maxOf(zd / TurnModels.Z, 1))
            // Dove cercare un pixel disegnato intorno al mezzo di un cubetto, prima i più vicini.
            val around = (0..reach).flatMap { TurnModels.ring(it) }
            val xy = TurnModels.XY
            for (kz in 0 until grid.nz) for (ky in 0 until grid.ny) for (kx in 0 until grid.nx) {
                // Il mezzo del cubetto, rispetto al punto di aggancio.
                val cx = kx * xy - xd + xy / 2
                val cy = ky * xy - yd + xy / 2
                val cz = kz * TurnModels.Z + TurnModels.Z / 2
                val sx = (cx - cy).floorDiv(4)
                val sy = (cx + cy).floorDiv(8) - cz
                for ((ddx, ddy) in NEAR) {
                    val p = TurnModels.framePixel(f, flipped, sx + ddx, sy + ddy)
                    if (p >= 0) covered[p] = true
                }
                var found = 0
                for ((ddx, ddy) in around) {
                    val p = TurnModels.framePixel(f, flipped, sx + ddx, sy + ddy)
                    if (p < 0) continue
                    val c = f.argb[p]
                    if (c ushr 24 != 0 && c != skip) {
                        found = c
                        break
                    }
                }
                grid.cells[grid.index(kx, ky, kz)] = found
            }
            return grid to covered
        }
    }
}
