// Porting di crates/u8engine/src/world/actors.rs: chi combatte e contro chi, le azioni di ANIM.DAT fatte per gli
// script, l'ultima azione. Le armi disegnate sopra i personaggi arrivano con il combattimento.
package io.github.michelelopsdev.paganrebirth.engine.world

import io.github.michelelopsdev.paganrebirth.engine.data.ActorAction
import io.github.michelelopsdev.paganrebirth.engine.data.AnimAction
import io.github.michelelopsdev.paganrebirth.engine.data.AnimFrame
import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem

/** Contro chi combatte qualcuno: [now], e [fixed], il primo nominato (da uno script o da un colpo), a cui torna (0: chiunque). */
data class Target(val now: Int = 0, val fixed: Int = 0)

/** Un'azione in coda (NPC.C doAnim): azione, direzione (8: quella che ha quando parte) e il processo che aspetta (0: nessuno). */
data class Next(val action: Int, val dir: Int, val pid: Int)

/**
 * Un personaggio che fa un'azione di ANIM.DAT: ogni fotogramma resta [per] tick (la ripetizione dell'azione più 1);
 * l'ultimo resta.
 */
internal class Acting(
    val id: Int,
    val action: Int,
    val dir: Int,
    /** I fotogrammi che fa, in ordine ([animRange]). */
    val frames: List<Int>,
    val per: Int,
    /** Fatta dall'ultimo fotogramma (e ferma): rialzarsi al contrario è cadere. */
    val backwards: Boolean,
    /** Un'azione a due passi (camminare): finita, cambia il piede che parte. */
    val twoStep: Boolean,
    /**
     * Com'era [id] prima del primo fotogramma, e dove l'ha lasciato quel fotogramma, finché non passa un tick:
     * l'originale mostra il primo fotogramma al primo giro, quindi un'azione fermata subito non si è mai vista.
     */
    var before: Pair<MapItem, Point>?,
    /** Un'azione che non si ferma ed è andata a sbattere: continua senza muoversi. */
    var stuck: Boolean,
) {
    var step = 0
    var wait = per

    /** Cosa fare quando finisce, in ordine. */
    var then: List<Next> = emptyList()

    /** Il processo dello script che la aspetta, finito con lei se fallisce; con [ends] anche quando finisce. */
    var pid = 0
    var ends = false
}

/** Lo stato dei personaggi che il mondo tiene (i campi del World del fork per actors.rs). */
class ActorState {
    internal val fighting = HashMap<Int, Target>()
    /** L'arma disegnata sopra un personaggio (solo l'Avatar, in guardia). */
    internal val overlays = HashMap<Int, Overlay>()
    internal val acting = mutableListOf<Acting>()
    internal val starting = mutableListOf<Pair<Int, MutableList<Next>>>()

    /** I suoni dei fotogrammi mostrati: suono, chi, ed è un passo (correndo?) o null. */
    internal val sounds = mutableListOf<Triple<Int, Int, Boolean?>>()

    /** I fotogrammi speciali di fantasmi e teschi, per il gioco: chi e l'azione. */
    val calls = mutableListOf<Pair<Int, Int>>()

    /** I personaggi la cui azione finisce con loro spariti. */
    val gone = mutableListOf<Int>()

    /** I processi che aspettavano azioni finite (in coda), fallite o tolte: il gioco li finisce. */
    val ended = mutableListOf<Int>()
    internal val fails = HashMap<Int, Int>()

    /** Chi un fotogramma ha lasciato senza appoggio, e con che spinta: cade (la gravità arriva con il passo 2.4). */
    internal val aloft = mutableListOf<Pair<Int, Point>>()
    internal val lastAnim = HashMap<Int, Int>()
    internal val lastDir = HashMap<Int, Int>()

    /** Uno script ha girato l'Avatar: la sua prossima mossa parte da lì. */
    var avatarTurned: Int? = null
    internal val firstStep = HashSet<Int>()

