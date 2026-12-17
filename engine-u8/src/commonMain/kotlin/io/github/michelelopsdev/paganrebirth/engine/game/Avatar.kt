// Porting di crates/u8engine/src/avatar.rs: l'Avatar guidato dal giocatore. Il gioco delle azioni (ANIMPRIM.C) è in
// AvatarActs.kt. Non c'è l'arma disegnata sopra di lui (WPNOVLAY.DAT), che arriva con il combattimento.
package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.data.ActorAction
import io.github.michelelopsdev.paganrebirth.engine.data.AnimFrame
import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.world.ActorFlag
import io.github.michelelopsdev.paganrebirth.engine.world.Corner
import io.github.michelelopsdev.paganrebirth.engine.world.Point
import io.github.michelelopsdev.paganrebirth.engine.world.Stats
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.animFits
import io.github.michelelopsdev.paganrebirth.engine.world.animTrial
import io.github.michelelopsdev.paganrebirth.engine.world.facingBy
import io.github.michelelopsdev.paganrebirth.engine.world.floorUnder
import io.github.michelelopsdev.paganrebirth.engine.world.inCombat
import io.github.michelelopsdev.paganrebirth.engine.world.landSupport
import io.github.michelelopsdev.paganrebirth.engine.world.setInCombat

/**
 * Quello che vuole il giocatore in un aggiornamento. [dir]: la direzione (0-7) verso cui muoversi, il tasto di
 * movimento è tenuto. [run] puntatore lontano, [careful] vicino, se no si cammina. [jump] tutti e due i tasti (vale per
 * un aggiornamento). [aim]: il punto sotto il puntatore, dove salta un salto da fermo se ci arriva. Le altre sono del
 * combattimento: estrarre o riporre l'arma, colpo, calcio (per un aggiornamento), parata (tenuta), girarsi in guardia.
 */
data class AvatarInput(
    val dir: Int? = null,
    val run: Boolean = false,
    val careful: Boolean = false,
    val jump: Boolean = false,
    val aim: Aim? = null,
    val combat: Boolean = false,
    val attack: Boolean = false,
    val kick: Boolean = false,
    val block: Boolean = false,
    val face: Int? = null,
) {
    companion object {
        val NONE = AvatarInput()
    }
}

/** Un punto su una cosa del mondo (quella sotto il puntatore): [on] è la cosa di cui è sulla cima (0: nessuna). */
data class Aim(val at: Point, val on: Int)

/** La fatica che fa crescere forza e destrezza: arrampicata (passi da 8 sopra 16), colpo o calcio. */
sealed interface Effort {
    data class Climb(val steps: Int) : Effort
    data object Strike : Effort
}

/** Un'azione in corso: i fotogrammi in ordine, ognuno mostrato per il suo tempo. */
internal class Act(
    val action: Int,
    val dir: Int,
    val flags: Int,
    val frames: List<Int>,
    var step: Int = 0,
    /** Secondi al prossimo fotogramma. */
    var wait: Float = 0f,
    val pace: Float,
    /** Questo colpo ha già preso qualcosa. */
    var struck: Boolean = false,
    /** Un salto da fermo ha incontrato qualcosa: continua su e giù dov'è. */
    var stopped: Boolean = false,
    /** Un salto verso un punto (StandingLeap di ANIMCLAS.C). */
    val leap: Leap? = null,
)

internal data class Leap(val fromX: Int, val fromY: Int, val toX: Int, val toY: Int, val rise: Int, val total: Int)

/** Lo spostamento di un fotogramma come si disegna: è già lì (come lo muove l'originale), disegnato mentre ci va. */
internal data class Glide(val from: Point, val to: Point, var t: Float, val pace: Float)

/**
 * L'Avatar guidato dal giocatore, come lo muove l'originale (WORLD.C, ANIM.C): ogni mossa è un'azione di ANIM.DAT al suo
 * ritmo; camminare, correre e i passi cauti portano dove dicono i loro fotogrammi; si gira guardando oltre la spalla,
 * barcolla su un bordo, salta, prende la rincorsa, sbatte contro i muri, si aggrappa a una sporgenza cadendo.
 */
