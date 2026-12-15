package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.GameVerifier
import io.github.michelelopsdev.paganrebirth.content.SupportedGame
import io.github.michelelopsdev.paganrebirth.content.Verification
import io.github.michelelopsdev.paganrebirth.content.sha256Hex
import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import java.io.File

/** --verify: dice se la cartella contiene una copia supportata; restituisce la copia riconosciuta, o null. */
fun verifyCommand(folder: File): SupportedGame? {
    println("Cartella: $folder")
    val result = GameVerifier(SupportedGame.bundled()).verify(GameFolderReader.read(folder))
    when (result) {
        is Verification.Recognized -> {
            println("${result.game.displayName} riconosciuto.")
            if (result.missingOptional.isNotEmpty()) {
                println("Avviso: parlato non trovato (${result.missingOptional.size} file, per esempio ${result.missingOptional.first()}).")
                println("Il gioco funziona lo stesso; per le voci copia i file E*.FLX del parlato nella cartella SOUND.")
            }
        }
        is Verification.NeedsPatch -> {
            println("${result.game.displayName}, ma senza la patch 2.12: questi file hanno la dimensione di prima.")
            result.patchedFiles.forEach { println("  $it") }
        }
        is Verification.MissingFiles -> {
            println("Copia incompleta di ${result.game.displayName}: mancano questi file.")
            result.paths.forEach { println("  $it") }
        }
        is Verification.DifferentFiles -> {
            println("Copia diversa da ${result.game.displayName}: questi file non hanno la dimensione o l'impronta attese.")
            result.paths.forEach { println("  $it") }
            println("Se è un'altra versione, --hashes stampa i dati per aggiungerla a supported-games.json.")
        }
        Verification.NotUltima8 -> {
            println("Qui non c'è ${GameVerifier.SHAPES_FILE}: non è la cartella di Ultima VIII.")
            println("Indica la cartella che contiene STATIC (per esempio ...\\ENGLISH).")
        }
    }
    return (result as? Verification.Recognized)?.game
}

/** --hashes: percorso, dimensione e impronta di ogni file, già nel formato di supported-games.json. */
fun hashesCommand(folder: File) {
    val files = GameFolderReader.read(folder)
    files.paths().forEach { path ->
        val bytes = files.read(path)!!
        println("""{ "path": "${path.uppercase()}", "bytes": ${bytes.size}, "sha256": "${sha256Hex(bytes)}" },""")
    }
}

/** --flex: le voci piene di un archivio Flex, con posizione e lunghezza. */
fun flexCommand(file: File) {
    val archive = FlexArchive(file.readBytes())
    val spans = (0 until archive.entryCount).mapNotNull { index -> archive.entrySpan(index)?.let { index to it } }
    println("${file.name}: ${archive.entryCount} voci, ${spans.size} piene")
    println("voce\tinizio\tlunghezza")
    spans.forEach { (index, span) -> println("$index\t${span.first}\t${span.last - span.first + 1}") }
}
