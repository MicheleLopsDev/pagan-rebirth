package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsExtractor
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsKind
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsReport
import io.github.michelelopsdev.paganrebirth.content.world.WorldExtractor
import io.github.michelelopsdev.paganrebirth.content.world.WorldKind
import io.github.michelelopsdev.paganrebirth.content.world.WorldReport
import java.io.File
import kotlin.time.measureTime

/**
 * I tipi che --extract-only conosce: "graphics" e "world" per un gruppo intero, oppure una parte sola.
 */
val EXTRACT_TYPES: List<String> =
    listOf("graphics", "world") + GraphicsKind.entries.map { it.id } + WorldKind.entries.map { it.id }

/** I resoconti di un'estrazione: null per la parte che non si è estratta. */
data class ExtractReports(val graphics: GraphicsReport?, val world: WorldReport?)

/** --extract-only: estrae una parte delle risorse da [gameFolder] in [outputFolder]. */
fun extractCommand(type: String, gameFolder: File, outputFolder: File): ExtractReports {
    val graphics = when (type) {
        "graphics" -> GraphicsKind.entries.toSet()
        else -> GraphicsKind.entries.filter { it.id == type }.toSet()
    }
    val world = when (type) {
        "world" -> WorldKind.entries.toSet()
        else -> WorldKind.entries.filter { it.id == type }.toSet()
    }
    println("Cartella del gioco: $gameFolder")
    println("Uscita: ${outputFolder.absolutePath}")
    val files = GameFolderReader.read(gameFolder)
    val output = FolderOutput(outputFolder)
    var graphicsReport: GraphicsReport? = null
    var worldReport: WorldReport? = null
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
    return ExtractReports(graphicsReport, worldReport)
}
