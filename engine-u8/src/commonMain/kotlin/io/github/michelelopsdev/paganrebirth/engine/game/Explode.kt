// Porting di explode, explosive e ignite di crates/u8engine/src/gravity.rs del fork.
package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeEvent
import io.github.michelelopsdev.paganrebirth.engine.world.Dmg
import io.github.michelelopsdev.paganrebirth.engine.world.Geom
import io.github.michelelopsdev.paganrebirth.engine.world.destroy
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import io.github.michelelopsdev.paganrebirth.engine.world.startSprite

/** Fin dove arriva uno scoppio (di lato e in altezza) e il colpo che dà a chi è lì (da 6 a 11). */
private const val BLAST = 160
private const val BLAST_LOW = 6
private const val BLAST_HIGH = 11

/** Lo scoppio: la shape e i suoi fotogrammi; i due botti possibili. */
private const val BLAST_SHAPE = 578
private const val BLAST_FIRST = 20
private const val BLAST_LAST = 34
private val BLAST_SFX = intArrayOf(31, 158)

/** Le fiasche d'olio, che `igniteChaos` accende. */
private const val OIL_FLASK = 592

/**
 * [id] esplode: lo scoppio e il botto dove era, sparisce (se [destroy]) e chi è vicino prende un colpo di botta e fuoco
 * (Item::explode degli script, una cosa esplosiva colpita, un teschio che scoppia).
 */
internal fun GameTick.explode(id: Int, destroy: Boolean) {
    val it = world.get(id) ?: return
    world.startSprite(vm.spawnExternal(0, 0), BLAST_SHAPE, BLAST_FIRST, BLAST_LAST, 1, 1, Triple(it.x, it.y, it.z))
    sfx(BLAST_SFX[world.roll(2)], 0)
    if (destroy) world.destroy(id)
    for (o in world.area(it.x, it.y, BLAST).filter { o -> o != id }) {
        val t = world.get(o)?.takeIf { t -> kotlin.math.abs(t.z - it.z) <= BLAST && !world.isVoid(o) } ?: continue
        val dir = Geom.dirTowards(t.x - it.x, t.y - it.y)
        val damage = BLAST_LOW + world.roll(BLAST_HIGH - BLAST_LOW + 1)
        receiveHit(o, 0, dir, damage, Dmg.BLUNT or Dmg.FIRE)
    }
}

/** `igniteChaos(x, y)`: ogni fiasca d'olio vicina al punto si usa (si accende). */
internal fun GameTick.ignite(x: Int, y: Int) {
    val flasks = world.area(x, y, BLAST).filter { o -> world.get(o)?.shape == OIL_FLASK }
    for (f in flasks) trigger(f, UsecodeEvent.USE)
}