    companion object {
        /** Le flag delle azioni di ANIM.DAT (AnimAction di ScummVM). */
        const val TWO_STEP = 0x0001
        const val LOOPING = 0x0004

        /** Continua senza muoversi quando sbatte (ASTREAM.H unstoppable). */
        const val UNSTOPPABLE = 0x0008

        /** Resta sospesa: se fallisce non cade (ASTREAM.H hanging). */
        const val HANGING = 0x0080

        /** Il personaggio sparisce quando l'azione finisce (ASTREAM.H destroyActor). */
        const val DESTROYS = 0x8000

        /** L'ultima azione di chi ha un'azione fallita (ANIMPRIM.C failFunction). */
        const val FAILED = 61

        /** Il passo nell'acqua bassa (pavimenti 126 e 128), che schizza anche. */
        const val WET_STEP = 0xCD

        /** Il fantasma e il teschio che si stacca e manda contro di te (ANIMCALL.C). */
        const val GHOST = 411
        const val SKULL = 413

        /**
         * I fotogrammi che fa un'azione di [size] fotogrammi (ANIMPRIM.C figureStartingPhase e process): un'azione a due
         * passi ne fa uno (la prima metà con [firstStep], se no la seconda), e una che gira in tondo, già avviata, non
         * mostra il fotogramma 0: rifatta ([again]) parte dal secondo. Le altre partono sempre dal fotogramma 0.
         */
        fun animRange(flags: Int, size: Int, firstStep: Boolean, again: Boolean): List<Int> {
            val looping = flags and LOOPING != 0
            val (start, end) = when {
                flags and TWO_STEP != 0 -> if (firstStep) (if (looping) size - 1 else 0) to size / 2 else size / 2 to (if (looping) size - 1 else size)
                looping && again && size > 1 -> 1 to size
                else -> 0 to size
            }
            fun next(f: Int): Int {
                val n = f + 1
                return when {
                    n == end -> end
                    n >= size -> if (looping) 1 else 0
                    else -> n
                }
            }
            val v = mutableListOf<Int>()
            var f = start
            while (f != end && v.size < 2 * size) {
                v += f
                f = next(f)
            }
            if (v.isEmpty()) v += minOf(start, maxOf(size - 1, 0))
            return v
        }

        /** Lo spostamento di un fotogramma verso [dir] (ANIMPRIM.C getPoint): 4 volte il suo avanti, e la sua salita. */
        fun frameMove(f: AnimFrame, dir: Int): Point {
            val fwd = 4 * f.ddir
            return Point(Geom.DIRS[dir].first * fwd, Geom.DIRS[dir].second * fwd, f.dz)
        }
    }
}

private fun World.anim(shape: Int, action: Int): AnimAction? = shapes.anim(shape, action)

private fun AnimAction.frameAt(dir: Int, step: Int): AnimFrame? = frames.getOrNull(dir)?.getOrNull(step)

/** Il fotogramma della shape e se è specchiato al passo [step] di un'azione (avatar.rs anim_frame). */
fun World.animFrame(shape: Int, action: Int, dir: Int, step: Int): Pair<Int, Boolean>? {
    val frames = anim(shape, action)?.frames?.getOrNull(dir) ?: return null
    val f = frames.getOrNull(step % maxOf(frames.size, 1)) ?: return null
    return f.frame to f.has(AnimFrame.FLIPPED)
}

private fun MapItem.showing(frameAndFlip: Pair<Int, Boolean>): MapItem =
    copy(frame = frameAndFlip.first, flags = if (frameAndFlip.second) flags or ItemFlag.FLIPPED else flags and ItemFlag.FLIPPED.inv())

private fun Point.of(it: MapItem) = Point(it.x, it.y, it.z)

private fun MapItem.at(p: Point) = copy(x = p.x, y = p.y, z = p.z)

fun World.inCombat(id: Int): Boolean = id in people.fighting

/** L'arma disegnata sopra [id]: shape e fotogramma, spostamento dall'origine sullo schermo, specchiata. */
data class Overlay(val shape: Int, val frame: Int, val dx: Int, val dy: Int, val flip: Boolean)

/** L'arma disegnata sopra [id], se c'è. */
fun World.overlay(id: Int): Overlay? = people.overlays[id]

/** Disegna (o smette di disegnare) un'arma sopra [id] (set_overlay di actors.rs). */
fun World.setOverlay(id: Int, o: Overlay?) {
    if (people.overlays[id] == o) return
    if (o == null) people.overlays.remove(id) else people.overlays[id] = o
    index(id)?.let { touch(it) }
}

