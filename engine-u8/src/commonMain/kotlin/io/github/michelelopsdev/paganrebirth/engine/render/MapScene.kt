// Porting delle parti di Painter (in_view, sort) e di Entry (crates/u8engine/src/world.rs) che servono a disegnare una mappa.
package io.github.michelelopsdev.paganrebirth.engine.render

import io.github.michelelopsdev.paganrebirth.engine.data.FrameBox
import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFamily
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFlag
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeInfo
import io.github.michelelopsdev.paganrebirth.engine.data.TypeFlags

/**
 * Un oggetto della scena: la sua posizione nella lista di partenza ([index]), l'oggetto, le proprietà della sua shape,
 * se si anima, il rettangolo dello sprite e la scatola.
 */
class SceneItem(val index: Int, val item: MapItem, val info: ShapeInfo, val animated: Boolean, val rect: ScreenRect?) {
    val box: SortBox = SortBox.of(item, info, animated)

    /** Si vede nel gioco: ha pixel, non è un uovo, né un segnaposto dell'editor, né invisibile. */
    val shown: Boolean =
        rect != null && !ShapeFamily.isEgg(info.family) && !info.has(ShapeFlag.EDITOR) && item.flags and ItemFlag.INVISIBLE == 0
}

/**
 * Gli oggetti di una mappa pronti per il disegno. [frames] dà i fotogrammi di una shape
 * (chi chiama tiene la cache). Gli oggetti dentro i contenitori non vanno passati.
 */
class MapScene(items: List<MapItem>, typeFlags: TypeFlags, frames: (Int) -> List<FrameBox>) {
    val entries: List<SceneItem> = items.mapIndexed { i, item ->
        val info = typeFlags[item.shape]
        val shapeFrames = frames(item.shape)
        val animated = animates(info, shapeFrames.size)
        SceneItem(i, item, info, animated, Projection.spriteRect(item, shapeFrames, allFrames = animated))
    }

    private val roofCovers = HashMap<Int?, RoofCover>()
    private val index by lazy { SceneIndex(entries.map { it.rect }) }

    /** Il rettangolo che contiene tutto ciò che si vede da fuori; null se la mappa non ha niente da mostrare. */
    fun bounds(): ScreenRect? {
        val cover = cover(null)
        val rects = entries.filter { it.shown && !cover.hides(it.item, it.info) }.mapNotNull { it.rect }
        if (rects.isEmpty()) return null
        val left = rects.minOf { it.x }
        val top = rects.minOf { it.y }
        return ScreenRect(left, top, rects.maxOf { it.right } - left, rects.maxOf { it.bottom } - top)
    }

    /**
     * Ciò che si vede in [view], nell'ordine in cui si disegna. Con [maxZ] lo spaccato dentro un edificio;
     * senza, da fuori: ciò che il tetto nasconde non c'è.
     */
    fun drawOrder(view: ScreenRect, maxZ: Int? = null): List<SceneItem> {
        val cover = cover(maxZ)
        // L'indice dà subito gli oggetti vicini al rettangolo, nell'ordine della scena: così l'ordine finale non cambia.
        val visible = index.within(view).map { entries[it] }.filter {
            it.shown && it.rect!!.overlaps(view) && cover.underCut(it.item, it.info) && !cover.hides(it.item, it.info)
        }
        return DrawOrder.order(visible.map { it.box }, visible.map { it.rect!! }).map { visible[it] }
    }

    private fun cover(maxZ: Int?): RoofCover = roofCovers.getOrPut(maxZ) { RoofCover(entries.map { it.item to it.info }, maxZ) }

    companion object {
        /** La shape si anima da sola: tipo di animazione da 1 a 6, con almeno due fotogrammi (o il tipo 5, guidato dal suo script). */
        fun animates(info: ShapeInfo, frameCount: Int): Boolean =
            info.animType in 1..6 && (info.animType == 5 || frameCount >= 2)
    }
}
