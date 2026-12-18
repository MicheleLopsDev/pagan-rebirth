package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.game.Aim
import io.github.michelelopsdev.paganrebirth.engine.game.AvatarInput

/** Quanto è lontano il puntatore: passi cauti, camminata, corsa. */
enum class Reach { SHORT, MEDIUM, LONG }

/**
 * Il mouse e i tasti che guidano l'Avatar (docs/21, scelta 3.3.1 A), come `mouse.rs`, `controls.rs` e `input.rs` del
 * fork: con il tasto destro tenuto l'Avatar va verso il puntatore (vicino passi cauti, lontano corre); con le frecce o
 * WASD cammina, con Maiuscolo tenuto corre; Spazio o tutti e due i tasti del mouse saltano (fermo, camminando verso
 * dove va, correndo un salto in corsa). I tasti valgono più del mouse. Senza Compose, così si prova nei test.
 *
 * Il combattimento (docs/24, scelta 3.3.1 B), come `controls.rs` e `frame.rs` del fork: un doppio clic destro
 * sull'Avatar (o C) estrae o ripone l'arma; in guardia un doppio clic sinistro colpisce, il sinistro tenuto para, un
 * doppio clic destro lontano dall'Avatar calcia. Con il puntatore da un'altra parte rispetto a dove guarda l'Avatar,
 * una pressione lo gira invece di parare o calciare. In più F colpisce, G calcia e Ctrl tenuto para, verso dove guarda.
 */
class Controls {
    private var up = false
    private var down = false
    private var left = false
    private var right = false
    private var shift = false

    /** Dove fa camminare il pad (stick o croce, docs/27): dopo i tasti, prima del mouse. */
    var padWalk: PadWalk? = null

    /** Dove fa camminare lo stick virtuale sullo schermo (docs/58): come [padWalk], che il pad vero riscrive a ogni immagine. */
    var touchWalk: PadWalk? = null

    /** Tasti lungo le strade (docs/33): frecce e WASD girate di un ottavo in senso orario. */
    var roadKeys = false

    /** Il tasto destro del mouse è tenuto. */
    var moveButton = false

    /** Un salto chiesto e non ancora preso da un tick. */
    private var jumpAsked = false

    /** Estrarre o riporre l'arma, colpire, calciare: chiesti e non ancora presi da un tick (col mouse: [byMouse]). */
    private var combatAsked = false
    private var attackAsked = false
    private var kickAsked = false
    private var byMouse = false

    /** Girarsi verso il puntatore, chiesto da una pressione in guardia. */
    private var faceAsked: Int? = null

    /** Ctrl tenuto: para. */
    var blockKey = false

    /** Il sinistro tenuto in guardia: para. */
    var blockButton = false
        private set

    /** Quando sono stati premuti l'ultimo sinistro in guardia e l'ultimo destro che può fare un doppio clic (-1: mai). */
    private var lastLeft = -1L
    private var lastRight = -1L

    /** Tick in cui il destro tenuto non fa ancora camminare (si aspetta il secondo clic di un doppio). */
    private var walkWait = 0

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

    /**
     * Salta: vale per il prossimo tick soltanto (come i due tasti premuti insieme nell'originale). [aimed]: verso il
     * puntatore, atterrando sul punto sotto di lui se ci arriva (il salto mirato, docs/45; frame.rs del fork).
     */
    fun jump(aimed: Boolean = false) {
        jumpAsked = true
        aimAsked = aimed
    }

    /** Il punto del mondo sotto il punto ([x], [y]) della vista, per il salto mirato (lo dà la vista). */
    var aimAt: ((Int, Int) -> Aim?)? = null
    private var aimAsked = false

    /** C: estrae o ripone l'arma. */
    fun toggleCombat() {
        combatAsked = true
    }

    /** F: colpisce verso dove guarda (solo in guardia). */
    fun attack() {
        attackAsked = true
        byMouse = false
    }

    /** G: calcia verso dove guarda (solo in guardia). */
    fun kick() {
        kickAsked = true
        byMouse = false
    }

    /**
     * Il sinistro premuto in guardia al tempo [now] (millisecondi): il secondo entro [DOUBLE_CLICK_MS] colpisce; il
     * primo para finché è tenuto, o gira l'Avatar se il puntatore è da un'altra parte ([avatarDir], [blocking]).
     */
    fun combatLeftPress(now: Long, avatarDir: Int?, blocking: Boolean) {
        val double = lastLeft >= 0 && now - lastLeft < DOUBLE_CLICK_MS
        lastLeft = if (double) -1L else now
        if (double) {
            attackAsked = true
            byMouse = true
            return
        }
        val away = away(avatarDir, blocking)
        if (away != null) faceAsked = away else blockButton = true
    }

    /** Il sinistro lasciato: non para più. */
    fun leftRelease() {
        blockButton = false
    }

