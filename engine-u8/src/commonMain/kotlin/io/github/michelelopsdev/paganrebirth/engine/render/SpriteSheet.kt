// Porting di Canvas::blit di crates/u8render/src/lib.rs, sugli atlanti della cartella estratta.
package io.github.michelelopsdev.paganrebirth.engine.render

import io.github.michelelopsdev.paganrebirth.engine.data.FrameBox
import io.github.michelelopsdev.paganrebirth.engine.data.Palette

/** Un fotogramma dentro un atlante: dove sta ([x], [y]) e le sue misure. */
data class SpriteFrame(
    val x: Int,
    val y: Int,
    override val width: Int,
    override val height: Int,
    override val xoff: Int,
    override val yoff: Int,
) : FrameBox

/** Un fotogramma con i suoi pixel ARGB (alfa 0: niente), riga per riga. */
class FramePixels(val width: Int, val height: Int, val xoff: Int, val yoff: Int, val argb: IntArray) {
    /** Il pixel (colonna, riga) o 0 fuori dal fotogramma. */
    fun at(col: Int, row: Int): Int = if (col in 0 until width && row in 0 until height) argb[row * width + col] else 0
}

/** Un buffer di pixel ARGB, in pixel del gioco: la vista che si disegna (opaca) o una scritta (alfa 0 dove non c'è niente). */
class FrameBuffer(val width: Int, val height: Int) {
    val argb = IntArray(width * height)

    fun fill(color: Int) = argb.fill(color)
}

/**
 * L'atlante di una shape: i pixel ARGB ([width] x [height]) e i fotogrammi. Alfa 0 è trasparente, 255 opaco;
 * gli altri valori sono i pixel semitrasparenti delle shape TRANSL, già calcolati dall'estrattore.
 */
class SpriteSheet(val width: Int, val height: Int, private val argb: IntArray, val frames: List<SpriteFrame>) {
    init {
        require(argb.size == width * height) { "atlante ${width}x$height con ${argb.size} pixel" }
    }

    /**
     * Disegna il fotogramma [frame] con il punto di aggancio in ([originX], [originY]) del buffer, specchiato se [flip].
     * Ciò che esce dal buffer non si disegna.
     */
    fun draw(frame: Int, originX: Int, originY: Int, flip: Boolean, target: FrameBuffer) = draw(frame, originX, originY, flip, target, null, 0)

    /**
     * Come [draw]; in più scrive [id] in [ids] (una voce per pixel di [target]) dove il fotogramma ha un pixel. Con
     * [strength] sotto 256 il fotogramma si mescola col fondo per quella parte (una creatura che compare piano, docs/39).
     */
    fun draw(frame: Int, originX: Int, originY: Int, flip: Boolean, target: FrameBuffer, ids: IntArray?, id: Int, strength: Int = 256) {
        val f = frames.getOrNull(frame)?.takeUnless { it.isEmpty } ?: return
        val top = originY - f.yoff
        val left = originX + f.left(flip)
        val y0 = maxOf(0, -top)
        val y1 = minOf(f.height, target.height - top)
        val x0 = maxOf(0, -left)
        val x1 = minOf(f.width, target.width - left)
        for (y in y0 until y1) {
            val row = (top + y) * target.width + left
            for (x in x0 until x1) {
                // Specchiato: la colonna x del buffer prende la colonna di destra dell'atlante.
                val sx = if (flip) f.width - 1 - x else x
                val src = argb[(f.y + y) * width + f.x + sx]
                val alpha = if (strength >= 256) src ushr 24 else (src ushr 24) * strength / 256
                if (alpha == 0) continue
                target.argb[row + x] = if (alpha == 255) src else over((src and 0xFFFFFF) or (alpha shl 24), target.argb[row + x])
                if (ids != null) ids[row + x] = id
            }
        }
    }

    /**
     * Il pixel ([dx], [dy]) dal punto di aggancio del fotogramma [frame] (specchiato se [flip]) si vede?
     * Frame::hit del fork: conta anche un pixel semitrasparente.
     */
    fun opaque(frame: Int, dx: Int, dy: Int, flip: Boolean): Boolean {
        val f = frames.getOrNull(frame)?.takeUnless { it.isEmpty } ?: return false
        val x = dx - f.left(flip)
        val col = if (flip) f.width - 1 - x else x
        val row = dy + f.yoff
        if (col !in 0 until f.width || row !in 0 until f.height) return false
        return argb[(f.y + row) * width + f.x + col] ushr 24 != 0
    }

    /** I pixel del fotogramma [frame] (ARGB, alfa 0 dove non c'è niente), per la vista girata; null se vuoto. */
    fun framePixels(frame: Int): FramePixels? {
        val f = frames.getOrNull(frame)?.takeUnless { it.isEmpty } ?: return null
        val px = IntArray(f.width * f.height)
        for (row in 0 until f.height) argb.copyInto(px, row * f.width, (f.y + row) * width + f.x, (f.y + row) * width + f.x + f.width)
        return FramePixels(f.width, f.height, f.xoff, f.yoff, px)
    }

    companion object {
        /** Il colore [src] (con la sua trasparenza) sopra il colore opaco [dst], come MapRenderer della fase 1. */
        fun over(src: Int, dst: Int): Int {
            val a = src ushr 24
            fun mix(shift: Int) = ((src shr shift and 0xFF) * a + (dst shr shift and 0xFF) * (255 - a) + 127) / 255
            return Palette.argb(mix(16), mix(8), mix(0))
        }
    }
}
