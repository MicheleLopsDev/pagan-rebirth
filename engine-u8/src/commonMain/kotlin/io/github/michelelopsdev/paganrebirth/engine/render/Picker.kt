// Porting di hit, pick_all e targets di crates/u8render/src/painter.rs.
package io.github.michelelopsdev.paganrebirth.engine.render

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFlag

/**
 * Le cose sotto il mouse: quelle disegnate nel punto dello schermo, dalla più in alto, solo dove lo sprite ha un
 * pixel. Si guarda la stessa scena del disegno, con lo stesso spaccato, così si trova quello che si vede.
 */
object Picker {

    /**
     * Gli oggetti della [scene] disegnati nel punto ([sx], [sy]) (pixel del gioco nel mondo), dal più in alto.
     * Come Painter::targets del fork si salta quello che il clic attraversa (campi di fuoco, ragnatele, lava:
     * il flag IGNORE). [sprites] dà l'atlante di una shape, come per il disegno.
     */
    fun pickAll(scene: MapScene, sprites: (Int) -> SpriteSheet?, sx: Int, sy: Int, maxZ: Int? = null): List<SceneItem> =
        scene.drawOrder(ScreenRect(sx, sy, 1, 1), maxZ).asReversed().filter { entry ->
            !entry.info.has(ShapeFlag.IGNORE) && hit(entry, sprites, sx, sy)
        }

    /** Il primo di [pickAll]: la cosa su cui si è cliccato, o null. */
    fun pick(scene: MapScene, sprites: (Int) -> SpriteSheet?, sx: Int, sy: Int, maxZ: Int? = null): SceneItem? =
        pickAll(scene, sprites, sx, sy, maxZ).firstOrNull()

    /** Il punto ([sx], [sy]) cade su un pixel dello sprite dell'oggetto? */
    fun hit(entry: SceneItem, sprites: (Int) -> SpriteSheet?, sx: Int, sy: Int): Boolean {
        val item = entry.item
        val sheet = sprites(item.shape) ?: return false
        val px = Projection.screenX(item.x, item.y)
        val py = Projection.screenY(item.x, item.y, item.z)
        return sheet.opaque(item.frame, sx - px, sy - py, item.flags and ItemFlag.FLIPPED != 0)
    }
}
