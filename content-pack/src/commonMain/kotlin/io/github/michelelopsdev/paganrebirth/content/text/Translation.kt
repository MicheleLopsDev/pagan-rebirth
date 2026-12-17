package io.github.michelelopsdev.paganrebirth.content.text

import io.github.michelelopsdev.paganrebirth.engine.usecode.Translator

/**
 * La traduzione presa dal foglio (docs/26): per un testo degli script prima la riga del suo indirizzo esatto (le
 * eccezioni, colonna `indirizzo` "classe:posizione"), poi la riga del testo inglese. Una cella vuota, o un testo che il
 * foglio non ha, non ha traduzione: si mostra l'inglese.
 */
class Translation private constructor(private val byText: Map<String, String>, private val byPlace: Map<String, String>) : Translator {
    /** Quanti testi tradotti ha. */
    val size: Int get() = byText.size + byPlace.size

    /** La traduzione di [english] (un testo fuori dagli script, o senza indirizzo); null: nessuna. */
    fun show(english: String): String? = byText[english]

    /** [show], o l'inglese se non c'è traduzione. */
    fun text(english: String): String = show(english) ?: english

    override fun show(classId: Int, at: Int, english: String): String? = byPlace["$classId:$at"] ?: byText[english]

    companion object {
        /** Nessuna traduzione: tutto in inglese. */
        val ENGLISH = Translation(emptyMap(), emptyMap())

        /** Dalle righe del foglio. */
        fun of(rows: List<SheetRow>): Translation {
            val done = rows.filter { it.italian.isNotBlank() }
            return Translation(
                done.filter { it.address.isEmpty() }.associate { it.english to it.italian },
                done.filter { it.address.isNotEmpty() }.associate { it.address to it.italian },
            )
        }

        /** Dal testo del foglio (CSV UTF-8); null se non è un foglio di traduzione. */
        fun parse(csv: String): Translation? = TranslationSheet.parse(csv)?.let(::of)
    }
}
