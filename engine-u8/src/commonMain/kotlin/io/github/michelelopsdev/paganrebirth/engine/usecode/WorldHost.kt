// Porting di WorldHost di crates/u8engine/src/usecode/host.rs.
package io.github.michelelopsdev.paganrebirth.engine.usecode

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.world.Elsewhere
import io.github.michelelopsdev.paganrebirth.engine.world.Equip
import io.github.michelelopsdev.paganrebirth.engine.world.Monsters
import io.github.michelelopsdev.paganrebirth.engine.world.Npc
import io.github.michelelopsdev.paganrebirth.engine.world.Stats
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.animFrame
import io.github.michelelopsdev.paganrebirth.engine.world.ascend
import io.github.michelelopsdev.paganrebirth.engine.world.canAdd
import io.github.michelelopsdev.paganrebirth.engine.world.canExistAt
import io.github.michelelopsdev.paganrebirth.engine.world.canReach
import io.github.michelelopsdev.paganrebirth.engine.world.clearAt
import io.github.michelelopsdev.paganrebirth.engine.world.contacts
import io.github.michelelopsdev.paganrebirth.engine.world.container
import io.github.michelelopsdev.paganrebirth.engine.world.contents
import io.github.michelelopsdev.paganrebirth.engine.world.destroy
import io.github.michelelopsdev.paganrebirth.engine.world.etherealTop
import io.github.michelelopsdev.paganrebirth.engine.world.facing
import io.github.michelelopsdev.paganrebirth.engine.world.fighters
import io.github.michelelopsdev.paganrebirth.engine.world.holds
import io.github.michelelopsdev.paganrebirth.engine.world.inCombat
import io.github.michelelopsdev.paganrebirth.engine.world.isActing
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import io.github.michelelopsdev.paganrebirth.engine.world.lastAnim
import io.github.michelelopsdev.paganrebirth.engine.world.moveToMap
import io.github.michelelopsdev.paganrebirth.engine.world.play
import io.github.michelelopsdev.paganrebirth.engine.world.pushEthereal
import io.github.michelelopsdev.paganrebirth.engine.world.putInto
import io.github.michelelopsdev.paganrebirth.engine.world.queue
import io.github.michelelopsdev.paganrebirth.engine.world.queued
import io.github.michelelopsdev.paganrebirth.engine.world.rangeBetween
import io.github.michelelopsdev.paganrebirth.engine.world.searchArea
import io.github.michelelopsdev.paganrebirth.engine.world.searchSurface
import io.github.michelelopsdev.paganrebirth.engine.world.setInCombat
import io.github.michelelopsdev.paganrebirth.engine.world.setTarget
import io.github.michelelopsdev.paganrebirth.engine.world.setVoid
import io.github.michelelopsdev.paganrebirth.engine.world.slotFree
import io.github.michelelopsdev.paganrebirth.engine.world.slotOf
import io.github.michelelopsdev.paganrebirth.engine.world.stopActing
import io.github.michelelopsdev.paganrebirth.engine.world.sweep
import io.github.michelelopsdev.paganrebirth.engine.world.target
import io.github.michelelopsdev.paganrebirth.engine.world.waitOnActing
import io.github.michelelopsdev.paganrebirth.engine.world.weight
import io.github.michelelopsdev.paganrebirth.engine.world.wornZ
import kotlin.math.abs

/**
 * [Host] sopra un [World] vivo (la mappa attuale: cambia con i cambi di mappa) e i numeri dei personaggi, con le loro
 * azioni ([Acting.kt]). Con [others] gli script vedono e cambiano anche le persone che stanno sulle altre mappe.
 */
class WorldHost(var world: World, val stats: Stats, val others: Elsewhere? = null) : Host {
    override fun item(id: Int): MapItem? = world.get(id) ?: elsewhere(id)

    /** La persona [id] su un'altra mappa; su una mappa non ancora costruita, come è salvata (non se se n'è andata da lì). */
    private fun elsewhere(id: Int): MapItem? {
        val o = others ?: return null
        if (id !in 2 until World.FIRST_ITEM) return null
        o.whereIs(id)?.let { return o.visited[it]?.get(id) }
        val (m, it) = o.source.actor(id) ?: return null
        return it.takeIf { m != world.map && m !in o.visited }
    }

