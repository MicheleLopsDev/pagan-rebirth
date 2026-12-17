// L'inventario migliore (docs/51): come inventory.rs di PaganRebuild (scareglow23, GPL-3.0-or-later), con le pile solo
// a vista e la casella scritta nella posizione della cosa, così i salvataggi restano quelli dell'originale.
package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.FramePixels

/**
 * Lo zaino dell'Avatar a caselle fisse, a pagine: dove sta ogni cosa (solo calcolo, il mondo non si tocca) e come si
 * disegna lo zaino originale allargato. Le misure sono quelle della finestra allargata.
 */
object BackpackGrid {
    const val COLS = 6
    const val ROWS = 4
    const val PER_PAGE = COLS * ROWS
    const val SLOT = 30

    /** Lo zaino originale (U8GUMPS 2) è 128 x 102: si allungano due strisce di colonne e una di righe. */
    private const val PACK_W = 128
    private const val PACK_H = 102
    private val X_STRIPS = listOf(42 to 58, 72 to 88)
    private val Y_STRIP = 57 to 77
    private const val MORE_X = 52
    private const val MORE_Y = 95
    const val WIDTH = PACK_W + 2 * MORE_X
    const val HEIGHT = PACK_H + MORE_Y

    /** L'angolo delle caselle; la tasca sotto, con le frecce e il numero di pagina. */
    private const val GRID_X = 26
    private const val GRID_Y = 53
    private const val POCKET_Y = 79 + MORE_Y
    private const val ARROW_Y = POCKET_Y + 11
    private const val ARROW_DX = 46

    /**
     * La casella nella posizione della cosa dentro lo zaino (l'area originale è 77 x 39): x = 12 colonna + pagina,
     * y = 9 riga + 4. Fino a [MAX_PAGES] pagine.
     */
    private const val STEP_X = 12
    private const val STEP_Y = 9
    private const val MARK_Y = 4
    const val MAX_PAGES = STEP_X

    /** Le monete e la loro casella; le pozioni con il tasto (gialla, rossa, arancione, viola, nera) nella riga in basso. */
    const val COINS = 143
    const val POTION = 766
    val QUICK_FRAMES = intArrayOf(3, 1, 2, 5, 7)
    private const val MONEY_SLOT = 0
    private const val POTION_SLOTS = PER_PAGE - COLS

    private const val GOLD = 0xFFE0A830.toInt()
    private const val GOLD_DARK = 0xFF6A4818.toInt()
    private const val SLOT_FACE = 0xFF1A120A.toInt()
    private const val SLOT_SHADE = 0xFF070402.toInt()
    private const val SLOT_LIGHT = 0xFF4A3622.toInt()

    /** Una casella e le cose che ci stanno (la prima è quella che si prende e si usa). */
    data class Pile(val slot: Int, val ids: List<Int>)

    /** Cosa c'è in un punto della finestra. */
    sealed interface Hit {
        data class Slot(val slot: Int) : Hit
        data object Back : Hit
        data object Next : Hit
        data object Frame : Hit
    }

    /** La casella scritta nella posizione ([x], [y]) di una cosa nello zaino; null se non è una posizione di casella. */
    fun slotOf(x: Int, y: Int): Int? {
        if (y < 0 || y % STEP_Y != MARK_Y || y / STEP_Y >= ROWS || x < 0 || x >= COLS * STEP_X) return null
        return (x % STEP_X) * PER_PAGE + (y / STEP_Y) * COLS + x / STEP_X
    }

    /** La posizione nello zaino che ricorda la casella [slot]. */
    fun spotOf(slot: Int): Pair<Int, Int> {
        val k = slot % PER_PAGE
        return (k % COLS) * STEP_X + slot / PER_PAGE to (k / COLS) * STEP_Y + MARK_Y
    }

    /** La casella fissa di una cosa di questa specie e figura (monete, pozioni con il tasto), se c'è. */
    fun keptSlot(shape: Int, frame: Int): Int? = when (shape) {
        COINS -> MONEY_SLOT
        POTION -> QUICK_FRAMES.indexOf(frame).takeIf { it >= 0 }?.let { POTION_SLOTS + it }
        else -> null
    }

