// Porting di crates/u8engine/src/gravity.rs (hurl, fall, fly, slide, stop_flight, landed) e della parte di
// receive_hit e die di combat.rs che serve all'Avatar ferito da una caduta o da un urto. Le esplosioni e i danni da
// caduta degli altri personaggi arrivano con il combattimento.
package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.data.ActorAction
import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFamily
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFlag
import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent
import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeEvent
import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeVm
import io.github.michelelopsdev.paganrebirth.engine.world.Corner
import io.github.michelelopsdev.paganrebirth.engine.world.Point
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.contacts
import io.github.michelelopsdev.paganrebirth.engine.world.container
import io.github.michelelopsdev.paganrebirth.engine.world.facingBy
import io.github.michelelopsdev.paganrebirth.engine.world.fits
import io.github.michelelopsdev.paganrebirth.engine.world.inCombat
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import io.github.michelelopsdev.paganrebirth.engine.world.landSupport
import io.github.michelelopsdev.paganrebirth.engine.world.lastAnim
import io.github.michelelopsdev.paganrebirth.engine.world.play
import io.github.michelelopsdev.paganrebirth.engine.world.setInCombat
import io.github.michelelopsdev.paganrebirth.engine.world.stopActing
import io.github.michelelopsdev.paganrebirth.engine.world.sweep
import io.github.michelelopsdev.paganrebirth.engine.world.thenPlay

/** Una cosa in volo (GravityProcess di ScummVM): velocità per tick, gravità, punto più alto, chi aspetta che si posi. */
internal class Flight(
    val id: Int,
    var vx: Int,
    var vy: Int,
    var vz: Int,
    var gravity: Int,
    var top: Int,
    val pids: MutableList<Int>,
    /** Scivola giù da qualcosa (classico): un muro la rimanda indietro tutta, non a metà. */
    var sliding: Boolean = false,
    /** Tick di fila in cui è stata fermata di lato senza muoversi. */
    var stalled: Int = 0,
)

/** Le cadute da almeno questa altezza fanno male; da questa uccidono. */
private const val HURT_FROM = 80
private const val KILL_FROM = 104

/** La gravità di `fall` degli script e delle cose spinte giù. */
internal const val GRAVITY = 4

/** Un colpo da almeno questo fa barcollare di più (HEAVY del fork). */
private const val HEAVY = 6

/** I tipi di danno che servono qui (dmg del fork): perforante (niente armatura, non si schiva) e caduta. */
internal const val DMG_PIERCE = 0x80
internal const val DMG_FALLING = 0x100

/** Il suono di chi si fa male cadendo. */
private const val FALL_HURT_SFX = 51

/** Forza e destrezza crescono fino a 25; la crescita si accumula fino a 650. */
private const val STAT_MAX = 25
private const val STAT_GROWTH = 650

/** Manda [id] in volo ([vx], [vy], [vz] unità a tick, tirato giù da [gravity]); a uno già in volo si somma la spinta. */
fun GameTick.hurl(id: Int, vx: Int, vy: Int, vz: Int, gravity: Int, pid: Int?) {
    val it = world.get(id)?.takeIf { world.container(id) == null }
    if (it == null) {
        pid?.let { vm.finish(it, 0) }
        return
    }
    val f = flights.firstOrNull { it.id == id }
    if (f != null) {
        f.vx += vx
        f.vy += vy
        f.vz += vz
        f.gravity = maxOf(f.gravity, gravity)
        pid?.let { f.pids += it }
    } else {
        flights += Flight(id, vx, vy, vz, gravity, it.z, listOfNotNull(pid).toMutableList())
    }
}

/** [id] cade se niente lo regge (le cose fisse, senza peso o appese no). */
fun GameTick.fall(id: Int) {
    val it = world.get(id) ?: return
    val tf = world.shapes.typeFlags[it.shape]
    if (tf.has(ShapeFlag.FIXED) || tf.weight == 0 || it.flags and ITEM_HANGING != 0) return
    hurl(id, 0, 0, 0, GRAVITY, null)
}

