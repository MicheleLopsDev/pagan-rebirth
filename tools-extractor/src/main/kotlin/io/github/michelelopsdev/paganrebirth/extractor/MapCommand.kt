package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.CatalogOutput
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
 * --full-check: la prova completa in un colpo (docs/13, docs/14 e docs/16): estrazione di tutto con --extract
 * (verifica della copia, grafica, mondo, testi, audio, filmati, armi, catalogo) in [outputFolder], disegno della
 * mappa [map], foglio di traduzione (scritto o aggiornato senza perdere le traduzioni), script e mondo confrontati
 * con il fork (docs/18, docs/19), inizio della partita, Avatar, salvataggi e viaggi confrontati con il fork (docs/20, docs/21, docs/22);
 * alla fine un riepilogo.
 * Restituisce true se tutto è andato bene.
 */
fun fullCheckCommand(gameFolder: File, outputFolder: File, map: Int = FULL_CHECK_MAP): Boolean {
    println("== 1/11 Estrazione di tutto ==")
    val all = extractAllCommand(gameFolder, outputFolder)
    println()
    println("== 2/11 Disegno della mappa $map ==")
    val png = defaultMapFile(map)
    val image = mapCommand(map, gameFolder, png)
    println()
    println("== 3/11 Foglio di traduzione ==")
    val sheetOk = exportCsvCommand(gameFolder, DEFAULT_SHEET)
    val sheet = if (sheetOk) importCsvCommand(gameFolder, DEFAULT_SHEET) else null
    println()
    println("== 4/11 Script ==")
    val scripts = runEventsCommand(outputFolder, null)
    println()
    println("== 5/11 Mondo ==")
    val world = runWorldCommand(outputFolder)
    println()
    println("== 6/11 Inizio della partita ==")
    val opening = runOpeningCommand(outputFolder)
    println()
    println("== 7/11 Avatar ==")
    val avatar = runAvatarCommand(outputFolder)
    println()
    println("== 8/11 Salvataggi ==")
    val saves = saveCheckCommand(outputFolder)
    println()
    println("== 9/11 Viaggi ==")
    val travel = runTravelCommand(outputFolder)
    println()
    println("== 10/11 Oggetti ==")
    val items = runItemsCommand(outputFolder)
    println()
    println("== 11/11 Combattimento ==")
    val combat = runCombatCommand(outputFolder)

    val graphicsOk = all.graphics.brokenShapes.isEmpty() && all.graphics.warnings.isEmpty()
    val films = all.films
    val catalog = all.catalog
    val lines = listOf(
        (all.game != null) to (all.game?.let { "Copia del gioco riconosciuta: ${it.displayName}" } ?: "Copia del gioco non riconosciuta"),
        graphicsOk to "Grafica: ${all.graphics.filesWritten} file, ${all.graphics.frames} fotogrammi, " +
            "${all.graphics.brokenShapes.size} shape rotte, ${all.graphics.warnings.size} avvisi",
        (all.world.maps > 0) to "Mondo: ${all.world.filesWritten} file, ${all.world.maps} mappe, ${all.world.records} record, ${all.world.globs} glob",
        (image != null) to (image?.let { "Mappa $map: ${it.width} x ${it.height} pixel in ${png.absolutePath}" } ?: "Mappa $map: non disegnata"),
        all.texts.stats.problems.isEmpty() to "Testi: ${all.texts.stats.unique.texts} diversi da tradurre, ${all.texts.stats.unique.words} parole " +
            "(${all.texts.stats.problems.size} classi con problemi)",
        (sheet != null && sheet.errors.isEmpty()) to (sheet?.let {
            "Foglio: ${DEFAULT_SHEET.absolutePath}, tradotti ${it.translated} testi su ${it.rows}, ${it.errors.size} errori"
        } ?: "Foglio: non scritto"),
        (all.audio.problems.isEmpty() && all.audio.warnings.isEmpty()) to "Audio: ${all.audio.sounds} effetti, ${all.audio.speechLines} battute, " +
            "${all.audio.songs} brani, ${all.audio.problems.size} problemi, ${all.audio.warnings.size} avvisi",
        (films.films > 0 && films.warnings.isEmpty()) to "Filmati: ${films.films}, ${films.pictures} immagini, " +
            "${films.lines} battute, ${films.subtitles} sottotitoli, ${films.warnings.size} avvisi",
        (all.weapons.weapons > 0) to "Armi: ${all.weapons.weapons} nella tabella di U8.EXE",
        (catalog.fileCount > 0 && all.originalWarnings.isEmpty()) to "Catalogo: ${catalog.fileCount} file, ${catalog.totalBytes / (1024 * 1024)} MB " +
            "(${all.originalWarnings.size} file originali mancanti) in ${outputFolder.resolve(CatalogOutput.FILE).absolutePath}",
        (scripts != null && scripts.report.failed == 0 && scripts.sameAsFork) to (scripts?.let {
            "Script: ${it.report.events} eventi, ${it.report.failed} con errori, " +
                if (it.sameAsFork) "stesse chiamate del fork" else "chiamate DIVERSE dal fork"
        } ?: "Script: EUSECODE.FLX non trovato"),
        (world != null && world.report.errors == 0 && world.sameAsFork) to (world?.let {
            "Mondo: guarda e usa su ${it.report.items} cose della mappa $RUN_WORLD_MAP, ${it.report.errors} errori, " +
                if (it.sameAsFork) "uguale al fork" else "DIVERSO dal fork"
        } ?: "Mondo: estrazione non leggibile"),
        (opening != null && opening.report.errors == 0 && opening.sameAsFork) to (opening?.let {
            "Inizio partita: ${it.report.ticks / 30} secondi nella mappa $OPENING_MAP, ${it.report.barks} frasi, ${it.report.asks} domande, " +
                "${it.report.errors} errori, " + if (it.sameAsFork) "uguale al fork" else "DIVERSO dal fork"
        } ?: "Inizio partita: estrazione non leggibile"),
        (avatar != null && avatar.report.errors == 0 && avatar.sameAsFork) to (avatar?.let {
            "Avatar: ${it.report.ticks / 30} secondi di comandi fissi nella mappa $OPENING_MAP, ${it.report.errors} errori, " +
                if (it.sameAsFork) "uguale al fork" else "DIVERSO dal fork"
        } ?: "Avatar: estrazione non leggibile"),
        (saves != null && saves.all { it.ok }) to (saves?.let { runs ->
            "Salvataggi: ${runs.size} nel formato dell'originale, " +
                (if (runs.all { it.sameAsFork }) "uguali al fork" else "DIVERSI dal fork") + ", " +
                (if (runs.all { it.differences.isEmpty() }) "riletti uguali" else "riletti con ${runs.sumOf { it.differences.size }} differenze")
        } ?: "Salvataggi: estrazione non leggibile"),
        (travel != null && travel.report.errors == 0 && travel.sameAsFork) to (travel?.let {
            "Viaggi: ${it.report.ticks / 30} secondi tra ${it.maps.size} mappe con orari e teletrasporti, ${it.report.errors} errori, " +
                if (it.sameAsFork) "traccia e salvataggio uguali al fork" else "DIVERSI dal fork"
        } ?: "Viaggi: estrazione non leggibile"),
        (items != null && items.report.errors == 0 && items.sameAsFork) to (items?.let {
            "Oggetti: ${it.done} mosse riuscite (zaino, baule, indossare, mucchi, lancio), ${it.report.errors} errori, " +
                if (it.sameAsFork) "traccia e salvataggio uguali al fork" else "DIVERSI dal fork"
        } ?: "Oggetti: estrazione non leggibile"),
        (combat != null && combat.report.errors == 0 && combat.sameAsFork) to (combat?.let {
            "Combattimento: ${it.report.ticks / 30} secondi di colpi, mostro dall'uovo, fame e cibo, esplosione, palla di fuoco e Grant Peace, ${it.report.errors} errori, " +
                if (it.sameAsFork) "traccia, salvataggio e file accanto uguali al fork" else "DIVERSI dal fork"
        } ?: "Combattimento: estrazione non leggibile"),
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