class Avatar private constructor(var dir: Int, first: Boolean, combat: Boolean) {
    internal var act: Act? = null
    /** Le prossime azioni (azione, direzione: null per dove guarda allora). */
    internal val then = ArrayDeque<Pair<Int, Int?>>()
    /** L'ultima azione cominciata (lastAnimSet dell'originale) e la sua direzione. */
    internal var last: Pair<Int, Int>
    /** La prossima azione a due passi fa la prima metà. */
    internal var first = first
    internal var glide: Glide? = null
    /** Dove era prima di uno spostamento di lato fatto subito. */
    internal var slip: Point? = null
    internal var combat = combat
    /** Uscito dalla guardia per correre: ci torna quando si ferma. */
    internal var pending = false
    /** Azione e passo mostrati per ultimi. */
    internal var pose: Pair<Int, Int>
    internal var swing: Pair<Int, Int>? = null
    internal var effort: Effort? = null
    internal var blocking = false
    internal var hanging = false
    internal var hungAt = Point(0, 0, 0)
    /** In bilico su un bordo: il prossimo passo cauto da quella parte va oltre. */
    internal var balancing = false
    /** A terra dopo una caduta, finché non si rialza. */
    internal var down = false
    internal var over = false
    internal var stopped = false
    /** Il tasto di movimento era tenuto nell'ultimo aggiornamento. */
    internal var held = false
    internal var aimed: Point? = null
    /** Sopra il vuoto: il gioco lo fa cadere. */
    internal var drop = false
    internal var fling = Point(0, 0, 0)
    internal var bump: Boolean? = null
    internal val sounds = mutableListOf<Pair<Int, Boolean?>>()
    internal var spare: Float? = null
    /** Di quanto è disegnato indietro rispetto a dove è (lag del fork): solo per il disegno. */
    var lag = Point(0, 0, 0)
        internal set

    /** La forza, che limita fin dove arriva un salto verso il puntatore (la tiene aggiornata il gioco). */
    var strength = 0

    /** Cammina sull'aria (la tiene aggiornata il gioco): un salto in avanti è quello lungo. */
    var airwalk = false

    init {
        val stand = if (combat) ActorAction.COMBAT_STAND else ActorAction.STAND
        last = stand to dir
        pose = stand to 0
    }

    /** La prossima camminata comincia dalla prima metà (NPCDATA 0x2F bit 0x04, tenuto nei salvataggi)? */
    fun firstStep(): Boolean = first

    /** L'azione che mostra (camminare, un colpo, la guardia...). */
    fun action(): Int = pose.first

    /** L'ultima azione cominciata, come la tiene l'originale (61 dopo una che ha sbattuto). */
    fun lastAction(): Int = last.first

    fun busy(): Boolean = act != null || then.isNotEmpty() || glide != null

    fun blocking(): Boolean = blocking

    fun hanging(): Boolean = hanging

    /** È finito sopra il vuoto dall'ultima volta? Con lo spostamento con cui è andato oltre il bordo, da continuare cadendo. */
    fun takeDrop(): Point? {
        val f = fling
        fling = Point(0, 0, 0)
        return if (drop) f.also { drop = false } else null
    }

    /** Ha sbattuto contro qualcosa dall'ultima volta: (si fa male di sicuro, se no 1 volta su 3; la direzione). */
    fun takeBump(): Pair<Boolean, Int>? = bump?.let { b -> bump = null; b to dir }

    /** I suoni dei fotogrammi mostrati dall'ultima volta: suono, ed è un passo (correndo?) o null. */
    fun takeSounds(): List<Pair<Int, Boolean?>> = sounds.toList().also { sounds.clear() }

    /** Ferito da una caduta (ITEM.C): a terra sulla schiena, si rialza e (caduta leggera, non in guardia) si guarda intorno. */
    fun knockDown(dazed: Boolean) {
        stop()
        hanging = false
        blocking = false
        down = true
        val stand = stance()
        for (a in listOf(ActorAction.FALL_BACKWARDS, ActorAction.STAND_UP, stand)) then.addLast(a to null)
        if (dazed && !combat) {
            val look = listOf(ActorAction.LOOK_LEFT, stand, ActorAction.LOOK_RIGHT, stand)
            for (a in look + look) then.addLast(a to null)
        }
    }

