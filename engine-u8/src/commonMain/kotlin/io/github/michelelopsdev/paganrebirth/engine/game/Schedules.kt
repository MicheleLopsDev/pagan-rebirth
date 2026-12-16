// Porting di schedule e due_schedules (crates/u8engine/src/game/clock.rs) e del girovagare (spawn.rs, Loiter).
package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeEvent
import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeVm
import io.github.michelelopsdev.paganrebirth.engine.world.Point
import io.github.michelelopsdev.paganrebirth.engine.world.Walk
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.inCombat
import io.github.michelelopsdev.paganrebirth.engine.world.isActing
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import io.github.michelelopsdev.paganrebirth.engine.world.setInCombat

/** Qualcuno che girovaga: la camminata in corso, o i tick alla prossima; e il suo processo (un'attività, 0x205). */
class Loiter internal constructor(internal var walk: Walk?, internal var wait: Int, val pid: Int)

/** Le ore di gioco in minuti dall'inizio del primo giorno. */
val GameTick.minutes: Int get() = clock / GameTick.TICKS_PER_MINUTE

/**
 * A ogni ora di gioco l'evento `schedule` di ogni persona decide dove deve stare (lo Scheduler di ITEMCACH.C: tutti,
 * anche l'Avatar, su qualunque mappa). Chi sta su un'altra mappa si raggiunge attraverso le altre mappe. Chi combatte
 * lontano dall'area veloce smette prima (Npc::schedule di NPC.C).
 */
internal fun GameTick.schedule() {
    val hour = minutes / 60
    if (scheduled == hour) return
    scheduled = hour
    for (id in dueSchedules()) {
        if (id != AVATAR && !world.isFast(id)) {
            world.setInCombat(id, false)
            elsewhere?.visited?.values?.forEach { it.setInCombat(id, false) }
            stats[id]?.let { stats[id] = it.copy(inCombat = false) } // (come salvato, per una mappa non ancora caricata)
        }
        trigger(id, UsecodeEvent.SCHEDULE)
    }
}

/** Di chi gira `schedule`: tutti i vivi, qui o altrove, ma non i mostri messi via. */
private fun GameTick.dueSchedules(): List<Int> = (AVATAR until World.FIRST_ITEM).filter { id ->
    stats[id]?.dead != true && vm.host.item(id)?.let { it.flags and ItemFlag.ETHEREAL == 0 } == true
}

/** [id] comincia a girovagare (attività 0) intorno a dove si trova. */
internal fun GameTick.startLoitering(id: Int) {
    stopLoitering(id)
    loiters[id] = Loiter(null, 0, vm.spawnExternal(id, UsecodeVm.ACTIVITY))
}

/** [id] smette di girovagare (resta in piedi dove era arrivato). */
internal fun GameTick.stopLoitering(id: Int) {
    val l = loiters.remove(id) ?: return
    l.walk?.stand(world)
    vm.finish(l.pid, 0)
}

/** Ferma le camminate ordinate dagli script per [id] (dicendo loro che non è arrivato). */
internal fun GameTick.stopWalking(id: Int) {
    val stopped = walks.filter { it.actor == id }.map { it.pid }
    walks.removeAll { it.actor == id }
    for (pid in stopped) vm.finish(pid, 0)
}

/**
 * Un tick di chi girovaga nell'area veloce: una camminata breve verso un punto fino a [LOITER_STEPS] passi da 32 più in
 * là, poi una pausa di 4-7 secondi (LoiterProcess di ScummVM).
 */
internal fun GameTick.loiter() {
    for (id in loiters.keys.toList()) {
        val it = world.get(id)?.takeIf { !world.isVoid(id) && !world.inCombat(id) }
        val killed = loiters[id]?.let { l -> l.pid != 0 && !vm.alive(l.pid) } == true
        if (it == null || killed || stats[id]?.dead == true) {
            stopLoitering(id)
            continue
        }
        if (!world.isFast(id) || world.isActing(id)) continue
        val l = loiters.remove(id) ?: continue
        val w = l.walk
        when {
            w != null -> if (w.step(world) != null) {
                l.walk = null
                l.wait = LOITER_PAUSE.first + world.roll(LOITER_PAUSE.second - LOITER_PAUSE.first + 1)
            }
            l.wait > 0 -> l.wait--
            else -> {
                fun off() = (world.roll(2 * LOITER_STEPS + 1) - LOITER_STEPS) * 32
                val x = it.x + off()
                val y = it.y + off()
                l.walk = Walk.route(0, id, Point(x, y, it.z), 0)
            }
        }
        loiters[id] = l
    }
}

/** Fin dove si girovaga, in passi da 32, e la pausa tra una camminata e l'altra, in tick. */
private const val LOITER_STEPS = 10
private val LOITER_PAUSE = 4 * 30 to 7 * 30
