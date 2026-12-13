// Porting di crates/u8data/src/anim.rs.
package io.github.michelelopsdev.paganrebirth.engine.data

/** Un fotogramma di un'animazione. Nel file 6 byte: fotogramma basso, (fotogramma alto 3 bit, flag alte 5 bit), dz, suono, ddir, flag basse. */
data class AnimFrame(val frame: Int, val dz: Int, val sfx: Int, val ddir: Int, val flags: Int) {
    /** Fin dove arriva questo fotogramma di un attacco, in passi (0: non colpisce). */
    val attackRange: Int get() = (flags shr 2) and 7

    fun has(flag: Int): Boolean = flags and flag != 0

    companion object {
        const val FLIPPED = 0x0020
        /** Il passo resta a terra (sale e scende come camminando). */
        const val ON_GROUND = 0x0002
        /** Il fotogramma esegue il codice della shape: quasi sempre un passo. */
        const val SPECIAL = 0x0800
    }
}

/** Un'azione: flag, ripetizione e i fotogrammi per ognuna delle 8 direzioni. */
data class AnimAction(val flags: Int, val repeat: Int, val frames: List<List<AnimFrame>>)

/** I numeri delle azioni, come li mostrano i fotogrammi dell'Avatar. */
object ActorAction {
    const val WALK = 0
    const val RUN = 1
    const val STAND = 2
    const val JUMP_UP = 3
    const val STAND_UP = 4
    const val READY_WEAPON = 5
    const val UNREADY_WEAPON = 6
    const val ATTACK = 7
    const val ADVANCE = 8
    const val RETREAT = 9
    const val RUNNING_JUMP = 10
    const val SHAKE_HEAD = 11
    /** Un passo prudente; sul bordo, invece, in bilico. */
    const val STEP = 12
    const val STUMBLE = 13
    const val DIE = 14
    const val COMBAT_STAND = 15
    const val LAND = 16
    const val JUMP = 17
    /** Il salto lungo camminando nell'aria (Air Walk, il salto nel vuoto di Stratos). */
    const val AIRWALK_JUMP = 18
    /** Arrampicarsi su qualcosa alto da 16 a 72 unità (19-26). */
    const val CLIMB_16 = 19
    const val CLIMB_72 = 26
    const val CAST1 = 27
    const val CAST2 = 28
    const val CAST3 = 29
    const val LOOK_LEFT = 32
    const val LOOK_RIGHT = 33
    const val EDGE_BALANCE = 42
    const val FALL_BACKWARDS = 44
    const val HANG = 45
    const val CLIMB_UP = 46
    const val TALK = 53
    const val KICK = 58
    const val START_BLOCK = 59
    const val STOP_BLOCK = 60
}

/**
 * STATIC/ANIM.DAT: per ogni shape di personaggio, 64 azioni per 8 direzioni per N fotogrammi.
 * In testa una tabella di posizioni u32, una per shape; per ogni shape una tabella di 64 posizioni u32.
 */
class AnimDat(bytes: ByteArray) {
    private val shapes: List<List<AnimAction?>?>

    init {
        fun at(offset: Long): Int? =
            if (offset >= 0 && offset + 4 <= bytes.size) bytes.readUInt32(offset.toInt()).takeIf { it in 1 until bytes.size }?.toInt() else null

        shapes = List(minOf(bytes.size / 4, MAX_SHAPES)) { shape ->
            val base = at(shape * 4L) ?: return@List null
            List(ACTIONS) { action -> at(base + action * 4L)?.let { parseAction(bytes, it) } }
        }
    }

    /** Quante shape ha la tabella (al massimo 2.048). */
    val shapeCount: Int get() = shapes.size

    /** Le 64 azioni della shape (null se non ha animazioni); un'azione che manca è null. */
    fun actions(shape: Int): List<AnimAction?>? = shapes.getOrNull(shape)

    operator fun get(shape: Int, action: Int): AnimAction? = actions(shape)?.getOrNull(action)

    private fun parseAction(bytes: ByteArray, offset: Int): AnimAction? {
        if (offset + 4 > bytes.size) return null
        val size = bytes.readUInt8(offset)
        val start = offset + 4
        if (start + DIRECTIONS * size * FRAME_SIZE > bytes.size) return null
        val frames = List(DIRECTIONS) { dir ->
            List(size) { i ->
                val p = start + (dir * size + i) * FRAME_SIZE
                val b1 = bytes.readUInt8(p + 1)
                AnimFrame(
                    frame = bytes.readUInt8(p) or ((b1 and 7) shl 8),
                    dz = bytes[p + 2].toInt(),
                    sfx = bytes.readUInt8(p + 3),
                    ddir = bytes[p + 4].toInt(),
                    flags = bytes.readUInt8(p + 5) or ((b1 and 0xF8) shl 8),
                )
            }
        }
        return AnimAction(bytes.readUInt8(offset + 1) or (bytes.readUInt8(offset + 3) shl 8), bytes.readUInt8(offset + 2), frames)
    }

    companion object {
        const val ACTIONS = 64
        const val DIRECTIONS = 8
        private const val MAX_SHAPES = 2048
        private const val FRAME_SIZE = 6
    }
}