    override fun setItem(id: Int, item: MapItem) {
        val o = others
        if (world.get(id) != null || o == null || id !in 2 until World.FIRST_ITEM) return world.set(id, item)
        // Qualcuno su un'altra mappa: cambia lì (costruita prima, se non c'era).
        val m = (o.whereIs(id) ?: o.source.actor(id)?.first)?.takeIf { it != world.map } ?: return
        val w = o.built(m)
        if (w.get(id) != null) w.set(id, item)
    }

    /** Via per sempre, ma mai l'Avatar; quello che c'era dentro passa al contenitore di sopra o sulla mappa (Container::destroy). */
    override fun destroy(id: Int) {
        if (id != World.AVATAR) world.destroy(id)
    }

    override fun create(item: MapItem, onMap: Boolean): Int {
        val id = world.add(item, onMap)
        if (!onMap) world.pushEthereal(id)
        return id
    }

    override fun typeflag(shape: Int): ByteArray = world.shapes.typeFlags.raw(shape)

    override fun frameCount(shape: Int): Int = world.shapes.frameCount(shape)

    override fun area(x: Int, y: Int, range: Int): List<Int> = world.area(x, y, range)

    override fun searchArea(x: Int, y: Int, range: Int, recurse: Boolean): List<Int> = world.searchArea(x, y, range, 0 to 0, recurse)

    override fun searchSurface(id: Int, above: Boolean, below: Boolean): List<Int> = world.searchSurface(id, above, below, false)

    override fun ascend(id: Int, dz: Int): Pair<Boolean, List<Int>> = world.ascend(id, dz)

    override fun surfaceWeight(id: Int): Int = world.searchSurface(id, above = true, below = false, recurse = true).sumOf { world.weight(it) }

    override fun grab(id: Int): List<Int> = world.searchSurface(id, above = true, below = false, recurse = true)

    override fun contents(container: Int): List<Int> = world.contents(container)

    override fun container(id: Int): Int? = world.container(id)

    override fun mapNum(): Int = world.map

    override fun here(id: Int): Boolean = world.get(id) != null

    override fun home(id: Int): Int? = if (here(id)) world.map else others?.whereIs(id)

    /** (Qualcuno su un'altra mappa: dentro o fuori dal vuoto di quella mappa.) */
    override fun setEthereal(id: Int, on: Boolean) {
        val m = others?.whereIs(id)?.takeIf { world.get(id) == null }
        if (m != null) others.visited[m]?.setVoid(id, on) else world.setVoid(id, on)
    }

    override fun pushEthereal(id: Int) = world.pushEthereal(id)

    override fun etherealTop(): Int? = world.etherealTop()

    override fun popEthereal(to: Pop): Int? {
        val id = world.etherealTop() ?: return null
        when (to) {
            Pop.Back -> world.setVoid(id, false)
            is Pop.At -> world.moveToMap(id, to.x, to.y, to.z)
            is Pop.Into -> popInto(id, to.container)
        }
        return id
    }

    /** Dentro [c] (se non ci va resta nel vuoto); sulla mappa dove sta [c] se non tiene niente; via se [c] non c'è (popToContainer). */
    private fun popInto(id: Int, c: Int) {
        val it = world.get(c)
        when {
            it == null -> world.remove(id) // (nessun posto dove andare)
            c < 256 || world.holds(c) -> moveInto(id, c, false)
            else -> world.moveToMap(id, it.x, it.y, it.z)
        }
    }

    override fun canExistAt(shape: Int, x: Int, y: Int, z: Int): Boolean = world.clearAt(shape, x, y, z)

    override fun existsAt(shape: Int, x: Int, y: Int, z: Int, flags: Int, mover: Int?): Boolean =
        world.canExistAt(shape, x, y, z, flags, mover)

    override fun stats(id: Int): Npc? = stats[id]?.takeIf { world.get(id)?.npc?.let { it != 0 } == true }

    override fun setStats(id: Int, npc: Npc) {
        stats[id] = npc
    }

    override fun weight(id: Int): Int = world.weight(id)

    override fun npcDead(id: Int): Boolean? = if (id < 256) stats[id]?.dead else null

    override fun collideMove(id: Int, x: Int, y: Int, z: Int, abort: Boolean): Collide? {
        var it = world.get(id) ?: return null
        if (world.container(id) != null || world.isVoid(id)) {
            // Da una borsa (o dal vuoto) conta solo dove arriva (ScummVM la teletrasporta).
            world.moveToMap(id, x, y, z)
            it = world.get(id) ?: return null
        }
        val before = world.contacts(id)
        val blocked = world.sweep(id, x, y, z) != null
        if (blocked && abort) {
            world.set(id, it)
            return null
        }
        return Collide(!blocked, before, world.contacts(id))
    }

