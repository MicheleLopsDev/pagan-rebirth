// Porting di crates/u8data/src/overlay.rs.
package io.github.michelelopsdev.paganrebirth.engine.data

/** Dove si disegna l'arma: spostamento sullo schermo dall'origine del personaggio e fotogramma della shape dell'arma. */
data class OverlayFrame(val dx: Int, val dy: Int, val frame: Int)

/** Dove si disegna l'arma impugnata nelle azioni dell'Avatar: da WPNOVLAY.DAT o da weapon-overlay.json. */
interface OverlayTable {
    /** Nell'azione si disegna un'arma? (Non camminando o stando fermi a riposo.) */
    fun has(action: Int): Boolean

    /** L'arma nel fotogramma [step] dell'azione, verso [dir], impugnata nel modo [kind]; null dove non si disegna. */
    fun get(action: Int, kind: Int, dir: Int, step: Int): OverlayFrame?
}

/**
 * STATIC/WPNOVLAY.DAT: dove si disegna l'arma impugnata sopra le animazioni dell'Avatar.
 * Un Flex con una voce per azione dell'Avatar; ogni voce ha, per ogni modo di impugnare,
 * 8 direzioni per i fotogrammi dell'azione di 4 byte (dx i8, dy i8, fotogramma u16).
 */
class WeaponOverlays(flex: FlexArchive, anims: AnimDat) : OverlayTable {
    /** Per azione: fotogrammi per direzione e byte della voce; null se l'arma non si disegna. */
    private val actions: List<Pair<Int, ByteArray>?> = List(flex.entryCount) { action ->
        val bytes = flex.entry(action) ?: return@List null
        val length = anims[AVATAR_SHAPE, action]?.frames?.firstOrNull()?.size ?: 0
        if (length > 0) length to bytes else null
    }

    val actionCount: Int get() = actions.size

    override fun has(action: Int): Boolean = actions.getOrNull(action) != null

    /** I fotogrammi per direzione dell'azione; 0 se l'arma non si disegna. */
    fun framesPerDirection(action: Int): Int = actions.getOrNull(action)?.first ?: 0

    /** Quanti modi di impugnare ha la voce. */
    fun kindCount(action: Int): Int = actions.getOrNull(action)?.let { (length, bytes) -> bytes.size / (8 * length * 4) } ?: 0

    override fun get(action: Int, kind: Int, dir: Int, step: Int): OverlayFrame? {
        val (length, bytes) = actions.getOrNull(action) ?: return null
        val at = ((kind * 8 + dir) * length + step % length) * 4
        if (at < 0 || at + 4 > bytes.size) return null
        val frame = OverlayFrame(bytes[at].toInt(), bytes[at + 1].toInt(), bytes.readUInt16(at + 2))
        return frame.takeIf { it != EMPTY }
    }

    private companion object {
        /** La shape dell'Avatar, di cui la tabella segue le animazioni. */
        const val AVATAR_SHAPE = 1
        val EMPTY = OverlayFrame(0, 0, 0)
    }
}
