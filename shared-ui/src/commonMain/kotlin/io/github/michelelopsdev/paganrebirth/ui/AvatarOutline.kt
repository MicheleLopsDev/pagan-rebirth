// Porting di src/silhouette.rs di PaganRebuild (scareglow23, GPL-3.0-or-later): il contorno dell'Avatar.
package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.PaintMarks
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteSheet

/**
 * Il contorno dell'Avatar (docs/38, opzione `contorno_avatar`): dove qualcosa gli sta davanti (un muro, un albero,
 * l'orlo di un tetto) il suo contorno azzurro chiaro si vede attraverso. Compare solo se è coperto abbastanza da
 * [DELAY] tick, e arriva e se ne va piano ([FADE] tick).
 */
class AvatarOutline {
    /** Quanto si vede (da 0 a 1), il tick dell'ultimo conto e da quando è coperto abbastanza. */
    private var strength = 0f
    private var tick = 0
    private var hiddenSince: Int? = null

    /** Partita nuova o vista cambiata: si ricomincia da niente. */
    fun reset() {
        strength = 0f
        hiddenSince = null
    }

    /**
     * Disegna in [target] il contorno della voce dei segni [entry] (l'Avatar, da 0; null: non si vede) al tick [now],
     * se è coperta almeno per [share] per cento. Restituisce quanti pixel ha toccato.
     */
    fun draw(target: FrameBuffer, marks: PaintMarks, entry: Int?, share: Int, now: Int, sheet: (Int) -> SpriteSheet?): Int {
        val figure = entry?.takeIf { share > 0 }?.let { figure(target, marks, it, sheet) }
        if (figure == null) {
            reset()
            return 0
        }
        val steps = (now - tick).coerceIn(0, 30).toFloat()
        tick = now
        // Una volta comparso resta finché ne è coperta la metà di quanto chiesto (non va e viene).
        val shown = strength > 0f
        val need = if (shown) share / 2 else share
        val enough = figure.hidden.isNotEmpty() && figure.hidden.size * 100 >= figure.total * need
        hiddenSince = if (enough) hiddenSince ?: now else null
        val on = hiddenSince?.let { shown || now - it >= DELAY } == true
        strength = if (on) minOf(1f, strength + steps / FADE) else maxOf(0f, strength - steps / FADE)
        if (strength <= 0f) return 0
        for ((col, row) in figure.hidden) {
            val edge = !(figure.at(col - 1, row) && figure.at(col + 1, row) && figure.at(col, row - 1) && figure.at(col, row + 1))
            val i = (figure.top + row) * target.width + figure.left + col
            target.argb[i] = blend(target.argb[i], ((if (edge) LINE else FILL) * strength).toInt())
        }
        return figure.hidden.size
    }

    /** La figura della voce [e] nell'immagine: il riquadro, i suoi pixel, quanti sullo schermo e quali coperti. */
    private class Figure(val left: Int, val top: Int, val width: Int, val height: Int, val body: BooleanArray, val total: Int, val hidden: List<Pair<Int, Int>>) {
        fun at(col: Int, row: Int) = col in 0 until width && row in 0 until height && body[row * width + col]
    }

    private fun figure(target: FrameBuffer, marks: PaintMarks, e: Int, sheet: (Int) -> SpriteSheet?): Figure? {
        val w = target.width
        val h = target.height
        if (marks.ids.size != w * h) return null
        val item = marks.items.getOrNull(e)?.item ?: return null
        if (item.flags and ItemFlag.INVISIBLE != 0) return null
        val f = sheet(item.shape)?.framePixels(item.frame) ?: return null
        val flip = item.flags and ItemFlag.FLIPPED != 0
        val left = marks.originX[e] + if (flip) f.xoff + 1 - f.width else -f.xoff
        val top = marks.originY[e] - f.yoff
        val body = BooleanArray(f.width * f.height) { i -> f.at(if (flip) f.width - 1 - i % f.width else i % f.width, i / f.width) ushr 24 != 0 }
        var total = 0
        val hidden = mutableListOf<Pair<Int, Int>>()
        for (row in 0 until f.height) for (col in 0 until f.width) {
            val x = left + col
            val y = top + row
            if (!body[row * f.width + col] || x !in 0 until w || y !in 0 until h) continue
            total++
            if (marks.ids[y * w + x] != e + 1) hidden += col to row
        }
        return Figure(left, top, f.width, f.height, body, total, hidden)
    }

    companion object {
        /** Le parti coperte che lo fanno comparire, nell'ordine del valore di `contorno_avatar`. */
        val SHARES = listOf(0, 25, 50, 80, 100)

        /** Tick coperto prima di comparire, tick per arrivare o andarsene. */
        const val DELAY = 9
        const val FADE = 6f

        /** Il colore (azzurro chiaro) e quanto ci vanno il bordo e l'interno (su 256). */
        private const val EDGE_R = 200
        private const val EDGE_G = 225
        private const val EDGE_B = 255
        private const val LINE = 210
        private const val FILL = 64

        fun blend(px: Int, k: Int): Int {
            fun mix(c: Int, t: Int) = (c * (256 - k) + t * k) shr 8
            return (px and 0xFF000000.toInt()) or (mix(px shr 16 and 0xFF, EDGE_R) shl 16) or
                (mix(px shr 8 and 0xFF, EDGE_G) shl 8) or mix(px and 0xFF, EDGE_B)
        }
    }
}
