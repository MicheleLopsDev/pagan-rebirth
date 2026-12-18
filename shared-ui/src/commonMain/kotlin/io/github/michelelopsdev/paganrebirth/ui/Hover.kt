package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.PaintMarks
import io.github.michelelopsdev.paganrebirth.engine.render.ScreenRect
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteSheet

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

    /** True se la cosa sotto il puntatore si trova dentro una finestra aperta (gump). */
    var inWindow: Boolean = false
        private set

    /** Riquadro in pixel del buffer per la cosa in finestra (null se su mappa o non disponibile). */
    var windowRect: ScreenRect? = null
        private set




    /** Cose diverse sotto il puntatore: [id], se [worth] ne vale la pena, con il suo [name] (chiesto solo qui). */
    fun change(
        id: Int?,
        worth: (Int) -> Boolean,
        name: (Int) -> String?,
        inWindow: Boolean = false,
        windowRect: ScreenRect? = null,
    ): Boolean {
        val now = id?.takeIf(worth)
        val nowInWindow = if (now != null) inWindow else false
        val nowRect = if (now != null && nowInWindow) windowRect else null
        if (now == this.id && nowInWindow == this.inWindow && nowRect == this.windowRect) return false
        this.id = now
        this.inWindow = nowInWindow
        this.windowRect = nowRect
        this.name = now?.let(name)
        return true
    }

    fun clear() {
        point = null
        id = null
        name = null
        inWindow = false
        windowRect = null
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


        /** Bordo giallo leggero sui pixel opachi di uno sprite in finestra (come [outline] sul mondo). */
        fun outlineSprite(
            target: FrameBuffer,
            sheet: SpriteSheet,
            frameIndex: Int,
            drawX: Int,
            drawY: Int,
            flipped: Boolean,
        ) {
            val sheetFrame = sheet.frames.getOrNull(frameIndex) ?: return
            if (sheetFrame.isEmpty) return
            val pixels: IntArray = sheet.framePixels(frameIndex)?.argb ?: return
            val fw = sheetFrame.width
            val fh = sheetFrame.height
            if (pixels.size != fw * fh) return
            val left = drawX - sheetFrame.xoff
            val top = drawY - sheetFrame.yoff
            val tw = target.width
            val th = target.height
            val px = target.argb

            fun opaqueAt(sx: Int, sy: Int): Boolean {
                if (sx !in 0 until fw || sy !in 0 until fh) return false
                val mappedX = if (flipped) fw - 1 - sx else sx
                return (pixels[sy * fw + mappedX] ushr 24) != 0
            }

            for (sy in 0 until fh) {
                val ty = top + sy
                if (ty !in 0 until th) continue
                for (sx in 0 until fw) {
                    if (!opaqueAt(sx, sy)) continue
                    val tx = left + sx
                    if (tx !in 0 until tw) continue
                    val edge = !opaqueAt(sx - 1, sy) || !opaqueAt(sx + 1, sy) ||
                            !opaqueAt(sx, sy - 1) || !opaqueAt(sx, sy + 1)
                    if (edge) {
                        val idx = ty * tw + tx
                        px[idx] = half(px[idx], YELLOW)
                    }
                }
            }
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

        /** Bordo giallo leggero su un rettangolo di finestra (per gli oggetti dentro i contenitori). */
        fun outlineRect(target: FrameBuffer, rect: ScreenRect) {
            val x0 = rect.x.coerceAtLeast(0)
            val y0 = rect.y.coerceAtLeast(0)
            val x1 = (rect.x + rect.width).coerceAtMost(target.width)
            val y1 = (rect.y + rect.height).coerceAtMost(target.height)
            if (x0 >= x1 || y0 >= y1) return
            val px = target.argb
            val w = target.width
            for (x in x0 until x1) {
                val top = y0 * w + x
                px[top] = half(px[top], YELLOW)
                if (y1 - 1 > y0) {
                    val bot = (y1 - 1) * w + x
                    px[bot] = half(px[bot], YELLOW)
                }
            }
            for (y in y0 until y1) {
                val row = y * w
                px[row + x0] = half(px[row + x0], YELLOW)
                if (x1 - 1 > x0) {
                    px[row + x1 - 1] = half(px[row + x1 - 1], YELLOW)
                }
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