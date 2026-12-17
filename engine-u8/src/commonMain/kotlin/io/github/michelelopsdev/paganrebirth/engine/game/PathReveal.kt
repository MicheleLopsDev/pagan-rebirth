// Porting di src/pathreveal.rs di PaganRebuild (scareglow23, GPL-3.0-or-later): il sentiero invisibile.
package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.world.container
import io.github.michelelopsdev.paganrebirth.engine.world.fits
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import kotlin.math.abs

/**
 * Il sentiero invisibile (docs/39, opzione `sentiero`): sul piano della terra sopra la lava corre un sentiero che non si
 * vede. Una cosa che si ferma su una mattonella la mostra, con le vicine; restano mostrate (anche nel salvataggio).
 * Qui il motore: quali mattonelle sono mostrate e da che tick ([revealedPath]); il disegno lo fa la finestra.
 */
object PathReveal {
    /** Le mattonelle invisibili del sentiero (shape). */
    const val TILE_SHAPE = 797

    /** Il lato di una mattonella in unità del mondo. */
    const val TILE = 128

    /** Le mattonelle entro tante (anche di sbieco) da quella toccata si mostrano. */
    const val REACH = 1

    /** I tick in cui una mattonella mostrata compare. */
    const val FADE_TICKS = 20
}

/** Le mattonelle del sentiero vicine a (x, y), presenti sulla mappa. */
private fun GameTick.tilesNear(x: Int, y: Int, range: Int) =
    world.area(x, y, range).filter { world.get(it)?.shape == PathReveal.TILE_SHAPE && !world.isVoid(it) && world.container(it) == null }

/** La mattonella [tile] è stata toccata: lei e le vicine (di là da un buco, quella dopo) si mostrano. */
internal fun GameTick.pathHit(tile: Int) {
    val t = world.get(tile)?.takeIf { it.shape == PathReveal.TILE_SHAPE } ?: return
    val size = PathReveal.TILE
    val tiles = tilesNear(t.x, t.y, 2 * size + size / 2).mapNotNull { id -> world.get(id)?.let { id to it } }.filter { abs(it.second.z - t.z) <= 8 }
    fun at(dx: Int, dy: Int) = tiles.firstOrNull { (_, o) -> abs(o.x - t.x - dx * size) <= size / 2 && abs(o.y - t.y - dy * size) <= size / 2 }?.first
    val show = mutableListOf(tile)
    for (dx in -PathReveal.REACH..PathReveal.REACH) for (dy in -PathReveal.REACH..PathReveal.REACH) {
        if (dx == 0 && dy == 0) continue
        (at(dx, dy) ?: at(2 * dx, 2 * dy))?.let { show += it }
    }
    val shown = revealedPath.getOrPut(world.map) { HashMap() }
    for (id in show) shown.getOrPut(id) { tick }
}

/**
 * Una cosa (non un personaggio) lanciata o posata si è fermata: se sta sotto una mattonella (è arrivata di lato, il
 * sentiero è sottile) sale sopra; stando sul sentiero, lo mostra. La mattonella su cui sta, o null.
 */
fun GameTick.pathLanding(id: Int): Int? {
    if (!pathReveal) return null
    val it = world.get(id)?.takeIf { o -> o.npc == 0 && !world.isVoid(id) && world.container(id) == null } ?: return null
    val d = world.shapes.typeFlags[it.shape].dims()
    val size = PathReveal.TILE
    val tile = tilesNear(it.x, it.y, 2 * size).mapNotNull { t -> world.get(t)?.let { t to it } }
        .filter { (_, t) -> t.z >= it.z && t.z - it.z <= 64 && it.x > t.x - size && it.x - d.x < t.x && it.y > t.y - size && it.y - d.y < t.y }
        .minByOrNull { it.second.z } ?: return null
    if (it.z < tile.second.z) {
        val z = listOf(0, 8, 16, 24).map { up -> tile.second.z + up }.firstOrNull { z -> world.fits(id, it.x, it.y, z) } ?: return null
        world.set(id, it.copy(z = z))
    }
    pathHit(tile.first)
    return tile.first
}

/**
 * Dove scende una cosa lanciata verso (x, y, z): sul sentiero, se quel punto ci sta sotto (il giocatore mira alla lava,
 * il sentiero non si vede; scendendo di sbieco sulla lava la cosa scivolerebbe sotto il sentiero).
 */
fun GameTick.throwTarget(x: Int, y: Int, z: Int): Int {
    if (!pathReveal) return z
    val size = PathReveal.TILE
    return tilesNear(x, y, size).mapNotNull { world.get(it) }
        .filter { t -> t.z > z && x > t.x - size && x <= t.x && y > t.y - size && y <= t.y }
        .minOfOrNull { it.z } ?: z
}

/** Le righe del file accanto al salvataggio per le mattonelle mostrate: `path mappa id tick`. */
internal fun GameTick.pathLines(): List<String> =
    revealedPath.toSortedMap().flatMap { (map, tiles) -> tiles.toSortedMap().map { (id, since) -> "path $map $id $since" } }
