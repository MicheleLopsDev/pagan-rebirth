// Porting di crates/u8engine/src/avatar/acts.rs: le azioni dell'Avatar (ANIMPRIM.C), ogni fotogramma mostrato per il
// tempo dell'azione, con lo spostamento che porta; cosa succede se la strada è chiusa o finisce; aggrapparsi a una
// sporgenza cadendo e restarci appeso (GRAVITY.C).
package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.data.ActorAction
import io.github.michelelopsdev.paganrebirth.engine.data.AnimFrame
import io.github.michelelopsdev.paganrebirth.engine.world.ActorState
import io.github.michelelopsdev.paganrebirth.engine.world.Corner
import io.github.michelelopsdev.paganrebirth.engine.world.Geom
import io.github.michelelopsdev.paganrebirth.engine.world.Point
import io.github.michelelopsdev.paganrebirth.engine.world.Slot
import io.github.michelelopsdev.paganrebirth.engine.world.WALK_STEP
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.animFits
import io.github.michelelopsdev.paganrebirth.engine.world.animTrial
import io.github.michelelopsdev.paganrebirth.engine.world.floorUnder
import io.github.michelelopsdev.paganrebirth.engine.world.footstep
import io.github.michelelopsdev.paganrebirth.engine.world.groundBelow
import io.github.michelelopsdev.paganrebirth.engine.world.landSupport
import io.github.michelelopsdev.paganrebirth.engine.world.onATop
import io.github.michelelopsdev.paganrebirth.engine.world.roomFor
import io.github.michelelopsdev.paganrebirth.engine.world.shiftTo
import io.github.michelelopsdev.paganrebirth.engine.world.stepFrom
import io.github.michelelopsdev.paganrebirth.engine.world.tryMove
import io.github.michelelopsdev.paganrebirth.engine.world.tryMoveAir
import io.github.michelelopsdev.paganrebirth.engine.world.worn

/** Dove porta lo spostamento di un fotogramma. */
private sealed interface Way {
    data class To(val p: Point) : Way
    /** Oltre un bordo, più di un gradino giù: lì, per cadere. */
    data class Over(val p: Point) : Way
    data object Blocked : Way
}

/** Le azioni in aria (le altre restano a terra, salvo le arrampicate, la cui strada è già stata provata). */
private fun airborne(action: Int) =
    action == ActorAction.JUMP || action == ActorAction.RUNNING_JUMP || action == ActorAction.JUMP_UP || action == ActorAction.AIRWALK_JUMP

private fun climb(action: Int) = action in ActorAction.CLIMB_16..ActorAction.CLIMB_72 || action == ActorAction.CLIMB_UP

private fun Point.plus(dx: Int, dy: Int, dz: Int) = Point(x + dx, y + dy, z + dz)

/**
 * Non sta su niente dov'è: cade. Classico, terra sotto due angoli opposti dell'impronta, uno ai suoi piedi
 * (checkGravity di ANIMPRIM.C, figureInfo di GRAVITY.C); migliorato, qualcosa di solido con la cima ai suoi piedi.
 */
internal fun unsupported(world: World): Boolean {
    val it = world.get(AVATAR) ?: return false
    return if (world.classic) !Corner.supported(world.landSupport(AVATAR, it.x, it.y, it.z, true)) else !world.onATop(AVATAR)
}

/** Arrotonda come `f32::round` di Rust: metà lontano dallo zero. */
private fun roundAway(v: Float): Int = if (v < 0f) -kotlin.math.floor(-v + 0.5f).toInt() else kotlin.math.floor(v + 0.5f).toInt()

