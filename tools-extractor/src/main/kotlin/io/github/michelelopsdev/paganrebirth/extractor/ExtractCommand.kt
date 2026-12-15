package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.audio.AudioExtractor
import io.github.michelelopsdev.paganrebirth.content.audio.AudioKind
import io.github.michelelopsdev.paganrebirth.content.audio.AudioReport
import io.github.michelelopsdev.paganrebirth.content.film.FilmExtractor
import io.github.michelelopsdev.paganrebirth.content.film.FilmKind
import io.github.michelelopsdev.paganrebirth.content.film.FilmReport
import io.github.michelelopsdev.paganrebirth.content.graphics.ExtractOutput
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsExtractor
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsKind
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsReport
import io.github.michelelopsdev.paganrebirth.content.text.TextExtractor
import io.github.michelelopsdev.paganrebirth.content.text.TextReport
import io.github.michelelopsdev.paganrebirth.content.world.WorldExtractor
import io.github.michelelopsdev.paganrebirth.content.world.WorldKind
import io.github.michelelopsdev.paganrebirth.content.world.WorldReport
import io.github.michelelopsdev.paganrebirth.engine.data.GameFiles
import java.io.File
import kotlin.time.measureTime

/**
 * I tipi che --extract-only conosce: "graphics" e "world" per un gruppo intero, oppure una parte sola;
 * "usecode" per lo script e i testi; "audio" per suoni, parlato e musica (o una parte sola);
 * "films" per i filmati e "weapons" per la tabella delle armi.
 */
val EXTRACT_TYPES: List<String> =
    listOf("graphics", "world", USECODE_TYPE, "audio") + GraphicsKind.entries.map { it.id } + WorldKind.entries.map { it.id } +
        AudioKind.entries.map { it.id } + FilmKind.entries.map { it.id }

const val USECODE_TYPE = "usecode"

/** I resoconti di un'estrazione: null per la parte che non si è estratta. */
data class ExtractReports(
    val graphics: GraphicsReport?,
    val world: WorldReport?,
    val texts: TextReport? = null,
    val audio: AudioReport? = null,
    val films: FilmReport? = null,
)

/**
 * --extract-only: estrae una parte delle risorse da [gameFolder] in [outputFolder].
 * [files] e [output] si passano quando --extract fa tutte le parti di seguito.
 */
fun extractCommand(
    type: String,
    gameFolder: File,
    outputFolder: File,
    files: GameFiles = GameFolderReader.read(gameFolder),
    output: ExtractOutput = FolderOutput(outputFolder),
): ExtractReports {
    val graphics = when (type) {
        "graphics" -> GraphicsKind.entries.toSet()
        else -> GraphicsKind.entries.filter { it.id == type }.toSet()
    }
    val world = when (type) {
        "world" -> WorldKind.entries.toSet()
        else -> WorldKind.entries.filter { it.id == type }.toSet()
    }
    val audio = when (type) {
        "audio" -> AudioKind.entries.toSet()
        else -> AudioKind.entries.filter { it.id == type }.toSet()
    }
    val film = FilmKind.entries.filter { it.id == type }.toSet()
    println("Cartella del gioco: $gameFolder")
    println("Uscita: ${outputFolder.absolutePath}")
    var graphicsReport: GraphicsReport? = null
    var worldReport: WorldReport? = null
    var textReport: TextReport? = null
    var audioReport: AudioReport? = null
    var filmReport: FilmReport? = null
    if (graphics.isNotEmpty()) {
        val time = measureTime {
            val report = GraphicsExtractor(files, output).extract(graphics)
            graphicsReport = report
            println("Grafica: ${report.filesWritten} file con ${report.frames} fotogrammi.")
            println("Memoria dei fotogrammi decodificati in RGBA: ${report.argbBytes / (1024 * 1024)} MB.")
            report.warnings.forEach { println("Avviso: $it") }
            if (report.brokenShapes.isEmpty()) {
                println("Nessuna shape rotta.")
            } else {
                println("Shape rotte (${report.brokenShapes.size}), lasciate vuote:")
                report.brokenShapes.forEach { println("  $it") }
            }
        }
        println("Grafica estratta in ${time.inWholeMilliseconds / 1000.0} secondi.")
    }
    if (world.isNotEmpty()) {
        val time = measureTime {
            val r = WorldExtractor(files, output).extract(world)
            worldReport = r
            println("Mondo: ${r.filesWritten} file; ${r.maps} mappe con ${r.records} record, ${r.globs} glob, ${r.animatedShapes} shape con animazioni, ${r.overlayActions} azioni con l'arma.")
        }
        println("Mondo estratto in ${time.inWholeMilliseconds / 1000.0} secondi.")
    }
    if (type == USECODE_TYPE) {
        val time = measureTime {
            val r = TextExtractor(files, output).extract()
            textReport = r
            println("Script e testi: ${r.filesWritten} file.")
            printTextReport(r, top = 10)
        }
        println("Script e testi estratti in ${time.inWholeMilliseconds / 1000.0} secondi.")
    }
    if (audio.isNotEmpty()) {
        val time = measureTime {
            val r = AudioExtractor(files, output).extract(audio)
            audioReport = r
            println("Audio: ${r.filesWritten} file; ${r.sounds} effetti (${r.soundSeconds.toInt()} s), ${r.speechLines} battute (${r.speechSeconds.toInt()} s), ${r.songs} brani (${(r.musicSeconds / 60).toInt()} min).")
            r.warnings.forEach { println("Avviso: $it") }
            r.problems.forEach { println("Problema: $it") }
        }
        println("Audio estratto in ${time.inWholeMilliseconds / 1000.0} secondi.")
    }
    if (film.isNotEmpty()) {
        val time = measureTime {
            val r = FilmExtractor(files, output).extract(film)
            filmReport = r
            if (FilmKind.FILMS in film) println("Filmati: ${r.films}, ${r.pictures} immagini, ${r.lines} battute, ${r.subtitles} sottotitoli.")
            if (FilmKind.WEAPONS in film) println("Armi: ${r.weapons}.")
            r.warnings.forEach { println("Avviso: $it") }
        }
        println("Filmati e armi estratti in ${time.inWholeMilliseconds / 1000.0} secondi.")
    }
    return ExtractReports(graphicsReport, worldReport, textReport, audioReport, filmReport)
}
