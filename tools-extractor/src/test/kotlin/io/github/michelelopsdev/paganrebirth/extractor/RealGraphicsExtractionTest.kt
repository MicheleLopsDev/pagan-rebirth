package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsExtractor
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsJson
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsKind
import io.github.michelelopsdev.paganrebirth.content.graphics.ShapeSheetJson
import java.io.File
import javax.imageio.ImageIO
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * La grafica della copia del maintainer si estrae (docs/12-sessione-2-palette-e-shape.md).
 * Le shape del mondo (95 MB in RGBA) si estraggono con la configurazione "estrai grafica", non qui,
 * per tenere veloci i test; qui le parti piccole. Senza u8.game.dir il test non fa nulla.
 */
class RealGraphicsExtractionTest {
    private val gameFolder: File? = System.getProperty("u8.game.dir")?.let(::File)?.takeIf { it.isDirectory }

    @Test
    fun `palette, typeflag, finestre, puntatori e caratteri`() {
        val game = gameFolder ?: return
        val out = createTempDirectory("u8-estratto").toFile()
        try {
            val kinds = GraphicsKind.entries.toSet() - GraphicsKind.SHAPES
            val report = GraphicsExtractor(GameFolderReader.read(game), FolderOutput(out)).extract(kinds)
            assertEquals(emptyList(), report.brokenShapes)
            assertEquals(emptyList(), report.warnings)
            assertEquals(186 + 42 + 3_172, report.frames)
            assertEquals(73, out.resolve("gumps").listFiles()!!.count { it.extension == "png" })
            assertEquals(16, out.resolve("fonts").listFiles()!!.count { it.extension == "png" })
            assertTrue(out.resolve("typeflag.json").isFile)

            // Il PNG ha la misura scritta nel suo JSON.
            val sheet = GraphicsJson.json.decodeFromString<ShapeSheetJson>(out.resolve("cursors.json").readText())
            val image = ImageIO.read(out.resolve("cursors.png"))
            assertEquals(sheet.atlasWidth to sheet.atlasHeight, image.width to image.height)
            assertEquals(42, sheet.frames.count { it.width > 0 })
        } finally {
            out.deleteRecursively()
        }
    }
}
