// Porting di Painter::draw di crates/u8render/src/painter.rs.
package io.github.michelelopsdev.paganrebirth.engine.render

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.world.Overlay

/**
 * Disegna una scena in un buffer di pixel del gioco. [sprites] dà l'atlante di una shape (null se non c'è):
 * chi chiama tiene la cache, perché caricarli dipende dalla piattaforma. [overlay] dà l'arma disegnata sopra la voce
 * della scena al posto dato (l'Avatar in guardia), o null.
 */
class WorldPainter(
    private val scene: MapScene,
    private val overlay: (Int) -> Overlay? = { null },
    private val sprites: (Int) -> SpriteSheet?,
) {

    /**
     * Disegna in [target] il pezzo di mondo [view] (target e view hanno le stesse misure). Con [maxZ] lo spaccato:
     * ciò che sta sopra quell'altezza non c'è. Restituisce quanti oggetti ha disegnato.
     */
    fun paint(view: ScreenRect, target: FrameBuffer, maxZ: Int? = null): Int {
        require(target.width == view.width && target.height == view.height) { "buffer ${target.width}x${target.height}, vista ${view.width}x${view.height}" }
        target.fill(BACKGROUND)
        val order = scene.drawOrder(view, maxZ)
        for (entry in order) {
            val item = entry.item
            val sheet = sprites(item.shape) ?: continue
            val x = Projection.screenX(item.x, item.y) - view.x
            val y = Projection.screenY(item.x, item.y, item.z) - view.y
            sheet.draw(item.frame, x, y, item.flags and ItemFlag.FLIPPED != 0, target)
            overlay(entry.index)?.let { o -> sprites(o.shape)?.draw(o.frame, x + o.dx, y + o.dy, o.flip, target) }
        }
        return order.size
    }

    companion object {
        const val BACKGROUND = 0xFF000000.toInt()
    }
}
