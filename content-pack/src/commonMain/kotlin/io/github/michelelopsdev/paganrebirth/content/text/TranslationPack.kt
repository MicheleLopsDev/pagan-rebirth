package io.github.michelelopsdev.paganrebirth.content.text

import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.data.GameFiles
import io.github.michelelopsdev.paganrebirth.engine.film.Skf
import io.github.michelelopsdev.paganrebirth.engine.film.SkfObject
import io.github.michelelopsdev.paganrebirth.engine.usecode.Usecode

/**
 * Il pacchetto di una lingua (docs/61, come in Metal Mutant e in Zork): un CSV con solo `id`, `indirizzo` e il testo
 * tradotto, senza il testo inglese del gioco. Il foglio intero (docs/14) si ricompone sul telefono unendo il pacchetto
 * al foglio inglese ricavato dalla copia del giocatore ([englishSheet]): i numeri sono gli stessi perché vengono dallo
 * stesso `EUSECODE.FLX` (l'indice dei pacchetti ne porta l'impronta).
 */
object TranslationPack {
    val HEADER = listOf("id", "indirizzo", "italiano")

    /**
     * I testi fuori dagli script (docs/26): i sottotitoli del filmato iniziale [intro] (STATIC/EINTRO.SKF; quelli del
     * finale sono vuoti) e i testi del motore.
     */
    fun extras(intro: ByteArray?): List<ExtraText> {
        val subtitles = intro?.let { Skf(FlexArchive(it)) }?.let { skf ->
            (0 until skf.objectCount).mapNotNull { (runCatching { skf.objectAt(it) }.getOrNull() as? SkfObject.Subtitle)?.text?.trimEnd('\u0000') }
        }.orEmpty().filter { it.isNotBlank() }
        return subtitles.map { ExtraText(TranslationSheet.FILM, it) } + EngineTexts.ALL.map { ExtraText(TranslationSheet.ENGINE, it) }
    }

    /** Il foglio inglese della copia [files], senza traduzioni: lo stesso che scrive `--export-csv` la prima volta. */
    fun englishSheet(files: GameFiles): String {
        val usecode = files.read("USECODE/EUSECODE.FLX") ?: error("manca USECODE/EUSECODE.FLX")
        return TranslationSheet.export(TextCatalog(Usecode(FlexArchive(usecode))), extras = extras(files.read("STATIC/EINTRO.SKF")))
    }

    /** Il pacchetto delle righe [rows]: solo quelle tradotte e diverse dall'inglese (dove sono uguali il gioco mostra comunque l'inglese). */
    fun write(rows: List<SheetRow>): String =
        Csv.write(listOf(HEADER) + rows.filter { it.italian.isNotBlank() && it.italian != it.english }.map { listOf(it.id, it.address, it.italian) })

    /**
     * Il foglio intero: il foglio inglese [english] con le traduzioni del pacchetto [pack]. Una riga del pacchetto senza
     * indirizzo traduce la riga con lo stesso id; con l'indirizzo diventa un'eccezione di quella riga. null se [pack]
     * non è un pacchetto (intestazione diversa).
     */
    fun merge(english: List<SheetRow>, pack: String): List<SheetRow>? {
        val table = Csv.read(pack)
        if (table.firstOrNull()?.map { it.trim().lowercase() } != HEADER) return null
        val lines = table.drop(1).filter { it.size >= 3 }
        val general = lines.filter { it[1].isEmpty() }.associate { it[0] to it[2] }
        val byId = english.filter { it.address.isEmpty() }.associateBy { it.id }
        val exceptions = lines.filter { it[1].isNotEmpty() }.mapNotNull { l -> byId[l[0]]?.copy(address = l[1], times = "", italian = l[2]) }
            .groupBy { it.id }
        return english.filter { it.address.isEmpty() }.flatMap { row ->
            listOf(row.copy(italian = general[row.id] ?: row.italian)) + exceptions[row.id].orEmpty()
        }
    }
}
