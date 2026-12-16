package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.content.sha256Hex
import io.github.michelelopsdev.paganrebirth.engine.game.OpeningReport
import io.github.michelelopsdev.paganrebirth.engine.game.OpeningRunner
import java.io.File

/** Com'è andato l'inizio della partita: il resoconto e l'impronta della traccia. */
data class OpeningRun(val report: OpeningReport, val fingerprint: String) {
    val sameAsFork: Boolean get() = fingerprint == FORK_OPENING_TRACE_SHA256
}

/**
 * L'impronta SHA-256 della traccia dei primi 900 tick della partita nuova nella mappa 3, fatta dal fork
 * (open-ultima8-italian 0.8.11) con la stessa parte di Game::tick che c'è nella sessione 10 (docs/20, blocco 2d-2).
 * Il programma Rust che la calcola sta solo nel container dell'assistente.
 */
const val FORK_OPENING_TRACE_SHA256 = "38ad011f224e544a6cd85eda88f23d25c31c08acb7b21a8288a10beb38562f96"

/** La mappa dove comincia la partita nuova. */
const val OPENING_MAP = 3

/** --run-opening: fa girare l'inizio della partita con la cartella estratta; null se non si può aprire. */
fun runOpeningCommand(extracted: File): OpeningRun? {
    val game = when (val opening = ExtractedGame.open { extracted.resolve(it).takeIf(File::isFile)?.readBytes() }) {
        is Opening.Ready -> opening.game
        is Opening.Outdated -> return null.also { println("La cartella $extracted è di un estrattore vecchio: lancia di nuovo --extract.") }
        else -> return null.also { println("Manca l'estrazione in $extracted: lancia prima --extract.") }
    }
    val usecode = game.usecode ?: return null.also { println("Manca original/EUSECODE.FLX in $extracted: lancia di nuovo --extract.") }
    val trace = StringBuilder()
    val report = OpeningRunner.run(game.world(OPENING_MAP), game.stats(), usecode) { trace.append(it).append('\n') }
    val run = OpeningRun(report, sha256Hex(trace.toString().encodeToByteArray()))
    println("Inizio della partita nella mappa $OPENING_MAP: ${report.ticks} tick (${report.ticks / 30} secondi)")
    println("Frasi ${report.barks}, domande ${report.asks}, script con errori ${report.errors}, processi ancora vivi ${report.running}")
    println("Funzioni native che mancano ancora: " +
        report.missing.entries.joinToString { "0x${it.key.toString(16)} (${it.value} volte)" }.ifEmpty { "nessuna" })
    println("Impronta della traccia: ${run.fingerprint}")
    println(if (run.sameAsFork) "Uguale a quella del fork." else "DIVERSA da quella del fork: $FORK_OPENING_TRACE_SHA256.")
    return run
}