    /** Atterrato da una caduta che non fa male (GRAVITY.C): in piedi. */
    fun land() {
        stop()
        queue(ActorAction.LAND, null)
        if (combat) queue(ActorAction.COMBAT_STAND, null)
    }

    /** La fatica dall'ultima volta, se c'è. */
    fun takeEffort(): Effort? = effort.also { effort = null }

    /** Il colpo che arriva dall'ultima volta: (direzione, portata in passi), se c'è. */
    fun takeSwing(): Pair<Int, Int>? = swing.also { swing = null }

    /** Colpito (non mentre para, è appeso o a terra): un colpo leggero lo fa barcollare, uno forte lo ferma soltanto. */
    fun hurt(heavy: Boolean) {
        if (blocking || hanging || down) return
        stop()
        stopped = true
        if (!heavy) {
            then.addLast(ActorAction.STUMBLE to null)
            then.addLast(stance() to null)
        }
    }

    /** Il colpo ha preso qualcosa: i fotogrammi dopo non colpiscono più. */
    fun struck() {
        act?.struck = true
    }

    /** Un colpo preso parando: l'arma sobbalza e torna su. */
    fun parry() {
        if (blocking && !busy()) queue(ActorAction.START_BLOCK, null)
    }

    internal fun stance(): Int = if (combat) ActorAction.COMBAT_STAND else ActorAction.STAND

    /** Ferma tutto quello che fa, dov'è. */
    internal fun stop() {
        act = null
        glide = null
        aimed = null
        over = false
        then.clear()
    }

    private fun strikes(): Int =
        (listOfNotNull(act?.action) + then.map { it.first }).count { it == ActorAction.ATTACK || it == ActorAction.KICK }

    internal fun queue(action: Int, dir: Int?) {
        then.addLast(action to dir)
    }

    /** Cadendo conta solo se il tasto di movimento è tenuto (per aggrapparsi a una sporgenza). */
    fun keepHolding(world: World, held: Boolean): Boolean {
        this.held = held
        return glideBy(world, 0f)
    }

    /** Va avanti di [dt] secondi. Vero se l'Avatar si è mosso o ha cambiato fotogramma. */
    fun update(world: World, input: AvatarInput, dt: Float): Boolean {
        var changed = false
        if (world.inCombat(AVATAR) != combat) {
            // Uno script l'ha messo in guardia o l'ha tolto.
            combat = !combat
            pending = false
            if (!busy()) changed = changed or stand(world)
        }
        val held = input.dir != null
        val pressed = held && !this.held
        val released = this.held && !held
        this.held = held
        if (hanging && !busy()) {
            changed = changed or updateHanging(world, input, released)
            if (hanging) {
                changed = changed or holdFrame(world) or glideBy(world, 0f)
                return changed
            }
        } else if (!down) {
            command(world, input, pressed, released)
        }
        changed = changed or updateAct(world, dt)
        // Un'azione finita a metà aggiornamento con il tasto ancora tenuto: la prossima parte in tempo, non un
        // aggiornamento dopo (camminare e correre andrebbero a scatti).
        val d = input.dir
        if (d != null && !pressed && !input.jump && !blocking && !down && !hanging) {
            val s = spare
            if (s != null && !busy()) {
                keepGoing(world, input, d)
                next(world)
                act?.wait = s
                changed = changed or updateAct(world, 0f)
            }
        }
        spare = null
        return changed
    }

