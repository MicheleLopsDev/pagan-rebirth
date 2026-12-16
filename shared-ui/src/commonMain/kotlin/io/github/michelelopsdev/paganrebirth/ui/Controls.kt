package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.game.AvatarInput

/** Quanto è lontano il puntatore: passi cauti, camminata, corsa. */
enum class Reach { SHORT, MEDIUM, LONG }

/**
 * Il mouse e i tasti che guidano l'Avatar (docs/21, scelta 3.3.1 A), come `mouse.rs`, `controls.rs` e `input.rs` del
 * fork: con il tasto destro tenuto l'Avatar va verso il puntatore (vicino passi cauti, lontano corre); con le frecce o
 * WASD cammina, con Maiuscolo tenuto corre; Spazio o tutti e due i tasti del mouse saltano (fermo, camminando verso
 * dove va, correndo un salto in corsa). I tasti valgono più del mouse. Senza Compose, così si prova nei test.
 */
class Controls {
    private var up = false
    private var down = false
    private var left = false
    private var right = false
    private var shift = false

    /** Il tasto destro del mouse è tenuto. */
    var moveButton = false

    /** Un salto chiesto e non ancora preso da un tick. */
    private var jumpAsked = false

    /** Il puntatore in pixel del gioco dentro la vista, e le misure della vista; null se è fuori. */
    private var pointer: Pair<Int, Int>? = null
    private var view = 320 to 200

    /** Un tasto di movimento premuto o lasciato. True se è uno di quelli dell'Avatar. */
    fun key(key: MoveKey, pressed: Boolean): Boolean {
        when (key) {
            MoveKey.UP -> up = pressed
            MoveKey.DOWN -> down = pressed
            MoveKey.LEFT -> left = pressed
            MoveKey.RIGHT -> right = pressed
            MoveKey.SHIFT -> shift = pressed
        }
        return true
    }

    /** Il puntatore è nel punto ([x], [y]) di una vista di [width] x [height] pixel del gioco. */
    fun pointAt(x: Int, y: Int, width: Int, height: Int) {
        pointer = x to y
        view = width to height
    }

    /** Salta: vale per il prossimo tick soltanto (come i due tasti premuti insieme nell'originale). */
    fun jump() {
        jumpAsked = true
    }

    /** Lascia tutto (la finestra ha perso il fuoco, si è cambiata mappa): l'Avatar si ferma. */
    fun release() {
        up = false
        down = false
        left = false
        right = false
        shift = false
        moveButton = false
        jumpAsked = false
    }

    /** Quello che vuole il giocatore adesso (chiesto una volta per tick: il salto si consuma qui). */
    fun input(): AvatarInput {
        val jump = jumpAsked
        jumpAsked = false
        val keys = facingOf((if (right) 1 else 0) - (if (left) 1 else 0), (if (down) 1 else 0) - (if (up) 1 else 0))
        if (keys != null) return AvatarInput(dir = keys, run = shift, jump = jump)
        val p = pointer
        if (moveButton && p != null) {
            val (sector, reach) = aim(p.first, p.second, view.first, view.second)
            return AvatarInput(dir = facing(sector), run = reach == Reach.LONG, careful = reach == Reach.SHORT, jump = jump)
        }
        return AvatarInput(run = shift, jump = jump)
    }

    companion object {
        /** Dove comincia la corsa (di lato, in su, in giù dal punto del puntatore), come nei 320 x 200 del DOS. */
        private val RUN_AT = Triple(151, 105, 77)

        /** In una vista troppo piccola la corsa comincia a questa parte della strada fino al bordo (3/4). */
        private const val RUN_SHARE_NUM = 3
        private const val RUN_SHARE_DEN = 4

        /**
         * Il puntatore in ([x], [y]) pixel del gioco in una vista [w] x [h], come lo legge l'originale (getFrame e
         * calcErection di U8POINT.C): da un punto fisso, il mezzo della vista 14 più in giù; la direzione dalla pendenza
         * dy·8/dx in numeri interi; passi cauti entro 30 di lato e 25 su o giù, corsa oltre [RUN_AT]. Restituisce
         * (settore dello schermo 0-7, in senso orario dall'alto, quanto è lontano).
         */
        fun aim(x: Int, y: Int, w: Int, h: Int): Pair<Int, Reach> {
            val dx = x - w / 2
            val dy = y - (h / 2 + 14)
            val s = if (dx == 0) 12 else dy * 8 / dx
            val sector = when {
                kotlin.math.abs(s) >= 12 -> if (dy > 0) 4 else 0
                s < -2 -> 1 + if (dx < 0) 4 else 0
                s > 2 -> 3 + if (dy <= 0) 4 else 0
                else -> 2 + if (dx < 0) 4 else 0
            }
            // (Mai dentro il riquadro dei passi cauti, per quanto piccola sia la vista.)
            fun edge(d: Int, toEdge: Int) = maxOf(minOf(d, toEdge * RUN_SHARE_NUM / RUN_SHARE_DEN), 31)
            val rx = edge(RUN_AT.first, w / 2)
            val upTo = edge(RUN_AT.second, h / 2 + 14)
            val downTo = edge(RUN_AT.third, h / 2 - 14)
            val reach = when {
                kotlin.math.abs(dx) >= rx || dy <= -upTo || dy >= downTo -> Reach.LONG
                kotlin.math.abs(dx) <= 30 && kotlin.math.abs(dy) <= 25 -> Reach.SHORT
                else -> Reach.MEDIUM
            }
            return sector to reach
        }

        /** La direzione dell'Avatar (0 nord-est ... 7 nord) di un settore dello schermo. */
        fun facing(sector: Int): Int = (sector + 7) % 8

        /** La direzione dell'Avatar per gli assi dello schermo (-1, 0 o 1): su 7, destra 1, giù 3, sinistra 5. */
        fun facingOf(ax: Int, ay: Int): Int? = when (ax to ay) {
            0 to -1 -> 7
            1 to -1 -> 0
            1 to 0 -> 1
            1 to 1 -> 2
            0 to 1 -> 3
            -1 to 1 -> 4
            -1 to 0 -> 5
            -1 to -1 -> 6
            else -> null
        }
    }
}

/** I tasti che muovono l'Avatar: le quattro direzioni (frecce o WASD) e Maiuscolo per correre. */
enum class MoveKey { UP, DOWN, LEFT, RIGHT, SHIFT }
