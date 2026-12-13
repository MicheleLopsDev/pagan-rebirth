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
 * --full-check: la prova completa in un colpo (docs/13 e docs/14): verifica della copia,
 * estrazione di grafica, mondo e testi in [outputFolder], disegno della mappa [map], foglio di traduzione
 * (scritto o aggiornato senza perdere le traduzioni), estrazione dell'audio; alla fine un riepilogo. Restituisce true se tutto è andato bene.
 */
fun fullCheckCommand(gameFolder: File, outputFolder: File, map: Int = FULL_CHECK_MAP): Boolean {
    println("== 1/7 Verifica della copia ==")
    val recognized = verifyCommand(gameFolder)
    println()
    println("== 2/7 Estrazione della grafica ==")
    val graphics = extractCommand("graphics", gameFolder, outputFolder).graphics!!
    println()
    println("== 3/7 Estrazione del mondo ==")
    val world = extractCommand("world", gameFolder, outputFolder).world!!
    println()
    println("== 4/7 Disegno della mappa $map ==")
    val png = defaultMapFile(map)
    val image = mapCommand(map, gameFolder, png)
    println()
    println("== 5/7 Estrazione dello script e dei testi ==")
    val texts = extractCommand(USECODE_TYPE, gameFolder, outputFolder).texts!!
    println()
    println("== 6/7 Foglio di traduzione ==")
    val sheetOk = exportCsvCommand(gameFolder, DEFAULT_SHEET)
    val sheet = if (sheetOk) importCsvCommand(gameFolder, DEFAULT_SHEET) else null
    println()
    println("== 7/7 Estrazione dell'audio ==")
    val audio = extractCommand("audio", gameFolder, outputFolder).audio!!

    val graphicsOk = graphics.brokenShapes.isEmpty() && graphics.warnings.isEmpty()
    val lines = listOf(
        recognized to "Copia del gioco riconosciuta",
        graphicsOk to "Grafica: ${graphics.filesWritten} file, ${graphics.frames} fotogrammi, " +
            "${graphics.brokenShapes.size} shape rotte, ${graphics.warnings.size} avvisi",
        (world.maps > 0) to "Mondo: ${world.filesWritten} file, ${world.maps} mappe, ${world.records} record, ${world.globs} glob",
        (image != null) to (image?.let { "Mappa $map: ${it.width} x ${it.height} pixel in ${png.absolutePath}" } ?: "Mappa $map: non disegnata"),
        texts.stats.problems.isEmpty() to "Testi: ${texts.stats.unique.texts} diversi da tradurre, ${texts.stats.unique.words} parole " +
            "(${texts.stats.problems.size} classi con problemi)",
        (sheet != null && sheet.errors.isEmpty()) to (sheet?.let {
            "Foglio: ${DEFAULT_SHEET.absolutePath}, tradotti ${it.translated} testi su ${it.rows}, ${it.errors.size} errori"
        } ?: "Foglio: non scritto"),
        (audio.problems.isEmpty() && audio.warnings.isEmpty()) to "Audio: ${audio.sounds} effetti, ${audio.speechLines} battute, " +
            "${audio.songs} brani, ${audio.problems.size} problemi, ${audio.warnings.size} avvisi",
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