    private fun reserved(slot: Int) = slot == MONEY_SLOT || slot in POTION_SLOTS until POTION_SLOTS + QUICK_FRAMES.size

    /**
     * Dove sta ogni cosa di [things] (in ordine di contenitore): monete e pozioni con il tasto nei posti fissi; ogni
     * altra sulla pila di una uguale ([alike]), se no nella sua casella se è libera, se no nella prima libera.
     */
    fun piles(things: List<Pair<Int, MapItem>>, alike: (MapItem, MapItem) -> Boolean): List<Pile> {
        val out = mutableListOf<Pair<Int, MutableList<Int>>>()
        val firsts = HashMap<Int, MapItem>()
        val taken = HashSet<Int>()
        for (s in 0 until PER_PAGE) if (reserved(s)) taken += s
        val rest = mutableListOf<Pair<Int, MapItem>>()
        for ((id, it) in things) {
            val s = keptSlot(it.shape, it.frame)
            if (s != null && out.none { o -> o.first == s }) {
                out += s to mutableListOf(id)
                firsts[s] = it
            } else rest += id to it
        }
        val homeless = mutableListOf<Pair<Int, MapItem>>()
        fun join(id: Int, it: MapItem): Boolean {
            val pile = out.firstOrNull { (s, _) -> firsts[s]?.let { f -> keptSlot(f.shape, f.frame) == null && alike(f, it) } == true } ?: return false
            pile.second += id
            return true
        }
        for ((id, it) in rest) {
            if (join(id, it)) continue
            val s = slotOf(it.x, it.y)?.takeIf { s -> s !in taken }
            if (s == null) {
                homeless += id to it
                continue
            }
            taken += s
            out += s to mutableListOf(id)
            firsts[s] = it
        }
        var free = 0
        for ((id, it) in homeless) {
            if (join(id, it)) continue
            while (free in taken) free++
            taken += free
            out += free to mutableListOf(id)
            firsts[free] = it
        }
        return out.sortedBy { it.first }.map { Pile(it.first, it.second) }
    }

    /** La prima casella libera (non fissa) da [from] in poi. */
    fun freeSlot(piles: List<Pile>, from: Int = 0): Int {
        var s = from
        while (reserved(s) || piles.any { it.slot == s }) s++
        return s
    }

    /** Le pagine: fino all'ultima cosa, più una se sono tutte piene (al massimo [MAX_PAGES]). */
    fun pages(piles: List<Pile>): Int {
        val last = piles.maxOfOrNull { it.slot } ?: 0
        val full = freeSlot(piles) >= (last / PER_PAGE + 1) * PER_PAGE
        return minOf(last / PER_PAGE + 1 + if (full) 1 else 0, MAX_PAGES)
    }

    /** Il punto ([x], [y]) della finestra allargata nello zaino originale. */
    private fun stretched(x: Int, y: Int): Pair<Int, Int> {
        fun along(d0: Int, parts: List<Triple<Int, Int, Int>>): Int {
            var d = d0
            for ((a, b, more) in parts) {
                if (d < b - a + more) return a + d % (b - a)
                d -= b - a + more
            }
            return parts.last().second - 1
        }
        val (a0, b0) = X_STRIPS[0]
        val (a1, b1) = X_STRIPS[1]
        val xs = listOf(Triple(0, a0, 0), Triple(a0, b0, MORE_X), Triple(b0, a1, 0), Triple(a1, b1, MORE_X), Triple(b1, PACK_W, 0))
        val ys = listOf(Triple(0, Y_STRIP.first, 0), Triple(Y_STRIP.first, Y_STRIP.second, MORE_Y), Triple(Y_STRIP.second, PACK_H, 0))
        return along(x, xs) to along(y, ys)
    }

    /** Lo zaino allargato ([WIDTH] x [HEIGHT], 0 = trasparente) dal disegno originale; null se non è lo zaino di 128 x 102. */
    fun stretch(pack: FramePixels?): IntArray? {
        if (pack == null || pack.width != PACK_W || pack.height != PACK_H) return null
        return IntArray(WIDTH * HEIGHT) { i ->
            val (sx, sy) = stretched(i % WIDTH, i / WIDTH)
            pack.argb[sy * PACK_W + sx]
        }
    }

