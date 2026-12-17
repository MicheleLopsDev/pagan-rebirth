package io.github.michelelopsdev.paganrebirth.engine.render

import kotlin.math.abs

/**
 * La levigatura dei pixel (filtro xBR di Hyllian, al doppio): guarda i 5x5 pixel intorno a ogni pixel, trova i
 * bordi che ci passano e riempie i quattro pixel nuovi in modo che gli scalini dei bordi storti diventino linee,
 * mentre bordi dritti e zone piatte restano netti come erano.
 *
 * Porting di `src/xbr.rs` di PaganRebuild (scareglow23, GPL-3.0-or-later, attraverso il fork PaganRebuildIItalian),
 * senza i thread e senza la maschera dei pixel lasciati netti (docs/29-sessione-18-filtri-grafici.md). Il risultato è
 * uguale pixel per pixel a quello del Rust (XbrTest).
 *
 * Per velocità, quello che serve a più pixel si calcola una volta per immagine: le differenze di colore tra vicini e,
 * per ogni quadrato di 2x2 pixel, quanto cambiano i colori lungo le sue due diagonali. I buffer restano da
 * un'immagine all'altra (un oggetto per chi disegna, non da usare da due thread insieme).
 *
 * [parts] e [inBands] dividono il lavoro a bande: `inBands(n, job)` chiama `job(0)`..`job(n-1)`, anche insieme su più
 * core (sul PC, `jvmBands`); normalmente una banda dopo l'altra.
 */