    /**
     * Il destro premuto al tempo [now]: il secondo entro [DOUBLE_CLICK_MS] sull'Avatar estrae o ripone l'arma, altrove
     * in guardia ([inCombat]) calcia. True se era un doppio clic (allora non cammina). Sull'Avatar o in guardia il
     * primo aspetta un poco prima di far camminare, così il secondo clic non diventa un passo.
     */
    fun rightPress(now: Long, inCombat: Boolean): Boolean {
        val onAvatar = aimNow()?.second == Reach.SHORT
        if (lastRight >= 0 && now - lastRight < DOUBLE_CLICK_MS) {
            lastRight = -1L
            walkWait = 0
            if (onAvatar) {
                combatAsked = true
            } else if (inCombat) {
                kickAsked = true
                byMouse = true
            }
            return true
        }
        lastRight = if (onAvatar || inCombat) now else -1L
        walkWait = if (onAvatar || inCombat) WALK_WAIT_TICKS else 0
        return false
    }

    /** Dove punta il mouse adesso: (settore dello schermo, quanto è lontano); null se è fuori dalla vista. */
    /** Il puntatore in pixel del gioco dentro la vista (null: fuori). */
    val pointerAt: Pair<Int, Int>? get() = pointer

    fun aimNow(): Pair<Int, Reach>? = pointer?.let { (x, y) -> aim(x, y, view.first, view.second) }

    /** In guardia, la direzione del puntatore quando l'Avatar non guarda lì (non vicino a lui, non mentre para). */
    private fun away(avatarDir: Int?, blocking: Boolean): Int? {
        val (sector, reach) = aimNow() ?: return null
        val d = facing(sector)
        return d.takeIf { reach != Reach.SHORT && avatarDir != null && avatarDir != d && !blocking }
    }

    /** Lascia tutto (la finestra ha perso il fuoco, si è cambiata mappa): l'Avatar si ferma. */
    fun release() {
        up = false
        down = false
        left = false
        right = false
        shift = false
        padWalk = null
        touchWalk = null
        moveButton = false
        jumpAsked = false
        combatAsked = false
        attackAsked = false
        kickAsked = false
        faceAsked = null
        blockKey = false
        blockButton = false
        walkWait = 0
    }

    /**
     * Quello che vuole il giocatore adesso (chiesto una volta per tick: salto, arma, colpo e calcio si consumano qui).
     * [avatarDir] e [blocking] dicono dove guarda l'Avatar e se para: un colpo o un calcio col mouse verso un'altra
     * parte prima lo girano (frame.rs del fork).
     */
    fun input(avatarDir: Int? = null, blocking: Boolean = false): AvatarInput {
        val jump = jumpAsked
        val aimed = jump && aimAsked
        jumpAsked = false
        aimAsked = false
        var base = walking()
        val p = pointer
        if (aimed && p != null) {
            // (Mirato: la direzione e la distanza del puntatore, e il punto su cui atterrare.)
            val (sector, reach) = aim(p.first, p.second, view.first, view.second)
            base = AvatarInput(dir = facing(sector), run = reach == Reach.LONG, careful = reach == Reach.SHORT, aim = aimAt?.invoke(p.first, p.second))
        }
        var attack = attackAsked
        var kick = kickAsked
        val block = blockKey || blockButton
        var face = faceAsked
        val mouse = byMouse
        val combat = combatAsked
        combatAsked = false
        attackAsked = false
        kickAsked = false
        faceAsked = null
        if (mouse && (attack || kick) && base.dir == null) {
            away(avatarDir, blocking)?.let { d ->
                face = d
                kick = false
            }
        }
        return base.copy(jump = jump, aim = base.aim, combat = combat, attack = attack, kick = kick, block = block, face = face)
    }

    /** Il movimento: i tasti, altrimenti il destro tenuto verso il puntatore (dopo l'attesa di un doppio clic). */
    private fun walking(): AvatarInput {
        val keys = facingOf((if (right) 1 else 0) - (if (left) 1 else 0), (if (down) 1 else 0) - (if (up) 1 else 0))
        if (keys != null) return AvatarInput(dir = if (roadKeys) (keys + 1) % 8 else keys, run = shift)
        (padWalk ?: touchWalk)?.let { return AvatarInput(dir = it.dir, run = it.run, careful = it.careful) }
        val p = pointer
        if (walkWait > 0) walkWait--
        if (moveButton && p != null && walkWait == 0) {
            val (sector, reach) = aim(p.first, p.second, view.first, view.second)
            return AvatarInput(dir = facing(sector), run = reach == Reach.LONG, careful = reach == Reach.SHORT)
        }
        return AvatarInput(run = shift)
    }

    companion object {
        /** Un doppio clic: il secondo entro questo tempo (millisecondi), come DOUBLE_CLICK del fork. */
        const val DOUBLE_CLICK_MS = 450L

        /** I tick (1/30 di secondo) di un doppio clic: tanto aspetta il destro prima di far camminare. */
        const val WALK_WAIT_TICKS = 14

        /** Il fotogramma del puntatore (U8MOUSE.SHP): le frecce blu per settore e distanza, quelle rosse in guardia. */
        fun pointerFrame(sector: Int, reach: Reach, combat: Boolean): Int =
            if (combat) 25 + sector else reach.ordinal * 8 + sector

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