    /** Quello che vuole il giocatore, come WORLD.C prende il mouse: l'arma, un salto, il tasto premuto, tenuto, lasciato. */
    private fun command(world: World, input: AvatarInput, pressed: Boolean, released: Boolean) {
        val face = input.face
        if (blocking && !(input.block && combat && input.dir == null)) {
            // Lasciato (o si muove, o non è più in guardia): prima l'arma scende.
            blocking = false
            then.addLast(ActorAction.STOP_BLOCK to null)
            then.addLast(stance() to null)
        } else if (input.combat) {
            combat = !combat
            pending = false
            world.setInCombat(AVATAR, combat)
            val a = if (combat) ActorAction.READY_WEAPON else ActorAction.UNREADY_WEAPON
            then.addLast(a to null)
            then.addLast(stance() to null)
        } else if (face != null && combat && face != dir && !blocking) {
            if (!busy()) {
                val nextTo = face == (dir + 1) % 8 || face == (dir + 7) % 8
                if (input.attack && nextTo && strikes() < 2) {
                    then.addLast(stance() to face)
                    then.addLast(ActorAction.ATTACK to face)
                    then.addLast(stance() to null)
                } else {
                    turnTo(face, true)
                }
            }
        } else if ((input.attack || input.kick) && combat && strikes() < 2) {
            // (Un colpo in corso e uno dopo al massimo: avatarSwing di ANIM.C.)
            then.addLast((if (input.attack) ActorAction.ATTACK else ActorAction.KICK) to null)
            then.addLast(stance() to null)
        } else if (input.block && !blocking && combat && input.dir == null && !busy()) {
            blocking = true
            queue(ActorAction.START_BLOCK, null)
        }
        val d = input.dir
        if (released) {
            if (pending) {
                // Di nuovo nella guardia da cui è uscito per correre.
                pending = false
                combat = true
                world.setInCombat(AVATAR, true)
                queue(ActorAction.WALK, null)
            } else if (last.first == ActorAction.RUN && !combat) {
                queue(ActorAction.WALK, null)
            }
            queue(stance(), null)
        } else if (input.jump && !combat) {
            when {
                last.first == ActorAction.STAND && !busy() -> {
                    val (jd, how) = if (d == null) dir to 1 else d to erection(input)
                    jump(world, jd, how, input.aim)
                }
                (last.first == ActorAction.RUN || last.first == ActorAction.RUNNING_JUMP) && then.isEmpty() ->
                    queue(ActorAction.RUNNING_JUMP, null)
            }
        } else if (d != null && !blocking) {
            if (pressed && !combat) {
                if (d != dir) {
                    if (!busy()) turnTo(d, true)
                } else if (input.careful) {
                    carefulStep(world, d)
                } else {
                    queue(ActorAction.WALK, d)
                }
            } else if (!busy()) {
                keepGoing(world, input, d)
            }
        }
        next(world)
    }

    /**
     * Il tasto di movimento tenuto, niente in corso (commandNoEvents di WORLD.C): in guardia avanza o indietreggia
     * (correndo esce dalla guardia); se no si gira se è molto di lato, altrimenti va al passo che chiede il puntatore
     * (si corre solo già in movimento).
     */
    private fun keepGoing(world: World, input: AvatarInput, d: Int) {
        if (combat) {
            val back = (d + 4) % 8
            if (input.run) {
                combat = false
                pending = true
                world.setInCombat(AVATAR, false)
            } else if (dir == back) {
                queue(ActorAction.RETREAT, back)
            } else if (!turnTo(d, false)) {
                queue(ActorAction.ADVANCE, d)
            }
            return
        }
        if (turnTo(d, false)) return
        val a = when (erection(input)) {
            1 -> return carefulNow(world, d)
            3 -> if (last.first == ActorAction.RUN || last.first == ActorAction.RUNNING_JUMP || last.first == ActorAction.WALK) ActorAction.RUN else ActorAction.WALK
            else -> ActorAction.WALK
        }
        queue(a, d)
    }

