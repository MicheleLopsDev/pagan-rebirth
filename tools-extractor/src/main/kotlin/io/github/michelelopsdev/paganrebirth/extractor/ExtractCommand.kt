package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsExtractor
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsKind
import java.io.File
import kotlin.time.measureTimedValue

/** I tipi che --extract-only conosce: "graphics" per tutta la grafica, oppure una parte sola. */
val EXTRACT_TYPES: List<String> = listOf("graphics") + GraphicsKind.entries.map { it.id }

/** --extract-only: estrae una parte delle risorse da [gameFolder] in [outputFolder]. */
fun extractCommand(type: String, gameFolder: File, outputFolder: File) {
    val kinds = when (type) {
        "graphics" -> GraphicsKind.entries.toSet()
        else -> setOf(GraphicsKind.entries.first { it.id == type })
    }
    println("Cartella del gioco: $gameFolder")
    println("Uscita: ${outputFolder.absolutePath}")
    val files = GameFolderReader.read(gameFolder)
    val (report, time) = measureTimedValue { GraphicsExtractor(files, FolderOutput(outputFolder)).extract(kinds) }
    println("Scritti ${report.filesWritten} file con ${report.frames} fotogrammi in ${time.inWholeMilliseconds / 1000.0} secondi.")
    println("Memoria dei fotogrammi decodificati in RGBA: ${report.argbBytes / (1024 * 1024)} MB.")
    report.warnings.forEach { println("Avviso: $it") }
    if (report.brokenShapes.isEmpty()) {
        println("Nessuna shape rotta.")
    } else {
        println("Shape rotte (${report.brokenShapes.size}), lasciate vuote:")
        report.brokenShapes.forEach { println("  $it") }
    }
}