fun World.setInCombat(id: Int, on: Boolean) {
    if (on) people.fighting.getOrPut(id) { Target() } else people.fighting.remove(id)
}

/** Tutti quelli in posizione di combattimento, in ordine di numero. */
fun World.fighters(): List<Int> = people.fighting.keys.sorted()

fun World.target(id: Int): Target = people.fighting[id] ?: Target()

/** Rimette la preda di [id] com'era (anche nessuna). */
fun World.restoreTarget(id: Int, t: Target) {
    people.fighting[id] = t
}

/** La preda di adesso di [id] diventa [t] (se combatte), la prima resta. */
fun World.retarget(id: Int, t: Int) {
    people.fighting[id]?.let { people.fighting[id] = it.copy(now = t) }
}

/** Manda [id] (in combattimento, se non lo è) contro [t]; il primo nominato resta la sua preda. */
fun World.setTarget(id: Int, t: Int) {
    val old = people.fighting[id] ?: Target()
    people.fighting[id] = Target(t, if (old.fixed == 0) t else old.fixed)
}

/**
 * Fa partire [id] con [action] verso [dir] (al posto di quello che faceva). Restituisce quanti tick dura (0: il primo
 * fotogramma non va, quindi è fallita subito), o null se la sua shape non ha quell'azione.
 */
fun World.play(id: Int, action: Int, dir: Int): Int? = playPart(id, action, dir, 0)

/** [play] che si ferma dopo [steps] fotogrammi (0: tutti). Un'azione a due passi tagliata non conta come passo. */
fun World.playPart(id: Int, action: Int, dir: Int, steps: Int): Int? {
    val it = get(id) ?: return null
    val a = anim(it.shape, action) ?: return null
    val dirFrames = a.frames.getOrNull(dir) ?: return null
    var frames = framesToPlay(id, action, a.flags, dirFrames.size)
    val cut = steps > 0 && steps < frames.size
    if (cut) frames = frames.take(steps)
    val first = frames.firstOrNull() ?: return null
    animFrame(it.shape, action, dir, first) ?: return null
    dropActing(id)
    // Anche il primo fotogramma deve starci, o fallisce prima di mostrare qualcosa: si gira soltanto.
    val to = frameTo(id, action, dir, first)
    if (id == World.AVATAR) people.avatarTurned = dir
    if (to.blocked && a.flags and ActorState.UNSTOPPABLE == 0) {
        people.lastDir[id] = dir
        fail(id, action, dir, first, emptyList(), 0)
        return 0
    }
    showFrame(id, action, dir, first, to.point)
    checkSupport(id, action, dir, first, Point(it.x, it.y, it.z))
    val before = get(id)?.let { now -> it to now.let { n -> Point(n.x, n.y, n.z) } }
    val per = a.repeat + 1
    people.acting += Acting(id, action, dir, frames, per, backwards = false, twoStep = a.flags and ActorState.TWO_STEP != 0 && !cut, before, stuck = to.blocked)
    people.lastAnim[id] = action
    people.lastDir[id] = dir
    return frames.size * per
}

/**
 * Dove sarebbe [id] dopo il prossimo passo di [action] verso [dir] ([steps] fotogrammi, 0 tutti), ogni fotogramma
 * come lo fa camminando; null se qualcosa è in mezzo (tryAnim di ScummVM prima di ogni passo di un percorso).
 */
fun World.walkFits(id: Int, action: Int, dir: Int, steps: Int): Point? {
    val it = get(id) ?: return null
    val a = anim(it.shape, action) ?: return null
    val frames = a.frames.getOrNull(dir) ?: return null
    var at = Point(it.x, it.y, it.z)
    val ks = framesToPlay(id, action, a.flags, frames.size)
    for (k in if (steps == 0) ks else ks.take(steps)) at = frameStep(id, at, frames[k], dir, true) ?: return null
    return at
}

/**
 * Il prossimo passo di [id] ([action] verso [dir], come [walkFits]) urterebbe [target]? (Il passo di prova del
 * pathfinder di ANIMPRIM.C, reachedTarget): un fotogramma che lo porta dentro la scatola della meta, per strada o dove
 * il passo si ferma.
 */