    /** L'angolo in alto a sinistra della casella [slot] (della pagina mostrata) nella finestra. */
    fun slotCorner(slot: Int): Pair<Int, Int> {
        val k = slot % PER_PAGE
        return GRID_X + (k % COLS) * SLOT to GRID_Y + (k / COLS) * SLOT
    }

    /** Cosa c'è nel punto ([lx], [ly]) della finestra, alla pagina [page]; null fuori dal disegno ([image]). */
    fun hit(image: IntArray, lx: Int, ly: Int, page: Int): Hit? {
        if (lx < 0 || ly < 0 || lx >= WIDTH || ly >= HEIGHT || image[ly * WIDTH + lx] ushr 24 == 0) return null
        if (ly >= POCKET_Y) {
            val mid = WIDTH / 2
            return if (lx < mid - 20) Hit.Back else if (lx > mid + 20) Hit.Next else Hit.Frame
        }
        val cx = lx - GRID_X
        val cy = ly - GRID_Y
        if (cx < 0 || cy < 0 || cx >= COLS * SLOT || cy >= ROWS * SLOT) return Hit.Frame
        return Hit.Slot(page * PER_PAGE + (cy / SLOT) * COLS + cx / SLOT)
    }

    /**
     * Disegna la finestra in ([x], [y]) alla pagina [page] di [pages]: lo zaino allargato, le caselle incavate, le cose
     * ([pictures]: il disegno della prima cosa di una casella), i posti fissi vuoti in trasparenza ([hints]), i numeri
     * ([counts]: quante cose ci sono, scritte da [number]) e le frecce con il numero di pagina (scritto da [words]).
     */
    fun draw(
        target: FrameBuffer, image: IntArray, x: Int, y: Int, page: Int, pages: Int,
        piles: List<Pile>, pictures: (Int) -> FramePixels?, counts: (Pile) -> Int,
        hints: (Int, Int) -> FramePixels?, number: (String) -> FrameBuffer?, words: (String) -> FrameBuffer? = number,
    ) {
        for (py in 0 until HEIGHT) for (px in 0 until WIDTH) {
            val c = image[py * WIDTH + px]
            if (c ushr 24 != 0) put(target, x + px, y + py, c)
        }
        for (s in 0 until PER_PAGE) {
            val (sx, sy) = slotCorner(s)
            for (dy in 1 until SLOT - 1) for (dx in 1 until SLOT - 1) {
                val c = when {
                    dx == 1 || dy == 1 -> SLOT_SHADE
                    dx == SLOT - 2 || dy == SLOT - 2 -> SLOT_LIGHT
                    else -> SLOT_FACE
                }
                put(target, x + sx + dx, y + sy + dy, c)
            }
        }
        if (page == 0) {
            // (I posti fissi vuoti: un bordo d'oro scuro e, in trasparenza, la cosa a cui servono.)
            val kept = listOf(Triple(MONEY_SLOT, COINS, 5)) + QUICK_FRAMES.mapIndexed { i, f -> Triple(POTION_SLOTS + i, POTION, f) }
            for ((s, shape, frame) in kept) {
                if (piles.any { it.slot == s }) continue
                val (sx, sy) = slotCorner(s)
                for (i in 2 until SLOT - 2) for ((dx, dy) in listOf(i to 2, i to SLOT - 3, 2 to i, SLOT - 3 to i)) put(target, x + sx + dx, y + sy + dy, GOLD_DARK)
                hints(shape, frame)?.let { paintFitted(target, it, x + sx + SLOT / 2, y + sy + SLOT / 2, SLOT - 6, faint = true) }
            }
        }
        for (p in piles) {
            if (p.slot / PER_PAGE != page) continue
            val (sx, sy) = slotCorner(p.slot)
            pictures(p.ids.first())?.let { paintFitted(target, it, x + sx + SLOT / 2, y + sy + SLOT / 2, SLOT - 6, faint = false) }
        }
        for (p in piles) {
            if (p.slot / PER_PAGE != page) continue
            val n = counts(p)
            if (n > 1 && !potionSlot(p.slot)) drawNumber(target, number, n.toString(), x, y, p.slot)
        }
        if (page == 0) {
            QUICK_FRAMES.indices.forEach { i ->
                val s = POTION_SLOTS + i
                val n = piles.firstOrNull { it.slot == s }?.let(counts) ?: 0
                drawNumber(target, number, n.toString(), x, y, s)
                val (sx, sy) = slotCorner(s)
                number("${i + 1}")?.let { put(target, it, x + sx + 3, y + sy + 3) }
            }
        }
        val mid = y + ARROW_Y
        fun arrow(ax: Int, dir: Int, lit: Boolean) {
            val c = if (lit) GOLD else GOLD_DARK
            for (i in 0 until 6) for (dy in -i..i) put(target, ax + dir * (6 - i), mid + dy, c)
        }
        arrow(x + WIDTH / 2 - ARROW_DX, -1, page > 0)
        arrow(x + WIDTH / 2 + ARROW_DX, 1, page + 1 < pages)
        words("${page + 1} - $pages")?.let { put(target, it, x + (WIDTH - it.width) / 2, mid - it.height / 2) } // (i caratteri del gioco non hanno "/")
    }

