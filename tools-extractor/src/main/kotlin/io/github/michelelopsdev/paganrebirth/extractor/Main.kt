package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.EngineInfo
import java.io.File
import java.util.Properties
import kotlin.system.exitProcess

private const val USAGE = """uso: tools-extractor <comando>
  --verify [cartella]   riconosce la copia del gioco
  --hashes [cartella]   stampa dimensioni e impronte dei file, nel formato di supported-games.json
  --flex <file>         elenca le voci piene di un archivio Flex (anche relativo alla cartella del gioco)
  --extract [cartella] [uscita]
                        estrae tutto (grafica, mondo, script e testi, audio, filmati, armi)
                        e scrive catalog.json con l'elenco dei file e le loro impronte
  --extract-only <tipo> [cartella] [uscita]
                        estrae una parte delle risorse; tipo: graphics (palette, typeflag, shapes,
                        gumps, cursors, fonts), world (maps, anim, overlay), usecode
                        (script, testi, crediti), audio (sounds, speech, music), films oppure weapons
  --strings [cartella]  conta i testi da tradurre: per tipo, per personaggio o libro, ripetizioni
  --export-csv [foglio] [cartella]
                        scrive il foglio di traduzione (senza foglio: games/u8/traduzione.csv);
                        se c'è già, tiene le traduzioni
  --pack [foglio] [uscita] [cartella]
                        scrive il pacchetto italiano (solo id, indirizzo, italiano) e index.json
                        in translations/ (docs/61)
  --import-csv [foglio] [cartella]
                        rilegge il foglio e lo controlla: quanto è tradotto, errori, avvisi
  --map <numero> [png] [cartella]
                        disegna una mappa intera in un PNG (senza png: games/u8/map-NNN.png)
  --run-events [evento] [estratto]
                        fa girare gli script di tutte le classi (un evento, per esempio look, o tutti)
                        con le funzioni native finte e confronta la traccia con quella del fork
  --run-world [estratto]
                        fa "guarda" e "usa" su tutte le cose intorno all'Avatar nella mappa 3, con le
                        funzioni native vere, e confronta la traccia con quella del fork
  --run-opening [estratto]
                        fa girare i primi 30 secondi della partita nuova (Devon e la scena iniziale)
                        e confronta la traccia con quella del fork
  --run-avatar [estratto]
                        guida l'Avatar nella mappa 3 con comandi fissi (camminare, correre, passi cauti,
                        girarsi) e confronta la traccia con quella del fork
  --save-check [estratto]
                        salva nel formato dell'originale dopo l'inizio partita e la prova dell'Avatar,
                        confronta i byte con il fork e rilegge il salvataggio
  --run-travel [estratto]
                        orari e teletrasporti tra la mappa 3 e le altre, con salvataggio alla fine,
                        e confronta traccia e salvataggio con quelli del fork
  --run-items [estratto]
                        sposta, mette nello zaino, indossa, divide e lancia le cose vicino all'Avatar
                        e confronta traccia e salvataggio con quelli del fork
  --run-combat [estratto]
                        colpi, un mostro dall'uovo che combatte, fame e cibo vicino all'Avatar
                        e confronta traccia e salvataggio con quelli del fork
  --full-check [cartella] [uscita]
                        prova completa: --extract, mappa 3, foglio, script, mondo, inizio partita, Avatar,
                        salvataggi, viaggi, oggetti, combattimento, riepilogo
Senza cartella si usa u8.game.dir di local.properties; senza uscita, games/u8/estratto."""

private const val DEFAULT_OUTPUT = "games/u8/estratto"

