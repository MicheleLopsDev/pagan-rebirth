package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.CatalogOutput
import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.OriginalFiles
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsJson
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsKind
import io.github.michelelopsdev.paganrebirth.content.world.WorldKind
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsExtractor
import io.github.michelelopsdev.paganrebirth.content.world.MapDrawing
import io.github.michelelopsdev.paganrebirth.content.world.MapRenderer
import io.github.michelelopsdev.paganrebirth.content.world.WorldExtractor
import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.data.Globs
import io.github.michelelopsdev.paganrebirth.engine.data.MapReader
import io.github.michelelopsdev.paganrebirth.engine.data.SaveGame
import io.github.michelelopsdev.paganrebirth.engine.data.TypeFlags
import io.github.michelelopsdev.paganrebirth.engine.render.Camera
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.MapScene
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteSheet
import io.github.michelelopsdev.paganrebirth.engine.render.WorldPainter
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.io.path.createTempDirectory
import kotlinx.serialization.encodeToString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.measureTime

/**
 * Il disegno nuovo (WorldPainter con gli atlanti estratti) è uguale, pixel per pixel, alla mappa PNG della fase 1
 * (MapRenderer, confrontato con il fork), e una vista grande si disegna in fretta
 * (docs/17-sessione-7-mondo-nella-finestra.md). Estrae da sé, in una cartella temporanea, le parti che servono
 * (proprietà e atlanti delle shape, mappe, file originali). Senza u8.game.dir il test non fa nulla.
 */
class RealWorldPainterTest {
    private val gameFolder: File? = System.getProperty("u8.game.dir")?.let(::File)?.takeIf { it.isDirectory }
    private val extracted: ExtractedGame? by lazy { gameFolder?.let(::extract) }
    private val sheets = HashMap<Int, SpriteSheet?>()

    private fun sheet(game: ExtractedGame, shape: Int) = sheets.getOrPut(shape) { game.spriteSheet(shape, ::decode) }

    private fun extract(game: File): ExtractedGame {
        val out = createTempDirectory("u8-disegno").toFile().apply { deleteOnExit() }
        val files = GameFolderReader.read(game)
        val output = CatalogOutput(FolderOutput(out))
        GraphicsExtractor(files, output).extract(setOf(GraphicsKind.TYPEFLAG, GraphicsKind.SHAPES))
        WorldExtractor(files, output).extract(setOf(WorldKind.MAPS))
        OriginalFiles(files, output).copy()
        out.resolve(CatalogOutput.FILE).writeText(GraphicsJson.json.encodeToString(output.catalog(null) { out.resolve(it).readBytes() }))
        Runtime.getRuntime().addShutdownHook(Thread { out.deleteRecursively() })
        return assertIs<Opening.Ready>(ExtractedGame.open { out.resolve(it).takeIf(File::isFile)?.readBytes() }).game
    }

    private fun decode(png: ByteArray): IntArray? {
        val image = ImageIO.read(ByteArrayInputStream(png)) ?: return null
        return image.getRGB(0, 0, image.width, image.height, null, 0, image.width)
    }

    @Test
    fun `la mappa 3 come il PNG della fase 1`() {
        val game = gameFolder ?: return
        val extracted = extracted ?: return
        val files = GameFolderReader.read(game)
        val expected = assertIs<MapDrawing.Image>(MapRenderer(files).render(3))

        // Gli stessi oggetti di MapRenderer: fissi con i glob e mobili di NONFIXED.DAT, senza personaggi né zona in memoria.
        val typeFlags = TypeFlags(files.read(GraphicsExtractor.TYPEFLAG_FILE)!!)
        val globs = Globs(FlexArchive(files.read(WorldExtractor.GLOB_FILE)!!))
        val fixed = MapReader.fixed(FlexArchive(files.read(WorldExtractor.FIXED_FILE)!!).entry(3)!!, globs, typeFlags)
        val save = SaveGame.parse(files.read(MapRenderer.NEW_GAME_FILE)!!)
        val movable = MapReader.nonFixed(FlexArchive(save[MapRenderer.NONFIXED_FILE]!!).entry(3)!!, typeFlags)
        val scene = MapScene(fixed + movable, extracted.typeFlags, extracted::frames)
        val bounds = scene.bounds()!!
        assertEquals(expected.width to expected.height, bounds.width to bounds.height)

        val target = FrameBuffer(bounds.width, bounds.height)
        val drawn = WorldPainter(scene) { sheet(extracted, it) }.paint(bounds, target)
        assertEquals(expected.drawn, drawn)
        val different = expected.argb.indices.count { expected.argb[it] != target.argb[it] }
        assertEquals(0, different, "pixel diversi su ${expected.argb.size}")
    }

    @Test
    fun `una vista di 1920 x 1200 vicino all Avatar si disegna in fretta`() {
        val extracted = extracted ?: return
        val (map, avatar) = extracted.avatar()!!
        val scene = extracted.scene(map)
        val camera = Camera().apply { lookAt(avatar.x, avatar.y, avatar.z) }
        val view = camera.view(1920, 1200).let { it.copy(width = 1920, height = 1200) }
        val target = FrameBuffer(view.width, view.height)
        val painter = WorldPainter(scene) { sheet(extracted, it) }
        painter.paint(view, target)
        // La prima volta carica gli atlanti; poi conta solo il disegno.
        val times = List(5) { measureTime { painter.paint(view, target) }.inWholeMilliseconds }
        println("Vista 1920 x 1200 sulla mappa $map: ${times.joinToString()} ms")
        assertTrue(times.min() < 50, "disegno in ${times.min()} ms")
    }
}