/** Il volo di [id] finisce dov'è, senza atterrare né farsi male; chi aspettava va avanti. */
internal fun GameTick.stopFlight(id: Int) {
    val i = flights.indexOfFirst { it.id == id }
    if (i < 0) return
    for (p in flights.removeAt(i).pids) vm.finish(p, 0)
}

/** Un tick di tutto quello che è in aria. */
internal fun GameTick.fly() {
    val list = flights.toMutableList()
    flights.clear()
    // Ogni spostamento di un tick è un collideMove (makeItSo di MOTRAK.C): quello che incontra e che non toccava
    // all'inizio del tick riceve il colpo.
    val starts = list.filter { !world.isVoid(it.id) }.mapNotNull { f ->
        world.get(f.id)?.let { Triple(f.id, Point(it.x, it.y, it.z), world.contacts(f.id)) }
    }
    // Cadendo con il tasto di movimento tenuto, l'Avatar può prendere una sporgenza (GRAVITY.C).
    val i = list.indexOfFirst { it.id == AVATAR }
    if (i >= 0 && !avatarDead && avatar?.cling(world) == true) {
        for (p in list.removeAt(i).pids) vm.finish(p, 0)
    }
    val landed = mutableListOf<Triple<Int, Int, List<Int>>>()
    val struck = mutableListOf<Pair<Int, Int>>()
    val keep = mutableListOf<Flight>()
    for (f in list) {
        if (flyOne(f, landed, struck)) keep += f
    }
    keep += flights // (quelli partiti nel frattempo)
    flights.clear()
    flights += keep
    for ((id, from, before) in starts) {
        val it = world.get(id) ?: continue
        val dx = it.x - from.x
        val dy = it.y - from.y
        val dz = it.z - from.z
        // Prima quello che l'ha fermato (hit e gotHit, ma non un mucchio contro uno della stessa cosa), poi quello che tocca di nuovo.
        val hit = struck.firstOrNull { s -> s.first == id }?.second?.takeIf { h -> !samePile(id, h) }
        if (hit != null) {
            val f = GameTick.force(dx, dy, dz)
            trigger(id, UsecodeEvent.HIT, contactArgs(hit, f))
            trigger(hit, UsecodeEvent.GOT_HIT, contactArgs(id, f))
        }
        if (dx != 0 || dy != 0 || dz != 0) {
            val now = touched(id, before + listOfNotNull(hit), 0)
            noteFooting(id, now)
        }
    }
    for ((id, height, pids) in landed) {
        landed(id, height)
        for (p in pids) vm.finish(p, 0)
    }
}

