package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.content.sha256Hex
import io.github.michelelopsdev.paganrebirth.engine.usecode.WorldRunReport
import io.github.michelelopsdev.paganrebirth.engine.usecode.WorldRunner
import java.io.File

/** Com'è andata la prova sul mondo: il resoconto e l'impronta della traccia. */
data class WorldRun(val report: WorldRunReport, val fingerprint: String) {
    val sameAsFork: Boolean get() = fingerprint == FORK_WORLD_TRACE_SHA256
}

/**
 * L'impronta SHA-256 della traccia di "guarda" e "usa" su tutte le cose entro 2048 dall'Avatar nella mappa 3 della
 * partita nuova, fatta dal fork (open-ultima8-italian 0.8.11) con tutte le sue funzioni native vere (anche quelle
 * della palette, dal blocco 2d-3) e le azioni dei personaggi che vanno avanti un passo per tick (docs/20, blocco 2d-1). Il programma Rust che
 * la calcola sta solo nel container dell'assistente (docs/19, punto 3.2).
 */
const val FORK_WORLD_TRACE_SHA256 = "7bce2a1fea2ed480008af770fdf1e43051e88700cfcd8c94bf044dfdfddbacc5"

/** La mappa della prova sul mondo. */
const val RUN_WORLD_MAP = 3

/** --run-world: fa la prova sul mondo con la cartella estratta; null se non si può aprire. */
fun runWorldCommand(extracted: File): WorldRun? {
    val game = when (val opening = ExtractedGame.open { extracted.resolve(it).takeIf(File::isFile)?.readBytes() }) {
        is Opening.Ready -> opening.game
        is Opening.Outdated -> return null.also { println("La cartella $extracted è di un estrattore vecchio: lancia di nuovo --extract.") }
        else -> return null.also { println("Manca l'estrazione in $extracted: lancia prima --extract.") }
    }
    val usecode = game.usecode ?: return null.also { println("Manca original/EUSECODE.FLX in $extracted: lancia di nuovo --extract.") }
    val trace = StringBuilder()
    val report = WorldRunner.run(game.world(RUN_WORLD_MAP), game.stats(), usecode, translator = sheetTranslation()) { trace.append(it).append('\n') }
    val run = WorldRun(report, sha256Hex(trace.toString().encodeToByteArray()))
    println("Mondo della mappa $RUN_WORLD_MAP: ${report.items} cose intorno all'Avatar, ${report.events} eventi (guarda e usa)")
    println("Frasi ${report.barks}, domande ${report.asks}, script con errori ${report.errors}")
    println("Funzioni native che mancano ancora: " +
        report.missing.entries.joinToString { "0x${it.key.toString(16)} (${it.value} volte)" }.ifEmpty { "nessuna" })
    println("Impronta della traccia: ${run.fingerprint}")
    println(if (run.sameAsFork) "Uguale a quella del fork." else "DIVERSA da quella del fork: $FORK_WORLD_TRACE_SHA256.")
    return run
}
