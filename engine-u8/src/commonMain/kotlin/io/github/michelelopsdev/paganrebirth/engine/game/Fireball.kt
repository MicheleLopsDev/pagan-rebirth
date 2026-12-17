// Porting di crates/u8engine/src/fireball.rs del fork (TonysBalls di LEVER, BALLS.C).
package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.world.Dmg
import io.github.michelelopsdev.paganrebirth.engine.world.Geom
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.clearAt
import io.github.michelelopsdev.paganrebirth.engine.world.facing
import io.github.michelelopsdev.paganrebirth.engine.world.sweep

private const val BALL = 260
private const val FLAME = 261
private const val MAX_SPEED = 25

/**
 * Una palla di fuoco (260, il fotogramma è il suo tipo) che insegue [target], con la scia di fiamme (261) in [tail].
 * [variety]: bit 1 si muove anche in altezza, bit 2 lascia la scia. [pause]: tick in cui sta ferma prima di dividersi.
 */
class Fireball(val id: Int, val target: Int, val variety: Int, val tail: List<Int>) {
    internal var vx = 0
    internal var vy = 0
    internal var vz = 0
    internal var pause = 0
    internal var bursting = false
}

/** TonysBalls(tipo, varietà, punto): una palla che insegue l'Avatar. */
internal fun GameTick.tonysBall(kind: Int, variety: Int, at: Triple<Int, Int, Int>) {
    newBall(kind, variety, AVATAR, at)
}

/**
 * Ball::init: messa nel primo punto con spazio da 100 indietro in x e y, a passi di 25 in un quadrato di 200 (35 più in
 * alto se si muove in altezza); nessuna se non c'è posto.
 */
private fun GameTick.newBall(kind: Int, variety: Int, target: Int, at: Triple<Int, Int, Int>): Boolean {
    val z = if (variety and 1 != 0) at.third + 35 else at.third
    var spot: Pair<Int, Int>? = null
    search@ for (j in 0 until 8) for (i in 0 until 8) {
        val x = at.first - 100 + 25 * i
        val y = at.second - 100 + 25 * j
        if (world.clearAt(BALL, x, y, z)) {
            spot = x to y
            break@search
        }
    }
    val (x, y) = spot ?: return false
    val it = MapItem(x = x, y = y, z = z, shape = BALL, frame = kind, flags = ItemFlag.FAST_ONLY or ItemFlag.DISPOSABLE)
    val id = world.add(it, onMap = true)
    val tail = if (variety and 2 == 0) emptyList() else List(if (kind == 4) 3 else 5) { i ->
        val frame = if (kind == 4) i + 1 else kind
        world.add(it.copy(shape = FLAME, frame = frame, x = x + 64), onMap = true)
    }
    fireballs += Fireball(id, target, variety, tail)
    return true
}

