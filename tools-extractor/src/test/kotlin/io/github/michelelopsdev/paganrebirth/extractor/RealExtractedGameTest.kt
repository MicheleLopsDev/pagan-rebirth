package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.CatalogOutput
import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.content.OriginalFiles
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsExtractor
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsJson
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsKind
import io.github.michelelopsdev.paganrebirth.content.world.MapRenderer
import io.github.michelelopsdev.paganrebirth.content.world.WorldExtractor
import io.github.michelelopsdev.paganrebirth.content.world.WorldKind
import io.github.michelelopsdev.paganrebirth.engine.data.CachedArea
import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.Globs
import io.github.michelelopsdev.paganrebirth.engine.data.MapReader
import io.github.michelelopsdev.paganrebirth.engine.data.SaveGame
import io.github.michelelopsdev.paganrebirth.engine.data.TypeFlags
import java.io.File
import kotlinx.serialization.encodeToString
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * La mappa 3 letta dalla cartella estratta ha gli stessi oggetti di quella letta dai file originali,
 * più i personaggi (docs/17-sessione-7-mondo-nella-finestra.md). Senza u8.game.dir il test non fa nulla.
 */
class RealExtractedGameTest {
    private val gameFolder: File? = System.getProperty("u8.game.dir")?.let(::File)?.takeIf { it.isDirectory }

    @Test
    fun `la mappa 3 dalla cartella estratta e dai file originali`() {
        val game = gameFolder ?: return
        val out = createTempDirectory("u8-mondo").toFile()
        try {
            val files = GameFolderReader.read(game)
            val output = CatalogOutput(FolderOutput(out))
            GraphicsExtractor(files, output).extract(setOf(GraphicsKind.TYPEFLAG))
            WorldExtractor(files, output).extract(setOf(WorldKind.MAPS))
            assertEquals(emptyList(), OriginalFiles(files, output).copy())
            out.resolve(CatalogOutput.FILE).writeText(GraphicsJson.json.encodeToString(output.catalog(null) { out.resolve(it).readBytes() }))

            val extracted = assertIs<Opening.Ready>(ExtractedGame.open { out.resolve(it).takeIf(File::isFile)?.readBytes() }).game
            assertEquals(42, extracted.maps.size)
            val layers = extracted.map(3)

            val typeFlags = TypeFlags(files.read(GraphicsExtractor.TYPEFLAG_FILE)!!)
            val globs = Globs(FlexArchive(files.read(WorldExtractor.GLOB_FILE)!!))
            val fixed = MapReader.fixed(FlexArchive(files.read(WorldExtractor.FIXED_FILE)!!).entry(3)!!, globs, typeFlags)
            val save = SaveGame.parse(files.read(MapRenderer.NEW_GAME_FILE)!!)
            val movable = MapReader.nonFixed(FlexArchive(save["NONFIXED.DAT"]!!).entry(3)!!, typeFlags)
            // Fuori dalla zona che il gioco aveva in memoria gli oggetti sono quelli dei file; dentro, quelli della memoria.
            val cache = FlexArchive(save["ITEMCACH.DAT"]!!)
            val area = CachedArea.parse(cache.entry(0)!!, cache.entry(1)!!)!!
            assertEquals(3, area.map)
            fun outside(items: List<MapItem>) = items.filter { CachedArea.chunkOf(it.x, it.y) !in area.chunks }
            assertEquals(outside(fixed), outside(layers.fixed))
            assertEquals(outside(movable), outside(layers.movable))
            // Gli oggetti in memoria che non sono fissi diventano lo strato mobile della zona.
            val heldMovable = layers.movable.size - outside(layers.movable).size
            assertTrue(heldMovable > 0)

            val (map, avatar) = extracted.avatar()!!
            assertEquals(1, avatar.shape)
            assertTrue(avatar in extracted.map(map).actors)
            assertTrue(layers.actors.isNotEmpty())
            println("Mappa 3: zona in memoria di ${area.chunks.size} blocchi e ${area.items.size} oggetti; ${layers.fixed.size} fissi, ${layers.movable.size} mobili, ${layers.actors.size} personaggi; Avatar sulla mappa $map a ${avatar.x}, ${avatar.y}, ${avatar.z}")
        } finally {
            out.deleteRecursively()
        }
    }
}
