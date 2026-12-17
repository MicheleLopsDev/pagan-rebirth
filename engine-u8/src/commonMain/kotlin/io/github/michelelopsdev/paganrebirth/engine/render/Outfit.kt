// Porting di src/outfit.rs di PaganRebuild (scareglow23, GPL-3.0-or-later): l'armatura, l'elmo e il bagliore sull'Avatar.
package io.github.michelelopsdev.paganrebirth.engine.render

/**
 * Un fotogramma in indici della palette (docs/46): [px] riga per riga, [Outfit.TRANSPARENT] dove non c'è niente.
 * [xoff] e [yoff] come negli atlanti.
 */
class IndexFrame(val width: Int, val height: Int, val xoff: Int, val yoff: Int, val px: IntArray)

/** Com'è la tunica: l'armatura (o il vestito) indossata. */
sealed interface Look {
    /** Niente armatura: come l'originale. */
    data object Plain : Look

    /** Uno dei vestiti (il suo numero fra loro, 0..12). */
    data class Cloth(val n: Int) : Look
    data object Leather : Look
    data object Chain : Look
    data object Plate : Look

    /** L'armatura magica che sembra maglia d'argento. */
    data object SilverMail : Look

    /** L'armatura magica a piastre di bronzo. */
    data object Bronze : Look
}

/** L'elmo indossato. L'Avatar è disegnato sempre con il grande elmo chiuso di ferro; gli altri ne cambiano i colori. */
enum class Helm { PLAIN, COIF, CAP, DARK, CREST, WINGED }

/** I pezzi magici indossati, che brillano al bordo. */
data class Glow(val head: Boolean = false, val body: Boolean = false, val arms: Boolean = false, val legs: Boolean = false) {
    fun any() = head || body || arms || legs
}

object Outfit {
    /** Le immagini dell'Avatar. */
    const val AVATAR_SHAPE = 1

    /** I vestiti: camicie, tuniche e simili, due fotogrammi ciascuno (a terra, indossato nella finestra). */
    const val CLOTHES_SHAPE = 823

    /** Un pixel vuoto in un [IndexFrame]. */
    const val TRANSPARENT = -1

    /** La scala rossa della palette (da chiaro a scuro): la tunica. */
    private val TUNIC = 32..47
    private val GREY = 16..31
    private val BROWN = 208..223
    private val STEEL = 240..254
    private val BRONZE = 162..174

    /** L'oro delle spalline e dei bracciali. */
    private val LIMB_GOLD = 162..174

    /** L'arancione della cresta, da chiaro a scuro. */
    private val CREST = 229..234

    /** La scala grigia: l'elmo dell'Avatar, ma anche le gambe. */
    private val HEAD = 16..31

    /** Il blu del bagliore delle cose magiche (le loro immagini lo hanno al bordo). */
    const val GLOW = 138

    /** Com'è un'armatura del corpo (shape, fotogramma), come la mostrano le cose del gioco. */
    fun lookOf(shape: Int, frame: Int): Look = when {
        shape == 523 && frame / 2 == 0 -> Look.Plate
        shape == 523 && frame / 2 == 1 -> Look.Chain
        shape == 523 && frame / 2 == 2 -> Look.Leather
        shape == 64 -> Look.SilverMail
        shape == 841 -> Look.Bronze
        shape == CLOTHES_SHAPE -> Look.Cloth(frame / 2)
        else -> Look.Plain
    }

    /** Com'è un elmo (shape, fotogramma). */
    fun helmOf(shape: Int, frame: Int): Helm = when {
        shape == 531 && frame / 2 == 1 -> Helm.COIF
        shape == 531 && frame / 2 == 2 -> Helm.CAP
        shape == 531 && frame / 2 == 3 -> Helm.DARK
        shape == 531 && frame / 2 == 4 -> Helm.CREST
        shape == 843 -> Helm.WINGED
        else -> Helm.PLAIN
    }

    /** Il pezzo magico che è una cosa indossata, se lo è: l'elmo alato, maglia d'argento e bronzo, bracciali e gambali. */
    fun addGlow(glow: Glow, shape: Int): Glow = when (shape) {
        843 -> glow.copy(head = true)
        64, 841 -> glow.copy(body = true)
        844 -> glow.copy(arms = true)
        845 -> glow.copy(legs = true)
        else -> glow
    }

