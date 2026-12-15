// Porting di crates/u8engine/src/sprites.rs (SpriteProcess di ScummVM), senza le fiamme del Flame Sting (fase di combattimento).
package io.github.michelelopsdev.paganrebirth.engine.world

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem

/**
 * Un effetto a tempo: i fotogrammi [first]..[last] di una shape in un punto (scintille, spruzzi, fumo), poi sparisce.
 * Lo script che lo ha chiesto aspetta [pid].
 */
class Sprite internal constructor(
    val pid: Int,
    val id: Int,
    val first: Int,
    val last: Int,
    internal var frame: Int,
    internal var repeats: Int,
    internal val delay: Int,
    internal var wait: Int = 0,
)

/** Gli effetti in corso. */
class Sprites {
    internal val running = mutableListOf<Sprite>()

    /** Quanti effetti sono in corso. */
    val size: Int get() = running.size
}

/** Avvia un effetto: fotogrammi [first]..[last] di [shape], [repeats] volte, uno ogni [delay] tick, nel punto [at]. */
fun World.startSprite(pid: Int, shape: Int, first: Int, last: Int, repeats: Int, delay: Int, at: Triple<Int, Int, Int>) {
    val item = MapItem(x = at.first, y = at.second, z = at.third, shape = shape, frame = first, flags = ItemFlag.DISPOSABLE)
    val id = add(item, onMap = true)
    sprites.running += Sprite(pid, id, first, maxOf(last, first), first, maxOf(repeats, 1), maxOf(delay, 1))
}

/** Un tick di ogni effetto: quelli finiti si tolgono dal mondo e il loro processo va in [ActorState.ended]. */
fun World.tickSprites() {
    sprites.running.retainAll { s ->
        if (s.wait > 0) {
            s.wait--
            return@retainAll true
        }
        if (s.frame > s.last) {
            s.repeats--
            if (s.repeats == 0) {
                remove(s.id)
                if (s.pid != 0) people.ended += s.pid
                return@retainAll false
            }
            s.frame = s.first
        }
        get(s.id)?.let { set(s.id, it.copy(frame = s.frame)) }
        s.frame++
        s.wait = s.delay - 1
        true
    }
}
