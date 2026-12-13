package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.text.TextCount
import io.github.michelelopsdev.paganrebirth.content.text.TextExtractor
import io.github.michelelopsdev.paganrebirth.content.text.TextKind
import io.github.michelelopsdev.paganrebirth.content.text.TextReport
import java.io.File
import java.util.Locale

/** --strings: quanto c'è da tradurre, senza scrivere niente. */
fun stringsCommand(gameFolder: File): TextReport {
    println("Cartella del gioco: $gameFolder")
    val report = TextExtractor(GameFolderReader.read(gameFolder), NoOutput).count()
    printTextReport(report, top = 30)
    return report
}

/** Stampa i conteggi dei testi; [top] classi più lunghe. */
fun printTextReport(report: TextReport, top: Int) {
    val s = report.stats
    println("Script: ${s.classes} classi lette, ${s.classesWithText} con testo, ${s.problems.size} problemi.")
    s.problems.forEach { println("  $it") }
    println("Testi nello script: ${n(s.occurrences)} (${n(s.occurrenceWords)} parole contando le ripetizioni).")
    println("Testi diversi da tradurre: ${line(s.unique)}.")
    println()
    println("Per tipo:")
    TextKind.entries.forEach { println("  ${it.label.padEnd(38)} ${line(s.byKind.getValue(it))}") }
    println("  ${"di cui frammenti di frase".padEnd(38)} ${line(s.fragments)}")
    println()
    println("Le $top classi con più parole:")
    s.byClass.take(top).forEach { (name, kind, count) ->
        println("  ${name.padEnd(10)} ${kind.id.padEnd(8)} ${n(count.words).padStart(7)} parole, ${n(count.texts)} testi")
    }
    println()
    println("I testi più ripetuti:")
    s.mostRepeated.forEach { (text, times) -> println("  ${times.toString().padStart(4)} volte  \"$text\"") }
    println("Testo più lungo: ${n(s.longest)} caratteri.")
    println("Crediti e citazioni: ${report.creditLines} + ${report.quoteLines} righe, ${n(report.creditWords)} parole.")
}

private fun line(c: TextCount) = "${n(c.texts)} testi, ${n(c.words)} parole, ${n(c.characters)} caratteri"

private fun n(value: Int) = String.format(Locale.ITALY, "%,d", value)

/** Un'uscita che non scrive niente: per contare senza estrarre. */
private object NoOutput : io.github.michelelopsdev.paganrebirth.content.graphics.ExtractOutput {
    override fun writePng(path: String, width: Int, height: Int, argb: IntArray) = Unit
    override fun writeText(path: String, text: String) = Unit
    override fun writeBytes(path: String, bytes: ByteArray) = Unit
}
