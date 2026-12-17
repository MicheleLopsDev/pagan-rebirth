// Porting di Painter::draw di crates/u8render/src/painter.rs.
package io.github.michelelopsdev.paganrebirth.engine.render

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.world.Overlay

/**
 * Disegna una scena in un buffer di pixel del gioco. [sprites] dà l'atlante di una shape (null se non c'è):
 * chi chiama tiene la cache, perché caricarli dipende dalla piattaforma. [overlay] dà l'arma disegnata sopra la voce
 * della scena al posto dato (l'Avatar in guardia), o null. [strength] dà quanto si vede la voce al posto dato, da 0 a
 * 256 (le creature che compaiono piano, docs/39).
 */
class WorldPainter(
    private val scene: MapScene,
    private val overlay: (Int) -> Overlay? = { null },
    private val strength: (Int) -> Int = { 256 },
    private val sprites: (Int) -> SpriteSheet?,
) {
    /** Di quanti pixel spostare il disegno di una voce (il movimento morbido, docs/47); null: dove sta. */
    var nudge: ((Int) -> Pair<Int, Int>?)? = null


    /**
     * Disegna in [target] il pezzo di mondo [view] (target e view hanno le stesse misure). Con [maxZ] lo spaccato:
     * ciò che sta sopra quell'altezza non c'è. Restituisce quanti oggetti ha disegnato.
     */
    fun paint(view: ScreenRect, target: FrameBuffer, maxZ: Int? = null, marks: PaintMarks? = null): Int {
        require(target.width == view.width && target.height == view.height) { "buffer ${target.width}x${target.height}, vista ${view.width}x${view.height}" }
        target.fill(BACKGROUND)
        val order = scene.drawOrder(view, maxZ)
        val ids = marks?.start(target.width * target.height)
        for (entry in order) {
            val item = entry.item
            val sheet = sprites(item.shape) ?: continue
            val moved = nudge?.invoke(entry.index)
            val x = Projection.screenX(item.x, item.y) - view.x + (moved?.first ?: 0)
            val y = Projection.screenY(item.x, item.y, item.z) - view.y + (moved?.second ?: 0)
            val id = marks?.add(entry, x, y) ?: 0
            val s = strength(entry.index)
            sheet.draw(item.frame, x, y, item.flags and ItemFlag.FLIPPED != 0, target, ids, id, s)
            overlay(entry.index)?.let { o -> sprites(o.shape)?.draw(o.frame, x + o.dx, y + o.dy, o.flip, target, ids, id, s) }
        }
        return order.size
    }

    companion object {
        const val BACKGROUND = 0xFF000000.toInt()
    }
}

/**
 * Quello che il disegno annota per l'illuminazione (docs/31): per ogni pixel, quale cosa disegnata lo copre ([ids]:
 * posto in [items] + 1, 0 niente) e, per ogni cosa disegnata, dove sta sullo schermo il suo punto di appoggio
 * ([originX], [originY]).
 */
class PaintMarks {
    var ids = IntArray(0)
        private set
    val items = ArrayList<SceneItem>()
    val originX = ArrayList<Int>()
    val originY = ArrayList<Int>()

    internal fun start(size: Int): IntArray {
        if (ids.size != size) ids = IntArray(size) else ids.fill(0)
        items.clear()
        originX.clear()
        originY.clear()
        return ids
    }

    internal fun add(entry: SceneItem, x: Int, y: Int): Int {
        items += entry
        originX += x
        originY += y
        return items.size
    }
}
