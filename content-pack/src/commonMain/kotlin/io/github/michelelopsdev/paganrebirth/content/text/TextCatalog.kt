package io.github.michelelopsdev.paganrebirth.content.text

import io.github.michelelopsdev.paganrebirth.engine.usecode.Usecode
import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeString
import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeStrings

/** Il tipo di un testo, dal nome della sua classe. La divisione è approssimata (docs/14, punto 2.1). */
enum class TextKind(val id: String, val label: String) {
    DIALOGUE("dialogo", "Dialoghi"),
    BOOK("libro", "Libri, pergamene, diari, incantesimi"),
    ITEM("oggetto", "Oggetti, lapidi, targhe"),
    ;

    companion object {
        private val BOOK_NAMES = Regex("BOOK|SCROLL|LOG$|LOGBOOK|SPEL|GRIMOIRE|MAG$")

        /** Le classi sopra 1024 sono personaggi; i libri si riconoscono dal nome; il resto sono oggetti. */
        fun of(classId: Int, className: String): TextKind = when {
            BOOK_NAMES.containsMatchIn(className) -> BOOK
            classId >= 1024 -> DIALOGUE
            else -> ITEM
        }
    }
}

/** Un testo diverso dagli altri, con tutti i posti dove compare. [id] parte da 1 e segue l'ordine del file. */
data class TextEntry(
    val id: Int,
    val text: String,
    val kind: TextKind,
    val className: String,
    val places: List<UsecodeString>,
) {
    val words: Int get() = TextCatalog.words(text)
    val fragment: Boolean get() = TextCatalog.isFragment(text)
}

/** Tutti i testi dello script raggruppati: uno per testo diverso, i vuoti esclusi. */
class TextCatalog(val usecode: Usecode) {
    val scan = UsecodeStrings.scan(usecode)

    /** Il nome di ogni classe con testo. */
    val classNames: Map<Int, String> = scan.strings.map { it.classId }.distinct()
        .associateWith { usecode.className(it) ?: "CLASSE$it" }

    fun kindOf(s: UsecodeString): TextKind = TextKind.of(s.classId, classNames.getValue(s.classId))

    val entries: List<TextEntry> = scan.strings.filter { it.text.isNotBlank() }
        .groupBy { it.text }.entries
        .mapIndexed { i, (text, places) ->
            val first = places.first()
            TextEntry(i + 1, text, kindOf(first), classNames.getValue(first.classId), places)
        }

    companion object {
        private val WORD = Regex("[\\p{L}']+")
        private val SENTENCE_END = Regex("[.!?\"')*:]\\s*$")

        fun words(text: String): Int = WORD.findAll(text).count()

        /** Un pezzo di frase che il gioco unisce ad altro: comincia con uno spazio o una minuscola, o non finisce come una frase. */
        fun isFragment(text: String): Boolean =
            text.isNotBlank() && (text[0] == ' ' || text[0].isLowerCase() || !SENTENCE_END.containsMatchIn(text))
    }
}