fun World.walkMeets(id: Int, action: Int, dir: Int, target: Int): Boolean {
    val it = get(id) ?: return false
    val i = index(id) ?: return false
    val t = index(target) ?: return false
    val a = anim(it.shape, action) ?: return false
    val frames = a.frames.getOrNull(dir) ?: return false
    val own = entries[i].bounds()
    val goal = entries[t].bounds()
    var at = Point(it.x, it.y, it.z)
    for (k in framesToPlay(id, action, a.flags, frames.size)) {
        val f = frames[k]
        val fwd = 4 * f.ddir
        val dx = Geom.DIRS[dir].first * fwd
        val dy = Geom.DIRS[dir].second * fwd
        if (own.shifted(at.x - it.x + dx, at.y - it.y + dy, at.z - it.z).overlaps(goal)) return true
        at = frameStep(id, at, f, dir, true) ?: return false
    }
    return false
}

/** Con quale piede parte [id]: vero per la prima metà di un'azione a due passi. */
fun World.firstStep(id: Int): Boolean = id in people.firstStep

fun World.setFirstStep(id: Int, on: Boolean) {
    if (on) people.firstStep += id else people.firstStep -= id
}

/** La direzione in cui [id] ha cominciato l'ultima azione. */
fun World.lastDir(id: Int): Int? = people.lastDir[id]

fun World.setLastDir(id: Int, dir: Int) {
    people.lastDir[id] = dir
}

private fun World.framesToPlay(id: Int, action: Int, flags: Int, size: Int): List<Int> =
    ActorState.animRange(flags, size, id in people.firstStep, lastAnim(id) == action)

/**
 * Fa [action] dall'ultimo fotogramma al primo, sul posto; l'ultima azione di [id] conta come [asAction] (una caduta
 * fatta di un rialzarsi al contrario è una morte).
 */
fun World.playBackwards(id: Int, action: Int, dir: Int, asAction: Int): Int? {
    val it = get(id) ?: return null
    val a = anim(it.shape, action) ?: return null
    val len = a.frames.getOrNull(dir)?.size ?: return null
    if (len == 0) return null
    val shown = animFrame(it.shape, action, dir, len - 1) ?: return null
    set(id, it.showing(shown))
    dropActing(id)
    val per = a.repeat + 1
    people.acting += Acting(id, action, dir, (0 until len).reversed().toList(), per, backwards = true, twoStep = false, it to Point(it.x, it.y, it.z), stuck = false)
    people.lastAnim[id] = asAction
    return len * per
}

/** Dove porta un fotogramma: [point] null se non si muove; [blocked] se qualcosa è in mezzo. */
private class FrameMove(val point: Point?, val blocked: Boolean)

/**
 * Dove porta [id] il fotogramma [step] di [action] (ANIMPRIM.C process): 4 volte il suo avanti lungo la direzione, e
 * la sua salita (in combattimento, un'azione sospesa sale di 1 verso l'altezza del bersaglio); un fotogramma a terra
 * sale e scende come camminando, e dove non c'è niente su cui mettere il piede va dritto nell'aria (a cadere). Lo
 * spostamento è tutto o niente. Prima si specchia come il fotogramma, come fa l'originale.
 */
private fun World.frameTo(id: Int, action: Int, dir: Int, step: Int): FrameMove {
    var it = get(id) ?: return FrameMove(null, true)
    val a = anim(it.shape, action)
    val f = a?.frameAt(dir, step) ?: return FrameMove(null, false)
    animFrame(it.shape, action, dir, step)?.let { (_, flip) ->
        if (flip != (it.flags and ItemFlag.FLIPPED != 0)) {
            it = it.copy(flags = it.flags xor ItemFlag.FLIPPED)
            set(id, it)
        }
    }
    val m = ActorState.frameMove(f, dir)
    var dz = m.z
    val hangs = a.flags and ActorState.HANGING != 0
    if (hangs && inCombat(id)) get(target(id).now)?.let { t -> dz += (t.z - it.z).sign() }
    val ground = f.has(AnimFrame.ON_GROUND)
    return when {
        // Sul posto, a terra, si assesta comunque, come fa ogni fotogramma dell'originale (superlegal_move).
        m.x == 0 && m.y == 0 && dz == 0 && ground -> FrameMove(tryWalk(id, 0, 0)?.takeIf { p -> p != Point(it.x, it.y, it.z) }, false)
        m.x == 0 && m.y == 0 && dz == 0 -> FrameMove(null, false)
        ground -> (tryWalk(id, m.x, m.y) ?: tryMoveAir(id, m.x, m.y, dz)).let { p -> FrameMove(p, p == null) }
        else -> tryMoveAir(id, m.x, m.y, dz).let { p -> FrameMove(p, p == null) }
    }
}