class Xbr(
    private val parts: Int = 1,
    private val inBands: (Int, (Int) -> Unit) -> Unit = { n, job -> for (k in 0 until n) job(k) },
) {
    private var size = -1
    private var cols = IntArray(0)
    private var ys = IntArray(0)
    private var us = IntArray(0)
    private var vs = IntArray(0)
    private var right = IntArray(0)
    private var down = IntArray(0)
    private var downRight = IntArray(0)
    private var downLeft = IntArray(0)
    private var slash = IntArray(0)
    private var backslash = IntArray(0)
    private var pw = 0

    /** Leviga [src] (`w` x `h`, colori ARGB) in [dst] grande il doppio (`2w` x `2h`). */
    fun scale2x(src: IntArray, w: Int, h: Int, dst: IntArray) {
        require(w > 0 && h > 0 && src.size >= w * h && dst.size >= 4 * w * h)
        pw = w + 4
        val n = pw * (h + 4)
        if (n != size) {
            size = n
            cols = IntArray(n); ys = IntArray(n); us = IntArray(n); vs = IntArray(n)
            right = IntArray(n); down = IntArray(n); downRight = IntArray(n); downLeft = IntArray(n)
            slash = IntArray(n); backslash = IntArray(n)
        }
        // 1. l'immagine con un bordo di due pixel tutto intorno (il bordo ripetuto) e il suo YUV
        for (r in 0 until h + 4) {
            val sy = (r - 2).coerceIn(0, h - 1)
            val row = r * pw
            for (x in 0 until pw) cols[row + x] = src[sy * w + (x - 2).coerceIn(0, w - 1)]
        }
        var last = 0
        var lastSet = false
        var ly = 0; var lu = 0; var lv = 0
        for (k in 0 until n) {
            val c = cols[k]
            if (!lastSet || c != last) {
                last = c; lastSet = true
                val r = (c shr 16) and 0xFF; val g = (c shr 8) and 0xFF; val b = c and 0xFF
                ly = (299 * r + 587 * g + 114 * b) / 1000
                lu = (-169 * r - 331 * g + 500 * b) / 1000
                lv = (500 * r - 419 * g - 81 * b) / 1000
            }
            ys[k] = ly; us[k] = lu; vs[k] = lv
        }
        // 2. le differenze tra vicini (fuori dalla griglia: 0)
        val chunk = (n + parts - 1) / parts
        inBands(parts) { part -> for (k in part * chunk until minOf(n, (part + 1) * chunk)) {
            right[k] = if (k + 1 < n) df(k, k + 1) else 0
            down[k] = if (k + pw < n) df(k, k + pw) else 0
            downRight[k] = if (k + pw + 1 < n) df(k, k + pw + 1) else 0
            downLeft[k] = if (k + pw - 1 < n) df(k, k + pw - 1) else 0
        } }
        // 3. per quadrato di 2x2 (E F H I, per E): il cambio lungo le sue due diagonali, con i vicini paralleli
        inBands(parts) { part -> for (e in part * chunk until minOf(n, (part + 1) * chunk)) {
            if (e < 2 * pw + 1 || e + 2 * pw + 2 >= n) continue
            val f = e + 1; val hh = e + pw
            val i = hh + 1; val b = e - pw; val d = e - 1
            val c = b + 1; val g = hh - 1
            val h5 = hh + pw; val f4 = f + 1; val i4 = i + 1; val i5 = i + pw
            slash[e] = d(e, c) + d(e, g) + d(i, h5) + d(i, f4) + (d(hh, f) shl 2)
            backslash[e] = d(hh, d) + d(hh, i5) + d(f, i4) + d(f, b) + (d(e, i) shl 2)
        } }
        // 4. i pixel nuovi
        val row = 2 * w
        val band = (h + parts - 1) / parts
        inBands(parts) { part ->
            val out = IntArray(4)
            for (y in part * band until minOf(h, (part + 1) * band)) for (x in 0 until w) {
                fourPixels((y + 2) * pw + x + 2, out)
                val o = 2 * y * row + 2 * x
                dst[o] = out[0]
                dst[o + 1] = out[1]
                dst[o + row] = out[2]
                dst[o + row + 1] = out[3]
            }
        }
    }

    /** Quanto sono diversi due colori a vedersi. */
    private fun df(a: Int, b: Int): Int =
        48 * abs(ys[a] - ys[b]) + 7 * abs(us[a] - us[b]) + 6 * abs(vs[a] - vs[b])

    /** I due colori sembrano uguali? */
    private fun eq(a: Int, b: Int): Boolean =
        abs(ys[a] - ys[b]) <= 48 && abs(us[a] - us[b]) <= 7 && abs(vs[a] - vs[b]) <= 6

    /** La differenza tra due posti della griglia, dalle tabelle quando sono vicini. */
    private fun d(a: Int, b: Int): Int {
        val lo = minOf(a, b)
        return when (maxOf(a, b) - lo) {
            1 -> right[lo]
            pw -> down[lo]
            pw + 1 -> downRight[lo]
            pw - 1 -> downLeft[lo]
            else -> df(a, b)
        }
    }

    /** I quattro pixel nuovi del pixel `e` (in alto a sinistra, in alto a destra, in basso a sinistra, in basso a destra). */
    private fun fourPixels(e: Int, out: IntArray) {
        val ce = cols[e]
        out.fill(ce)
        val b = e - pw; val d = e - 1; val f = e + 1; val hh = e + pw
        val cb = cols[b]; val cd = cols[d]; val cf = cols[f]; val ch = cols[hh]
        // Ogni angolo chiede prima se il pixel è diverso da tutti e due i vicini da quel lato; spesso no.
        val flat = (ce == ch || ce == cf) && (ce == cf || ce == cb) && (ce == cb || ce == cd) && (ce == cd || ce == ch)
        if (flat) return
        val a = b - 1; val c = b + 1; val g = hh - 1; val i = hh + 1
        val a0 = a - 1; val c1 = c - pw; val g5 = g + pw; val i4 = i + 1
        val a1 = a - pw; val c4 = c + 1; val g0 = g - 1; val i5 = i + pw
        val er = right[e]; val el = right[d]; val eu = down[b]; val ed = down[e]
        corner(slash[e], backslash[e], er, ed, e, i, hh, f, g, c, d, b, i4, i5, out, 1, 2, 3)
        corner(backslash[b], slash[b], eu, er, e, c, f, b, i, a, hh, d, c1, c4, out, 0, 3, 1)
        corner(slash[a], backslash[a], el, eu, e, a, b, d, c, g, f, hh, a0, a1, out, 2, 1, 0)
        corner(backslash[d], slash[d], ed, el, e, g, d, hh, a, i, b, f, g5, g0, out, 3, 0, 2)
    }

    /**
     * Un angolo dei quattro pixel nuovi (quello in basso a destra come scritto; gli altri passando i vicini girati).
     * I vicini, come nel disegno del Rust:
     * ```
     *        A1 B1 C1
     *     A0 A  B  C  C4
     *     D0 D  E  F  F4
     *     G0 G  H  I  I4
     *        G5 H5 I5
     * ```
     * `ee` e `ii` sono i cambi lungo e attraverso la diagonale E-I del quadrato E F H I, `ef` ed `eh` le differenze
     * E-F ed E-H; `n1`..`n3` i pixel nuovi che questo angolo può cambiare.
     */
    private fun corner(
        ee: Int, ii: Int, ef: Int, eh: Int, e: Int, i: Int, h: Int, f: Int, g: Int, c: Int, d: Int, b: Int,
        i4: Int, i5: Int, out: IntArray, n1: Int, n2: Int, n3: Int,
    ) {
        val col = cols
        if (ee > ii || col[e] == col[h] || col[e] == col[f]) return
        val px = if (ef <= eh) col[f] else col[h]
        val shape = (!eq(f, b) && !eq(h, d)) || (eq(e, i) && !eq(f, i4) && !eq(h, i5)) || eq(e, g) || eq(e, c)
        if (ee < ii && shape) {
            val ke = d(f, g)
            val ki = d(h, c)
            val ex2 = col[e] != col[c] && col[b] != col[c]
            val ex3 = col[e] != col[g] && col[d] != col[g]
            val shallow = (ke shl 1) <= ki && ex3
            val steep = ke >= (ki shl 1) && ex2
            when {
                shallow && steep -> {
                    out[n3] = blend(out[n3], px, 224)
                    out[n2] = blend(out[n2], px, 64)
                    out[n1] = out[n2]
                }
                shallow -> {
                    out[n3] = blend(out[n3], px, 192)
                    out[n2] = blend(out[n2], px, 64)
                }
                steep -> {
                    out[n3] = blend(out[n3], px, 192)
                    out[n1] = blend(out[n1], px, 64)
                }
                else -> out[n3] = blend(out[n3], px, 128)
            }
        } else {
            out[n3] = blend(out[n3], px, 64)
        }
    }

    private companion object {
        /** `dst` spostato verso `src` di `k`/256 (l'alfa resta quello di `dst`). */
        fun blend(dst: Int, src: Int, k: Int): Int {
            fun ch(s: Int): Int {
                val dv = (dst ushr s) and 0xFF
                val cv = (src ushr s) and 0xFF
                return ((dv * (256 - k) + cv * k) shr 8) shl s
            }
            return (dst and 0xFF000000.toInt()) or ch(16) or ch(8) or ch(0)
        }
    }
}
