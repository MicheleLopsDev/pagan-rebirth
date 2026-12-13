// Porting di project e overlap di crates/u8render/src/lib.rs e di sprite_rect di painter.rs.
package io.github.michelelopsdev.paganrebirth.engine.render

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFrame

/** Un rettangolo sullo schermo, in pixel del gioco. */
data class ScreenRect(val x: Int, val y: Int, val width: Int, val height: Int) {
    val right: Int get() = x + width
    val bottom: Int get() = y + height

    /** Si sovrappongono? Toccarsi non basta. */
    fun overlaps(o: ScreenRect): Boolean = x < o.right && o.x < right && y < o.bottom && o.y < bottom
}

/** La proiezione isometrica del gioco: dal punto (x, y, z) del mondo al punto sullo schermo. */
object Projection {
    fun screenX(x: Int, y: Int): Int = x / 4 - y / 4

    fun screenY(x: Int, y: Int, z: Int): Int = x / 8 + y / 8 - z

    /**
     * Il rettangolo dello sprite dell'oggetto sullo schermo; con [allFrames] copre tutti i fotogrammi
     * (così un'animazione non esce mai dal rettangolo usato per l'ordine). Null se non ha pixel.
     */
    fun spriteRect(item: MapItem, frames: List<ShapeFrame>, allFrames: Boolean): ScreenRect? {
        val flip = item.flags and ItemFlag.FLIPPED != 0
        var left = Int.MAX_VALUE
        var top = Int.MAX_VALUE
        var right = Int.MIN_VALUE
        var bottom = Int.MIN_VALUE
        val chosen = if (allFrames) frames else listOfNotNull(frames.getOrNull(item.frame))
        for (f in chosen) {
            if (f.isEmpty) continue
            val l = f.left(flip)
            left = minOf(left, l)
            top = minOf(top, -f.yoff)
            right = maxOf(right, l + f.width)
            bottom = maxOf(bottom, f.height - f.yoff)
        }
        if (left > right) return null
        return ScreenRect(screenX(item.x, item.y) + left, screenY(item.x, item.y, item.z) + top, right - left, bottom - top)
    }
}
