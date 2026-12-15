// Porting di crates/u8engine/src/fast_area.rs.
package io.github.michelelopsdev.paganrebirth.engine.world

import kotlin.math.abs
import kotlin.math.ceil

/** Chi è entrato e chi è uscito dall'ultimo aggiornamento. */
data class FastAreaChange(val entered: List<Int>, val left: List<Int>)

/**
 * L'"area veloce": i dintorni della telecamera (di solito sull'Avatar) dove il mondo è vivo. Le cose ricevono l'evento
 * `enterFastArea` quando ci entrano e `leaveFastArea` quando escono: i personaggi cominciano le loro giornate, fuochi e
 * fontane i loro suoni, molte uova i loro script. Come l'originale (calculateNeeded di ITEMCACH.C): le regioni da 512
 * unità entro 7 da quella dell'Avatar in x + y e 3 in x - y, senza i quattro angoli del rombo; una vista più grande
 * (lo zoom indietro, una finestra larga) la allarga di quanto si vede in più.
 *
 * [view]: quanto mondo si vede, in pixel del gioco.
 */
class FastArea(var view: Pair<Float, Float> = DOS_VIEW) {
    /** Fin dove arriva, in regioni: in x + y e in x - y. */
    fun reach(): Pair<Int, Int> {
        fun more(seen: Float, dos: Float, per: Float) = ceil(maxOf(seen - dos, 0f) / 2f / per).toInt()
        return DOS_REACH.first + more(view.second, DOS_VIEW.second, 64f) to DOS_REACH.second + more(view.first, DOS_VIEW.first, 128f)
    }

    fun holds(at: Pair<Int, Int>, x: Int, y: Int) = holds(reach(), at, x, y)

    /** Ricalcola intorno ad [at], dove guarda la telecamera (su una mappa senza l'Avatar niente è veloce). */
    fun update(world: World, at: Pair<Int, Int>): FastAreaChange {
        val now: List<Int> = if (world.get(World.AVATAR) != null) {
            val (sum, diff) = reach()
            world.fastReach = sum to diff
            world.fastAt = at
            val square = ((sum + diff) / 2 + 1) * REGION
            world.area(at.first, at.second, square).filter { id -> world.get(id)?.let { holds(at, it.x, it.y) } == true }
        } else {
            emptyList()
        }
        val entered = mutableListOf<Int>()
        for (id in now) if (!world.isFast(id)) {
            world.setFast(id, true)
            entered += id
        }
        val inside = now.toSet()
        val left = mutableListOf<Int>()
        for (i in 0 until world.size) {
            val e = world.entry(i)
            if (e.fast && world.id(i) !in inside) {
                e.fast = false
                if (!e.gone) left += world.id(i)
            }
        }
        return FastAreaChange(entered, left)
    }

    companion object {
        const val REGION = 512
        val DOS_REACH = 7 to 3
        val DOS_VIEW = 320f to 200f

        /** Un punto è nell'area che arriva a (somma, differenza) regioni intorno ad [at] (il rombo, senza i suoi angoli)? */
        fun holds(reach: Pair<Int, Int>, at: Pair<Int, Int>, x: Int, y: Int): Boolean {
            fun r(v: Int) = v.floorDiv(REGION)
            val s = (r(x) + r(y)) - (r(at.first) + r(at.second))
            val d = (r(x) - r(y)) - (r(at.first) - r(at.second))
            return abs(s) <= reach.first && abs(d) <= reach.second && !(abs(s) == reach.first && abs(d) == reach.second)
        }
    }
}