    /** È un pixel della tunica nelle immagini originali dell'Avatar? */
    fun isTunic(p: Int) = p in TUNIC

    /** I colori di un vestito dalla sua immagine nella finestra: quelli che ne fanno almeno un cinquantesimo (non il nero). */
    fun clothColours(frames: List<IndexFrame>, n: Int): List<Int> {
        val f = frames.getOrNull(n * 2 + 1) ?: frames.getOrNull(n * 2) ?: return emptyList()
        val count = IntArray(256)
        for (p in f.px) if (p != TRANSPARENT && p != 0) count[p]++
        val total = count.sum().coerceAtLeast(1)
        return (0 until 256).filter { count[it] * 50 >= total }
    }

    /** La luminosità di un colore della palette (il canale più forte). */
    private fun value(c: Int) = maxOf((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)

    /** Per ogni colore della tunica: quello di [colours] di luminosità vicina (per [k]). */
    private fun rampMap(pal: IntArray, colours: List<Int>, k: Float): IntArray = IntArray(16) { n ->
        val i = TUNIC.first + n
        val want = (value(pal[i]) * k).toInt()
        colours.minByOrNull { kotlin.math.abs(value(pal[it]) - want) } ?: i
    }

    /** Un passo più chiaro ([d] < 0) o più scuro dentro una scala. */
    private fun step(i: Int, d: Int, ramp: IntRange) = (i + d).coerceIn(ramp.first, ramp.last)

    /**
     * Le immagini dell'Avatar con la tunica nei colori di [look], l'elmo [helm] e i pezzi magici [glow]. [cloth]: i
     * colori del vestito ([clothColours]); [pal]: i 256 colori ARGB; [fallen]: i fotogrammi di caduta e di rialzarsi.
     */
    fun dress(orig: List<IndexFrame>, look: Look, helm: Helm, glow: Glow, pal: IntArray, cloth: List<Int>, fallen: Set<Int>): List<IndexFrame> {
        val plain = look == Look.Plain || (look is Look.Cloth && cloth.isEmpty())
        val (ramp, k, rings) = if (plain) Triple(TUNIC, 1f, false) else when (look) {
            Look.Plain, is Look.Cloth -> Triple(TUNIC, 1f, false)
            Look.Leather -> Triple(BROWN, 0.8f, false)
            Look.Chain -> Triple(GREY, 0.85f, true)
            Look.Plate -> Triple(STEEL, 1f, false)
            Look.SilverMail -> Triple(STEEL, 1.1f, true)
            Look.Bronze -> Triple(BRONZE, 0.9f, false)
        }
        val colours = if (look is Look.Cloth) cloth else ramp.toList()
        val map = rampMap(pal, colours, k)
        return orig.mapIndexed { i, f ->
            val out = f.px.copyOf()
            putOnHelm(out, f, i, helm, pal, fallen)
            if (!plain) {
                for (row in 0 until f.height) for (col in 0 until f.width) {
                    val at = row * f.width + col
                    val p = out[at]
                    if (p == TRANSPARENT || p !in TUNIC) continue
                    var c = map[p - TUNIC.first]
                    if (rings) {
                        // (Anellini: un punto scuro ogni pochi pixel, uno chiaro accanto, spostati da riga a riga.)
                        when ((col + 2 * row).mod(4)) {
                            0 -> c = step(c, 2, ramp)
                            1 -> c = step(c, -1, ramp)
                        }
                    } else if (look == Look.Plate || look == Look.Bronze) {
                        // (Lucidato: le parti chiare ancora un po' più chiare.)
                        if (c <= ramp.first + 5) c = step(c, -1, ramp)
                    }
                    out[at] = c
                }
            }
            glowOutline(IndexFrame(f.width, f.height, f.xoff, f.yoff, out), f, i, glow, fallen)
        }
    }

    /**
     * Fa brillare i pezzi magici: una linea blu un pixel fuori dalla figura (il suo bordo nero resta), dove c'è un pezzo
     * fino a due pixel. L'immagine cresce di un pixel per lato. Le braccia sono il grigio e l'oro sopra l'orlo della
     * tunica, le gambe il grigio da lì in giù.
     */
    private fun glowOutline(out: IndexFrame, f: IndexFrame, frame: Int, glow: Glow, fallen: Set<Int>): IndexFrame {
        if (!glow.any()) return out
        val w = f.width
        val h = f.height
        val head = headPixels(f, frame, fallen)?.toHashSet() ?: emptySet()
        val hem = (h - 1 downTo 0).firstOrNull { y -> (0 until w).any { x -> f.px[y * w + x] in TUNIC } }?.let { it - 2 }
        fun pixel(x: Int, y: Int): Int? = if (x >= 0 && y >= 0 && x < w && y < h) f.px[y * w + x] else null
        fun solid(x: Int, y: Int) = pixel(x, y).let { it != null && it != TRANSPARENT }
        fun glows(x: Int, y: Int): Boolean {
            val c = pixel(x, y) ?: return false
            if (y * w + x in head) return glow.head
            if (c in TUNIC) return glow.body
            if (hem == null) return false
            val low = y >= hem
            return (glow.legs && low && c in GREY) || (glow.arms && !low && (c in GREY || c in LIMB_GOLD))
        }
        fun nearPiece(x: Int, y: Int) = (-2..2).any { dy -> (-2..2).any { dx -> glows(x + dx, y + dy) } }
        fun touches(x: Int, y: Int) = solid(x - 1, y) || solid(x + 1, y) || solid(x, y - 1) || solid(x, y + 1)
        val nw = w + 2
        val nh = h + 2
        val px = IntArray(nw * nh) { TRANSPARENT }
        for (y in -1..h) for (x in -1..w) {
            val at = (y + 1) * nw + x + 1
            if (solid(x, y)) px[at] = out.px[y * w + x] else if (touches(x, y) && nearPiece(x, y)) px[at] = GLOW
        }
        return IndexFrame(nw, nh, out.xoff + 1, out.yoff + 1, px)
    }

    /** Ricolora la testa in [out] (copia dell'immagine originale [f]). */
    private fun putOnHelm(out: IntArray, f: IndexFrame, frame: Int, helm: Helm, pal: IntArray, fallen: Set<Int>) {
        if (helm == Helm.PLAIN) return
        val head = headPixels(f, frame, fallen) ?: return
        val w = f.width
        fun near(ramp: IntRange, i: Int, k: Float): Int {
            val want = (value(pal[i]) * k).toInt()
            return ramp.minByOrNull { kotlin.math.abs(value(pal[it]) - want) } ?: i
        }
        // (Il pixel più alto della testa in ogni colonna, per la cresta.)
        val colTop = IntArray(w) { Int.MAX_VALUE }
        for (p in head) colTop[p % w] = minOf(colTop[p % w], p / w)
        for (p in head) {
            val x = p % w
            val y = p / w
            val i = f.px[p]
            out[p] = when (helm) {
                Helm.PLAIN -> i
                Helm.COIF -> {
                    val c = near(GREY, i, 1.6f)
                    when ((x + 2 * y) % 4) {
                        0 -> step(c, 2, GREY)
                        1 -> step(c, -1, GREY)
                        else -> c
                    }
                }
                Helm.CAP -> near(STEEL, i, 1.7f)
                Helm.DARK -> near(GREY, i, 0.6f)
                Helm.CREST -> if (y < colTop[x] + 2) near(CREST, i, 3f) else near(GREY, i, 0.6f)
                Helm.WINGED -> near(STEEL, i, 1.6f)
            }
        }
    }

    /**
     * I pixel della testa dell'Avatar (il suo elmo chiuso) in una sua immagine, come indici nei pixel: la macchia grigia
     * più alta, per quanto sta sopra la tunica. Null dove non è chiaro. Se non si trova, un secondo sguardo (chinato, o
     * con le braccia alzate), ma non nei fotogrammi di caduta e di rialzarsi ([fallen]): lì una gamba tesa sembra una testa.
     */
    fun headPixels(f: IndexFrame, frame: Int, fallen: Set<Int>): List<Int>? =
        findHead(f, false) ?: if (frame in fallen) null else findHead(f, true)

    private fun findHead(f: IndexFrame, secondLook: Boolean): List<Int>? {
        val w = f.width
        val h = f.height
        fun at(x: Int, y: Int) = f.px[y * w + x]
        val tunicTop = (0 until h).firstOrNull { y -> (0 until w).any { x -> at(x, y) in TUNIC } } ?: return null
        val tunicBottom = (h - 1 downTo 0).firstOrNull { y -> (0 until w).any { x -> at(x, y) in TUNIC } } ?: return null
        val colTunic = IntArray(w) { x -> (0 until h).firstOrNull { y -> at(x, y) in TUNIC } ?: h }
        val seen = BooleanArray(w * h)
        val pieces = mutableListOf<List<Int>>()
        for (start in 0 until w * h) {
            if (seen[start] || f.px[start] !in HEAD) continue
            val patch = mutableListOf<Int>()
            val todo = ArrayDeque<Int>()
            todo.addLast(start)
            seen[start] = true
            while (todo.isNotEmpty()) {
                val p = todo.removeLast()
                patch += p
                val x = p % w
                val y = p / w
                for (dy in -1..1) for (dx in -1..1) {
                    if (dx == 0 && dy == 0) continue
                    val nx = x + dx
                    val ny = y + dy
                    if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue
                    val q = ny * w + nx
                    if (!seen[q] && f.px[q] in HEAD) {
                        seen[q] = true
                        todo.addLast(q)
                    }
                }
            }
            // (Da davanti l'elmo tocca il grigio delle braccia sopra il collo: è testa solo quello sopra la tunica.)
            val kept = if (secondLook) {
                patch.filter { it / w < colTunic[it % w] && it / w <= tunicBottom }
            } else {
                patch.filter { it / w < tunicTop }
            }
            if (kept.isNotEmpty()) pieces += kept
        }
        fun bbox(v: List<Int>): IntArray {
            var x0 = Int.MAX_VALUE
            var y0 = Int.MAX_VALUE
            var x1 = 0
            var y1 = 0
            for (p in v) {
                x0 = minOf(x0, p % w); x1 = maxOf(x1, p % w); y0 = minOf(y0, p / w); y1 = maxOf(y1, p / w)
            }
            return if (v.isEmpty()) intArrayOf(0, 0, 0, 0) else intArrayOf(x0, y0, x1, y1)
        }
        // (I pezzi vicini stanno insieme: un braccio davanti all'elmo lo taglia in due.)
        val group = IntArray(pieces.size) { it }
        val boxes = pieces.map { bbox(it) }
        do {
            var changed = false
            for (a in pieces.indices) for (b in pieces.indices) {
                val ba = boxes[a]
                val bb = boxes[b]
                val near = ba[0] <= bb[2] + 2 && bb[0] <= ba[2] + 2 && ba[1] <= bb[3] + 2 && bb[1] <= ba[3] + 2
                if (near && group[a] != group[b]) {
                    val g = minOf(group[a], group[b])
                    group[a] = g
                    group[b] = g
                    changed = true
                }
            }
        } while (changed)
        // (Una testa è compatta: larga quasi quanto alta e ben piena.)
        fun headLike(head: List<Int>): Boolean {
            val b = bbox(head)
            val bw = b[2] - b[0] + 1
            val bh = b[3] - b[1] + 1
            val least = if (secondLook) 7 else 5
            val fill = if (secondLook) 45 else 50
            return head.size in 25..220 && bw >= least && bh >= least && maxOf(bw, bh) <= 16 &&
                maxOf(bw, bh) <= 2 * minOf(bw, bh) && head.size * 100 >= fill * bw * bh
        }
        var best: Pair<Int, List<Int>>? = null
        for (g in pieces.indices) {
            val members = pieces.indices.filter { group[it] == g }
            if (members.isEmpty()) continue
            val whole = members.flatMap { pieces[it] }
            val head = if (headLike(whole)) {
                whole
            } else {
                val big = members.maxByOrNull { pieces[it].size } ?: continue
                if (headLike(pieces[big])) {
                    pieces[big]
                } else if (secondLook) {
                    // (Braccia alzate sopra la testa: la parte bassa di un pezzo; un braccio che pende dalla testa
                    // arrampicandosi: la parte alta; dal pezzo più grande.)
                    val bySize = members.sortedByDescending { pieces[it].size }
                    val ends = bySize.asSequence().flatMap { kk ->
                        val bb = bbox(pieces[kk])
                        val top = bb[1]
                        val bottom = bb[3]
                        sequenceOf(pieces[kk].filter { it / w + 12 > bottom }, pieces[kk].filter { it / w < top + 12 })
                    }
                    ends.firstOrNull { headLike(it) } ?: continue
                } else {
                    continue
                }
            }
            val top = bbox(head)[1]
            if (best == null || top < best.first) best = top to head
        }
        return best?.second
    }
}
