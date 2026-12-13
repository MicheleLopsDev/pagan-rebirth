// Porting di Painter::draw e del disegno dei fotogrammi di crates/u8render (fork Rust).
package io.github.michelelopsdev.paganrebirth.content.world

import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsExtractor
import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.data.GameFiles
import io.github.michelelopsdev.paganrebirth.engine.data.Globs
import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.MapReader
import io.github.michelelopsdev.paganrebirth.engine.data.Palette
import io.github.michelelopsdev.paganrebirth.engine.data.SaveGame
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFlag
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFormatException
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFrame
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeReader
import io.github.michelelopsdev.paganrebirth.engine.data.TypeFlags
import io.github.michelelopsdev.paganrebirth.engine.data.XForm
import io.github.michelelopsdev.paganrebirth.engine.render.MapScene
import io.github.michelelopsdev.paganrebirth.engine.render.Projection

/** Com'è andato il disegno di una mappa. */
sealed interface MapDrawing {
    /** La mappa in pixel ARGB, riga per riga; [drawn] oggetti disegnati. */
    class Image(val width: Int, val height: Int, val argb: IntArray, val drawn: Int) : MapDrawing

    /** La mappa non ha niente da mostrare (per esempio la 0). */
    data object Empty : MapDrawing

    /** Il numero di mappa non esiste in FIXED.DAT. */
    data class Missing(val map: Int, val mapCount: Int) : MapDrawing

    /** L'immagine sarebbe troppo grande (oltre [MapRenderer.MAX_SIDE] per lato o [MapRenderer.MAX_PIXELS] pixel). */
    data class TooLarge(val width: Int, val height: Int) : MapDrawing
}

/**
 * Disegna una mappa intera, vista da fuori (i tetti coprono gli interni): oggetti fissi,
 * glob e oggetti mobili della partita nuova (SAVEGAME/U8SAVE.000, se c'è). Sfondo nero.
 * Vedi docs/13-sessione-3-mappe.md, punto 3.
 */
class MapRenderer(private val files: GameFiles) {
    private val typeFlags by lazy { TypeFlags(require(GraphicsExtractor.TYPEFLAG_FILE)) }
    private val palette by lazy { Palette.parse(require(GraphicsExtractor.PALETTE_FILE)) }
    private val xform by lazy { files.read(GraphicsExtractor.XFORM_FILE)?.let { XForm.parse(FlexArchive(it)) } ?: XForm.DEFAULT }
    private val shapes by lazy { FlexArchive(require(GraphicsExtractor.SHAPES_FILE)) }
    private val fixed by lazy { FlexArchive(require(WorldExtractor.FIXED_FILE)) }
    private val globs by lazy { Globs(FlexArchive(require(WorldExtractor.GLOB_FILE))) }
    private val nonFixed by lazy {
        files.read(NEW_GAME_FILE)?.let { SaveGame.parse(it)[NONFIXED_FILE] }?.let(::FlexArchive)
    }
    private val frameCache = HashMap<Int, List<ShapeFrame>>()

    fun render(map: Int): MapDrawing {
        if (map !in 0 until fixed.entryCount) return MapDrawing.Missing(map, fixed.entryCount)
        val scene = MapScene(items(map), typeFlags, ::frames)
        val bounds = scene.bounds() ?: return MapDrawing.Empty
        if (bounds.width > MAX_SIDE || bounds.height > MAX_SIDE || bounds.width.toLong() * bounds.height > MAX_PIXELS) {
            return MapDrawing.TooLarge(bounds.width, bounds.height)
        }
        val argb = IntArray(bounds.width * bounds.height) { BACKGROUND }
        val order = scene.drawOrder(bounds)
        for (entry in order) {
            val frame = frames(entry.item.shape).getOrNull(entry.item.frame) ?: continue
            val blend = if (entry.info.has(ShapeFlag.TRANSL)) xform else null
            draw(frame, entry.item, blend, argb, bounds.width, bounds.height, -bounds.x, -bounds.y)
        }
        return MapDrawing.Image(bounds.width, bounds.height, argb, order.size)
    }

    private fun items(map: Int): List<MapItem> {
        val fixedItems = fixed.entry(map)?.let { MapReader.fixed(it, globs, typeFlags) }.orEmpty()
        val movable = nonFixed?.entry(map)?.let { MapReader.nonFixed(it, typeFlags) }.orEmpty()
        return fixedItems + movable
    }

    private fun frames(shape: Int): List<ShapeFrame> = frameCache.getOrPut(shape) {
        try {
            shapes.entry(shape)?.let(ShapeReader::read).orEmpty()
        } catch (_: ShapeFormatException) {
            emptyList()
        }
    }

    /** Disegna il fotogramma dell'oggetto, specchiato se serve; i pixel semitrasparenti si mescolano a ciò che c'è sotto. */
    private fun draw(frame: ShapeFrame, item: MapItem, blend: XForm?, target: IntArray, width: Int, height: Int, dx: Int, dy: Int) {
        val flip = item.flags and ItemFlag.FLIPPED != 0
        val originX = Projection.screenX(item.x, item.y) + dx
        val top = Projection.screenY(item.x, item.y, item.z) + dy - frame.yoff
        for (y in 0 until frame.height) {
            val ty = top + y
            if (ty !in 0 until height) continue
            for (x in 0 until frame.width) {
                if (!frame.isOpaque(x, y)) continue
                val tx = if (flip) originX + frame.xoff - x else originX - frame.xoff + x
                if (tx !in 0 until width) continue
                val index = frame.index(x, y)
                val at = ty * width + tx
                val color = blend?.blendColor(index)
                target[at] = if (color == null) palette[index] else over(color, target[at])
            }
        }
    }

    companion object {
        const val MAX_SIDE = 16_384
        const val MAX_PIXELS = 400_000_000L
        const val NEW_GAME_FILE = "SAVEGAME/U8SAVE.000"
        const val NONFIXED_FILE = "NONFIXED.DAT"
        const val BACKGROUND = 0xFF000000.toInt()

        /** Il colore [src] (con la sua trasparenza) sopra il colore opaco [dst]. */
        fun over(src: Int, dst: Int): Int {
            val a = src ushr 24
            fun mix(shift: Int) = ((src shr shift and 0xFF) * a + (dst shr shift and 0xFF) * (255 - a) + 127) / 255
            return Palette.argb(mix(16), mix(8), mix(0))
        }
    }

    private fun require(path: String): ByteArray = files.read(path) ?: error("manca $path")
}
