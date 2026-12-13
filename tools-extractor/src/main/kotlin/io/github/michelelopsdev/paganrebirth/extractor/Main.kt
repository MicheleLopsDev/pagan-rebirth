package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.EngineInfo
import java.io.File
import java.util.Properties
import kotlin.system.exitProcess

private const val USAGE = """uso: tools-extractor <comando>
  --verify [cartella]   riconosce la copia del gioco
  --hashes [cartella]   stampa dimensioni e impronte dei file, nel formato di supported-games.json
  --flex <file>         elenca le voci piene di un archivio Flex (anche relativo alla cartella del gioco)
Senza cartella si usa u8.game.dir di local.properties."""

fun main(args: Array<String>) {
    println("${EngineInfo.NAME}: estrattore per ${EngineInfo.SUPPORTED_GAME}")
    val command = args.getOrNull(0)
    val argument = args.getOrNull(1)
    when (command) {
        "--verify" -> verifyCommand(gameFolder(argument))
        "--hashes" -> hashesCommand(gameFolder(argument))
        "--flex" -> flexCommand(flexFile(argument ?: fail("--flex vuole il percorso di un file")))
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
