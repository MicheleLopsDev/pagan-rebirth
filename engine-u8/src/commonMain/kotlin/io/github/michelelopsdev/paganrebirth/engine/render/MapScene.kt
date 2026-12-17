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
 * se si anima, il rettangolo dello sprite e la scatola. Con [gone] il posto resta ma l'oggetto non c'è (distrutto, nel
 * vuoto, dentro qualcosa): così le posizioni restano quelle del mondo.
 */
class SceneItem(
    val index: Int,
    val item: MapItem,
    val info: ShapeInfo,
    val animated: Boolean,
    val rect: ScreenRect?,
    val gone: Boolean = false,
) {
    val box: SortBox = SortBox.of(item, info, animated)

    /** Si vede nel gioco: c'è, ha pixel, non è un uovo, né un segnaposto dell'editor, né invisibile. */
    val shown: Boolean = !gone && rect != null && !ShapeFamily.isEgg(info.family) && !info.has(ShapeFlag.EDITOR) &&
        item.flags and ItemFlag.INVISIBLE == 0
}

/**
 * Gli oggetti di una mappa pronti per il disegno. [frames] dà i fotogrammi di una shape
 * (chi chiama tiene la cache). Gli oggetti dentro i contenitori non vanno passati, o vanno segnati in [gone].
 * Quando il mondo cambia si aggiorna una cosa alla volta con [update], senza rifare tutto (docs/20, blocco 2d-1).
 */
class MapScene(
    items: List<MapItem>,
    private val typeFlags: TypeFlags,
    private val frames: (Int) -> List<FrameBox>,
    gone: (Int) -> Boolean = { false },
) {
    private val list = ArrayList<SceneItem>(items.size).apply { items.forEachIndexed { i, item -> add(entry(i, item, gone(i))) } }

    /** Gli oggetti, nell'ordine di partenza (le aggiunte in fondo). */
    val entries: List<SceneItem> get() = list

    private val roofCovers = HashMap<Int?, RoofCover>()
    private val index by lazy { SceneIndex(list.map { it.rect.takeUnless { _ -> it.gone } }) }

    /**
     * L'oggetto al posto [i] adesso è [item] ([gone]: non c'è più); un posto uguale al numero di oggetti è un'aggiunta
     * in fondo. Cambiano solo le sue celle nell'indice; gli spaccati dei tetti si rifanno solo se c'entra un tetto.
     */
    fun update(i: Int, item: MapItem, gone: Boolean = false) {
        require(i in 0..list.size) { "posto $i fuori dalla scena (${list.size})" }
        val old = list.getOrNull(i)
        val new = entry(i, item, gone)
        if (old == null) list += new else list[i] = new
        old?.rect?.takeUnless { old.gone }?.let { index.remove(i, it) }
        new.rect?.takeUnless { gone }?.let { index.add(i, it) }
        if ((old != null && covers(old)) || covers(new)) roofCovers.clear()
    }

    /** Il rettangolo che contiene tutto ciò che si vede da fuori; null se la mappa non ha niente da mostrare. */
    fun bounds(): ScreenRect? {
        val cover = cover(null)
        val rects = list.filter { it.shown && !cover.hides(it.item, it.info) }.mapNotNull { it.rect }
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
        val visible = index.within(view).map { list[it] }.filter {
            it.shown && it.rect!!.overlaps(view) && cover.underCut(it.item, it.info) && !cover.hides(it.item, it.info)
        }
        return DrawOrder.order(visible.map { it.box }, visible.map { it.rect!! }).map { visible[it] }
    }

    /** Le cose (anche nascoste dai tetti o invisibili) il cui sprite tocca [view], nell'ordine della scena (luci, docs/31). */
    fun near(view: ScreenRect): List<SceneItem> =
        index.within(view).map { list[it] }.filter { !it.gone && it.rect?.overlaps(view) == true }

    private fun entry(i: Int, item: MapItem, gone: Boolean): SceneItem {
        val info = typeFlags[item.shape]
        val shapeFrames = frames(item.shape)
        val animated = animates(info, shapeFrames.size)
        return SceneItem(i, item, info, animated, Projection.spriteRect(item, shapeFrames, allFrames = animated), gone)
    }

    /** Un oggetto che può fare da tetto per [RoofCover] (fisso e che copre). */
    private fun covers(e: SceneItem) = e.info.has(ShapeFlag.OCCL) && e.info.has(ShapeFlag.FIXED)

    private fun cover(maxZ: Int?): RoofCover =
        roofCovers.getOrPut(maxZ) { RoofCover(list.filter { !it.gone }.map { it.item to it.info }, maxZ) }

    companion object {
        /** La shape si anima da sola: tipo di animazione da 1 a 6, con almeno due fotogrammi (o il tipo 5, guidato dal suo script). */
        fun animates(info: ShapeInfo, frameCount: Int): Boolean =
            info.animType in 1..6 && (info.animType == 5 || frameCount >= 2)
    }
}
