package io.github.michelelopsdev.paganrebirth.content.text

/**
 * I testi che il gioco mostra e che non stanno negli script (docs/26): quelli dell'eseguibile dell'originale (la domanda
 * del nome, il primo posto del diario, la lapide della morte) e gli avvisi del fork quando una cosa non si sposta. Nel
 * foglio di traduzione hanno il tipo `motore`.
 */
object EngineTexts {
    const val ASK_NAME = "Give thy name:"
    const val BEGINNING = "The Beginning..."
    const val TOMBSTONE = "HERE LIES*THE AVATAR*REST IN PEACE"

    val ALL: List<String> = listOf(
        ASK_NAME, BEGINNING, TOMBSTONE,
        "It won't fit there.", "It won't go in there.", "It won't go there.", "It's gone.", "That's too heavy.",
        "There's no room for that.", "They don't go together.", "You can't move that.", "You can't reach that.",
        "You can't wear that.", "You have no backpack.",
    )
}