/** Comincia la prossima azione in coda, se non ne sta facendo nessuna. */
internal fun Avatar.next(world: World) {
    while (act == null) {
        val (queued, qdir) = then.removeFirstOrNull() ?: return
        var dir = (qdir ?: this.dir) % 8
        var action = queued
        slip = null
        if ((action == ActorAction.WALK || action == ActorAction.RUN || action == ActorAction.STEP) && !(action == ActorAction.STEP && over)) {
            val was = world.get(AVATAR)?.let { Point(it.x, it.y, it.z) }
            val chosen = chooseMove(world, action, dir)
            action = chosen.first
            dir = chosen.second
            // (Spostato di lato subito: disegnato mentre ci va durante il primo fotogramma, non a salti.)
            slip = was?.takeIf { w -> world.get(AVATAR)?.let { Point(it.x, it.y, it.z) != w } == true }
        }
        val it = world.get(AVATAR) ?: continue
        val a = world.shapes.anim(it.shape, action) ?: continue
        val size = a.frames.getOrNull(dir)?.size?.takeIf { it > 0 } ?: continue
        this.dir = dir
        val to = if (action == ActorAction.JUMP) aimed.also { aimed = null } else null
        val leap = to?.let { t -> Leap(it.x, it.y, t.x, t.y, t.z - it.z, a.frames[dir].sumOf { f -> 4 * f.ddir }) }
        act = Act(
            action = action,
            dir = dir,
            flags = a.flags,
            frames = ActorState.animRange(a.flags, size, first, last.first == action),
            pace = (a.repeat.toFloat() + 1f) / 30f,
            leap = leap,
        )
        over = over && action != ActorAction.STEP // (il passo oltre il bordo, fatto)
        last = action to dir
        // La fatica: colpi e calci; le arrampicate secondo l'altezza (tirarsi su come 40).
        effort = when {
            action == ActorAction.ATTACK || action == ActorAction.KICK -> Effort.Strike
            action == ActorAction.CLIMB_UP -> Effort.Climb(3)
            climb(action) -> Effort.Climb(action - ActorAction.CLIMB_16)
            else -> effort
        }
    }
}

/**
 * Come andrebbe [action] verso [dir] da [from] (ANIMPRIM.C, fatto come prova): false la fa tutta, true va oltre un
 * bordo (che per una prova è fallire anche quello), null è bloccata. Il secondo passo di una camminata, provato,
 * continua nel fotogramma che comincia il prossimo primo passo, quindi gli serve quel tanto di posto in più.
 */
private fun Avatar.tryAct(world: World, action: Int, dir: Int, from: Point): Boolean? {
    val a = world.get(AVATAR)?.let { world.shapes.anim(it.shape, action) } ?: return null
    val frames = a.frames.getOrNull(dir) ?: return null
    val ks = ActorState.animRange(a.flags, frames.size, first, last.first == action).toMutableList()
    if (a.flags and ActorState.TWO_STEP != 0 && a.flags and ActorState.LOOPING != 0 && !first) ks += frames.size - 1
    var at = from
    for (k in ks) {
        val fwd = 4 * (frames.getOrNull(k)?.ddir ?: 0)
        if (fwd != 0) {
            val to = world.stepFrom(AVATAR, at, Geom.DIRS[dir].first * fwd, Geom.DIRS[dir].second * fwd, true, WALK_STEP, Int.MAX_VALUE) ?: return null
            if (to.z < at.z - World.STEP) return true
            at = to
        }
    }
    return false
}

/**
 * La camminata, la corsa o il passo cauto che sta per cominciare, come lo sceglie initialize di ANIMPRIM.C: tra
 * corsa, camminata e passo cauto, da quello chiesto in giù, il primo che va fino in fondo, provato come chiesto; un
 * passo cauto girato a destra, poi a sinistra; spostato di 16 a sinistra, a destra, poi 32; una camminata o una corsa
 * girata a destra, poi a sinistra; spostata di 48 a sinistra, poi a destra. Uno spostamento si fa subito. Niente va:
 * la mossa chiesta se lo porta oltre un bordo (va giù), se no sta fermo.
 */
private fun Avatar.chooseMove(world: World, action: Int, dir: Int): Pair<Int, Int> {
    val it = world.get(AVATAR) ?: return action to dir
    val start = Point(it.x, it.y, it.z)
    fun fits(m: Int, d: Int, at: Point) = tryAct(world, m, d, at) == false
    fun turned(m: Int) = listOf((dir + 1) % 8, (dir + 7) % 8).firstOrNull { d -> fits(m, d, start) }
    // (Provato dal posto alla sua altezza; finisce lì su quello che lo regge.)
    fun shifted(m: Int, by: Int): Point? = listOf((dir + 6) % 8, (dir + 2) % 8).firstNotNullOfOrNull { side ->
        val to = Point(start.x + Geom.DIRS[side].first * by, start.y + Geom.DIRS[side].second * by, start.z)
        world.shiftTo(AVATAR, start, to)?.takeIf { fits(m, dir, to) }
    }
    val moves = listOf(ActorAction.RUN, ActorAction.WALK, ActorAction.STEP)
    val firstMove = moves.indexOf(action).takeIf { it >= 0 } ?: 2
    data class Found(val m: Int, val d: Int, val shift: Point?)
    val found = moves.drop(firstMove).firstNotNullOfOrNull { m ->
        val step = m == ActorAction.STEP
        fun turn(ok: Boolean) = if (ok) turned(m)?.let { d -> Found(m, d, null) } else null
        fun shift(by: List<Int>) = by.firstNotNullOfOrNull { b -> shifted(m, b) }?.let { p -> Found(m, dir, p) }
        (if (fits(m, dir, start)) Found(m, dir, null) else null)
            ?: turn(step)
            ?: shift(listOf(16, 32))
            ?: turn(!step)
            ?: shift(listOf(48))
    }
    return when {
        found != null -> {
            found.shift?.let { p -> world.set(AVATAR, it.copy(x = p.x, y = p.y, z = p.z)) }
            found.m to found.d
        }
        tryAct(world, action, dir, start) == true -> action to dir
        else -> ActorAction.STAND to dir
    }
}

