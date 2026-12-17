// Porting di crates/u8engine/src/game/travel.rs (cambi di mappa) e di put_away_all di spawn.rs.
package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.addCarried
import io.github.michelelopsdev.paganrebirth.engine.world.clearEthereal
import io.github.michelelopsdev.paganrebirth.engine.world.giveContents
import io.github.michelelopsdev.paganrebirth.engine.world.inCombat
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import io.github.michelelopsdev.paganrebirth.engine.world.lastAnim
import io.github.michelelopsdev.paganrebirth.engine.world.setInCombat
import io.github.michelelopsdev.paganrebirth.engine.world.setLastAnim
import io.github.michelelopsdev.paganrebirth.engine.world.setVoid
import io.github.michelelopsdev.paganrebirth.engine.world.takeContents

/*
 * Cambiare mappa: ogni mappa visitata resta come la si è lasciata ([GameTick.elsewhere]); i teletrasporti portano con
 * sé l'Avatar e quello che porta. Senza le altre mappe (GameTick senza sorgente) non si va da nessuna parte.
 */

/**
 * Fa diventare [map] la mappa attuale: la vecchia resta com'è, e gli script si fermano (i numeri delle cose sono per
 * mappa) tranne [keep], quello che ha portato qui l'Avatar. Falso se non si può (nessuna sorgente delle mappe).
 */
internal fun GameTick.enter(map: Int, keep: Int?): Boolean {
    val others = elsewhere ?: return false
    if (map == world.map) return true
    vm.killForMapChange(keep)
    putAwayAll() // le creature nate dalle uova non durano più della mappa
    world.clearEthereal() // né quello che gli script hanno lasciato nel vuoto
    val next = others.visited.remove(map) ?: others.source.world(map)
    val fresh = !next.entered
    next.entered = true
    next.classic = world.classic
    next.avoidFlames = world.avoidFlames
    next.roomyBags = world.roomyBags
    val old = world
    world = next
    host.world = next
    old.left()
    world.clearFlag(ItemFlag.GUMP_OPEN) // le finestre non sopravvivono all'uscita da una mappa
    others.visited[old.map] = old
    arrivals()
    walks.clear()
    fights.clear()
    resumeFights(fresh)
    loiters.clear()
    flights.clear()
    flares.clear()
    rising.clear()
    fireballs.clear() // (niente vola su un'altra mappa)
    footing.clear() // (si guarda di nuovo su cosa sta ognuno)
    camera.reset() // i suoi script sono andati; segue l'Avatar sulla mappa nuova
    scheduled = null // (caricare una mappa fa partire uno Scheduler: loadMapLevel di ITEMCACH.C)
    cacheIn = true
    mapChanged = true
    fadeIns.clear() // (gli id valgono in una mappa sola)
    return true
}

/** Le creature nate dalle uova se ne vanno con la mappa. */
private fun GameTick.putAwayAll() {
    val gone = (AVATAR + 1 until World.FIRST_ITEM).filter { id ->
        !world.isVoid(id) && world.get(id)?.let { it.flags and ItemFlag.FAST_ONLY != 0 && it.npc != 0 } == true
    }
    for (id in gone) putAway(id)
}

/**
 * Le persone che gli script hanno mandato qui mentre eravamo altrove (teletrasportate via da un'altra mappa: nel suo
 * vuoto, segnate per questa) arrivano, con quello che portano.
 */
private fun GameTick.arrivals() {
    val others = elsewhere ?: return
    val here = world.map
    val coming = mutableListOf<Pair<MapItem, List<Triple<Int, Int, MapItem>>>>()
    for (w in others.visited.values) {
        val sent = (AVATAR + 1 until World.FIRST_ITEM).filter { id -> w.isVoid(id) && w.get(id)?.mapnum == here }
        for (id in sent) {
            val it = w.get(id) ?: continue
            val things = w.takeContents(id)
            w.remove(id)
            coming += it to things
        }
    }
    for ((it, things) in coming) {
        val id = it.npc
        world.takeContents(id) // (quelle di una copia più vecchia)
        world.putActor(it)
        world.setVoid(id, false)
        world.giveContents(id, things)
    }
}

/**
 * Porta la persona [id] in [at] su questa mappa da dovunque sia: un'altra mappa visitata (con quello che porta),
 * altrimenti com'è nella cache degli oggetti del salvataggio.
 */
fun GameTick.fetch(id: Int, at: Triple<Int, Int, Int>) {
    val others = elsewhere ?: return
    val here = world.map
    val from = others.whereIs(id)
    val it: MapItem
    val things: List<Triple<Int, Int, MapItem>>
    var last: Int? = null
    if (from != null) {
        val w = others.visited.getValue(from)
        it = w.get(id) ?: return
        things = w.takeContents(id)
        last = w.lastAnim(id)
        w.remove(id)
    } else {
        // Come salvata, su una mappa non ancora costruita (non una da cui se n'è andata).
        val (m, saved) = others.source.actor(id) ?: return
        if (m == here || m in others.visited) return
        it = saved
        things = emptyList()
    }
    world.putActor(it.copy(x = at.first, y = at.second, z = at.third, mapnum = here and 0xFF))
    world.setVoid(id, false)
    if (things.isNotEmpty()) {
        world.giveContents(id, things)
    } else if (last == null) {
        world.addCarried(others.source.carried(), listOf(id))
    }
    (last ?: others.source.lastAnim(id))?.let { world.setLastAnim(id, it) }
}

/**
 * Porta l'Avatar all'uovo di arrivo [id] sulla mappa [map]. Falso (e non succede niente) se l'Avatar non è qui o
 * l'arrivo non c'è.
 */
fun GameTick.teleport(map: Int, id: Int): Boolean {
    if (world.get(AVATAR) == null) return false
    val dest = when {
        map == world.map -> world.teleportDestination(id)
        else -> elsewhere?.built(map)?.teleportDestination(id)
    } ?: return false
    return moveAvatar(map, dest, null)
}

/**
 * L'Avatar in [at] sulla mappa [map] (il teletrasporto di uno script: [keep] è quello script, che va avanti). Falso se
 * l'Avatar non c'è o la mappa non si può raggiungere.
 */
fun GameTick.moveAvatar(map: Int, at: Triple<Int, Int, Int>, keep: Int?): Boolean {
    var av = world.get(AVATAR) ?: return false
    val dir = avatar?.dir
    val first = avatar?.firstStep()
    val fighting = world.inCombat(AVATAR)
    var carried: List<Triple<Int, Int, MapItem>>? = null
    if (map != world.map) {
        if (elsewhere == null) return false
        carried = world.takeContents(AVATAR) // l'Avatar si porta dietro le sue cose
        world.remove(AVATAR)
        enter(map, keep)
    }
    av = av.copy(x = at.first, y = at.second, z = at.third, mapnum = map and 0xFF)
    if (carried != null) av = av.copy(flags = av.flags and ItemFlag.GUMP_OPEN.inv()) // (il paperdoll si è chiuso)
    world.putActor(av)
    world.setInCombat(AVATAR, fighting)
    if (carried != null) {
        val closed = carried.map { (old, parent, it) -> Triple(old, parent, it.copy(flags = it.flags and ItemFlag.GUMP_OPEN.inv())) }
        world.takeContents(AVATAR) // niente di vecchio da una visita di prima
        world.giveContents(AVATAR, closed)
    }
    avatar = Avatar.create(world, stats)?.also { a ->
        if (dir != null) a.dir = dir
        if (first != null) a.first = first // (comincia lo stesso piede)
        a.arrive(world)
    }
    eggs.arrivedByTeleport()
    return true
}
