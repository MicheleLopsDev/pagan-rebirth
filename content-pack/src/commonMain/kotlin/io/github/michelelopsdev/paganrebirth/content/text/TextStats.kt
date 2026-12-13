package io.github.michelelopsdev.paganrebirth.content.text

/** Quanto c'è da tradurre: testi, parole, caratteri. */
data class TextCount(val texts: Int, val words: Int, val characters: Int) {
    operator fun plus(o: TextCount) = TextCount(texts + o.texts, words + o.words, characters + o.characters)

    companion object {
        val ZERO = TextCount(0, 0, 0)
        fun of(entries: Collection<TextEntry>) = entries.fold(ZERO) { sum, e -> sum + TextCount(1, e.words, e.text.length) }
    }
}

/** I conteggi del catalogo, per --strings e per il riepilogo della prova completa. */
data class TextStats(
    val classes: Int,
    val classesWithText: Int,
    val occurrences: Int,
    val occurrenceWords: Int,
    val unique: TextCount,
    val byKind: Map<TextKind, TextCount>,
    /** Le classi con più parole, con il loro tipo. */
    val byClass: List<Triple<String, TextKind, TextCount>>,
    val fragments: TextCount,
    val mostRepeated: List<Pair<String, Int>>,
    val longest: Int,
    val problems: List<String>,
) {
    companion object {
        fun of(catalog: TextCatalog): TextStats {
            val entries = catalog.entries
            val nonBlank = catalog.scan.strings.filter { it.text.isNotBlank() }
            return TextStats(
                classes = catalog.scan.classes,
                classesWithText = catalog.classNames.size,
                occurrences = catalog.scan.strings.size,
                occurrenceWords = nonBlank.sumOf { TextCatalog.words(it.text) },
                unique = TextCount.of(entries),
                byKind = TextKind.entries.associateWith { k -> TextCount.of(entries.filter { it.kind == k }) },
                byClass = entries.groupBy { it.className }
                    .map { (name, list) -> Triple(name, list.first().kind, TextCount.of(list)) }
                    .sortedByDescending { it.third.words },
                fragments = TextCount.of(entries.filter { it.fragment }),
                mostRepeated = entries.sortedByDescending { it.places.size }.take(10).map { it.text to it.places.size },
                longest = entries.maxOfOrNull { it.text.length } ?: 0,
                problems = catalog.scan.problems,
            )
        }
    }
}