/** Un tick di ogni palla (Ball::process) e di ogni scoppio. */
internal fun GameTick.flyFireballs() {
    val balls = fireballs.toMutableList()
    fireballs.clear()
    val met = mutableListOf<Int>()
    balls.retainAll { f ->
        val b = world.get(f.id) ?: return@retainAll false
        if (f.bursting) {
            // (Lo scoppio: un fotogramma per tick, sparito dopo 7; intanto va ancora dove andava.)
            burnOut(f.id)
            for (t in f.tail) burnOut(t)
            if (world.get(f.id) == null) return@retainAll false
        }
        if (f.pause > 0) {
            f.pause--
            return@retainAll true
        }
        // Le fiamme seguono: ognuna quella davanti, la prima la palla.
        for (k in f.tail.indices.reversed()) {
            val to = if (k == 0) b else world.get(f.tail[k - 1])
            val t = world.get(f.tail[k])
            if (to != null && t != null) world.set(f.tail[k], t.copy(x = to.x, y = to.y, z = to.z))
        }
        if (f.bursting) {
            ballStep(f)
            return@retainAll true
        }
        if (b.frame == 3) {
            // (Si divide: una palla nuova, di tipo 1 o 2, dove è; poi diventa di tipo 0.)
            val kind = if (world.roll(2) == 0) 2 else 1
            if (newBall(kind, f.variety, AVATAR, Triple(b.x, b.y, b.z))) setFrame(f.id, 0)
        }
        if (b.frame == 0 && world.roll(600) == 0) setFrame(f.id, 1)
        val hit = ballStep(f) ?: return@retainAll true
        val hot = b.frame == 1 || b.frame == 4
        if (isPerson(hit)) {
            if (hot) {
                val n = 5 + world.roll(6)
                val facing = world.facing(f.target) ?: 0
                receiveHit(f.target, f.id, (facing + 4) % 8, n, Dmg.FIRE)
                ballBurst(f)
            } else if (b.frame == 2) {
                setFrame(f.id, 3)
                f.pause = 90
                f.vx = 0
                f.vy = 0
            } else {
                f.vx = -f.vx
                f.vy = -f.vy
            }
        } else if (world.get(hit)?.shape == BALL) {
            if (hot || world.get(hit)?.frame.let { it == 1 || it == 4 }) {
                met += hit
                ballBurst(f)
            } else {
                f.vx = -f.vx
                f.vy = -f.vy
            }
        } else if (world.roll(20) == 0) {
            ballBurst(f)
        } else {
            f.vx = -f.vx
            f.vy = -f.vy
        }
        true
    }
    // Una palla incontrata da un'altra scoppia anche lei.
    balls += fireballs // (e quelle appena divise)
    fireballs.clear()
    for (id in met) balls.firstOrNull { it.id == id }?.let { ballBurst(it) }
    fireballs += balls
}

/**
 * Ball::cantMove: accelera verso il bersaglio, poi va lì se la strada è libera (altrimenti, muovendosi in altezza, prova
 * in piano); cosa c'era in mezzo, se c'era.
 */
private fun GameTick.ballStep(f: Fireball): Int? {
    val b = world.get(f.id) ?: return null
    val t = world.get(f.target) ?: return null
    val d = Geom.DIRS[Geom.dirTowards(t.x - b.x, t.y - b.y)]
    f.vx = (f.vx + d.first).coerceIn(-MAX_SPEED, MAX_SPEED)
    f.vy = (f.vy + d.second).coerceIn(-MAX_SPEED, MAX_SPEED)
    val rises = f.variety and 1 != 0
    if (rises) f.vz += if (t.z > b.z) 1 else -1
    var z = b.z + f.vz
    val bounced = z !in 0 until 240
    if (bounced) {
        z = z.coerceIn(0, 240)
        f.vz = -f.vz
    }
    // (L'originale non la muove affatto se tutta la strada non è libera.)
    val hit = world.sweep(f.id, b.x + f.vx, b.y + f.vy, z)?.id
    if (hit != null) {
        world.set(f.id, b)
        if (rises && world.sweep(f.id, b.x + f.vx, b.y + f.vy, b.z) == null) {
            if (!bounced) f.vz = -f.vz
            return null // (in piano la strada era libera)
        }
        world.set(f.id, b)
    }
    return hit
}

/** Lo scoppio: la palla e le sue fiamme diventano gli scoppi di 261. */
private fun GameTick.ballBurst(f: Fireball) {
    if (f.bursting) return
    f.bursting = true
    for (id in listOf(f.id) + f.tail) {
        val it = world.get(id) ?: continue
        val frame = when (it.frame) {
            0 -> 5
            1, 4 -> 15
            2 -> 25
            else -> 35
        }
        // (I 7 tick dello scoppio si contano nella qualità: inizio + 6 è l'ultimo fotogramma.)
        world.set(id, it.copy(frame = frame, quality = 1, shape = FLAME))
    }
}

/** Il fotogramma dopo di uno scoppio; sparito dopo il settimo tick. */
private fun GameTick.burnOut(id: Int) {
    val it = world.get(id) ?: return
    val q = it.quality + 1
    if (q > 7) world.remove(id) else world.set(id, it.copy(quality = q, frame = it.frame + 1))
}

private fun GameTick.setFrame(id: Int, frame: Int) {
    world.get(id)?.let { world.set(id, it.copy(frame = frame)) }
}