    /**
     * Si gira verso [to] (turnToFace di ANIM.C): uno sguardo oltre la spalla per ogni direzione che attraversa (in
     * guardia, la guardia), fermo alla fine. Di una direzione sola, mentre si muove, non serve (salvo [force]). Falso
     * se non c'era niente da fare.
     */
    internal fun turnTo(to: Int, force: Boolean): Boolean {
        val d = dir
        val stand = stance()
        if (to != d && (force || (to != (d + 7) % 8 && to != (d + 1) % 8))) {
            val clockwise = (1..4).any { k -> (d + k) % 8 == to }
            val n = if (clockwise) (to + 8 - d) % 8 else (d + 8 - to) % 8
            if (last.first == ActorAction.RUN || last.first == ActorAction.RUNNING_JUMP) queue(ActorAction.WALK, d)
            val look = when {
                combat -> stand
                clockwise -> ActorAction.LOOK_RIGHT
                else -> ActorAction.LOOK_LEFT
            }
            for (k in 0 until n) queue(look, if (clockwise) (d + k) % 8 else (d + 8 - k) % 8)
            queue(stand, to)
            return true
        }
        if (force && last.first != stand) {
            queue(stand, d)
            return true
        }
        return false
    }

    private fun carefulStep(world: World, d: Int) {
        if (!busy()) {
            carefulNow(world, d)
            next(world)
        }
    }

    /** Un passo cauto (ANIM.C): uno che andrebbe oltre un bordo barcolla invece, due volte; riprovando, va oltre. */
    private fun carefulNow(world: World, d: Int) {
        if (balancing && dir == d) {
            balancing = false
            queue(ActorAction.STEP, d)
            over = true
            return
        }
        balancing = stepFalls(world, d)
        val a = if (balancing) ActorAction.EDGE_BALANCE else ActorAction.STEP
        queue(a, d)
        if (balancing) queue(a, d)
    }

    /**
     * Tutti e due i tasti, fermo (jumpAvatar di ANIM.C): guardando altrove si gira; camminando sull'aria, un salto in
     * avanti è quello lungo; se no sopra quello che ha davanti se ci arriva (classico: solo una cima di terra sotto due
     * angoli opposti), se no dritto in su (puntatore vicino), se no un salto in avanti: verso il puntatore se lì c'è
     * dove atterrare ed è abbastanza forte; se no alza le spalle.
     */
    private fun jump(world: World, d: Int, how: Int, aim: Aim?) {
        if (dir != d) {
            turnTo(d, true)
            return
        }
        if (airwalk && how != 1) {
            queue(ActorAction.AIRWALK_JUMP, null)
            queue(ActorAction.STAND, null)
            return
        }
        val climb = (ActorAction.CLIMB_16..ActorAction.CLIMB_72).firstOrNull { a ->
            if (world.classic) {
                world.animTrial(AVATAR, a, d, true)?.let { end -> Corner.supported(world.landSupport(AVATAR, end.x, end.y, end.z, true)) } == true
            } else {
                world.animFits(AVATAR, a, d) != null
            }
        }
        if (climb != null) {
            queue(climb, null)
        } else if (how == 1) {
            queue(ActorAction.JUMP_UP, null)
        } else {
            // Atterra con l'angolo 32 più in là del punto (ANIM.C: il lato lontano della sua impronta).
            val target = aim?.let { Aim(Point(it.at.x + 32, it.at.y + 32, it.at.z), it.on) }
            val me = world.get(AVATAR)
            fun reach(a: Aim, it: MapItem): Boolean = leapReach(world, a, it)
            if (target != null && me != null && !reach(target, me)) {
                // (Il salto trova l'Avatar occupato ad alzare le spalle: non lo fa mai.)
                val s = ActorAction.STAND
                for (a in listOf(ActorAction.LOOK_LEFT, s, ActorAction.LOOK_RIGHT, s)) then.addLast(a to null)
            } else {
                aimed = target?.at
                queue(ActorAction.JUMP, null)
            }
        }
        queue(ActorAction.STAND, null)
    }

    /** Il salto da fermo arriva al punto [a] (già spostato di 32 come in [jump]) da [it]: forza abbastanza e terra sotto. */
    private fun leapReach(world: World, a: Aim, it: MapItem): Boolean {
        val far = maxOf(kotlin.math.abs(a.at.x - it.x), kotlin.math.abs(a.at.y - it.y)) shr 5
        return strength >= far && world.index(a.on)?.let { i -> world.entry(i).traits.land } == true
    }

