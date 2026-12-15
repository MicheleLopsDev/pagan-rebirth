package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.CatalogJson
import io.github.michelelopsdev.paganrebirth.content.CatalogOutput
import io.github.michelelopsdev.paganrebirth.content.OriginalFiles
import io.github.michelelopsdev.paganrebirth.content.SupportedGame
import io.github.michelelopsdev.paganrebirth.content.audio.AudioReport
import io.github.michelelopsdev.paganrebirth.content.film.FilmKind
import io.github.michelelopsdev.paganrebirth.content.film.FilmReport
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsJson
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsReport
import io.github.michelelopsdev.paganrebirth.content.text.TextReport
import io.github.michelelopsdev.paganrebirth.content.world.WorldReport
import java.io.File
import kotlinx.serialization.encodeToString
import kotlin.time.measureTime

/** Com'è andata --extract: la copia riconosciuta (o null), i resoconti di ogni parte e il catalogo. */
data class ExtractAllReport(
    val game: SupportedGame?,
    val graphics: GraphicsReport,
    val world: WorldReport,
    val texts: TextReport,
    val audio: AudioReport,
    val films: FilmReport,
    val weapons: FilmReport,
    val catalog: CatalogJson,
    /** I file da copiare nel formato originale che mancavano. */
    val originalWarnings: List<String>,
)

/**
 * --extract: riconosce la copia, estrae tutto da [gameFolder] in [outputFolder] (grafica, mondo, script e testi,
 * audio, filmati, armi), copia i file che restano nel formato originale e alla fine scrive catalog.json (docs/16-sessione-6-filmati-armi-catalogo.md).
 * Se la copia non è riconosciuta l'estrazione si fa lo stesso, e il catalogo ha game null.
 */
fun extractAllCommand(gameFolder: File, outputFolder: File): ExtractAllReport {
    val game = verifyCommand(gameFolder)
    val files = GameFolderReader.read(gameFolder)
    val output = CatalogOutput(FolderOutput(outputFolder))
    fun part(type: String): ExtractReports {
        println()
        return extractCommand(type, gameFolder, outputFolder, files, output)
    }
    val graphics = part("graphics").graphics!!
    val world = part("world").world!!
    val texts = part(USECODE_TYPE).texts!!
    val audio = part("audio").audio!!
    val films = part(FilmKind.FILMS.id).films!!
    val weapons = part(FilmKind.WEAPONS.id).films!!
    println()
    val originalWarnings = OriginalFiles(files, output).copy()
    println("File nel formato originale copiati: ${OriginalFiles.FILES.size - originalWarnings.size} su ${OriginalFiles.FILES.size}.")
    originalWarnings.forEach { println("Avviso: $it") }
    lateinit var catalog: CatalogJson
    val time = measureTime {
        catalog = output.catalog(game?.id) { outputFolder.resolve(it).readBytes() }
        outputFolder.resolve(CatalogOutput.FILE).writeText(GraphicsJson.json.encodeToString(catalog), Charsets.UTF_8)
    }
    println("Catalogo: ${catalog.fileCount} file, ${catalog.totalBytes / (1024 * 1024)} MB, in ${outputFolder.resolve(CatalogOutput.FILE).absolutePath}")
    println("Catalogo scritto in ${time.inWholeMilliseconds / 1000.0} secondi.")
    return ExtractAllReport(game, graphics, world, texts, audio, films, weapons, catalog, originalWarnings)
}
