package io.github.michelelopsdev.paganrebirth.content.graphics

import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.data.GameFiles
import io.github.michelelopsdev.paganrebirth.engine.data.Palette
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFlag
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFormatException
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFrame
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeReader
import io.github.michelelopsdev.paganrebirth.engine.data.TypeFlags
import io.github.michelelopsdev.paganrebirth.engine.data.XForm
import kotlinx.serialization.encodeToString

/** Le parti della grafica che si possono estrarre una alla volta (--extract-only). */
enum class GraphicsKind(val id: String) {
    PALETTE("palette"),
    TYPEFLAG("typeflag"),
    SHAPES("shapes"),
    GUMPS("gumps"),
    CURSORS("cursors"),
    FONTS("fonts"),
}

/** Com'è andata: file scritti, fotogrammi, shape rotte, memoria dei fotogrammi decodificati in RGBA, avvisi. */
data class GraphicsReport(
    val filesWritten: Int,
    val frames: Int,
    val argbBytes: Long,
    val brokenShapes: List<String>,
    val warnings: List<String>,
)

/** Estrae palette, proprietà delle shape, shape, finestre, puntatori e caratteri in PNG e JSON. */
class GraphicsExtractor(private val files: GameFiles, private val output: ExtractOutput) {
    private var filesWritten = 0
    private var frames = 0
    private var argbBytes = 0L
    private val brokenShapes = mutableListOf<String>()
    private val warnings = mutableListOf<String>()

    private val palette by lazy { Palette.parse(require(PALETTE_FILE)) }
    private val typeFlags by lazy { TypeFlags(require(TYPEFLAG_FILE)) }
    private val xform by lazy {
        files.read(XFORM_FILE)?.let { XForm.parse(FlexArchive(it)) }
            ?: XForm.DEFAULT.also { warnings += "$XFORM_FILE mancante o incompleto: si usano i colori del fork" }
    }

    fun extract(kinds: Set<GraphicsKind> = GraphicsKind.entries.toSet()): GraphicsReport {
        if (GraphicsKind.PALETTE in kinds) extractPalette()
        if (GraphicsKind.TYPEFLAG in kinds) extractTypeFlags()
        if (GraphicsKind.SHAPES in kinds) extractFlex(SHAPES_FILE, "shapes", digits = 4, translucency = true)
        if (GraphicsKind.GUMPS in kinds) extractFlex(GUMPS_FILE, "gumps", digits = 3, translucency = false)
        if (GraphicsKind.CURSORS in kinds) extractCursors()
        if (GraphicsKind.FONTS in kinds) extractFonts()
        return GraphicsReport(filesWritten, frames, argbBytes, brokenShapes.toList(), warnings.toList())
    }

    private fun extractPalette() {
        writeJson("palette.json", PaletteJson(List(Palette.SIZE) { GraphicsJson.rgbHex(palette[it]) }))
        // 16 x 16 quadretti da 8 pixel, per guardarla.
        val side = 16 * SWATCH
        writePng("palette.png", side, side, IntArray(side * side) { p -> palette[(p / side / SWATCH) * 16 + (p % side) / SWATCH] })
        val blend = (XForm.FIRST_INDEX until XForm.FIRST_INDEX + XForm.COUNT).map { GraphicsJson.rgbaHex(xform.blendColor(it)!!) }
        writeJson("xform.json", XFormJson(XForm.FIRST_INDEX, blend, List(Palette.SIZE) { xform.unseenIndex(it) }))
    }

    private fun extractTypeFlags() {
        val shapes = (0 until typeFlags.count).map { shape ->
            val info = typeFlags[shape]
            ShapeInfoJson(
                shape = shape,
                raw = typeFlags.raw(shape).joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') },
                flags = FLAG_NAMES.filter { (flag, _) -> info.has(flag) }.map { it.second },
                family = info.family,
                x = info.x, y = info.y, z = info.z,
                weight = info.weight, volume = info.volume, equip = info.equip,
                animType = info.animType, animData = info.animData, animSpeed = info.animSpeed,
            )
        }
        writeJson("typeflag.json", TypeFlagJson(shapes))
    }

    private fun extractFlex(path: String, folder: String, digits: Int, translucency: Boolean) {
        val flex = FlexArchive(require(path))
        for (shape in 0 until flex.entryCount) {
            val frames = readShape(flex, path, shape) ?: continue
            val translucent = translucency && typeFlags[shape].has(ShapeFlag.TRANSL)
            writeSheet("$folder/${shape.toString().padStart(digits, '0')}", shape, frames, translucent)
        }
    }