private fun Int.sign() = when {
    this > 0 -> 1
    this < 0 -> -1
    else -> 0
}

/** Dopo un fotogramma a terra di [id], partito da [from]: se dove sta non lo regge, parte con lo spostamento del fotogramma e cade. */
private fun World.checkSupport(id: Int, action: Int, dir: Int, step: Int, from: Point) {
    val it = get(id) ?: return
    val ground = anim(it.shape, action)?.frameAt(dir, step)?.has(AnimFrame.ON_GROUND) == true
    if (ground && !Corner.supported(landSupport(id, it.x, it.y, it.z, true))) {
        people.aloft += id to Point(it.x - from.x, it.y - from.y, it.z - from.z)
    }
}

/** Mostra il fotogramma [step] di [action], con [id] spostato in [to]: lo sprite, il suo suono, il passo, e i fantasmi. */
private fun World.showFrame(id: Int, action: Int, dir: Int, step: Int, to: Point?) {
    var it = get(id) ?: return
    val f = anim(it.shape, action)?.frameAt(dir, step) ?: return
    animFrame(it.shape, action, dir, step)?.let { shown -> it = it.showing(shown) }
    if (to != null) it = it.at(to)
    set(id, it)
    if (f.sfx != 0) people.sounds += Triple(f.sfx, id, null)
    val run = action == ActorAction.RUN
    footstep(id, action, f.flags)?.let { people.sounds += Triple(it, id, run) }
    if (f.has(AnimFrame.SPECIAL) && (it.shape == ActorState.GHOST || it.shape == ActorState.SKULL)) people.calls += id to action
}

/**
 * L'azione di [id] ha sbattuto al fotogramma [step] e fallisce (ANIMPRIM.C failFunction): il fotogramma non si mostra,
 * l'ultima azione è 61, il processo che la aspettava finisce, e fa quello che veniva dopo o, se non c'è niente, sta
 * in piedi nella sua direzione (in posizione di combattimento se combatte). Se dove sta non lo regge, cade.
 */
private fun World.fail(id: Int, action: Int, dir: Int, step: Int, then: List<Next>, pid: Int) {
    if (pid != 0) people.ended += pid
    val it = get(id)
    if (it == null) {
        people.ended += pids(then)
        return
    }
    people.lastAnim[id] = ActorState.FAILED
    people.fails[id] = (people.fails[id] ?: 0) + 1
    if (noteDestroys(id, action)) {
        people.ended += pids(then)
        return
    }
    val a = anim(it.shape, action)
    val hangs = a != null && a.flags and ActorState.HANGING != 0
    if (!hangs && !Corner.supported(landSupport(id, it.x, it.y, it.z, true))) {
        val f = a?.frameAt(dir, step)
        people.aloft += id to (f?.let { ActorState.frameMove(it, dir) } ?: Point(0, 0, 0))
    }
    val stand = if (inCombat(id) && anim(it.shape, ActorAction.COMBAT_STAND) != null) ActorAction.COMBAT_STAND else ActorAction.STAND
    when {
        then.isNotEmpty() -> playNext(id, then)
        action != stand -> play(id, stand, dir)
    }
}

/** Quante azioni di [id] sono fallite. */
fun World.fails(id: Int): Int = people.fails[id] ?: 0

/** Il processo [pid] dello script aspetta l'azione di [id]: finisce se fallisce. */
fun World.waitOnActing(id: Int, pid: Int) {
    people.acting.firstOrNull { it.id == id }?.pid = pid
}

