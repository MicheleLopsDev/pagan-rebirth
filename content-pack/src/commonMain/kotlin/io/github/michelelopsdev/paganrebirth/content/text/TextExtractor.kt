package io.github.michelelopsdev.paganrebirth.content.text

import io.github.michelelopsdev.paganrebirth.content.graphics.ExtractOutput
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsJson
import io.github.michelelopsdev.paganrebirth.engine.data.Credits
import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.data.GameFiles
import io.github.michelelopsdev.paganrebirth.engine.usecode.Disassembler
import io.github.michelelopsdev.paganrebirth.engine.usecode.Usecode
import kotlinx.serialization.encodeToString

/** Com'è andata: file scritti, i conteggi dei testi, le righe di crediti e citazioni con le loro parole. */
data class TextReport(val filesWritten: Int, val stats: TextStats, val creditLines: Int, val quoteLines: Int, val creditWords: Int)

/** Estrae lo script e i testi (docs/14-sessione-4-usecode-e-testi.md, punto 5). */
class TextExtractor(private val files: GameFiles, private val output: ExtractOutput) {
    private var filesWritten = 0

    /** Il catalogo dei testi, letto una volta sola. */
    val catalog: TextCatalog by lazy { TextCatalog(Usecode(FlexArchive(require(USECODE_FILE)))) }

    /** Solo i conteggi, senza scrivere niente (--strings). */
    fun count(): TextReport {
        val credits = lines(CREDITS_FILE)
        val quotes = lines(QUOTES_FILE)
        return TextReport(0, TextStats.of(catalog), credits.size, quotes.size, (credits + quotes).sumOf(TextCatalog::words))
    }

    fun extract(): TextReport {
        val usecode = catalog.usecode
        for (c in 0 until usecode.classCount) {
            val bytes = usecode.classBytes(c) ?: continue
            val name = c.toString().padStart(4, '0')
            output.writeBytes("usecode/$name.bin", bytes)
            output.writeText("usecode/$name.txt", Disassembler.classText(usecode, c)!!)
            filesWritten += 2
        }
        val strings = catalog.scan.strings.map {
            UsecodeStringJson(it.classId, catalog.classNames.getValue(it.classId), it.at, catalog.kindOf(it).id, it.text)
        }
        writeJson("usecode-strings.json", UsecodeStringsJson(strings))
        writeJson("usecode-globals.json", UsecodeGlobalsJson(usecode.globals.map { UsecodeGlobalJson(it.name, it.offset, it.size) }))
        for ((path, file) in listOf("credits.txt" to CREDITS_FILE, "quotes.txt" to QUOTES_FILE)) {
            if (files.has(file)) {
                output.writeText(path, lines(file).joinToString("\n", postfix = "\n"))
                filesWritten++
            }
        }
        return count().copy(filesWritten = filesWritten)
    }

    private fun lines(path: String): List<String> = files.read(path)?.let(Credits::decode).orEmpty()

    private fun require(path: String): ByteArray = files.read(path) ?: error("manca $path")

    private inline fun <reified T> writeJson(path: String, value: T) {
        output.writeText(path, GraphicsJson.json.encodeToString(value))
        filesWritten++
    }

    companion object {
        const val USECODE_FILE = "USECODE/EUSECODE.FLX"
        const val CREDITS_FILE = "STATIC/ECREDITS.DAT"
        const val QUOTES_FILE = "STATIC/QUOTES.DAT"
    }
}