    private fun potionSlot(s: Int) = s in POTION_SLOTS until POTION_SLOTS + QUICK_FRAMES.size

    private fun drawNumber(target: FrameBuffer, number: (String) -> FrameBuffer?, text: String, x: Int, y: Int, slot: Int) {
        val img = number(text) ?: return
        val (sx, sy) = slotCorner(slot)
        put(target, img, x + sx + SLOT - 3 - img.width, y + sy + SLOT - 3 - img.height)
    }

    /** Copia i pixel non trasparenti di [img] in ([x], [y]). */
    private fun put(target: FrameBuffer, img: FrameBuffer, x: Int, y: Int) {
        for (py in 0 until img.height) for (px in 0 until img.width) {
            val c = img.argb[py * img.width + px]
            if (c ushr 24 != 0) put(target, x + px, y + py, c)
        }
    }

    /**
     * Dipinge [f] con il centro in ([cx], [cy]), rimpicciolito se è più grande di [room] (contano solo i pixel
     * disegnati); [faint]: mescolato al fondo della casella, per i posti fissi vuoti.
     */
    private fun paintFitted(target: FrameBuffer, f: FramePixels, cx: Int, cy: Int, room: Int, faint: Boolean) {
        var x0 = f.width
        var y0 = f.height
        var x1 = -1
        var y1 = -1
        for (y in 0 until f.height) for (x in 0 until f.width) {
            if (f.argb[y * f.width + x] ushr 24 != 0) {
                x0 = minOf(x0, x); y0 = minOf(y0, y); x1 = maxOf(x1, x); y1 = maxOf(y1, y)
            }
        }
        if (x1 < 0) return
        val w = x1 - x0 + 1
        val h = y1 - y0 + 1
        val scale = minOf(room.toFloat() / maxOf(w, h), 1f)
        val dw = maxOf(1, kotlin.math.round(w * scale).toInt())
        val dh = maxOf(1, kotlin.math.round(h * scale).toInt())
        val left = cx - dw / 2
        val top = cy - dh / 2
        for (dy in 0 until dh) for (dx in 0 until dw) {
            val sx = x0 + (dx / scale).toInt()
            val sy = y0 + (dy / scale).toInt()
            if (sx > x1 || sy > y1) continue
            val c = f.argb[sy * f.width + sx]
            if (c ushr 24 == 0) continue
            put(target, left + dx, top + dy, if (faint) blend(c, SLOT_FACE) else c)
        }
    }

    private fun blend(a: Int, b: Int): Int {
        fun ch(sh: Int) = (((a ushr sh) and 0xFF) * 6 + ((b ushr sh) and 0xFF) * 4) / 10
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    private fun put(target: FrameBuffer, x: Int, y: Int, argb: Int) {
        if (x in 0 until target.width && y in 0 until target.height) target.argb[y * target.width + x] = argb
    }
}
