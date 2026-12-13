// Porting di Sorted di crates/u8render/src/painter.rs (SortItem di ScummVM).
package io.github.michelelopsdev.paganrebirth.engine.render

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFlag
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeInfo

/**
 * Ciò che l'ordine di disegno sa di un oggetto: la sua scatola nel mondo (x, y, z l'angolo vicino in basso;
 * xLeft, yFar, zTop quelli lontani) e il contorno di quella scatola sullo schermo.
 */
class SortBox private constructor(
    val x: Int,
    val y: Int,
    val z: Int,
    val xLeft: Int,
    val yFar: Int,
    val zTop: Int,
    val shape: Int,
    val frame: Int,
    val flat: Boolean,
    val bigSquare: Boolean,
    val over: Boolean,
    val land: Boolean,
    val roof: Boolean,
    val draw: Boolean,
    val solid: Boolean,
    val occl: Boolean,
    val trans: Boolean,
    val anim: Boolean,
    /** La scatola del gioco originale (DL_ItemNode::compare): x e y in quarti, z com'è; poi le misure. */
    internal val q: IntArray,
) {
    // Sullo schermo: estremi sinistro e destro del contorno, angolo in alto (lontano) e in basso (vicino).
    // Ogni termine si divide da solo, come in ScummVM: anche l'arrotondamento fa parte del risultato.
    internal val sxLeft = xLeft / 4 - y / 4
    internal val sxRight = x / 4 - yFar / 4
    internal val sxTop = xLeft / 4 - yFar / 4
    internal val syTop = xLeft / 8 + yFar / 8 - zTop
    internal val sxBot = x / 4 - y / 4
    internal val syBot = x / 8 + y / 8 - z

    /** I contorni delle due scatole sullo schermo si sovrappongono (sapendo che gli sprite lo fanno)? */
    fun overlaps(o: SortBox): Boolean {
        val topX = sxTop - o.sxBot
        val topY = syTop - o.syBot
        val botX = sxBot - o.sxTop
        val botY = syBot - o.syTop
        val clear = sxRight <= o.sxLeft ||
            sxLeft >= o.sxRight ||
            topX + topY * 2 >= 0 ||
            -topX + topY * 2 >= 0 ||
            botX - botY * 2 >= 0 ||
            -botX - botY * 2 >= 0
        return !clear
    }

    companion object {
        /** La scatola di un oggetto; [animated]: la shape si anima da sola (animazione dello scenario). */
        fun of(item: MapItem, info: ShapeInfo, animated: Boolean): SortBox {
            val footprint = info.footpad(item.flags and ItemFlag.FLIPPED != 0)
            val xLeft = item.x - footprint.x
            val yFar = item.y - footprint.y
            val zTop = item.z + footprint.z
            val zd = if (zTop - item.z == 0 && !info.has(ShapeFlag.FIXED)) 1 else zTop - item.z
            return SortBox(
                x = item.x, y = item.y, z = item.z,
                xLeft = xLeft, yFar = yFar, zTop = zTop,
                shape = item.shape, frame = item.frame,
                flat = zTop == item.z,
                bigSquare = item.x - xLeft == item.y - yFar && item.x - xLeft >= 128,
                over = info.has(ShapeFlag.OVER),
                land = info.has(ShapeFlag.LAND),
                roof = info.has(ShapeFlag.ROOF),
                draw = info.has(ShapeFlag.DRAW),
                solid = info.has(ShapeFlag.SOLID),
                occl = info.has(ShapeFlag.OCCL),
                trans = info.has(ShapeFlag.TRANSL),
                anim = animated,
                q = intArrayOf(item.x shr 2, item.y shr 2, item.z, (item.x - xLeft) / 4, (item.y - yFar) / 4, zd),
            )
        }
    }
}
