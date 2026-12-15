// Porting di crates/u8render/src/text.rs del fork, nel buffer della vista (un pixel del gioco per pixel).
package io.github.michelelopsdev.paganrebirth.engine.render

/** Scritte e pannelli sopra la vista: le immagini di [GameFont.render] disegnate nel buffer di pixel del gioco. */
object TextPainter {
    private const val BLACK = 0xFF000000.toInt()

    /**
     * Disegna la scritta [image] con l'angolo in alto a sinistra in ([x], [y]) di [target]. Con [outlined] ha un bordo
     * scuro di un pixel, così si legge sopra qualsiasi sfondo (le frasi hanno già il loro bordo nel carattere).
     */
    fun draw(target: FrameBuffer, image: FrameBuffer, x: Int, y: Int, outlined: Boolean = false) {
        fun on(cx: Int, cy: Int) = cx in 0 until image.width && cy in 0 until image.height && image.argb[cy * image.width + cx] ushr 24 != 0
        if (outlined) {
            for (cy in -1..image.height) for (cx in -1..image.width) {
                if (!on(cx, cy) && (on(cx - 1, cy) || on(cx + 1, cy) || on(cx, cy - 1) || on(cx, cy + 1))) put(target, x + cx, y + cy, BLACK)
            }
        }
        for (cy in 0 until image.height) for (cx in 0 until image.width) {
            if (on(cx, cy)) put(target, x + cx, y + cy, image.argb[cy * image.width + cx] or BLACK)
        }
    }

    /** Scurisce il rettangolo ([x], [y], [width], [height]) per appoggiarci una scritta. */
    fun shade(target: FrameBuffer, x: Int, y: Int, width: Int, height: Int) {
        for (py in maxOf(0, y) until minOf(target.height, y + height)) for (px in maxOf(0, x) until minOf(target.width, x + width)) {
            val i = py * target.width + px
            val c = target.argb[i]
            target.argb[i] = BLACK or ((c shr 16 and 0xFF) / 3 shl 16) or ((c shr 8 and 0xFF) / 3 shl 8) or ((c and 0xFF) / 3)
        }
    }

    private fun put(target: FrameBuffer, x: Int, y: Int, color: Int) {
        if (x in 0 until target.width && y in 0 until target.height) target.argb[y * target.width + x] = color
    }
}
