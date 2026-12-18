// Porting della parte "puzzle spots" di src/puzzles.rs di PaganRebuild (scareglow23, GPL-3.0-or-later).
package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.contents
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid

/**
 * Un posto che serve a un rompicapo e non si nota (docs/40, opzione `punti_rompicapi`): la cosa che è il posto (mappa,
 * shape, posizione), il nome in italiano e in inglese, dove brilla (unità del mondo dalla sua posizione), quando brilla
 * e quando si mostra.
 */
class PuzzleSpot(
    val map: Int,
    val shape: Int,
    val x: Int,
    val y: Int,
    val z: Int,
    val italian: String,
    val english: String,
    val glow: Triple<Int, Int, Int>,
    val glowsWhile: (GameTick) -> Boolean,
    val shownWhile: (GameTick) -> Boolean,
)

object PuzzleSpots {
    /** Il Teschio dei Terremoti (shape). */
    const val SKULL_OF_QUAKES = 814

    val SPOTS = listOf(
        // L'incavo nel muro della tomba della necropoli per il Teschio dei Terremoti, finché il terremoto non c'è stato.
        PuzzleSpot(
            50, 805, 15519, 6143, 48, "Incavo a forma di teschio", "Skull-shaped hollow", Triple(-16, -24, 20),
            glowsWhile = { g -> g.carries(SKULL_OF_QUAKES) && g.flag("postEarthQuake") == 0 },
            shownWhile = { g -> g.flag("postEarthQuake") == 0 },
        ),
    )
}

/** La globale degli script [name] (0 se non c'è). */
fun GameTick.flag(name: String): Int {
    val g = vm.usecode.globals.firstOrNull { it.name == name } ?: return 0
    return vm.globals.bits(g.offset, g.size)
}

/** L'Avatar porta una cosa di [shape] (e di [frame], se c'è; addosso, nello zaino o in una borsa dentro)? */
fun GameTick.carries(shape: Int, frame: Int? = null): Boolean {
    val todo = ArrayDeque(world.contents(World.AVATAR))
    while (todo.isNotEmpty()) {
        val id = todo.removeFirst()
        if (world.get(id)?.let { it.shape == shape && (frame == null || it.frame == frame) } == true) return true
        todo += world.contents(id)
    }
    return false
}

/** Il punto di un rompicapo che è [id], se l'opzione è accesa e ora si mostra. */
fun GameTick.puzzleSpot(id: Int): PuzzleSpot? {
    if (!puzzleSpots || id == 0 || world.isVoid(id)) return null
    val it = world.get(id) ?: return null
    return PuzzleSpots.SPOTS.firstOrNull { s -> s.map == world.map && s.shape == it.shape && s.x == it.x && s.y == it.y && s.z == it.z }
        ?.takeIf { it.shownWhile(this) }
}

/** I punti della mappa di adesso che brillano ora, con la loro cosa: (id, punto). */
fun GameTick.glowingSpots(): List<Pair<Int, PuzzleSpot>> {
    if (!puzzleSpots) return emptyList()
    return PuzzleSpots.SPOTS.filter { it.map == world.map && it.glowsWhile(this) }.mapNotNull { s ->
        world.area(s.x, s.y, 1).firstOrNull { id -> world.get(id)?.let { it.shape == s.shape && it.x == s.x && it.y == s.y && it.z == s.z } == true }?.let { it to s }
    }
}