fun main(args: Array<String>) {
    println("${EngineInfo.NAME}: estrattore per ${EngineInfo.SUPPORTED_GAME}")
    val command = args.getOrNull(0)
    val argument = args.getOrNull(1)
    when (command) {
        "--verify" -> verifyCommand(gameFolder(argument))
        "--hashes" -> hashesCommand(gameFolder(argument))
        "--flex" -> flexCommand(flexFile(argument ?: fail("--flex vuole il percorso di un file")))
        "--extract" -> extractAllCommand(gameFolder(argument), File(args.getOrNull(2) ?: DEFAULT_OUTPUT))
        "--extract-only" -> {
            val type = argument?.takeIf { it in EXTRACT_TYPES } ?: fail("--extract-only vuole un tipo tra: ${EXTRACT_TYPES.joinToString()}")
            extractCommand(type, gameFolder(args.getOrNull(2)), File(args.getOrNull(3) ?: DEFAULT_OUTPUT))
        }
        "--strings" -> stringsCommand(gameFolder(argument))
        "--export-csv" -> {
            val sheet = argument?.let(::File) ?: DEFAULT_SHEET
            if (!exportCsvCommand(gameFolder(args.getOrNull(2)), sheet)) exitProcess(1)
        }
        "--pack" -> {
            val sheet = argument?.let(::File) ?: DEFAULT_SHEET
            if (!packCommand(gameFolder(args.getOrNull(3)), sheet, File(args.getOrNull(2) ?: "translations"))) exitProcess(1)
        }
        "--import-csv" -> {
            val sheet = argument?.let(::File) ?: DEFAULT_SHEET
            val check = importCsvCommand(gameFolder(args.getOrNull(2)), sheet)
            if (check == null || check.errors.isNotEmpty()) exitProcess(1)
        }
        "--map" -> {
            val map = argument?.toIntOrNull() ?: fail("--map vuole il numero della mappa, per esempio --map 3")
            val png = args.getOrNull(2)?.let(::File) ?: defaultMapFile(map)
            if (mapCommand(map, gameFolder(args.getOrNull(3)), png) == null) exitProcess(1)
        }
        "--run-events" -> {
            val extracted = File(args.getOrNull(2) ?: DEFAULT_OUTPUT)
            val run = runEventsCommand(extracted, argument?.takeIf { it != "all" })
            if (run == null || run.report.failed > 0 || (run.allEvents && !run.sameAsFork)) exitProcess(1)
        }
        "--run-world" -> {
            val run = runWorldCommand(File(argument ?: DEFAULT_OUTPUT))
            if (run == null || run.report.errors > 0 || !run.sameAsFork) exitProcess(1)
        }
        "--run-opening" -> {
            val run = runOpeningCommand(File(argument ?: DEFAULT_OUTPUT))
            if (run == null || run.report.errors > 0 || !run.sameAsFork) exitProcess(1)
        }
        "--run-avatar" -> {
            val run = runAvatarCommand(File(argument ?: DEFAULT_OUTPUT))
            if (run == null || run.report.errors > 0 || !run.sameAsFork) exitProcess(1)
        }
        "--run-travel" -> {
            val run = runTravelCommand(File(argument ?: DEFAULT_OUTPUT))
            if (run == null || run.report.errors > 0 || !run.sameAsFork) exitProcess(1)
        }
        "--run-items" -> {
            val run = runItemsCommand(File(argument ?: DEFAULT_OUTPUT))
            if (run == null || run.report.errors > 0 || !run.sameAsFork) exitProcess(1)
        }
        "--run-combat" -> {
            val run = runCombatCommand(File(argument ?: DEFAULT_OUTPUT))
            if (run == null || run.report.errors > 0 || !run.sameAsFork) exitProcess(1)
        }
        "--save-check" -> {
            val runs = saveCheckCommand(File(argument ?: DEFAULT_OUTPUT))
            if (runs == null || runs.any { !it.ok }) exitProcess(1)
        }
        "--full-check" -> {
            val ok = fullCheckCommand(gameFolder(argument), File(args.getOrNull(2) ?: DEFAULT_OUTPUT))
            if (!ok) exitProcess(1)
        }
        null -> println(USAGE)
        else -> fail("comando sconosciuto: $command\n$USAGE")
    }
}

/** La cartella indicata, oppure quella di u8.game.dir in local.properties. */
private fun gameFolder(argument: String?): File {
    val folder = argument?.let(::File) ?: configuredGameFolder()
        ?: fail("indica la cartella del gioco, oppure scrivi u8.game.dir in local.properties")
    if (!folder.isDirectory) fail("la cartella non esiste: $folder")
    return folder
}

/** Il file così com'è, oppure cercato dentro la cartella del gioco ("STATIC/U8SHAPES.FLX"). */
private fun flexFile(argument: String): File {
    File(argument).takeIf { it.isFile }?.let { return it }
    return configuredGameFolder()?.let { GameFolderReader.find(it, argument) }
        ?: fail("file non trovato: $argument")
}

private fun configuredGameFolder(): File? {
    val file = File("local.properties").takeIf { it.isFile } ?: return null
    val properties = Properties().apply { file.reader(Charsets.UTF_8).use(::load) }
    return properties.getProperty("u8.game.dir")?.let(::File)
}

private fun fail(message: String): Nothing {
    System.err.println(message)
    exitProcess(2)
}
