// Porting di crates/u8view/src/credits.rs del fork.
package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.GameFont
import io.github.michelelopsdev.paganrebirth.engine.render.TextPainter

/**
 * I titoli di coda e le citazioni (dal menu): il testo già decodificato (credits.txt, quotes.txt) che sale su uno
 * schermo nero di 320 x 200 sotto il titolo della sua parte e una riga rossa, come CreditsGump dell'originale: i nomi in
 * giallo, i ruoli in rosso, centrati; chi dice le citazioni rientrato; le righe vuote 48 pixel; le serie di `&` una
 * riga rossa corta; una parte nuova fa una pausa prima che il suo titolo prenda il posto del vecchio.
 */
class CreditsRoll(val kind: Kind, lines: List<String>, fonts: (Int) -> GameFont?) {

    /** Quale elenco: i titoli di coda (paragrafi vicini) o le citazioni (distanziate), con il loro brano di MUSIC.FLX. */
    enum class Kind(val file: String, val song: Int, val paragraphGap: Int) {
        CREDITS("credits.txt", 51, 24),
        QUOTES("quotes.txt", 113, 80),
    }

    private sealed interface Mark {
        class Text(val image: FrameBuffer, val x: Int) : Mark
        class Rule(val x: Int, val width: Int) : Mark
    }

    /** Quello che c'è, alle altezze dalla cima del rotolo; i titoli delle parti e da dove prendono il posto. */
    private val marks = mutableListOf<Pair<Int, Mark>>()
    private val titles = mutableListOf<Pair<Int, FrameBuffer>>()
    private val height: Int
    private var offset = 0f
    private var linger = 0f

    init {
        val red = fonts(RED_FONT)
        val yellow = fonts(YELLOW_FONT)
        var y = 0
        for (line in lines.map { it.trimEnd('\r') }.filter { it.isNotEmpty() }) {
            if (line.startsWith('+')) {
                val title = line.substring(1).substringBefore('*')
                val image = red?.let { it.render(it.typeset(title, TITLE_W).first, centre = true) } ?: continue
                if (titles.isNotEmpty()) {
                    titles += y to image
                    y += SECTION_GAP
                } else {
                    titles += 0 to image
                }
                continue
            }
            var font = red
            var centred = false
            var indent = 0
            var rest = line
            while (true) {
                val marked = rest.firstOrNull()?.takeIf { it in "+&}~@" }
                if (marked != null) {
                    rest = rest.substring(1)
                    when (marked) {
                        '&' -> { font = yellow; centred = true; indent = 0 }
                        '}' -> { font = red; centred = true; indent = 0 }
                        '~' -> { font = yellow; centred = false; indent = 32 }
                        else -> Unit // '@': la fine
                    }
                }
                val star = rest.indexOf('*')
                val part = if (star >= 0) rest.substring(0, star) else rest
                val more = if (star >= 0) rest.substring(star + 1) else null
                when {
                    marked == null && part.isEmpty() -> y += BLANK
                    part.startsWith('&') -> {
                        val w = minOf(part.length * 8, 192)
                        marks += (y + 3) to Mark.Rule(SCROLL_W / 2 - w / 2, w)
                        y += 7
                    }
                    part.isNotEmpty() && font != null -> {
                        val wrapped = font.typeset(part, SCROLL_W - indent).first
                        val image = font.render(wrapped, centre = centred)
                        val x = if (centred) (SCROLL_W - image.width) / 2 else indent
                        marks += y to Mark.Text(image, x)
                        y += image.height
                    }
                }
                if (more.isNullOrEmpty()) break
                rest = more
            }
            y += kind.paragraphGap
        }
        height = y
    }

    /** Va avanti di [dt] secondi. True quando è passato tutto (e si è fermato un po'): si chiude. */
    fun tick(dt: Float): Boolean {
        if (offset < height) {
            offset += SPEED * dt
            return false
        }
        linger += dt
        return linger >= LINGER
    }

    /** Disegna lo schermo intero, al centro di [target]. */
    fun draw(target: FrameBuffer) {
        target.argb.fill(BLACK)
        val ox = (target.width - 320) / 2
        val oy = (target.height - 200) / 2
        val top = oy + SCROLL_Y
        // Il rotolo comincia sotto la finestra e sale attraverso.
        for ((y, m) in marks) {
            val sy = top + SCROLL_H + y - offset.toInt()
            if (sy > oy + 200 || sy < top - 64) continue
            when (m) {
                is Mark.Text -> TextPainter.draw(target, m.image, ox + SCROLL_X + m.x, sy)
                is Mark.Rule -> block(target, ox + SCROLL_X + m.x, sy, m.width, 1, RULE)
            }
        }
        // Nero sopra e sotto la finestra, poi il titolo e la sua riga.
        block(target, 0, 0, target.width, top, BLACK)
        block(target, 0, oy + 200, target.width, target.height, BLACK)
        val shown = offset.toInt() - SCROLL_H
        titles.lastOrNull { it.first <= maxOf(shown, 0) }?.second?.let { title ->
            TextPainter.draw(target, title, ox + TITLE_X + (TITLE_W - title.width) / 2, oy + TITLE_Y - title.height)
        }
        block(target, ox + TITLE_X, oy + 41, TITLE_W, 1, RULE)
    }

    private fun block(target: FrameBuffer, x: Int, y: Int, w: Int, h: Int, colour: Int) {
        for (py in maxOf(0, y) until minOf(target.height, y + h)) for (px in maxOf(0, x) until minOf(target.width, x + w)) {
            target.argb[py * target.width + px] = colour
        }
    }

    /** L'altezza di tutto il rotolo (per i test). */
    val length: Int get() = height

    companion object {
        private const val RED_FONT = 6
        private const val YELLOW_FONT = 8

        /** La finestra che scorre dentro lo schermo di 320 x 200, e il titolo sopra. */
        private const val SCROLL_X = 32
        private const val SCROLL_Y = 44
        private const val SCROLL_W = 256
        private const val SCROLL_H = 156
        private const val TITLE_X = 64
        private const val TITLE_Y = 34
        private const val TITLE_W = 192
        private val RULE = 0xFFD43030.toInt()
        private const val BLACK = 0xFF000000.toInt()

        /** Velocità (pixel al secondo) e pausa prima di chiudere; spazio di una riga vuota e di una parte nuova. */
        private const val SPEED = 15f
        const val LINGER = 4f
        private const val BLANK = 48
        private const val SECTION_GAP = 160
    }
}