/** Va avanti per [dt] secondi. */
internal fun Avatar.updateAct(world: World, dt: Float): Boolean {
    var changed = glideBy(world, dt)
    next(world)
    act?.let { it.wait -= dt }
    while (act?.let { it.wait <= 0f } == true) changed = frame(world) or changed
    if (stopped) {
        stopped = false
        if (!hanging) drop = drop or unsupported(world) // (fermato in aria, un colpo a metà salto: scende)
    }
    return changed or glideBy(world, 0f)
}

/**
 * Il prossimo fotogramma dell'azione (o la sua fine): lo spostamento e, se ci riesce, il fotogramma mostrato, il suo
 * suono, il suo colpo (l'originale non mostra niente di un fotogramma che non si è potuto muovere).
 */
private fun Avatar.frame(world: World): Boolean {
    glideBy(world, Float.MAX_VALUE) // (lo spostamento dell'ultimo fotogramma disegnato tutto)
    val j = act ?: return false
    act = null
    val it = world.get(AVATAR) ?: return false
    val frames = world.shapes.anim(it.shape, j.action)?.frames?.getOrNull(j.dir) ?: emptyList()
    val k = j.frames.getOrNull(j.step)?.takeIf { it < frames.size }
    if (k == null) {
        finish(world, j)
        return true
    }
    val f = frames[k]
    val fwd = 4 * f.ddir
    var dx = Geom.DIRS[j.dir].first * fwd
    var dy = Geom.DIRS[j.dir].second * fwd
    var dz = f.dz
    val l = j.leap
    if (l != null && l.total != 0) {
        // La sua parte della strada fino al punto, e della salita dopo lo stacco.
        dx = (l.toX - l.fromX) * fwd / l.total
        dy = (l.toY - l.fromY) * fwd / l.total
        if (k > 5) dz += l.rise / (frames.size - 5)
    }
    dz = maxOf(dz, -it.z)
    val here = Point(it.x, it.y, it.z)
    // Fermato, il resto si fa dov'è; un fotogramma a terra prova l'appoggio lì, e senza cade da lì.
    if (j.stopped && f.has(AnimFrame.ON_GROUND) && unsupported(world)) {
        stop()
        drop = true
        return true
    }
    val to = when (val w = if (dx == 0 && dy == 0 && dz == 0) Way.To(here) else way(world, j, f, dx, dy, dz)) {
        Way.Blocked -> {
            fail(world, j)
            return true
        }
        is Way.Over -> {
            stop()
            drop = true
            fling = Point(w.p.x - here.x, w.p.y - here.y, w.p.z - here.z)
            w.p
        }
        is Way.To -> {
            val from = slip ?: here
            slip = null
            glide = Glide(from, w.p, -j.wait, j.pace)
            j.step++
            j.wait += j.pace
            w.p
        }
    }
    world.set(AVATAR, Avatar.show(it.copy(x = to.x, y = to.y, z = to.z), f.frame to f.has(AnimFrame.FLIPPED)))
    pose = j.action to k
    if (f.sfx != 0) sounds += f.sfx to null
    val draw = j.action == ActorAction.READY_WEAPON || j.action == ActorAction.UNREADY_WEAPON
    if (draw && f.has(AnimFrame.SPECIAL) && world.worn(AVATAR, Slot.WEAPON) != null) {
        sounds += (0x51 + world.roll(2)) to null // (la lama estratta o riposta)
    }
    val run = j.action == ActorAction.RUN
    world.footstep(AVATAR, j.action, f.flags)?.let { s -> sounds += s to run }
    if (f.attackRange > 0 && !j.struck) swing = j.dir to f.attackRange
    if (!drop) act = j
    return true
}

