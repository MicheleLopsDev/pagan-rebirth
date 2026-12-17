// Porting di src/hidden.rs di PaganRebuild (scareglow23, GPL-3.0-or-later): le chiavi quasi nascoste.
package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.PaintMarks
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteSheet

/**
 * Le chiavi nascoste (docs/34, opzione `chiavi_nascoste`): una chiave che si vede per meno della metà dietro qualcosa di
 * più grande (sotto uno scheletro), a portata dell'Avatar, mostra il bordo d'oro chiaro attraverso quello che la copre;
 * e un clic sulla cosa che la copre, proprio sopra la chiave o a [MARGIN] pixel, prende la chiave. Solo a portata,
 * così attraverso tetti e muri non si vede niente. Si lavora sui segni del disegno ([PaintMarks]).
 */
class HiddenKeys {
    /** Una chiave nascosta: il suo numero, il riquadro del disegno, i suoi pixel, quelli coperti. */
    class Key(val id: Int, val left: Int, val top: Int, val width: Int, val height: Int, val body: BooleanArray, val hidden: List<Int>) {
        fun at(col: Int, row: Int) = col in 0 until width && row in 0 until height && body[row * width + col]

        /** Copre il pixel ([x], [y]) o uno entro [r] da lì? */
        fun near(x: Int, y: Int, r: Int) = (-r..r).any { dy -> (-r..r).any { dx -> at(x + dx - left, y + dy - top) } }
    }

    /** Le chiavi nascoste dell'ultima immagine. */
    var keys: List<Key> = emptyList()
        private set

    /** Nessuna chiave (opzione spenta, vista girata, guardando un'altra mappa). */
    fun clear() {
        keys = emptyList()
    }

    /**
     * Cerca le chiavi nascoste tra le cose di [marks] (immagine [w] x [h]): [idOf] dà il numero di una voce,
     * [wanted] dice se si può prendere ed è a portata.
     */
    fun find(marks: PaintMarks, w: Int, h: Int, sheet: (Int) -> SpriteSheet?, idOf: (Int) -> Int, wanted: (Int) -> Boolean): List<Key> {
        val found = mutableListOf<Key>()
        if (marks.ids.size == w * h) for ((e, entry) in marks.items.withIndex()) {
            val item = entry.item
            if (item.shape != KEY || item.flags and ItemFlag.INVISIBLE != 0) continue
            val id = idOf(entry.index)
            if (!wanted(id)) continue
            val f = sheet(item.shape)?.framePixels(item.frame) ?: continue
            val flip = item.flags and ItemFlag.FLIPPED != 0
            val left = marks.originX[e] + if (flip) f.xoff + 1 - f.width else -f.xoff
            val top = marks.originY[e] - f.yoff
            val body = BooleanArray(f.width * f.height) { i ->
                val row = i / f.width
                val col = i % f.width
                f.at(if (flip) f.width - 1 - col else col, row) ushr 24 != 0
            }
            var total = 0
            val hidden = mutableListOf<Int>()
            for (row in 0 until f.height) for (col in 0 until f.width) {
                val x = left + col
                val y = top + row
                if (!body[row * f.width + col] || x !in 0 until w || y !in 0 until h) continue
                total++
                if (marks.ids[y * w + x] != e + 1) hidden += y * w + x
            }
            if (total > 0 && (total - hidden.size) * 100 <= total * VISIBLE) found += Key(id, left, top, f.width, f.height, body, hidden)
        }
        keys = found
        return found
    }

    /** Il bordo delle parti coperte, mescolato verso l'oro chiaro. */
    fun draw(target: FrameBuffer) {
        for (k in keys) for (i in k.hidden) {
            val col = i % target.width - k.left
            val row = i / target.width - k.top
            val edge = !(k.at(col - 1, row) && k.at(col + 1, row) && k.at(col, row - 1) && k.at(col, row + 1))
            if (edge) target.argb[i] = blend(target.argb[i])
        }
    }

    /**
     * Un clic nel punto ([x], [y]) dove la cosa più in alto è [top] (grande [topSize] pixel; non una persona): la
     * chiave nascosta lì sotto, se c'è ed è più piccola, altrimenti [top].
     */
    fun pick(x: Int, y: Int, top: Int, topSize: Int): Int =
        keys.firstOrNull { it.id != top && it.near(x, y, MARGIN) && it.body.count { b -> b } < topSize }?.id ?: top

    companion object {
        /** La chiave (shape). */
        const val KEY = 82

        /** Nascosta se se ne vede al massimo questa parte (per cento). */
        const val VISIBLE = 50

        /** Un clic a tanti pixel dalla chiave la prende ancora. */
        const val MARGIN = 2

        /** Il colore del bordo (oro chiaro) e quanto ci si va (su 256). */
        private const val EDGE_R = 255
        private const val EDGE_G = 225
        private const val EDGE_B = 150
        private const val LINE = 130

        fun blend(px: Int): Int {
            fun mix(c: Int, t: Int) = (c * (256 - LINE) + t * LINE) shr 8
            return (px and 0xFF000000.toInt()) or (mix(px shr 16 and 0xFF, EDGE_R) shl 16) or
                (mix(px shr 8 and 0xFF, EDGE_G) shl 8) or mix(px and 0xFF, EDGE_B)
        }
    }
}