/**
 * Il passo che fa un fotogramma di [action] (le sue [flags]), se lo chiede (ANIMCALL.C): secondo quello su cui sta
 * [id] (pietra, acqua, legno...), un altro correndo. Non le creature i cui fotogrammi fanno altro.
 */
fun World.footstep(id: Int, action: Int, flags: Int): Int? {
    val shape = get(id)?.shape ?: return null
    val other = shape == 411 || shape == 413 || (shape == 1 && (action == ActorAction.READY_WEAPON || action == ActorAction.UNREADY_WEAPON))
    if (flags and AnimFrame.SPECIAL == 0 || other) return null
    val floor = searchSurface(id, above = false, below = true).firstOrNull() ?: return null
    val run = action == ActorAction.RUN
    return when (get(floor)?.shape ?: return null) {
        3, 4, 9, 11, 92, 94 -> 0x2B
        in 161..164 -> if (run) 0x91 else 0x99
        126, 128 -> ActorState.WET_STEP
        else -> if (run) 0x90 else 0x97
    }
}

/** I suoni dei fotogrammi mostrati dall'ultima volta: suono, chi, ed è un passo (correndo?) o null. */
fun World.takeSounds(): List<Triple<Int, Int, Boolean?>> = people.sounds.toList().also { people.sounds.clear() }

/** L'azione che [id] ha cominciato per ultima (stare in piedi se non si sa). */
fun World.lastAnim(id: Int): Int = people.lastAnim[id] ?: ActorAction.STAND

fun World.setLastAnim(id: Int, action: Int) {
    people.lastAnim[id] = action
}

/** [id] sta facendo un'azione? */
fun World.isActing(id: Int): Boolean = people.acting.any { it.id == id } || people.starting.any { it.first == id }

/** Azione, direzione e fotogramma che [id] sta facendo, se ne fa una. */
fun World.acting(id: Int): Triple<Int, Int, Int>? = people.acting.firstOrNull { it.id == id }?.let { Triple(it.action, it.dir, it.frames[it.step]) }

/**
 * Un tick delle azioni di tutti; quelli che cadono ([falling]) aspettano (ANIMPRIM.C). Restituisce chi un fotogramma
 * ha lasciato senza appoggio, e con che spinta: cadono.
 */
fun World.tickActing(falling: Collection<Int> = emptyList()): List<Pair<Int, Point>> {
    val playing = people.acting.toMutableList()
    people.acting.clear()
    val next = mutableListOf<Pair<Int, List<Next>>>()
    val iter = playing.iterator()
    while (iter.hasNext()) {
        val a = iter.next()
        a.before = null
        if (a.id in falling) continue
        a.wait--
        if (a.wait > 0) continue
        a.step++
        a.wait = a.per
        if (a.step >= a.frames.size) {
            if (a.twoStep && !people.firstStep.remove(a.id)) people.firstStep += a.id
            if (a.ends) people.ended += a.pid
            if (a.then.isNotEmpty()) {
                next += a.id to a.then
                a.then = emptyList()
            }
            noteDestroys(a.id, a.action)
            iter.remove()
            continue
        }
        var it = get(a.id)
        if (it == null) {
            people.ended += pids(a.then)
            if (a.ends) people.ended += a.pid
            iter.remove()
            continue
        }
        val frameNo = a.frames[a.step]
        if (a.backwards) {
            animFrame(it.shape, a.action, a.dir, frameNo)?.let { shown -> set(a.id, it.showing(shown)) }
            continue
        }
        val to = if (a.stuck) FrameMove(null, false) else frameTo(a.id, a.action, a.dir, frameNo)
        val unstoppable = anim(it.shape, a.action)?.let { x -> x.flags and ActorState.UNSTOPPABLE != 0 } == true
        if (to.blocked && !unstoppable) {
            val then = a.then
            a.then = emptyList()
            fail(a.id, a.action, a.dir, frameNo, then, a.pid)
            iter.remove()
            continue
        }
        a.stuck = a.stuck || to.blocked
        showFrame(a.id, a.action, a.dir, frameNo, to.point)
        checkSupport(a.id, a.action, a.dir, frameNo, Point(it.x, it.y, it.z))
    }
    val starting = people.starting.map { it.first to it.second.toList() }
    people.starting.clear()
    for ((id, then) in next + starting) playNext(id, then)
    playing += people.acting // quelle partite intanto (o dopo)
    people.acting.clear()
    people.acting += playing
    return people.aloft.toList().also { people.aloft.clear() }
}

