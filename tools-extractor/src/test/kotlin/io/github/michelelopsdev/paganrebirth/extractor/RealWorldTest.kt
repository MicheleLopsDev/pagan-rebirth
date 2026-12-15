package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.CatalogOutput
import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.content.OriginalFiles
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsExtractor
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsJson
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsKind
import io.github.michelelopsdev.paganrebirth.content.world.WorldExtractor
import io.github.michelelopsdev.paganrebirth.content.world.WorldKind
import io.github.michelelopsdev.paganrebirth.engine.world.FastArea
import io.github.michelelopsdev.paganrebirth.engine.world.animated
import io.github.michelelopsdev.paganrebirth.engine.world.searchArea
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.measureTimedValue
import kotlinx.serialization.encodeToString

/**
 * Il mondo vivo della mappa 3 nella partita nuova è uguale a quello del fork (World::build con U8SAVE.000): stesse cose,
 * stessi numeri, stesso contenuto dei contenitori, stesse uova, stessa ricerca intorno all'Avatar (docs/19).
 * I numeri del fork vengono da un programma Rust che sta solo nel container. Senza u8.game.dir il test non fa nulla.
 */
class RealWorldTest {
    private val gameFolder: File? = System.getProperty("u8.game.dir")?.let(::File)?.takeIf { it.isDirectory }

    @Test
    fun `il mondo della partita nuova si carica come nel fork`() {
        val game = gameFolder ?: return
        val out = createTempDirectory("u8-mondo-vivo").toFile()
        try {
            val files = GameFolderReader.read(game)
            val output = CatalogOutput(FolderOutput(out))
            GraphicsExtractor(files, output).extract(setOf(GraphicsKind.TYPEFLAG, GraphicsKind.SHAPES))
            WorldExtractor(files, output).extract(setOf(WorldKind.MAPS))
            OriginalFiles(files, output).copy()
            out.resolve(CatalogOutput.FILE).writeText(GraphicsJson.json.encodeToString(output.catalog(null) { out.resolve(it).readBytes() }))
            val extracted = assertIs<Opening.Ready>(ExtractedGame.open { out.resolve(it).takeIf(File::isFile)?.readBytes() }).game

            val (w, time) = measureTimedValue { extracted.world(3) }
            val n = w.size
            val inside = (0 until n).count { w.entry(it).parent != null && !w.entry(it).gone }
            val globs = (0 until n).count { w.entry(it).glob }
            val sum = (0 until n).sumOf { i ->
                val e = w.entry(i)
                e.item.x * 3L + e.item.y * 5L + e.item.shape * 7L + e.item.frame + w.id(i) * 13L + (e.parent ?: 0) * 17L
            }
            println("Mondo della mappa 3: $n voci, ${w.objects().size} sulla mappa, $inside dentro qualcosa, $globs da glob, " +
                "${w.eggs().size} uova, ${w.animated()} animate, in $time")
            assertEquals(listOf(20_940, 20_911, 29, 18_940, 31, 31), listOf(n, w.objects().size, inside, globs, w.eggs().size, w.animated()))
            assertEquals(4_195_451_168L, sum, "posizioni, shape, fotogrammi, numeri e contenitori come nel fork")
            assertEquals(
                listOf(13886, 13911, 14789, 21092, 21093, 14796, 21099, 21100, 21101, 21102, 21103, 1, 2),
                w.searchArea(14527, 5887, 256),
                "la ricerca intorno all'Avatar, nell'ordine del fork",
            )
            assertTrue(FastArea().update(w, 14527 to 5887).entered.isNotEmpty())
        } finally {
            out.deleteRecursively()
        }
    }
}
