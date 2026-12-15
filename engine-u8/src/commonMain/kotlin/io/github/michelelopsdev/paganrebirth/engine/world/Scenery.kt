// Porting di crates/u8engine/src/world/scenery.rs.
package io.github.michelelopsdev.paganrebirth.engine.world

/** Quante cose dello scenario si animano. */
fun World.animated(): Int = anims.size

/**
 * Il fotogramma [frame] (30 al secondo) dello scenario animato, come Item::animateItem di ScummVM (TYPEFLAG byte 4: tipo
 * nel nibble basso, dato in quello alto; byte 5: ogni quanti fotogrammi). Restituisce le cose che vogliono far girare
 * il loro script `anim` (tipo 5: la clessidra e simili si mettono il fotogramma da sole).
 */
fun World.animate(frame: Int): List<Int> {
    val scripted = mutableListOf<Int>()
    for (idx in anims.toList()) {
        val e = entries[idx]
        val shape = e.item.shape
        if (!shapes.animates(shape)) {
            anims.remove(idx) // diventata una cosa ferma (o sparita)
            continue
        }
        val info = shapes.typeFlags[shape]
        val kind = info.animType
        val data = info.animData
        val speed = maxOf(info.animSpeed, 1)
        val n = shapes.frameCount(shape)
        if (!e.present() || e.parent != null || frame % speed != 0) continue
        val f = e.item.frame
        fun r() = random().toLong() and 0xFFFFFFFFL
        val next: Int = when {
            kind == 2 -> if (r() and 1L == 1L) ((r() shr 8) % n).toInt() else continue // tremola dove capita
            (kind == 1 || kind == 3) && data == 0 -> (f + 1) % n
            (kind == 1 || kind == 3) && data == 1 -> if (r() and 1L == 1L) (f + 1) % n else continue
            (kind == 1 || kind == 3) && data > 1 -> if ((f + 1) % data == 0) f / data * data else f + 1 // giro in blocchi di data
            // Ogni tanto un giro di tutti i fotogrammi.
            kind == 4 -> if (f != 0 || (r() shr 8) % (data + 2) == 0L) (f + 1) % n else continue
            kind == 5 -> {
                scripted += ids[idx]
                continue
            }
            // Il fotogramma 0 resta; gli altri girano (1..n, o in blocchi di data dopo il primo).
            kind == 6 && f != 0 && data == 0 -> if (f + 1 >= n) 1 else f + 1
            kind == 6 && f != 0 && data == 1 -> if (r() and 1L == 1L) (if (f + 1 >= n) 1 else f + 1) else continue
            kind == 6 && data > 1 && f % data != 0 -> if ((f + 1) % data == 0) f / data * data + 1 else f + 1
            else -> continue
        }
        if (next < n && next != f) {
            entries[idx] = entries[idx].replaced(shapes, e.item.copy(frame = next))
            touch(idx)
        }
    }
    return scripted
}
