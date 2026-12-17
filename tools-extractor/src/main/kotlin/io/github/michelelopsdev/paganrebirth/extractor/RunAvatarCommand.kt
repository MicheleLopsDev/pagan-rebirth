package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.content.sha256Hex
import io.github.michelelopsdev.paganrebirth.engine.game.OpeningReport
import io.github.michelelopsdev.paganrebirth.engine.game.OpeningRunner
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import java.io.File

/** Com'è andata la prova dell'Avatar: il resoconto, dove è finito l'Avatar e l'impronta della traccia. */
data class AvatarRun(val report: OpeningReport, val end: Triple<Int, Int, Int>?, val fingerprint: String) {
    val sameAsFork: Boolean get() = fingerprint == FORK_AVATAR_TRACE_SHA256
}

/**
 * L'impronta SHA-256 della traccia di `--run-avatar` (620 tick nella mappa 3, senza l'uovo dell'inizio, con i comandi
 * fissi di [OpeningRunner.AVATAR_SCRIPT]), fatta dal fork (open-ultima8-italian 0.8.11) con `Avatar::update` e la
 * stessa parte di Game::update e Game::tick, con salti, cadute e voli (docs/21, blocchi 2e-1 e 2e-2). Il programma Rust sta solo nel container.
 */
const val FORK_AVATAR_TRACE_SHA256 = "12050fd4cc07fd1716d75fcf67ccd3424b38189e38bfc1b539f7249ec601f1f3"

/** --run-avatar: guida l'Avatar con i comandi fissi nella mappa 3 della cartella estratta; null se non si può aprire. */
fun runAvatarCommand(extracted: File): AvatarRun? {
    val game = when (val opening = ExtractedGame.open { extracted.resolve(it).takeIf(File::isFile)?.readBytes() }) {
        is Opening.Ready -> opening.game
        is Opening.Outdated -> return null.also { println("La cartella $extracted è di un estrattore vecchio: lancia di nuovo --extract.") }
        else -> return null.also { println("Manca l'estrazione in $extracted: lancia prima --extract.") }
    }
    val usecode = game.usecode ?: return null.also { println("Manca original/EUSECODE.FLX in $extracted: lancia di nuovo --extract.") }
    val trace = StringBuilder()
    val world = game.world(OPENING_MAP)
    val start = world.get(AVATAR)?.let { Triple(it.x, it.y, it.z) }
    val report = OpeningRunner.run(world, game.stats(), usecode, OpeningRunner.AVATAR_TICKS, newGame = false, input = OpeningRunner::scriptAt, source = game.worldSource, translator = sheetTranslation()) {
        trace.append(it).append('\n')
    }
    val end = world.get(AVATAR)?.let { Triple(it.x, it.y, it.z) }
    System.getenv("PAGAN_TRACE")?.let { File(it).writeText(trace.toString()) } // (per cercare le differenze col fork)
    val run = AvatarRun(report, end, sha256Hex(trace.toString().encodeToByteArray()))
    println("Avatar nella mappa $OPENING_MAP: ${report.ticks} tick (${report.ticks / 30} secondi) di comandi fissi")
    println("Partito da ${start?.toList()?.joinToString(", ")}, arrivato a ${end?.toList()?.joinToString(", ")}")
    println("Script con errori ${report.errors}")
    println("Impronta della traccia: ${run.fingerprint}")
    println(if (run.sameAsFork) "Uguale a quella del fork." else "DIVERSA da quella del fork: $FORK_AVATAR_TRACE_SHA256.")
    return run
}
