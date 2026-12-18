// Il diario delle missioni (docs/53): come journal.rs di PaganRebuild (scareglow23, GPL-3.0-or-later), più semplice:
// l'ordine è quello del diario e niente si scrive nel salvataggio.
package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.holds

/**
 * Le voci raggiunte nella partita aperta: restano anche se la loro condizione smette di valere (salvo quelle con `!`,
 * che valgono solo finché vale). Con una partita nuova o caricata si ricalcolano dalle variabili, senza annunciarle.
 */
class QuestJournal {
    private val reached = HashSet<Pair<Int, Int>>()
    private var game: GameTick? = null
    private var synced = false
    private var pending: Quest? = null
    private var ticks = 0

    /** Le voci nuove di [g] (la prima missione che ne ha); la prima volta per una partita, nessuna (si notano in silenzio). */
    private fun sync(g: GameTick): Quest? {
        if (g !== game) {
            game = g
            reached.clear()
            synced = false
            pending = null
        }
        var first: Quest? = null
        QUESTS.forEachIndexed { qi, q ->
            q.stages.forEachIndexed { si, s ->
                if ((qi to si) !in reached && g.holds(s.whenCond)) {
                    reached += qi to si
                    if (first == null) first = q
                }
            }
        }
        val quiet = !synced
        synced = true
        return if (quiet) null else first
    }

    /**
     * A ogni aggiornamento della partita [g]: ogni [CHECK] cerca voci nuove, e a scena finita (non [busy]) restituisce
     * l'annuncio "Diario: titolo" ([italian]: in italiano); null se non c'è niente da dire.
     */
    fun step(g: GameTick, italian: Boolean, busy: Boolean): String? {
        if (++ticks % CHECK != 0 && g === game) return null
        sync(g)?.let { pending = pending ?: it }
        if (busy) return null
        val q = pending ?: return null
        pending = null
        return if (italian) "Diario: ${q.it}" else "Journal: ${q.en}"
    }

    /** Il testo del libro: ogni missione iniziata su una pagina sua, con le voci raggiunte e "Completata" se è finita. */
    fun text(g: GameTick, italian: Boolean): String {
        sync(g)
        val parts = mutableListOf<String>()
        QUESTS.forEachIndexed { qi, q ->
            val shown = q.stages.withIndex().filter { (si, s) -> (qi to si) in reached && (!s.whenCond.contains('!') || g.holds(s.whenCond)) }
            if (shown.isEmpty()) return@forEachIndexed
            val sb = StringBuilder((if (italian) q.it else q.en).uppercase()).append("\n\n")
            sb.append(shown.joinToString("\n\n") { if (italian) it.value.it else it.value.en })
            val done = q.stages.withIndex().any { (si, s) -> s.whenCond == q.done && (qi to si) in reached }
            if (done) sb.append("\n\n").append(if (italian) "- Completata -" else "- Completed -")
            parts += sb.toString()
        }
        if (parts.isEmpty()) return if (italian) "Ancora nessuna voce." else "No entries yet."
        return parts.joinToString("*") // (l'asterisco gira pagina nei libri del gioco)
    }

    private companion object {
        const val CHECK = 30
    }
}
