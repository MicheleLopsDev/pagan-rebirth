package io.github.michelelopsdev.paganrebirth.engine.data

/**
 * Le misure di un fotogramma, senza i pixel: bastano per il rettangolo sullo schermo e per l'ordine di disegno.
 * Le hanno sia i fotogrammi letti dai file originali ([ShapeFrame]) sia quelli degli atlanti estratti.
 */
interface FrameBox {
    val width: Int
    val height: Int
    val xoff: Int
    val yoff: Int

    val isEmpty: Boolean get() = width == 0 || height == 0

    /** Il bordo sinistro rispetto alla x dell'oggetto sullo schermo; specchiato, gira attorno al pixel di aggancio. */
    fun left(flip: Boolean): Int = if (flip) xoff + 1 - width else -xoff
}
