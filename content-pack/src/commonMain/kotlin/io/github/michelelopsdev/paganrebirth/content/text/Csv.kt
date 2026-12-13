package io.github.michelelopsdev.paganrebirth.content.text

/**
 * CSV come lo scrivono e lo leggono LibreOffice ed Excel: celle tra virgolette quando contengono
 * il separatore, virgolette o a capo; le virgolette dentro la cella si raddoppiano.
 */
object Csv {
    const val BOM = '﻿'

    fun write(rows: List<List<String>>, separator: Char = ','): String = buildString {
        append(BOM)
        for (row in rows) {
            row.forEachIndexed { i, cell ->
                if (i > 0) append(separator)
                if (cell.any { it == separator || it == '"' || it == '\n' || it == '\r' } || cell.startsWith(' ') || cell.endsWith(' ')) {
                    append('"').append(cell.replace("\"", "\"\"")).append('"')
                } else {
                    append(cell)
                }
            }
            append("\r\n")
        }
    }

    /** Il separatore: quello che compare di più nella prima riga tra virgola, punto e virgola e tabulazione. */
    fun separatorOf(text: String): Char {
        val header = text.removePrefix(BOM.toString()).lineSequence().firstOrNull().orEmpty()
        return listOf(',', ';', '\t').maxBy { sep -> header.count { it == sep } }
    }

    fun read(text: String, separator: Char = separatorOf(text)): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = if (text.startsWith(BOM)) 1 else 0
        fun endCell() { row += cell.toString(); cell.clear() }
        fun endRow() { endCell(); rows += row; row = mutableListOf() }
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && text.getOrNull(i + 1) == '"' -> { cell.append('"'); i++ }
                quoted && c == '"' -> quoted = false
                quoted -> cell.append(c)
                c == '"' && cell.isEmpty() -> quoted = true
                c == separator -> endCell()
                c == '\r' && text.getOrNull(i + 1) == '\n' -> { endRow(); i++ }
                c == '\n' || c == '\r' -> endRow()
                else -> cell.append(c)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) endRow()
        return rows
    }
}
