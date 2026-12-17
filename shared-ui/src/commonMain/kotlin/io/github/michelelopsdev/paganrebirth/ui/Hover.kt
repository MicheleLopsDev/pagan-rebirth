package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.PaintMarks

/**
 * Quello che c'è sotto il puntatore (docs/36, migliorie #14 da `hover.rs` di PaganRebuild): la cosa che serve a
 * qualcosa ha un bordo giallo leggero dove si vede, e sopra il suo nome. Il nome si chiede una volta, quando cambia
 * la cosa sotto il puntatore.
 */
class Hover {
    /** Il punto del buffer dove sta il puntatore (null: fuori dal mondo). */
    var point: Pair<Int, Int>? = null

    /** La cosa sotto il puntatore all'ultima immagine (null: niente o niente che serva). */
    var id: Int? = null
        private set
    var name: String? = null
        private set

    /** Cose diverse sotto il puntatore: [id], se [worth] ne vale la pena, con il suo [name] (chiesto solo qui). */
    fun change(id: Int?, worth: (Int) -> Boolean, name: (Int) -> String?): Boolean {
        val now = id?.takeIf(worth)
        if (now == this.id) return false
        this.id = now
        this.name = now?.let(name)
        return true
    }

    fun clear() {
        point = null
        id = null
        name = null
    }

    companion object {
        /** Il giallo verso cui va il bordo, a metà strada. */
        const val YELLOW = 0xFFFFE060.toInt()

        /** La voce dei segni ([PaintMarks.ids], da 1) disegnata nel punto [p] del buffer; 0 niente. */
        fun entryAt(marks: PaintMarks, width: Int, p: Pair<Int, Int>): Int {
            val (x, y) = p
            if (x < 0 || y < 0 || x >= width) return 0
            return marks.ids.getOrElse(y * width + x) { 0 }
        }

        /** Il bordo della voce [entry] in [target]: i suoi pixel con accanto un pixel non suo vanno a metà verso il giallo. */
        fun outline(target: FrameBuffer, marks: PaintMarks, entry: Int) {
            val w = target.width
            val h = target.height
            val ids = marks.ids
            if (entry <= 0 || ids.size != w * h) return
            val px = target.argb
            for (y in 0 until h) for (x in 0 until w) {
                val i = y * w + x
                if (ids[i] != entry) continue
                val edge = x == 0 || ids[i - 1] != entry || x == w - 1 || ids[i + 1] != entry ||
                    y == 0 || ids[i - w] != entry || y == h - 1 || ids[i + w] != entry
                if (edge) px[i] = half(px[i], YELLOW)
            }
        }

        private fun half(a: Int, b: Int): Int {
            val r = ((a shr 16 and 0xFF) + (b shr 16 and 0xFF)) / 2
            val g = ((a shr 8 and 0xFF) + (b shr 8 and 0xFF)) / 2
            val bl = ((a and 0xFF) + (b and 0xFF)) / 2
            return (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
        }
    }
}
