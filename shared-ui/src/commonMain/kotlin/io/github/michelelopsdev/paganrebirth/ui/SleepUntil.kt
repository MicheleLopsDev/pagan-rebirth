// Porting di src/sleep.rs di PaganRebuild (scareglow23, GPL-3.0-or-later): dormire fino a un'ora.
package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR

/**
 * Dormire fino a un'ora (docs/38, opzione `dormire_fino`). Il letto e il giaciglio chiedono nell'originale per quanti
 * periodi (da 0 a 5, quattro ore l'uno) riposare; con l'opzione la domanda la fa l'Avatar con l'ora di adesso, e le
 * risposte sono le ore d'inizio dei prossimi cinque periodi e "Non dormire". Allo script va "1" (dorme) o "0"; l'ora a
 * cui si sveglia è quella scelta ([chosen], che la partita usa al posto dell'ora che lo script chiede).
 */
class SleepUntil {
    /** La domanda delle ore aperta: il processo che aspetta la risposta e l'ora (dall'inizio) di ogni risposta. */
    private var asking: Pair<Int, List<Int?>>? = null

    /**
     * L'evento [e] della cosa di shape [shape], alle ore di gioco [hours]: la frase e la domanda di un letto cambiate;
     * gli altri come sono. [italian]: la lingua delle frasi nuove.
     */
    fun shown(e: UiEvent, shape: Int?, hours: Int, italian: Boolean): UiEvent {
        if (shape !in BEDS) return e
        return when (e) {
            is UiEvent.Bark -> if (e.text.trim().startsWith(REST_QUESTION)) question(hours, italian).let { e.copy(item = AVATAR, text = it, shown = it) } else e
            is UiEvent.Ask -> if (e.options.map { it.trim() } != PERIODS) e else {
                val period = hours % 24 / PERIOD_HOURS
                val dayStart = hours - hours % 24
                val targets = (1..5).map { k -> dayStart + (period + k) * PERIOD_HOURS }
                asking = e.pid to targets + null
                val labels = targets.map { label(it % 24, italian) } + if (italian) "Non dormire" else "Do not rest"
                UiEvent.Ask(e.pid, AVATAR, List(5) { "1" } + "0", labels)
            }
            else -> e
        }
    }

    /** La risposta [k] alla domanda del processo [pid]: l'ora scelta (null: non dorme, o non era la domanda del sonno). */
    fun answered(pid: Int, k: Int): Int? {
        val (p, targets) = asking ?: return null
        if (p != pid) return null
        asking = null
        return targets.getOrNull(k)
    }

    companion object {
        /** Il giaciglio e i due letti (i loro script: BEDROLL, BEDNS, BEDEW). */
        val BEDS = setOf(534, 175, 196)
        const val PERIOD_HOURS = 4
        private const val REST_QUESTION = "Rest for how many periods"
        private val PERIODS = (0..5).map { it.toString() }

        /** L'ora [h] (0-23) detta per intero. */
        fun hourName(h: Int, italian: Boolean): String = if (!italian) "%d:00".format(h) else when (h) {
            0 -> "mezzanotte"
            12 -> "mezzogiorno"
            1 -> "l'una"
            else -> "le $h"
        }

        fun question(hours: Int, italian: Boolean): String {
            val h = hours % 24
            if (!italian) return "It is ${hourName(h, false)}. Rest until..."
            val now = when (h) {
                0 -> "È mezzanotte"
                12 -> "È mezzogiorno"
                1 -> "È l'una"
                else -> "Sono le $h"
            }
            return "$now. Dormire fino a..."
        }

        fun label(h: Int, italian: Boolean): String = hourName(h, italian)
    }
}
