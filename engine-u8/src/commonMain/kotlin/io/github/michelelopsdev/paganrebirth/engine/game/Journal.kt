// Le condizioni del diario delle missioni (docs/53): come journal.rs di PaganRebuild (scareglow23, GPL-3.0-or-later).
package io.github.michelelopsdev.paganrebirth.engine.game

/** C'è una variabile globale con questo nome. */
fun GameTick.knowsFlag(name: String): Boolean = vm.usecode.globals.any { it.name == name }

/**
 * La condizione [cond] vale adesso: gruppi separati da `|` (ne basta uno), in ogni gruppo termini separati da `&`
 * (tutti). Un termine è il nome di una variabile (diversa da 0), `nome=n` (vale proprio n), `has:shape` o
 * `has:shape:frame` (l'Avatar porta una cosa così), `dead:npc` (quella persona è morta); `!` davanti lo rovescia.
 * Vuota: mai. (`flag` e `carries` sono in PuzzleSpots.kt.)
 */
fun GameTick.holds(cond: String): Boolean {
    if (cond.isBlank()) return false
    return cond.split('|').any { group -> group.split('&').all { term(it.trim()) } }
}

private fun GameTick.term(t: String): Boolean {
    if (t.startsWith("!")) return !term(t.drop(1).trim())
    if (t.startsWith("has:")) {
        val parts = t.removePrefix("has:").split(':').map { it.trim().toIntOrNull() }
        val shape = parts.getOrNull(0) ?: return false
        return carries(shape, parts.getOrNull(1))
    }
    if (t.startsWith("dead:")) return t.removePrefix("dead:").trim().toIntOrNull()?.let { stats[it]?.dead == true } == true
    val eq = t.indexOf('=')
    if (eq >= 0) return flag(t.substring(0, eq).trim()) == t.substring(eq + 1).trim().toIntOrNull()
    return flag(t) != 0
}