    override fun moveInto(id: Int, into: Int, check: Boolean): Boolean {
        val holder = into < 256 || world.holds(into)
        val strength = stats[World.AVATAR]?.str ?: 15
        if (!holder || world.canAdd(id, into, check, strength) != null) return false
        world.putInto(id, into)
        return true
    }

    override fun canReach(id: Int, other: Int, range: Int): Boolean = world.canReach(id, other, range)

    override fun rangeBetween(id: Int, other: Int): Int? = world.rangeBetween(id, other)

    override fun enterFast(id: Int): Boolean? {
        world.get(id) ?: return null
        world.setFast(id, true)
        return stats[id]?.dead != true
    }

    override fun inFastArea(x: Int, y: Int): Boolean = world.inFastArea(x, y)

    override fun setEquip(who: Int, id: Int): Boolean {
        val it = world.get(id) ?: return false
        if (!world.slotFree(who, id) || !moveInto(id, who, false)) return false
        val spot = world.slotOf(it.shape)?.spot ?: Equip.BACKPACK_SPOT
        world.get(id)?.let { now ->
            world.set(id, now.copy(x = spot.first, y = spot.second, z = world.wornZ(now.shape), flags = now.flags or ItemFlag.EQUIPPED))
        }
        return true
    }

    override fun moveTo(id: Int, x: Int, y: Int, z: Int) = world.moveToMap(id, x, y, z)

    override fun dir(id: Int): Int = world.facing(id) ?: 4

    override fun createActor(id: Int, shape: Int, frame: Int): Boolean {
        val av = world.get(World.AVATAR) ?: return false
        val taken = world.get(id)?.let { it.flags and ItemFlag.ETHEREAL == 0 || !world.isVoid(id) } == true
        if (taken) return false // preso da quando è stata fatta la lista
        world.putActor(MapItem(shape = shape, frame = frame, flags = ItemFlag.IN_NPC_LIST, npc = id, npcnum = id and 0xFF, mapnum = av.mapnum))
        world.pushEthereal(id)
        val kind = Monsters[shape]
        fun roll(range: Pair<Int, Int>) = range.first + world.roll(maxOf(range.second - range.first, 0) + 1)
        val hp = kind?.let { roll(it.hp) } ?: 0
        val dex = kind?.let { roll(it.dex) } ?: 0
        if (stats[id] != null) {
            stats[id] = Npc(hp = hp, dex = dex, alignment = (kind?.alignment ?: 0) and 0xF, enemies = (kind?.alignment ?: 0) shr 4)
        }
        return true
    }

    override fun inCombat(id: Int): Boolean = world.inCombat(id)

    override fun setInCombat(id: Int, on: Boolean) = world.setInCombat(id, on)

    /** Il bersaglio di [id]; 0 se è morto. */
    override fun target(id: Int): Int {
        val t = world.target(id).now
        return if (stats[t]?.dead == true) 0 else t
    }

    override fun setTarget(id: Int, target: Int) = world.setTarget(id, target)

    override fun fightingNear(id: Int, range: Int): Boolean {
        val me = world.get(id) ?: return false
        fun up(t: Int) = stats[t]?.let { !it.dead && it.feigning == 0 } == true
        return world.fighters().any { t ->
            t != id && up(t) && world.get(t)?.let { maxOf(abs(it.x - me.x), abs(it.y - me.y)) <= range } == true
        }
    }

    override fun busy(id: Int): Boolean = world.isActing(id)

    override fun lastAnim(id: Int): Int = world.lastAnim(id)

    override fun stopActing(id: Int) = world.stopActing(id)

    override fun play(id: Int, action: Int, dir: Int): Int? = if (stats[id]?.animLock == true) 0 else world.play(id, action, dir)

    override fun waitOnActing(id: Int, pid: Int) = world.waitOnActing(id, pid)

    override fun queued(id: Int): Int = world.queued(id)

    override fun queue(id: Int, action: Int, dir: Int, pid: Int): Boolean {
        if (stats[id]?.animLock == true) return false
        world.queue(id, action, dir, pid)
        return true
    }

    override fun animFrame(shape: Int, action: Int, dir: Int, step: Int): AnimFrame? {
        val len = world.shapes.anim(shape, action)?.frames?.getOrNull(dir)?.size ?: return null
        return world.animFrame(shape, action, dir, step)?.let { (frame, flip) -> AnimFrame(frame, flip, len) }
    }
}
