// Porting di draw_health_bars e health_bar_colour di src/combat.rs di PaganRebuild (scareglow23, GPL-3.0-or-later).
package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.PaintMarks

/**
 * La barra della salute dei nemici (docs/33, opzione `salute_nemici`): sopra ogni creatura che combatte contro l'Avatar
 * una barretta rossa con il bordo d'oro, piena quanto la sua salute. Una creatura dietro un muro o un tetto non ha la
 * barra: servono almeno [MIN_SEEN] pixel suoi nell'immagine (gli `ids` dei [PaintMarks]).
 *
 * La salute piena non sta nei dati: si tiene la più alta vista per ogni creatura (almeno la minima della sua specie),
 * come `full_hp` del riferimento.
 */
class HealthBars {
    private val full = HashMap<Int, Int>()

    /** Partita nuova o caricata: le saluti piene ricominciano. */
    fun reset() = full.clear()

    /**
     * Disegna in [target] le barre di [foes] (numeri delle creature) tra le cose di [marks]. [idOf] dà il numero della
     * creatura di una voce dei segni, [hp] la sua salute, [least] la minima della sua specie.
     */
    fun draw(target: FrameBuffer, marks: PaintMarks, foes: Set<Int>, idOf: (Int) -> Int, hp: (Int) -> Int, least: (Int) -> Int) {
        val entries = marks.items.indices.filter { idOf(marks.items[it].index) in foes }
        if (entries.isEmpty() || marks.ids.size != target.width * target.height) return
        // Quanti pixel suoi ha ognuna (una passata sola sull'immagine).
        val slot = IntArray(marks.items.size + 1) { -1 }
        entries.forEachIndexed { k, e -> slot[e + 1] = k }
        val seen = IntArray(entries.size)
        for (v in marks.ids) if (v > 0) slot[v].let { if (it >= 0) seen[it]++ }
        entries.forEachIndexed { k, e ->
            if (seen[k] < MIN_SEEN) return@forEachIndexed
            val item = marks.items[e]
            val id = idOf(item.index)
            val now = hp(id)
            val most = maxOf(full[id] ?: 0, now, least(id), 1)
            full[id] = most
            val filled = (maxOf(now, 0) * WIDTH + most - 1) / most
            val x0 = marks.originX[e] - WIDTH / 2
            val y0 = marks.originY[e] - item.info.z * 8 - 12
            for (dy in -2 until 5) for (dx in -2 until WIDTH + 2) put(target, x0 + dx, y0 + dy, colour(dx, dy, filled))
        }
    }

    private fun put(target: FrameBuffer, x: Int, y: Int, c: Int) {
        if (x in 0 until target.width && y in 0 until target.height) target.argb[y * target.width + x] = c
    }

    companion object {
        /** La larghezza della parte rossa, in pixel del gioco. */
        const val WIDTH = 24

        /** I pixel suoi che una creatura deve avere nell'immagine per avere la barra. */
        const val MIN_SEEN = 6

        /** Le tre righe di rosso, dall'alto. */
        private val RED = intArrayOf(0xFFD43030.toInt(), 0xFFBC0C0C.toInt(), 0xFF980404.toInt())

        /**
         * Un pixel della barra, a ([dx], [dy]) dal suo angolo in alto a sinistra dentro il bordo: contorno scuro, bordo
         * d'oro (chiaro in alto e a sinistra), rosso fino a [filled], poi il solco scuro.
         */
        fun colour(dx: Int, dy: Int, filled: Int): Int {
            val outline = dy == -2 || dy == 4 || dx == -2 || dx == WIDTH + 1
            val rim = dy == -1 || dy == 3 || dx == -1 || dx == WIDTH
            return when {
                outline -> 0xFF1C1008.toInt()
                rim -> if (dy == -1 || dx == -1) 0xFFF0C050.toInt() else 0xFF906018.toInt()
                dx < filled -> RED[dy]
                else -> 0xFF301800.toInt()
            }
        }
    }
}