/** Un tick di volo di [f]. Falso se è finito (atterrata o sparita). */
private fun GameTick.flyOne(f: Flight, landed: MutableList<Triple<Int, Int, List<Int>>>, struck: MutableList<Pair<Int, Int>>): Boolean {
    val it = world.get(f.id)?.takeIf { !world.isVoid(f.id) }
    if (it == null) {
        landed += Triple(f.id, 0, f.pids.toList().also { f.pids.clear() })
        return false
    }
    f.top = maxOf(f.top, it.z)
    if (it.z <= 0 && f.vz < 0) {
        landed += Triple(f.id, f.top - it.z, f.pids.toList().also { f.pids.clear() })
        return false
    }
    val to = Point(it.x + f.vx, it.y + f.vy, maxOf(it.z + f.vz, 0))
    val stop = world.sweep(f.id, to.x, to.y, to.z)
    if (stop == null) {
        f.vz -= f.gravity // volo libero
        return true
    }
    struck += f.id to stop.id
    if (stop.axes and 4 != 0 && f.vz < 0) {
        // È sceso su qualcosa.
        val actor = it.npc != 0
        val floor = world.index(stop.id)?.let { i -> world.entry(i).traits.land } == true
        val at = world.get(f.id)?.let { i -> Point(i.x, i.y, i.z) } ?: to
        var done = true
        if (f.id == AVATAR && world.classic) {
            done = slide(f, at)
        } else if (!world.fits(f.id, at.x, at.y, at.z)) {
            // Su un bordo: scivola giù.
            done = false
            f.vz = 0
            if (kotlin.math.abs(f.vx) < 16) f.vx = if (f.vx >= 0) 16 else -16
            if (kotlin.math.abs(f.vy) < 16) f.vy = if (f.vy >= 0) 16 else -16
        } else if (f.vz < -2 && !actor && (!floor || f.vz < -2 * f.gravity)) {
            // Un rimbalzo, di sbieco.
            f.vz = -f.vz / 3
            val speed = kotlin.math.abs(f.vx) + kotlin.math.abs(f.vy) + f.vz
            val turn = (world.roll(1000).toDouble() / 1000.0 - 0.5) * kotlin.math.PI
            val heading = kotlin.math.atan2(f.vy.toDouble(), f.vx.toDouble()) + turn
            f.vx += (kotlin.math.cos(heading) * speed).toInt()
            f.vy += (kotlin.math.sin(heading) * speed).toInt()
            if (floor) {
                f.vx /= 4
                f.vy /= 4
                f.vz /= 2
                done = f.vz == 0
            } else {
                done = false
                if (kotlin.math.abs(f.vx) > 2) f.vx /= 2
                if (kotlin.math.abs(f.vy) > 2) f.vy /= 2
            }
        }
        val z = world.get(f.id)?.z ?: 0
        if (done) {
            landed += Triple(f.id, f.top - z, f.pids.toList().also { f.pids.clear() })
            return false
        }
        f.top = z // toccato giù, rimbalza ancora
        return true
    }
    // Un muro (o un soffitto): indietro a metà velocità (scivolando, tutta). Incastrato tra due scivolando, scende in mezzo.
    val still = world.get(f.id)?.let { n -> n.x == it.x && n.y == it.y && n.z == it.z } == true
    f.stalled = if (still && f.sliding) f.stalled + 1 else 0
    if (f.stalled >= 2) {
        f.vx = 0
        f.vy = 0
        return true
    }
    val back = if (f.sliding) 1 else 2
    if (stop.axes and 1 != 0) f.vx = -f.vx / back
    if (stop.axes and 2 != 0) f.vy = -f.vy / back
    if (stop.axes and 4 != 0) f.vz = -f.vz / 2
    return true
}

/**
 * Classico, l'Avatar sceso su qualcosa (GRAVITY.C): in piedi se ha terra sotto due angoli opposti; se no scivola, spinto
 * di 4 lontano dalla terra che ha da un lato solo, e di 4 in più a ogni tick da dove va, fino a 16. Vero se sta in piedi.
 */
private fun GameTick.slide(f: Flight, at: Point): Boolean {
    val c = world.landSupport(f.id, at.x, at.y, at.z, false)
    f.sliding = !Corner.supported(c)
    if (!f.sliding) return true
    fun only(s: Int) = if (c != 0 && c and s.inv() == 0) 1 else 0
    f.vy += 4 * (only(Corner.NE or Corner.NW) - only(Corner.SE or Corner.SW))
    f.vx += 4 * (only(Corner.SW or Corner.NW) - only(Corner.NE or Corner.SE))
    fun push(v: Int): Int = if (kotlin.math.abs(v) < 16) v + when {
        v == 0 -> if (world.roll(2) == 0) 4 else -4
        v > 0 -> 4
        else -> -4
    } else v
    f.vx = push(f.vx)
    f.vy = push(f.vy)
    f.vz = 0
    return false
}

/** Due mucchi della stessa cosa (si unirebbero, non si colpiscono: MOTRAK.C). */
private fun GameTick.samePile(a: Int, b: Int): Boolean {
    val x = world.get(a) ?: return false
    val y = world.get(b) ?: return false
    val family = world.shapes.typeFlags[x.shape].family
    return x.shape == y.shape && (family == ShapeFamily.QUANTITY || family == ShapeFamily.REAGENT)
}

