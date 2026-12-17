package io.github.michelelopsdev.paganrebirth.content.text

import io.github.michelelopsdev.paganrebirth.engine.data.GameText

/**
 * Una riga del foglio di traduzione. [address] è vuoto per la riga generale (vale ovunque compare
 * il testo) oppure "classe:posizione" per un'eccezione che vale solo in quel punto.
 */
data class SheetRow(
    val id: String,
    val kind: String,
    val className: String,
    val address: String,
    val times: String,
    val fragment: String,
    val english: String,
    val italian: String,
    val note: String,
) {
    fun cells() = listOf(id, kind, className, address, times, fragment, english, italian, note)
}

/** Un testo che il gioco mostra e che non sta negli script ([TranslationSheet.FILM] o [TranslationSheet.ENGINE]). */
data class ExtraText(val kind: String, val text: String)

/** L'esito di --import-csv: quanto è tradotto, gli errori (da correggere) e gli avvisi (da guardare). */
data class SheetCheck(
    val rows: Int,
    val translated: Int,
    val translatedWords: Int,
    val totalWords: Int,
    val errors: List<String>,
    val warnings: List<String>,
)

/** Il foglio di traduzione (docs/14-sessione-4-usecode-e-testi.md, punto 3): una riga per testo diverso. */
object TranslationSheet {
    /** I tipi dei testi che non stanno negli script: i sottotitoli dei filmati e i testi del motore. */
    const val FILM = "filmato"
    const val ENGINE = "motore"

    val HEADER = listOf("id", "tipo", "classe", "indirizzo", "volte", "frammento", "inglese", "italiano", "note")

    /**
     * Il CSV del catalogo. Le traduzioni e le note di [previous] (un foglio già esistente) restano,
     * comprese le righe di eccezione, così riesportare non fa perdere lavoro.
     */
    fun export(catalog: TextCatalog, previous: List<SheetRow> = emptyList(), extras: List<ExtraText> = emptyList()): String {
        val old = previous.associateBy { it.english to it.address }
        val first = (catalog.entries.maxOfOrNull { it.id } ?: 0) + 1
        val more = extras.distinctBy { it.text }.mapIndexed { i, x ->
            val was = old[x.text to ""]
            SheetRow((first + i).toString(), x.kind, "", "", "1", "", x.text, was?.italian.orEmpty(), was?.note.orEmpty())
        }
        val rows = catalog.entries.flatMap { e ->
            val general = old[e.text to ""]
            val row = SheetRow(
                id = e.id.toString(), kind = e.kind.id, className = e.className, address = "",
                times = e.places.size.toString(), fragment = if (e.fragment) "sì" else "",
                english = e.text, italian = general?.italian.orEmpty(), note = general?.note.orEmpty(),
            )
            val exceptions = previous.filter { it.english == e.text && it.address.isNotEmpty() }
            listOf(row) + exceptions.map { it.copy(id = e.id.toString(), kind = e.kind.id) }
        }
        return Csv.write(listOf(HEADER) + (rows + more).map { it.cells() })
    }

    /** Le righe del CSV; null se la prima riga non è l'intestazione del foglio. */
    fun parse(text: String): List<SheetRow>? {
        val table = Csv.read(text)
        val header = table.firstOrNull()?.map { it.trim().lowercase() } ?: return null
        if (header.take(HEADER.size) != HEADER) return null
        return table.drop(1).filter { r -> r.any { it.isNotEmpty() } }.map { r ->
            val c = { i: Int -> r.getOrElse(i) { "" } }
            SheetRow(c(0), c(1), c(2), c(3), c(4), c(5), c(6), c(7), c(8))
        }
    }

    /** Controlla il foglio contro i testi del gioco. */
    fun check(catalog: TextCatalog, rows: List<SheetRow>, extras: List<ExtraText> = emptyList()): SheetCheck {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        val known = catalog.entries.associateBy { it.text }
        val outside = extras.map { it.text }.toSet()
        val addresses = catalog.scan.strings.map { "${it.classId}:${it.at}" to it.text }.toSet()
        val seen = HashSet<Pair<String, String>>()
        rows.forEachIndexed { i, row ->
            val line = "riga ${i + 2}"
            if (row.english !in known && row.english !in outside) errors += "$line: il testo inglese non è nel gioco: \"${row.english.take(60)}\""
            if (!seen.add(row.english to row.address)) errors += "$line: riga doppia (id ${row.id})"
            if (row.address.isNotEmpty() && (row.address to row.english) !in addresses) {
                errors += "$line: all'indirizzo ${row.address} non c'è questo testo"
            }
            val missing = row.italian.filterNot(GameText::canEncode).toSet()
            if (missing.isNotEmpty()) errors += "$line: lettere che il gioco non sa scrivere: ${missing.joinToString(" ")}"
            if (row.italian.isNotEmpty()) {
                for (mark in listOf('*', '~')) {
                    val en = row.english.count { it == mark }
                    val it = row.italian.count { it == mark }
                    if (en != it) warnings += "$line (id ${row.id}): '$mark' sono $en in inglese e $it in italiano"
                }
                // Il gioco attacca i frammenti uno all'altro: lo spazio all'inizio o alla fine serve.
                if (row.english.startsWith(' ') != row.italian.startsWith(' ') || row.english.endsWith(' ') != row.italian.endsWith(' ')) {
                    warnings += "$line (id ${row.id}): spazi all'inizio o alla fine diversi dall'inglese"
                }
            }
        }
        val generalTexts = rows.filter { it.address.isEmpty() }.map { it.english }.toSet()
        val lost = catalog.entries.filter { it.text !in generalTexts }
        if (lost.isNotEmpty()) errors += "mancano ${lost.size} testi, per esempio id ${lost.first().id}: \"${lost.first().text.take(60)}\""
        val translated = rows.filter { it.address.isEmpty() && it.italian.isNotBlank() && it.english in known }
        return SheetCheck(
            rows = rows.size,
            translated = translated.size,
            translatedWords = translated.sumOf { TextCatalog.words(it.english) },
            totalWords = catalog.entries.sumOf { it.words },
            errors = errors,
            warnings = warnings,
        )
    }
}
