package io.github.michelelopsdev.paganrebirth.content.graphics

import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFrame

/** Dove sta un fotogramma nell'atlante. */
data class AtlasSlot(val x: Int, val y: Int)

/** La misura dell'atlante e la posizione di ogni fotogramma; null per i fotogrammi vuoti. */
data class AtlasLayout(val width: Int, val height: Int, val slots: List<AtlasSlot?>) {
    val isEmpty: Boolean get() = width == 0 || height == 0
}

/**
 * Mette i fotogrammi di una shape in righe, da sinistra a destra, andando a capo quando la riga
 * supererebbe [MAX_WIDTH]. Tra un fotogramma e l'altro resta [PADDING] pixel trasparente, così
 * un ridimensionamento con filtro non mescola i bordi di due fotogrammi vicini.
 */
object AtlasPacker {
    const val MAX_WIDTH = 1024
    const val PADDING = 1

    fun pack(frames: List<ShapeFrame>, maxWidth: Int = MAX_WIDTH): AtlasLayout {
        var x = 0
        var y = 0
        var rowHeight = 0
        var width = 0
        val slots = frames.map { frame ->
            if (frame.isEmpty) return@map null
            if (x > 0 && x + frame.width > maxWidth) {
                y += rowHeight + PADDING
                x = 0
                rowHeight = 0
            }
            val slot = AtlasSlot(x, y)
            width = maxOf(width, x + frame.width)
            rowHeight = maxOf(rowHeight, frame.height)
            x += frame.width + PADDING
            slot
        }
        val height = if (width == 0) 0 else y + rowHeight
        return AtlasLayout(width, height, slots)
    }
}
