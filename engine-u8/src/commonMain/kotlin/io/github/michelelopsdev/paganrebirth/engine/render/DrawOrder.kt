// Porting di original, before, below e Painter::sort di crates/u8render/src/painter.rs.
package io.github.michelelopsdev.paganrebirth.engine.render

/**
 * Chi copre chi: l'ordine in cui si disegnano gli oggetti, dal primo (dietro) all'ultimo (davanti).
 * Prima si chiede la regola del gioco originale (DLASM.ASM, DL_ItemNode::compare); se non dà una
 * risposta coerente nei due versi, decide la regola di ScummVM (SortItem::below).
 */
object DrawOrder {
    /** Cella della griglia sullo schermo che limita i confronti ai vicini, in pixel del gioco. */
    private const val SORT_CELL = 64

    /**
     * La regola del gioco originale: true se [a] va sopra [b], false sotto, null se non lo dice.
     * Separati, a meno che i contorni si sovrappongano lungo x - z, y - z e x - y (toccarsi è essere separati);
     * poi chiaramente separati in x, in y, in z; poi il tipo segnato per andare sopra; poi la profondità maggiore.
     */
    fun original(a: SortBox, b: SortBox): Boolean? {
        val (ax, ay, az, axd, ayd, azd) = a.q
        val (bx, by, bz, bxd, byd, bzd) = b.q
        fun apart(a0: Int, a1: Int, b0: Int, b1: Int) = a0 >= b1 || a1 <= b0
        if (apart(ax - az - axd - azd, ax - az, bx - bz - bxd - bzd, bx - bz) ||
            apart(ay - az - ayd - azd, ay - az, by - bz - byd - bzd, by - bz) ||
            apart(ax - axd - ay, ax - ay + ayd, bx - bxd - by, bx - by + byd)
        ) {
            return null
        }
        if (ax - axd >= bx) return true
        if (ax <= bx - bxd) return false
        if (ay - ayd >= by) return true
        if (ay <= by - byd) return false
        if (az >= bz + bzd && az + azd > bz) return true
        if (az + azd <= bz && az < bz + bzd) return false
        if (a.over != b.over) return a.over
        val da = ax - axd + ay - ayd + 2 * az
        val db = bx - bxd + by - byd + 2 * bz
        return if (da != db) da > db else null
    }

    /**
     * Si disegna [a] prima di [b]? La regola originale quando risponde in modo coerente nei due versi
     * (uno sopra, l'altro sotto); altrimenti i contorni devono sovrapporsi e decide [below].
     */
    fun before(a: SortBox, b: SortBox): Boolean {
        val ab = original(a, b)
        val ba = original(b, a)
        return when {
            ab == false && ba == true -> true
            ab == true && ba == false -> false
            else -> b.overlaps(a) && below(a, b)
        }
    }

    /**
     * Si disegna [a] prima (dietro) di [b], sapendo che si sovrappongono sullo schermo? SortItem::below di
     * ScummVM per U8: chiaramente separati in z, y o x, poi le cose piatte, i tetti e il resto per tipo e posizione.
     */
    fun below(a: SortBox, b: SortBox): Boolean {
        // Chiaramente separati in z.
        if (a.flat && b.flat) {
            if (a.z != b.z) return a.z < b.z
        } else {
            if (a.zTop <= b.z) return true
            if (a.z >= b.zTop) return false
        }
        // Chiaramente separati in y.
        val yFlatA = a.yFar == a.y
        val yFlatB = b.yFar == b.y
        if (yFlatA && yFlatB) {
            if (a.y / 32 != b.y / 32) return a.y < b.y
        } else {
            if (a.y <= b.yFar) return true
            if (a.yFar >= b.y) return false
        }
        // Chiaramente separati in x.
        val xFlatA = a.xLeft == a.x
        val xFlatB = b.xLeft == b.x
        if (xFlatA && xFlatB) {
            if (a.x / 32 != b.x / 32) return a.x < b.x
        } else {
            if (a.x <= b.xLeft) return true
            if (a.xLeft >= b.x) return false
        }
        // In z, con 8 unità di margine.
        if (a.zTop - 8 <= b.z && a.z < b.zTop - 8) return true
        if (a.z >= b.zTop - 8 && a.zTop - 8 > b.z) return false
        // Piatto in y contro non piatto.
        if (yFlatA != yFlatB) {
            if (a.y / 32 <= b.yFar / 32) return true
            if (a.yFar / 32 >= b.y / 32) return false
            val ca = (a.yFar / 32 + a.y / 32) / 2
            val cb = (b.yFar / 32 + b.y / 32) / 2
            if (ca != cb) return ca < cb
        }
        // Piatto in x contro non piatto.
        if (xFlatA != xFlatB) {
            if (a.x / 32 <= b.xLeft / 32) return true
            if (a.xLeft / 32 >= b.x / 32) return false
            val ca = (a.xLeft / 32 + a.x / 32) / 2
            val cb = (b.xLeft / 32 + b.x / 32) / 2
            if (ca != cb) return ca < cb
        }
        // Cose piatte (in z).
        if (a.flat || b.flat) {
            if (a.z != b.z) return a.z < b.z
            // Prima: le piatte, poi le opache, le ferme, quelle con DRAW, le solide, le occludenti, i grandi quadrati.
            val pairs = listOf(
                a.flat to b.flat,
                !a.trans to !b.trans,
                !a.anim to !b.anim,
                a.draw to b.draw,
                a.solid to b.solid,
                a.occl to b.occl,
                a.bigSquare to b.bigSquare,
            )
            for ((p, q) in pairs) if (p != q) return p
        }
        if (a.x == b.x && a.y == b.y && a.trans != b.trans) return !a.trans
        // Il tipo segnato per andare sopra (tappeti, pentacoli, tende) va sopra quello che non lo è.
        if (a.over != b.over) return b.over
        // La terra prima del tetto; i tetti prima.
        if (a.land && b.land && a.roof != b.roof) return !a.roof
        if (a.roof != b.roof) return a.roof
        if (a.z != b.z) return a.z < b.z
        // Due cose piatte in y sullo stesso piano (quadri affiancati su un muro): il DOS disegna per ultima
        // la più vicina, con la x maggiore, quindi passano all'ordine per x + y qui sotto.
        val samePlane = yFlatA && yFlatB && a.y == b.y
        if (!samePlane && (xFlatA || xFlatB || yFlatA || yFlatB)) {
            // Prima quella più a destra sullo schermo; poi quella più in alto.
            if (a.sxLeft != b.sxLeft) return a.sxLeft > b.sxLeft
            if (a.syBot != b.syBot) return a.syBot < b.syBot
        }
        return compareKeys(a, b) < 0
    }