    private fun extractCursors() {
        val frames = try {
            ShapeReader.read(require(MOUSE_FILE))
        } catch (e: ShapeFormatException) {
            brokenShapes += "$MOUSE_FILE: ${e.message}"
            return
        }
        writeSheet("cursors", 0, frames, translucent = false)
    }

    private fun extractFonts() {
        val flex = FlexArchive(require(FONTS_FILE))
        val fonts = (0 until flex.entryCount).mapNotNull { font ->
            val glyphs = readShape(flex, FONTS_FILE, font) ?: return@mapNotNull null
            writeSheet("fonts/${font.toString().padStart(2, '0')}", font, glyphs, translucent = false)
            val missing = ITALIAN_LETTERS.filter { (_, byte) -> glyphs.getOrNull(byte)?.isEmpty ?: true }.keys
            FontInfoJson(
                font = font,
                height = glyphs.maxOfOrNull { it.height } ?: 0,
                baseline = glyphs.maxOfOrNull { it.yoff } ?: 0,
                missingItalian = missing.joinToString(""),
            )
        }
        writeJson("fonts/fonts.json", FontsJson(fonts))
    }

    /** I fotogrammi di una voce; null se la voce è vuota o la shape è rotta (si annota e si va avanti). */
    private fun readShape(flex: FlexArchive, path: String, shape: Int): List<ShapeFrame>? {
        val bytes = flex.entry(shape) ?: return null
        return try {
            ShapeReader.read(bytes)
        } catch (e: ShapeFormatException) {
            brokenShapes += "$path $shape: ${e.message}"
            null
        }
    }

    /** L'atlante PNG e il suo JSON; niente se tutti i fotogrammi sono vuoti. */
    private fun writeSheet(basePath: String, shape: Int, frames: List<ShapeFrame>, translucent: Boolean) {
        val layout = AtlasPacker.pack(frames)
        if (layout.isEmpty) return
        val atlas = IntArray(layout.width * layout.height)
        val blend = if (translucent) xform else null
        val frameJson = frames.mapIndexed { i, frame ->
            val slot = layout.slots[i] ?: return@mapIndexed FrameJson(xoff = frame.xoff, yoff = frame.yoff)
            frame.drawArgb(palette, blend, atlas, layout.width, slot.x, slot.y)
            this.frames++
            argbBytes += frame.width.toLong() * frame.height * 4
            FrameJson(slot.x, slot.y, frame.width, frame.height, frame.xoff, frame.yoff)
        }
        writePng("$basePath.png", layout.width, layout.height, atlas)
        writeJson("$basePath.json", ShapeSheetJson(shape, layout.width, layout.height, translucent, frameJson))
    }

    private fun require(path: String): ByteArray = files.read(path) ?: error("manca $path")

    private fun writePng(path: String, width: Int, height: Int, argb: IntArray) {
        output.writePng(path, width, height, argb)
        filesWritten++
    }

    private inline fun <reified T> writeJson(path: String, value: T) {
        output.writeText(path, GraphicsJson.json.encodeToString(value) + "\n")
        filesWritten++
    }

    companion object {
        const val PALETTE_FILE = "STATIC/U8PAL.PAL"
        const val XFORM_FILE = "STATIC/XFORMPAL.DAT"
        const val TYPEFLAG_FILE = "STATIC/TYPEFLAG.DAT"
        const val SHAPES_FILE = "STATIC/U8SHAPES.FLX"
        const val GUMPS_FILE = "STATIC/U8GUMPS.FLX"
        const val MOUSE_FILE = "STATIC/U8MOUSE.SHP"
        const val FONTS_FILE = "STATIC/U8FONTS.FLX"
        private const val SWATCH = 8

        /** Le lettere accentate italiane e il loro byte nella code page 437 (la È non c'è). */
        val ITALIAN_LETTERS = linkedMapOf('à' to 0x85, 'è' to 0x8A, 'é' to 0x82, 'ì' to 0x8D, 'ò' to 0x95, 'ù' to 0x97, 'ó' to 0xA2, 'É' to 0x90)

        private val FLAG_NAMES = listOf(
            ShapeFlag.FIXED to "FIXED", ShapeFlag.SOLID to "SOLID", ShapeFlag.SEA to "SEA", ShapeFlag.LAND to "LAND",
            ShapeFlag.OCCL to "OCCL", ShapeFlag.BAG to "BAG", ShapeFlag.DAMAGING to "DAMAGING", ShapeFlag.NOISY to "NOISY",
            ShapeFlag.DRAW to "DRAW", ShapeFlag.IGNORE to "IGNORE", ShapeFlag.ROOF to "ROOF", ShapeFlag.TRANSL to "TRANSL",
            ShapeFlag.EDITOR to "EDITOR", ShapeFlag.OVER to "OVER",
        )
    }
}
