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
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlinx.serialization.encodeToString

/**
 * Una sola estrazione (TYPEFLAG, shape, mappe e file originali) per tutti i test sul gioco vero, in una cartella
 * temporanea cancellata alla fine. Null senza u8.game.dir.
 */
object ExtractedForTests {
    val game: ExtractedGame? by lazy {
        val folder = System.getProperty("u8.game.dir")?.let(::File)?.takeIf { it.isDirectory } ?: return@lazy null
        val out = createTempDirectory("u8-estratto-test").toFile()
        Runtime.getRuntime().addShutdownHook(Thread { out.deleteRecursively() })
        val files = GameFolderReader.read(folder)
        val output = CatalogOutput(FolderOutput(out))
        GraphicsExtractor(files, output).extract(setOf(GraphicsKind.TYPEFLAG, GraphicsKind.SHAPES))
        WorldExtractor(files, output).extract(setOf(WorldKind.MAPS, WorldKind.ANIM))
        OriginalFiles(files, output).copy()
        out.resolve(CatalogOutput.FILE).writeText(GraphicsJson.json.encodeToString(output.catalog(null) { out.resolve(it).readBytes() }))
        (ExtractedGame.open { out.resolve(it).takeIf(File::isFile)?.readBytes() } as Opening.Ready).game
    }
}
