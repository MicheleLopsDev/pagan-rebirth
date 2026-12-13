package io.github.michelelopsdev.paganrebirth.content.graphics

import io.github.michelelopsdev.paganrebirth.content.graphics.FakeGame.flexOf
import io.github.michelelopsdev.paganrebirth.content.graphics.FakeGame.shapeOf
import io.github.michelelopsdev.paganrebirth.content.graphics.FakeGame.solidFrame
import io.github.michelelopsdev.paganrebirth.engine.data.GameFiles
import io.github.michelelopsdev.paganrebirth.engine.data.Palette
import io.github.michelelopsdev.paganrebirth.engine.data.XForm
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GraphicsExtractorTest {
    // Colore 5 rosso, colore 8 verde (ma nelle shape traslucide l'8 diventa il primo colore di XForm).
    private val palette = ByteArray(Palette.FILE_SIZE).also { it[4 + 15] = 63; it[4 + 24 + 1] = 63 }

    // Shape 1 normale, shape 2 traslucida (TYPEFLAG byte 1, bit 0x08), shape 3 rotta.
    private val typeFlags = ByteArray(8 * 4).also { it[2 * 8 + 1] = 0x08 }

    private val shapes = flexOf(
        null,
        shapeOf(solidFrame(2, 2, 5, xoff = 1, yoff = 2), null, solidFrame(3, 1, 5)),
        shapeOf(solidFrame(1, 1, 8)),
        byteArrayOf(0, 0, 0, 0, 9, 0), // dice 9 fotogrammi ma la tabella non c'è
    )

    // Carattere 0 con 256 simboli: c'è solo la "à" (0x85).
    private val fonts = flexOf(shapeOf(*Array(256) { if (it == 0x85) solidFrame(2, 3, 5, yoff = 2) else null }))

    private val game = GameFiles(
        mapOf(
            "STATIC/U8PAL.PAL" to palette,
            "STATIC/TYPEFLAG.DAT" to typeFlags,
            "STATIC/U8SHAPES.FLX" to shapes,
            "STATIC/U8GUMPS.FLX" to flexOf(shapeOf(solidFrame(4, 4, 5))),
            "STATIC/U8MOUSE.SHP" to shapeOf(solidFrame(1, 1, 5), solidFrame(1, 1, 5)),
            "STATIC/U8FONTS.FLX" to fonts,
        ),
    )

    private fun extract(): Pair<MemoryOutput, GraphicsReport> {
        val output = MemoryOutput()
        return output to GraphicsExtractor(game, output).extract()
    }

    @Test
    fun `scrive tutti i file attesi`() {
        val (output, report) = extract()
        assertEquals(
            setOf("palette.png", "shapes/0001.png", "shapes/0002.png", "gumps/000.png", "cursors.png", "fonts/00.png"),
            output.pngs.keys,
        )
        assertEquals(
            setOf(
                "palette.json", "xform.json", "typeflag.json", "shapes/0001.json", "shapes/0002.json",
                "gumps/000.json", "cursors.json", "fonts/00.json", "fonts/fonts.json",
            ),
            output.texts.keys,
        )
        assertEquals(15, report.filesWritten)
        assertEquals(7, report.frames)
        assertEquals(1, report.brokenShapes.size, "la shape 3 è rotta, ma l'estrazione continua")
        assertTrue(report.warnings.single().contains("XFORMPAL"), "manca XFORMPAL.DAT: si usano i colori del fork")
    }

    @Test
    fun `il JSON di una shape si rilegge con i rettangoli dell'atlante`() {
        val (output, _) = extract()
        val sheet = GraphicsJson.json.decodeFromString<ShapeSheetJson>(output.texts.getValue("shapes/0001.json"))
        assertEquals(1, sheet.shape)
        assertEquals(6, sheet.atlasWidth)
        assertEquals(2, sheet.atlasHeight)
        assertEquals(FrameJson(0, 0, 2, 2, 1, 2), sheet.frames[0])
        assertEquals(FrameJson(), sheet.frames[1])
        assertEquals(FrameJson(3, 0, 3, 1), sheet.frames[2])
        assertEquals(false, sheet.translucent)
    }

    @Test
    fun `la shape traslucida ha i pixel di XForm`() {
        val (output, _) = extract()
        val (_, pixels) = output.pngs.getValue("shapes/0002.png")
        assertEquals(XForm.DEFAULT.blendColor(8), pixels[0])
        assertTrue(GraphicsJson.json.decodeFromString<ShapeSheetJson>(output.texts.getValue("shapes/0002.json")).translucent)
        val (_, gump) = output.pngs.getValue("gumps/000.png")
        assertEquals(Palette.parse(palette)[5], gump[0], "le finestre non sono mai traslucide")
    }

    @Test
    fun `i caratteri dicono quali lettere accentate mancano`() {
        val (output, _) = extract()
        val info = GraphicsJson.json.decodeFromString<FontsJson>(output.texts.getValue("fonts/fonts.json")).fonts.single()
        assertEquals("èéìòùóÉ", info.missingItalian)
        assertEquals(3, info.height)
        assertEquals(2, info.baseline)
    }

    @Test
    fun `palette e typeflag in JSON`() {
        val (output, _) = extract()
        val colors = GraphicsJson.json.decodeFromString<PaletteJson>(output.texts.getValue("palette.json")).colors
        assertEquals("#FF0000", colors[5])
        assertEquals("#00FF00", colors[8])
        val shapes = GraphicsJson.json.decodeFromString<TypeFlagJson>(output.texts.getValue("typeflag.json")).shapes
        assertEquals(listOf("TRANSL"), shapes[2].flags)
        assertEquals("0008000000000000", shapes[2].raw)
    }

    @Test
    fun `si può estrarre una parte sola`() {
        val output = MemoryOutput()
        GraphicsExtractor(game, output).extract(setOf(GraphicsKind.CURSORS))
        assertEquals(setOf("cursors.json"), output.texts.keys)
    }
}
