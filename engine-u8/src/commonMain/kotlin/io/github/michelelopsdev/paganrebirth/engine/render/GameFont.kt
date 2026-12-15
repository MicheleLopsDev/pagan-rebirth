// Porting di crates/u8data/src/font.rs del fork (Fonts e typeset).
package io.github.michelelopsdev.paganrebirth.engine.render

import io.github.michelelopsdev.paganrebirth.engine.data.GameText

/**
 * Un carattere del gioco (U8FONTS.FLX, estratto in `fonts/NN.png`): il fotogramma N dell'atlante è la lettera con il
 * byte N. [number] serve per lo spazio tra le righe, che l'originale decide per numero di carattere.
 */
class GameFont(val number: Int, private val sheet: SpriteSheet) {

    /** Altezza di una riga: la più alta di alcune lettere di riferimento. */
    val height: Int = REFERENCE.mapNotNull(::glyph).maxOfOrNull { it.height } ?: 12

    /** Altezza come la usa l'originale per impaginare: la lettera più alta. */
    val fullHeight: Int = sheet.frames.maxOfOrNull { it.height } ?: 12

    /** Dove sta la linea di base delle righe: il punto di aggancio più basso. */
    val baseline: Int = sheet.frames.maxOfOrNull { it.yoff } ?: 0

    /** Dalla cima di una riga alla cima della successiva: l'altezza più lo spazio del carattere (u8game.ini, fontleads). */
    val lineSkip: Int = maxOf(1, fullHeight + lead(number))

    private fun glyph(c: Char): SpriteFrame? =
        sheet.frames.getOrNull(GameText.byteOf(c) ?: '?'.code)?.takeIf { it.width > 0 }

    private fun advance(c: Char): Int = glyph(c)?.width ?: glyph('n')?.width ?: 6

    /** Larghezza in pixel di [s]. */
    fun width(s: String): Int = s.sumOf(::advance)

    /**
     * Impagina [text] come l'originale (vedi [typeset]): larghezza [width] (0: nessun limite), altezza [height]
     * (0: nessun limite). Restituisce le righe e quante lettere di [text] hanno preso.
     */
    fun typeset(text: String, width: Int, height: Int = 0, paging: Boolean = false, centre: Boolean = false): Pair<List<String>, Int> =
        typeset(text, ::width, fullHeight, lineSkip, width, height.takeIf { it > 0 }, paging, centre)

    /**
     * Le righe [lines] a [lineSkip] di distanza, a sinistra o centrate in [width] (0: la riga più larga), con i colori
     * del carattere e senza margine. Fonts::render_set del fork.
     */
    fun render(lines: List<String>, width: Int = 0, centre: Boolean = false): FrameBuffer {
        val w = maxOf(1, if (width > 0) width else lines.maxOfOrNull(::width) ?: 0)
        val h = maxOf(0, lineSkip * maxOf(1, lines.size) - lineSkip) + fullHeight
        val image = FrameBuffer(w, h)
        lines.forEachIndexed { li, line ->
            var x = if (centre) maxOf(0, w - width(line)) / 2 else 0
            val top = li * lineSkip + baseline
            for (c in line) {
                sheet.draw(GameText.byteOf(c) ?: '?'.code, x, top, false, image)
                x += advance(c)
            }
        }
        return image
    }

    companion object {
        private val REFERENCE = "AgWy|".toList()

        /** Lo spazio tra le righe dei caratteri dell'originale. */
        fun lead(number: Int): Int = when (number) {
            4, 9, 16 -> 0
            10, 11 -> 4
            else -> -1
        }

        private fun isSpace(c: Char) = c in " \t\n\r%~*^"
        private fun isBreak(c: Char) = c in "\n~*"

        /**
         * Impagina il testo del gioco come l'originale (typesetText di ScummVM con i segni di U8), con un carattere
         * qualsiasi: [width] misura un pezzo di testo. `~` e `*` vanno a capo, `%` è una tabulazione (quattro spazi,
         * tolti all'inizio di una riga centrata), `^` uno spazio; le parole vanno a capo a [maxW] (0: mai), quelle troppo
         * lunghe si spezzano. Le righe sono a [skip] di distanza e alte [lineH]; si ferma quando la prossima non sta in
         * [page] o, con [paging], dopo un `*`. Restituisce le righe e quante lettere di [text] hanno preso.
         */
        fun typeset(
            text: String,
            width: (String) -> Int,
            lineH: Int,
            skip: Int,
            maxW: Int,
            page: Int?,
            paging: Boolean,
            centre: Boolean,
        ): Pair<List<String>, Int> {
            val n = text.length
            val lines = mutableListOf<String>()
            var cur = ""
            var i = 0
            var total = 0
            var breakHere = false
            while (true) {
                if (i == n || breakHere || isBreak(text[i])) {
                    val pageBreak = paging && !breakHere && i < n && text[i] == '*'
                    lines += cur
                    cur = ""
                    total += skip
                    if (i == n) return lines to i
                    if (!breakHere) i++
                    breakHere = false
                    if (pageBreak || (page != null && total + lineH > page)) return lines to i
                    continue
                }
                var next = i
                while (next < n && isSpace(text[next])) next++
                val spaces = StringBuilder()
                while (i < next && !isBreak(text[i])) {
                    val c = text[i]
                    val tab = c == '\t' || c == '%'
                    if (tab && !(cur.isEmpty() && centre)) {
                        spaces.append("    ")
                    } else if (!tab && cur.isNotEmpty()) {
                        spaces.append(' ')
                    }
                    i++
                }
                // A un a capo, o restano solo spazi.
                if (i < next || next == n) continue
                var end = next
                while (end < n && !isSpace(text[end])) end++
                val candidate = cur + spaces + text.substring(next, end)
                if (maxW == 0 || width(candidate) <= maxW) {
                    cur = candidate
                    i = end
                    continue
                }
                if (cur.isEmpty()) {
                    // Una parola più larga della riga: quanto ci sta (almeno una lettera).
                    var k = next + 1
                    while (k < end && width(spaces.toString() + text.substring(next, k + 1)) <= maxW) k++
                    cur = spaces.toString() + text.substring(next, k)
                    i = k
                } else {
                    i = next
                }
                breakHere = true
            }
        }
    }
}