    /** Un salto mirato a [aim] (il punto sotto il puntatore) ci atterrerebbe: per l'anello del salto mirato (docs/45). */
    fun leapReaches(world: World, aim: Aim): Boolean {
        val me = world.get(AVATAR) ?: return false
        return leapReach(world, Aim(Point(aim.at.x + 32, aim.at.y + 32, aim.at.z), aim.on), me)
    }

    /** Si gira verso [d] dove sta (doAnim(stand, dir) di ScummVM), se non è occupato. */
    fun turn(world: World, d: Int): Boolean {
        if (busy() || blocking || hanging || dir == d % 8) return false
        dir = d % 8
        stand(world)
        return true
    }

    /** Appena arrivato da qualche parte (un teletrasporto): in piedi, sul pavimento se è entro un gradino. */
    fun arrive(world: World) {
        stop()
        hanging = false
        down = false
        last = stance() to dir
        stand(world)
        val it = world.get(AVATAR)
        val z = world.floorUnder(AVATAR)
        if (it != null && z != null && kotlin.math.abs(z - it.z) <= World.STEP) world.set(AVATAR, it.copy(z = z))
    }

    /** Mostra il fotogramma da fermo (a riposo o in guardia). */
    internal fun stand(world: World): Boolean {
        val it = world.get(AVATAR) ?: return false
        world.set(AVATAR, pose(world, it, stance(), 0))
        return true
    }

    /** Mostra il fotogramma [step] di [action]. */
    internal fun pose(world: World, it: MapItem, action: Int, step: Int): MapItem {
        val f = animFrame(world, it.shape, action, dir, step) ?: return it
        pose = action to step
        return show(it, f)
    }

    companion object {
        /** Il tempo di un tick del gioco, che è anche quello di un aggiornamento dell'Avatar (docs/21, punto 3.1). */
        const val DT = 1f / 30f

        /** Flag delle azioni di ANIM.DAT: non si ferma per niente (salto da fermo); sbattere fa male 1 volta su 3, o sempre. */
        internal const val UNSTOPPABLE = 0x08
        internal const val BUMPS = 0x10
        internal const val HURTS = 0x20

        /** L'ultima azione dopo una che ha sbattuto (il 61 dell'originale). */
        internal const val FAILED = 61

        /** Arrampicarsi di 40: una sporgenza presa cadendo deve essere una su cui lo porterebbe. */
        internal const val CLIMB_40 = ActorAction.CLIMB_16 + 3

        /** Le mani arrivano fin qui sopra i piedi per appendersi a una sporgenza. */
        internal const val GRAB_SLACK = 8

        /** L'Avatar del mondo, se c'è, girato come il suo fotogramma (o come è salvato in NPCDATA). */
        fun create(world: World, stats: Stats): Avatar? {
            val it = world.get(AVATAR) ?: return null
            val (k, bit) = ActorFlag.FIRST_STEP
            val first = stats[AVATAR]?.flags?.getOrNull(k)?.let { it and bit != 0 } == true
            val dir = world.facingBy(it, true) ?: world.facingBy(it, false) ?: stats[AVATAR]?.dir ?: 3
            return Avatar(dir, first, world.inCombat(AVATAR))
        }

        /** (fotogramma, specchiato) di un passo di un'azione. */
        internal fun animFrame(world: World, shape: Int, action: Int, dir: Int, step: Int): Pair<Int, Boolean>? {
            val frames = world.shapes.anim(shape, action)?.frames?.getOrNull(dir) ?: return null
            val f = frames.getOrNull(step % maxOf(frames.size, 1)) ?: return null
            return f.frame to f.has(AnimFrame.FLIPPED)
        }

        internal fun show(it: MapItem, f: Pair<Int, Boolean>): MapItem =
            it.copy(frame = f.first, flags = if (f.second) it.flags or ItemFlag.FLIPPED else it.flags and ItemFlag.FLIPPED.inv())

        /** Quanto è lontano il puntatore (U8POINT.C): vicino (1, passi cauti), in mezzo (2, cammina), lontano (3, corre). */
        internal fun erection(input: AvatarInput): Int = when {
            input.careful -> 1
            input.run -> 3
            else -> 2
        }
    }
}