/**
 * Dove lo porta lo spostamento del fotogramma: a terra come camminando (su di un gradino, giù quanto vuole, oltre un
 * bordo); un'arrampicata come dicono i suoi fotogrammi; in aria solo se la strada è libera. Bloccato, il fotogramma
 * fallisce (nessuno scivolare lungo l'ostacolo), salvo un'azione che non si ferma, i cui fotogrammi continuano dov'è.
 */
private fun Avatar.way(world: World, j: Act, f: AnimFrame, dx: Int, dy: Int, dz: Int): Way {
    val it = world.get(AVATAR) ?: return Way.Blocked
    val here = Point(it.x, it.y, it.z)
    if (climb(j.action)) return Way.To(here.plus(dx, dy, dz))
    if (j.stopped) return Way.To(here)
    val way = if (!airborne(j.action) || f.has(AnimFrame.ON_GROUND)) {
        val p = world.tryMove(AVATAR, dx, dy)
        when {
            p != null && p.z >= it.z - World.STEP -> Way.To(p)
            p != null -> world.tryMoveAir(AVATAR, dx, dy, 0)?.let { Way.Over(it) } ?: Way.Blocked
            else -> Way.Blocked
        }
    } else {
        val clear = if ((dx == 0 && dy == 0) || world.groundBelow(AVATAR, dx, dy)) world.tryMoveAir(AVATAR, dx, dy, dz) else null
        clear?.let { Way.To(it) } ?: Way.Blocked
    }
    if (way == Way.Blocked && j.flags and Avatar.UNSTOPPABLE != 0) {
        j.stopped = true
        return Way.To(here)
    }
    return way
}

/**
 * La strada era chiusa (failFunction di ANIMPRIM.C): correndo o saltando contro può fare male (decide il gioco), e si
 * ferma tutto; se no quello in coda continua, e se non c'è altro sta fermo. Sollevato da terra, cade.
 */
private fun Avatar.fail(world: World, j: Act) {
    last = Avatar.FAILED to last.second
    if (j.flags and (Avatar.BUMPS or Avatar.HURTS) != 0) {
        stop() // (tutto quello che doveva fare, lasciato)
        bump = j.flags and Avatar.HURTS != 0
    } else {
        act = null
        glide = null
        aimed = null
        over = false
        if (then.isEmpty()) queue(stance(), null)
    }
    drop = unsupported(world)
}

/**
 * L'azione è finita: l'altro piede comincia (camminando); dopo un salto, su qualcosa ai suoi piedi o cade da lì; dopo
 * un'arrampicata giù su quello che c'è sotto, o se è più di un gradino, cade; classico, cade da ovunque non sia retto
 * (checkGravity di ANIMPRIM.C, GRAVITY.C); poi la prossima.
 */
private fun Avatar.finish(world: World, j: Act) {
    if (j.flags and ActorState.TWO_STEP != 0) first = !first
    if (j.action == ActorAction.STAND_UP) down = false
    if (airborne(j.action) && unsupported(world)) {
        stop()
        drop = true
        return
    }
    if (climb(j.action)) {
        val it = world.get(AVATAR) ?: return
        val z = world.floorUnder(AVATAR)
        if (z != null && z >= it.z - World.STEP) {
            world.set(AVATAR, it.copy(z = z))
        } else {
            stop()
            drop = true
            return
        }
    }
    // (Non dopo essersi tirato su con il tasto tenuto: finisce sempre a metà sul bordo e il DOS non prova niente lì.)
    val walksOn = j.action == ActorAction.CLIMB_UP && held
    if (world.classic && !walksOn && unsupported(world)) {
        stop()
        drop = true
        return
    }
    next(world)
    val n = act
    if (n != null) n.wait = j.wait else spare = j.wait
}

/** Disegna lo spostamento del fotogramma [dt] più avanti (niente, se qualcos'altro l'ha già spostato). */
internal fun Avatar.glideBy(world: World, dt: Float): Boolean {
    val was = lag
    val g = glide
    if (g == null) {
        lag = Point(0, 0, 0) // (fermato a metà fotogramma: disegnato dov'è)
        return was != lag
    }
    g.t = minOf(g.t + dt, g.pace)
    val k = if (g.pace > 0f) maxOf(g.t, 0f) / g.pace else 1f
    val there = world.get(AVATAR)?.let { Point(it.x, it.y, it.z) == g.to } == true
    glide = if (k < 1f && there) g else null
    fun back(a: Int, b: Int) = roundAway((a - b).toFloat() * (1f - k))
    val l = Point(back(g.from.x, g.to.x), back(g.from.y, g.to.y), (maxOf(g.from.z, g.to.z) - g.to.z) * (if (k < 1f) 1 else 0))
    lag = if (glide != null) l else Point(0, 0, 0)
    return lag != was
}