    private fun compareKeys(a: SortBox, b: SortBox): Int =
        compareValuesBy(a, b, { it.x + it.y }, { it.xLeft + it.yFar }, { it.y }, { it.x }, { it.shape }, { it.frame })

    /**
     * L'ordine di disegno di [boxes], con i rettangoli degli sprite in [rects] (stessa posizione):
     * gli indici di [boxes], dal primo da disegnare all'ultimo. Prima un ordine stabile (i più bassi
     * prima, le cose piatte prima delle altre alla stessa altezza), poi una visita in profondità:
     * tutto ciò che sta sotto un oggetto si disegna prima di lui. I cicli si spezzano senza bloccarsi.
     */
    fun order(boxes: List<SortBox>, rects: List<ScreenRect>): List<Int> {
        require(boxes.size == rects.size) { "una scatola per rettangolo" }
        val vis = boxes.indices.sortedWith(
            compareBy<Int>({ boxes[it].z }, { boxes[it].zTop != boxes[it].z }, { boxes[it].x + boxes[it].y }, { it }),
        )
        val grid = HashMap<Long, MutableList<Int>>()
        vis.forEachIndexed { k, i -> forEachCell(rects[i]) { cell -> grid.getOrPut(cell) { mutableListOf() } += k } }
        val state = ByteArray(vis.size)
        val result = ArrayList<Int>(vis.size)
        val stack = ArrayList<Long>()
        for (root in vis.indices) {
            stack += entry(root, false)
            while (stack.isNotEmpty()) {
                val top = stack.removeAt(stack.size - 1)
                val k = (top shr 1).toInt()
                if (top and 1L == 1L) {
                    state[k] = 2
                    result += vis[k]
                    continue
                }
                if (state[k] != 0.toByte()) continue
                state[k] = 1
                stack += entry(k, true)
                val me = boxes[vis[k]]
                val myRect = rects[vis[k]]
                val deps = ArrayList<Int>()
                forEachCell(myRect) { cell ->
                    grid[cell]?.forEach { j ->
                        if (j != k && state[j] == 0.toByte() && myRect.overlaps(rects[vis[j]]) && before(boxes[vis[j]], me)) deps += j
                    }
                }
                deps.sort()
                for (j in deps.distinct().asReversed()) stack += entry(j, false)
            }
        }
        return result
    }

    private fun entry(k: Int, done: Boolean): Long = (k.toLong() shl 1) or (if (done) 1L else 0L)

    private inline fun forEachCell(r: ScreenRect, action: (Long) -> Unit) {
        val x0 = r.x.floorDiv(SORT_CELL)
        val y0 = r.y.floorDiv(SORT_CELL)
        val x1 = r.right.floorDiv(SORT_CELL)
        val y1 = r.bottom.floorDiv(SORT_CELL)
        for (cx in x0..x1) for (cy in y0..y1) action((cx.toLong() shl 32) or (cy.toLong() and 0xFFFFFFFFL))
    }

    private operator fun IntArray.component6() = this[5]
}
