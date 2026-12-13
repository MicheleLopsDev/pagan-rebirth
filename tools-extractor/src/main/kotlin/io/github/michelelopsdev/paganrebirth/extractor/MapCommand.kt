package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.world.MapDrawing
import io.github.michelelopsdev.paganrebirth.content.world.MapRenderer
import java.io.File
import kotlin.time.measureTime

/** Il PNG di una mappa quando non si indica dove scriverlo: games/u8/map-003.png. */
fun defaultMapFile(map: Int): File = File("games/u8/map-${map.toString().padStart(3, '0')}.png")

/** --map: disegna la mappa [map] in [png]; restituisce l'immagine, o null se non si è potuta disegnare. */
fun mapCommand(map: Int, gameFolder: File, png: File): MapDrawing.Image? {
    println("Cartella del gioco: $gameFolder")
    var image: MapDrawing.Image? = null
    val time = measureTime {
        when (val drawing = MapRenderer(GameFolderReader.read(gameFolder)).render(map)) {
            is MapDrawing.Image -> {
                png.absoluteFile.parentFile.mkdirs()
                FolderOutput(png.absoluteFile.parentFile).writePng(png.name, drawing.width, drawing.height, drawing.argb)
                println("Mappa $map: ${drawing.width} x ${drawing.height} pixel, ${drawing.drawn} oggetti disegnati.")
                println("Scritta in ${png.absolutePath}")
                image = drawing
            }
            MapDrawing.Empty -> println("La mappa $map non ha niente da disegnare: nessun PNG.")
            is MapDrawing.Missing -> println("La mappa $map non esiste: le mappe vanno da 0 a ${drawing.mapCount - 1}.")
            is MapDrawing.TooLarge ->
                println("La mappa $map sarebbe ${drawing.width} x ${drawing.height} pixel: troppo grande per un PNG.")
        }
    }
    println("Mappa disegnata in ${time.inWholeMilliseconds / 1000.0} secondi.")
    return image
}

/**
 * --full-check: la prova completa in un colpo (docs/13-sessione-3-mappe.md): verifica della copia,
 * estrazione di grafica e mondo in [outputFolder], disegno della mappa [map]; alla fine un riepilogo.
 * Restituisce true se tutto è andato bene.
 */
fun fullCheckCommand(gameFolder: File, outputFolder: File, map: Int = FULL_CHECK_MAP): Boolean {
    println("== 1/4 Verifica della copia ==")
    val recognized = verifyCommand(gameFolder)
    println()
    println("== 2/4 Estrazione della grafica ==")
    val graphics = extractCommand("graphics", gameFolder, outputFolder).graphics!!
    println()
    println("== 3/4 Estrazione del mondo ==")
    val world = extractCommand("world", gameFolder, outputFolder).world!!
    println()
    println("== 4/4 Disegno della mappa $map ==")
    val png = defaultMapFile(map)
    val image = mapCommand(map, gameFolder, png)

    val graphicsOk = graphics.brokenShapes.isEmpty() && graphics.warnings.isEmpty()
    val lines = listOf(
        recognized to "Copia del gioco riconosciuta",
        graphicsOk to "Grafica: ${graphics.filesWritten} file, ${graphics.frames} fotogrammi, " +
            "${graphics.brokenShapes.size} shape rotte, ${graphics.warnings.size} avvisi",
        (world.maps > 0) to "Mondo: ${world.filesWritten} file, ${world.maps} mappe, ${world.records} record, ${world.globs} glob",
        (image != null) to (image?.let { "Mappa $map: ${it.width} x ${it.height} pixel in ${png.absolutePath}" } ?: "Mappa $map: non disegnata"),
    )
    println()
    println("== Riepilogo ==")
    lines.forEach { (ok, text) -> println("${if (ok) "[OK]" else "[KO]"} $text") }
    println("Estratto in ${outputFolder.absolutePath}")
    val allOk = lines.all { it.first }
    println(if (allOk) "Prova completa riuscita." else "Prova completa con problemi: guarda le righe [KO] qui sopra.")
    return allOk
}

const val FULL_CHECK_MAP = 3