/** Quando finisce quello che fa [id], fa [action] verso [dir] (al posto di quello in coda). */
fun World.thenPlay(id: Int, action: Int, dir: Int) {
    val a = people.acting.firstOrNull { it.id == id } ?: return
    people.ended += pids(a.then)
    a.then = listOf(Next(action, dir, 0))
}

/**
 * Mette in coda [action] verso [dir] (8: quella che ha quando parte) dopo quello che [id] fa e ha in coda, o la fa
 * subito al prossimo tick (NPC.C doAnim); [pid] (non 0) finisce quando finisce lei, o quando viene saltata.
 */
fun World.queue(id: Int, action: Int, dir: Int, pid: Int) {
    val a = people.acting.firstOrNull { it.id == id }
    if (a != null) {
        a.then = a.then + Next(action, dir, pid)
        return
    }
    val s = people.starting.firstOrNull { it.first == id }
    if (s != null) s.second += Next(action, dir, pid) else people.starting += id to mutableListOf(Next(action, dir, pid))
}

/** Quante azioni [id] sta facendo o ha in coda. */
fun World.queued(id: Int): Int {
    val starting = people.starting.firstOrNull { it.first == id }?.second?.size ?: 0
    return starting + (people.acting.firstOrNull { it.id == id }?.let { 1 + it.then.size } ?: 0)
}

/** Fa la prima di [then] che va, con le altre in coda dopo (una che la shape non ha, o che non parte, si salta). */
private fun World.playNext(id: Int, then: List<Next>) {
    for ((i, n) in then.withIndex()) {
        val dir = if (n.dir < 8) n.dir else facing(id) ?: 0
        if ((play(id, n.action, dir) ?: 0) > 0) {
            people.acting.firstOrNull { it.id == id }?.let { a ->
                a.then = then.drop(i + 1)
                a.pid = n.pid
                a.ends = n.pid != 0
            }
            return
        }
        if (n.pid != 0) people.ended += n.pid
    }
}

/** L'azione di [id] (se c'è) viene sostituita: chi la aspettava, o aspettava quelle in coda, finisce. */
internal fun World.dropActing(id: Int) {
    val s = people.starting.indexOfFirst { it.first == id }
    if (s >= 0) people.ended += pids(people.starting.removeAt(s).second)
    val i = people.acting.indexOfFirst { it.id == id }
    if (i < 0) return
    val a = people.acting.removeAt(i)
    people.ended += pids(a.then)
    if (a.ends) people.ended += a.pid
}

/** Ferma quello che fa [id] (il resetRef delle sue animazioni negli script), dove si trova; una cominciata in questo tick si annulla. */
fun World.stopActing(id: Int) {
    val s = people.starting.indexOfFirst { it.first == id }
    if (s >= 0) people.ended += pids(people.starting.removeAt(s).second)
    val i = people.acting.indexOfFirst { it.id == id }
    if (i < 0) return
    val a = people.acting.removeAt(i)
    people.ended += pids(a.then)
    if (a.ends) people.ended += a.pid
    noteDestroys(id, a.action)
    // Spostato nel frattempo da qualcos'altro (il teletrasporto di uno script): solo com'era.
    val before = a.before ?: return
    val now = get(id) ?: return
    set(id, if (Point(now.x, now.y, now.z) == before.second) before.first else now.copy(frame = before.first.frame, flags = before.first.flags))
}

/** Un'azione di [id] che finisce con lui sparito (ANIMPRIM.C pop e fail): segnata per il gioco. */
private fun World.noteDestroys(id: Int, action: Int): Boolean {
    val shape = get(id)?.shape ?: 0
    val gone = id != World.AVATAR && anim(shape, action)?.let { it.flags and ActorState.DESTROYS != 0 } == true
    if (gone) people.gone += id
    return gone
}

private fun pids(then: List<Next>): List<Int> = then.map { it.pid }.filter { it != 0 }
