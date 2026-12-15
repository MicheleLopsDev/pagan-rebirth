package io.github.michelelopsdev.paganrebirth.engine.film

import io.github.michelelopsdev.paganrebirth.engine.data.Palette
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFrame

/**
 * Lo schermo dei filmati: 320 x 200 indici di palette, all'inizio tutti 0. Ogni immagine si disegna sopra
 * la precedente nel suo punto di aggancio (le parti trasparenti lasciano quello che c'era), come SKFPlayer
 * di ScummVM. I colori si danno con la palette del momento, come sullo schermo VGA del DOS e nel fork.
 */
class FilmScreen {
    private val indices = IntArray(WIDTH * HEIGHT)
    var palette: Palette? = null

    fun draw(frame: ShapeFrame) {
        val left = frame.left(flip = false)
        val top = -frame.yoff
        for (y in 0 until frame.height) {
            val sy = top + y
            if (sy !in 0 until HEIGHT) continue
            for (x in 0 until frame.width) {
                val sx = left + x
                if (sx !in 0 until WIDTH || !frame.isOpaque(x, y)) continue
                indices[sy * WIDTH + sx] = frame.index(x, y)
            }
        }
    }

    fun index(x: Int, y: Int): Int = indices[y * WIDTH + x]

    /** I pixel ARGB con la palette del momento; nero senza palette. */
    fun argb(): IntArray {
        val p = palette ?: return IntArray(WIDTH * HEIGHT) { BLACK }
        return IntArray(WIDTH * HEIGHT) { p[indices[it]] or BLACK }
    }

    companion object {
        const val WIDTH = 320
        const val HEIGHT = 200
        /** Immagini al secondo (SKFPlayer di ScummVM). */
        const val FRAME_RATE = 15
        private const val BLACK = 0xFF000000.toInt()
    }
}
