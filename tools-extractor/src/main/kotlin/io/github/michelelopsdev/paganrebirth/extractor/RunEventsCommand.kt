package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.OriginalFiles
import io.github.michelelopsdev.paganrebirth.content.sha256Hex
import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.usecode.EventRunReport
import io.github.michelelopsdev.paganrebirth.engine.usecode.EventRunner
import io.github.michelelopsdev.paganrebirth.engine.usecode.Usecode
import java.io.File

/** Com'è andata la prova degli script: il resoconto e le impronte delle due tracce (risposte 0, risposte varie). */
data class ScriptRun(val report: EventRunReport, val fingerprints: List<String>, val allEvents: Boolean) {
    /** Le tracce sono uguali a quelle del fork (vale solo facendo girare tutti gli eventi). */
    val sameAsFork: Boolean get() = allEvents && fingerprints == FORK_TRACES_SHA256
}

/**
 * Le impronte SHA-256 delle tracce di tutti gli eventi di tutte le classi fatte dal fork (open-ultima8-italian 0.8.11)
 * sull'EUSECODE.FLX della versione 2.12 inglese: con le funzioni native che rispondono 0, e che rispondono
 * (numero + chiamate già fatte) % 3. Il programma Rust che le calcola sta solo nel container dell'assistente
 * (docs/18, punto 3.1).
 */
val FORK_TRACES_SHA256 = listOf(
    "0d67cf5a4df3ef072cf592f9a07658ef831be1b122abba218fcc978e349b6dbc",
    "9a1687158b25d0b123db48ee1a557e1d6bb6e2aa77bf1ddda907159b75eefcd1",
)

/** Fa girare un evento (per nome, per esempio "look") o tutti, di tutte le classi; null se manca EUSECODE.FLX. */
fun runEventsCommand(extracted: File, eventName: String?): ScriptRun? {
    val file = extracted.resolve(OriginalFiles.USECODE)
    if (!file.isFile) {
        println("Manca $file: lancia prima l'estrazione (--extract).")
        return null
    }
    val events = if (eventName == null) List(Usecode.EVENT_COUNT) { it } else {
        val e = Usecode.EVENTS.indexOf(eventName)
        if (e < 0) {
            println("Evento sconosciuto: $eventName. Eventi: ${Usecode.EVENTS.joinToString()}")
            return null
        }
        listOf(e)
    }
    val usecode = Usecode(FlexArchive(file.readBytes()))
    fun traced(answers: Boolean): Pair<EventRunReport, String> {
        val trace = StringBuilder()
        val report = EventRunner.run(usecode, events, answers, sheetTranslation()) { trace.append(it).append('\n') }
        return report to sha256Hex(trace.toString().encodeToByteArray())
    }
    val (report, zero) = traced(answers = false)
    val (other, varied) = traced(answers = true)
    val run = ScriptRun(report, listOf(zero, varied), eventName == null)
    println("Script: ${file.absolutePath}")
    println("Eventi fatti girare: ${report.events} (${eventName ?: "tutti"}), finiti ${report.finished}, " +
        "ancora in corso dopo ${EventRunner.MAX_TICKS} tick ${report.stillRunning}, con errori ${report.failed}")
    println("Funzioni native più chiamate (rispondono 0 fino al passo 2.3):")
    report.calls.entries.sortedByDescending { it.value }.take(10).forEach { (n, k) ->
        println("  0x${n.toString(16).padStart(3, '0')}  $k volte")
    }
    println("Con risposte varie: finiti ${other.finished}, ancora in corso ${other.stillRunning}, con errori ${other.failed}")
    println("Impronte delle tracce: $zero (risposte 0), $varied (risposte varie)")
    if (run.allEvents) println(if (run.sameAsFork) "Uguali a quelle del fork." else "DIVERSE da quelle del fork: ${FORK_TRACES_SHA256.joinToString()}.")
    return run
}