/** [id] è sceso da [height]: un personaggio che cade da in alto si fa male (o muore), poi atterra. */
private fun GameTick.landed(id: Int, height: Int) {
    val s = stats[id]?.takeIf { !it.dead && world.get(id)?.npc != 0 } ?: return
    val dir = world.get(id)?.let { world.facingBy(it, true) ?: world.facingBy(it, false) } ?: 0
    if (height >= HURT_FROM) {
        // (Gli altri personaggi feriti da una caduta: con il combattimento.)
        if (id == AVATAR) {
            hurtAvatar(dir, if (height < KILL_FROM) (height - 72) / 4 else s.hp, falling = true)
            vm.events.addLast(UiEvent.Sfx(FALL_HURT_SFX, 0, false))
        }
    } else if (world.lastAnim(id) == ActorAction.DIE) {
        // (Morendo, continua a morire.)
    } else if (id == AVATAR) {
        world.stopActing(id) // (finisce un'azione sua chiesta da uno script)
        avatar?.land()
    } else {
        // Quello che recitava finisce; atterra (e, se combatte, si mette in guardia).
        world.stopActing(id)
        val land = world.play(id, ActorAction.LAND, dir) != null
        if (world.inCombat(id)) {
            if (land) world.thenPlay(id, ActorAction.COMBAT_STAND, dir) else world.play(id, ActorAction.COMBAT_STAND, dir)
        }
    }
}

/**
 * L'Avatar colpito da niente (una caduta, un urto) da [dir] con [damage] perforante: receive_hit del fork per questo
 * caso (niente armatura, non si schiva). Ferito da una caduta va a terra; da un urto barcolla o si ferma.
 */
internal fun GameTick.hurtAvatar(dir: Int, damage: Int, falling: Boolean) {
    val s = stats[AVATAR]?.takeIf { world.get(AVATAR) != null } ?: return
    if (s.dead) return
    if (damage > 0 && !s.immortal && !s.invincible) {
        if (damage >= s.hp) {
            if (s.withstandDeath) {
                stats[AVATAR] = s.copy(hp = s.maxHp(), withstandDeath = false) // (salvato, una volta)
            } else {
                avatarDies((dir + 4) % 8)
                return
            }
        } else {
            stats[AVATAR] = s.copy(hp = s.hp - damage)
        }
    }
    if (falling && damage > 0) {
        avatar?.knockDown(damage < HEAVY)
        return
    }
    if (damage > 0) avatar?.hurt(damage >= HEAVY)
}

/** L'Avatar muore: i suoi processi finiscono, esce dalla guardia, cade. */
private fun GameTick.avatarDies(facing: Int) {
    stats[AVATAR]?.let { stats[AVATAR] = it.copy(dead = true, hp = 0) }
    vm.killItemProcesses(AVATAR, UsecodeVm.PROC_TYPE_ALL, 0)
    world.setInCombat(AVATAR, false)
    world.play(AVATAR, ActorAction.DIE, facing)
    avatarDead = true
}

/** La forza (0), la destrezza (1) o l'intelligenza (2) dell'Avatar crescono di [n] verso il prossimo punto. */
internal fun GameTick.grow(stat: Int, n: Int) {
    val s = stats[AVATAR] ?: return
    val value = listOf(s.str, s.dex, s.int)[stat]
    if (value >= STAT_MAX) return
    growth[stat] += n
    val acc = growth[stat]
    if (acc >= STAT_GROWTH || world.roll(STAT_GROWTH - acc) == 0) {
        growth[stat] = 0
        stats[AVATAR] = when (stat) {
            0 -> s.copy(str = s.str + 1)
            1 -> s.copy(dex = s.dex + 1)
            else -> s.copy(int = s.int + 1)
        }
    }
}

/** Gli argomenti di un evento di contatto: chi, e con che forza. */
internal fun contactArgs(o: Int, force: Int) = byteArrayOf(o.toByte(), (o shr 8).toByte(), force.toByte(), (force shr 8).toByte())

/** La flag di chi è appeso (non cade). */
private const val ITEM_HANGING = 0x1000