/** Un passo cauto verso [dir] lo porterebbe oltre un bordo? */
internal fun Avatar.stepFalls(world: World, dir: Int): Boolean {
    val it = world.get(AVATAR) ?: return false
    val frames = world.shapes.anim(it.shape, ActorAction.STEP)?.frames?.getOrNull(dir) ?: return false
    var at = Point(it.x, it.y, it.z)
    for (f in frames.filter { it.ddir != 0 }) {
        val fwd = 4 * f.ddir
        // (In mezzo c'è qualcosa: nessun passo.)
        val to = world.stepFrom(AVATAR, at, Geom.DIRS[dir].first * fwd, Geom.DIRS[dir].second * fwd, true, WALK_STEP, Int.MAX_VALUE) ?: return false
        if (to.z < it.z - World.STEP) return true
        at = to
    }
    return false
}

/**
 * Cadendo con il tasto di movimento tenuto (la caduta aggrappata di GRAVITY.C): una sporgenza appena davanti, su cui lo
 * porterebbe un'arrampicata di 40, presa con le mani. Vero se adesso è appeso. Classico come l'originale: da 64, 32,
 * 16 o 0 davanti alla sua altezza fino a 8 sotto, il primo punto da cui l'arrampicata va su terra da un lato solo.
 */
fun Avatar.cling(world: World): Boolean {
    val it = world.get(AVATAR)?.takeIf { held && !hanging } ?: return false
    val z = it.z and 7.inv()
    val (ex, ey) = Geom.DIRS[dir]
    for (k in listOf(64, 32, 16, 0)) {
        val at = it.copy(x = it.x + ex * k, y = it.y + ey * k, z = z)
        world.set(AVATAR, at)
        val caught = if (world.classic) {
            world.animTrial(AVATAR, Avatar.CLIMB_40, dir, true)?.let { end -> Corner.oneSide(world.landSupport(AVATAR, end.x, end.y, end.z, true)) } == true
        } else {
            world.roomFor(AVATAR, at.x, at.y, at.z) &&
                (world.floorUnder(AVATAR)?.let { f -> f < z - Avatar.GRAB_SLACK } ?: true) &&
                world.animFits(AVATAR, Avatar.CLIMB_40, dir) != null
        }
        if (caught) {
            hang(world)
            return true
        }
    }
    world.set(AVATAR, it)
    return false
}

/** Appeso per le mani dov'è. */
internal fun Avatar.hang(world: World) {
    stop()
    hanging = true
    hungAt = world.get(AVATAR)?.let { Point(it.x, it.y, it.z) } ?: Point(0, 0, 0)
    last = ActorAction.HANG to dir
    holdFrame(world)
}

/** Appeso: tutti e due i tasti si tira su sulla sporgenza; lasciando il tasto di movimento cade. */
internal fun Avatar.updateHanging(world: World, input: AvatarInput, released: Boolean): Boolean {
    if (world.get(AVATAR)?.let { Point(it.x, it.y, it.z) != hungAt } == true) {
        // Spostato (da uno script) da dove era appeso: di nuovo in piedi.
        hanging = false
        return stand(world)
    }
    if (input.jump && (world.classic || world.animFits(AVATAR, ActorAction.CLIMB_UP, dir) != null)) {
        hanging = false
        queue(ActorAction.CLIMB_UP, null)
        next(world)
        return true
    }
    if (released) {
        hanging = false
        drop = true
        last = ActorAction.STAND to dir
        return stand(world)
    }
    return false
}

/** Continua a mostrare il fotogramma da appeso (gli script potrebbero averne messo un altro). */
internal fun Avatar.holdFrame(world: World): Boolean {
    val it = world.get(AVATAR) ?: return false
    val now = pose(world, it, ActorAction.HANG, 0)
    world.set(AVATAR, now)
    return it.frame != now.frame || it.flags != now.flags
}

/** Di nuovo appeso com'era nel salvataggio, girato verso [dir] (restore di avatar.rs, Extra.kt). */
internal fun Avatar.restoreHanging(world: World, dir: Int) {
    this.dir = dir % 8
    hang(world)
}

/** Di nuovo a terra com'era nel salvataggio, girato verso [dir]: si rialza (la caduta c'è già stata). */
internal fun Avatar.restoreDown(dir: Int) {
    this.dir = dir % 8
    knockDown(false)
    then.removeFirstOrNull() // (già a terra)
}
