// Porting di Frame di crates/u8data/src/shape.rs.
package io.github.michelelopsdev.paganrebirth.engine.data

/**
 * Un fotogramma decodificato: per ogni pixel l'indice della palette e se è opaco.
 * Il punto di aggancio ([xoff], [yoff]) dice dove si disegna rispetto all'oggetto:
 * il fotogramma va in (x - xoff, y - yoff).
 */
class ShapeFrame(
    val width: Int,
    val height: Int,
    val xoff: Int,
    val yoff: Int,
    private val pixels: ByteArray,
    private val opaque: BooleanArray,
) {
    val isEmpty: Boolean get() = width == 0 || height == 0

    /** L'indice della palette del pixel (0-255). */
    fun index(x: Int, y: Int): Int = pixels[y * width + x].toInt() and 0xFF

    fun isOpaque(x: Int, y: Int): Boolean = opaque[y * width + x]

    /** Il bordo sinistro rispetto alla x dell'oggetto sullo schermo; specchiato, gira attorno al pixel di aggancio. */
    fun left(flip: Boolean): Int = if (flip) xoff + 1 - width else -xoff

    /** Il pixel (x, y) del fotogramma è opaco? Fuori dal fotogramma no. */
    fun hit(x: Int, y: Int): Boolean = x in 0 until width && y in 0 until height && isOpaque(x, y)

    /** I pixel in ARGB; trasparenti a 0. Con [xform] (shape traslucida) gli indici 8-14 diventano semitrasparenti. */
    fun toArgb(palette: Palette, xform: XForm?): IntArray =
        IntArray(width * height).also { drawArgb(palette, xform, it, width, 0, 0) }

    /**
     * Scrive i pixel ARGB in [target] (largo [targetWidth]) a partire da ([atX], [atY]), senza creare array nuovi:
     * serve agli atlanti. I pixel trasparenti non si scrivono.
     */
    fun drawArgb(palette: Palette, xform: XForm?, target: IntArray, targetWidth: Int, atX: Int, atY: Int) {
        for (y in 0 until height) {
            val row = y * width
            val targetRow = (atY + y) * targetWidth + atX
            for (x in 0 until width) {
                if (!opaque[row + x]) continue
                val index = pixels[row + x].toInt() and 0xFF
                target[targetRow + x] = xform?.blendColor(index) ?: palette[index]
            }
        }
    }

    companion object {
        /** Un fotogramma vuoto, che conserva il punto di aggancio se c'era. */
        fun empty(xoff: Int = 0, yoff: Int = 0) = ShapeFrame(0, 0, xoff, yoff, ByteArray(0), BooleanArray(0))
    }
}
