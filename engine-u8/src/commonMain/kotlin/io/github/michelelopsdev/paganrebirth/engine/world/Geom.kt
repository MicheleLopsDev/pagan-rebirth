// Porting di dir_towards di crates/u8engine/src/geom.rs, force di touch.rs e missile di game/items.rs.
package io.github.michelelopsdev.paganrebirth.engine.world

/** Conti di geometria che servono agli script e al gioco. */
object Geom {
    /** Le 8 direzioni dell'originale, in senso orario dal nord (y che cala): lo spostamento (dx, dy) di ognuna. */
    val DIRS = listOf(0 to -1, 1 to -1, 1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0, -1 to -1)

    /**
     * La direzione (0-7) verso (dx, dy) come la calcola l'originale (DIST.C): in diagonale finché uno scarto sta tra
     * metà e il doppio dell'altro, se no l'asse più lungo; senza scarto 1.
     */
    fun dirTowards(dx: Int, dy: Int): Int {
        val ax = kotlin.math.abs(dx)
        val ay = kotlin.math.abs(dy)
        return when {
            ax / 2 <= ay && ay <= ax * 2 -> when {
                dx < 0 && dy < 0 -> 7
                dx > 0 && dy > 0 -> 3
                dx < 0 && dy > 0 -> 5
                else -> 1
            }
            ax * 2 <= ay -> if (dy <= 0) 0 else 4
            dx <= 0 -> 6
            else -> 2
        }
    }

    /** Quanto forte colpisce uno spostamento di (dx, dy, dz) quello che incontra (makeItSo di MOTRAK.C). */
    fun force(dx: Int, dy: Int, dz: Int): Int {
        val x = kotlin.math.abs(dx shr 2)
        val y = kotlin.math.abs(dy shr 2)
        val z = kotlin.math.abs(dz)
        return ((x + y + z + maxOf(x, y, z)) / 2).toShort().toInt()
    }

    /** La velocità per tick di un lancio e se il bersaglio è a portata ([missile]). */
    data class Throw(val vx: Int, val vy: Int, val vz: Int, val inRange: Boolean)

    /**
     * La velocità per tick (x, y, z) che porta una cosa lanciata da [from] a [to] a circa [speed] di traverso, con
     * [gravity] (MissileTracker di MISSILE.C): i fotogrammi che servono a quella velocità, una spinta in su che la
     * riporta all'altezza del bersaglio, con un tetto; e se è a portata.
     */
    fun missile(from: Triple<Int, Int, Int>, to: Triple<Int, Int, Int>, speed: Int, gravity: Int): Throw {
        val dx = kotlin.math.abs(to.first - from.first)
        val dy = kotlin.math.abs(to.second - from.second)
        val range = (maxOf(dx, dy) + dx + dy) / 2
        fun inRange(vx: Int, vy: Int, vz: Int) =
            Throw(vx, vy, vz, vz <= speed / 4 && range <= if (gravity == 0) 3000 else speed * (speed * 2 / gravity))
        var frames = (range + speed / 2) / speed
        if (frames <= 0) return inRange(0, 0, if (to.third > from.third) speed / 4 else -speed / 4)
        fun up(f: Int) = (gravity * f * (f - 1) / 2 + to.third - from.third) / f
        if (up(frames) > speed / 4) {
            if (gravity == 0 || speed / (4 * gravity) <= frames) {
                if (speed >= 4 && (to.third - from.third) / (speed / 4) > frames) frames = (to.third - from.third) / (speed / 4)
            } else {
                frames = speed / (4 * gravity)
            }
        }
        val f = maxOf(frames, 1)
        return inRange(((to.first - from.first) + f / 2) / f, ((to.second - from.second) + f / 2) / f, up(f))
    }
}
