// Porting di Item di crates/u8data/src/map.rs.
package io.github.michelelopsdev.paganrebirth.engine.data

/**
 * Un oggetto della mappa, come nei record da 16 byte di FIXED.DAT e NONFIXED.DAT:
 * u16 x, u16 y, u8 z, u16 shape, u8 fotogramma, u16 flag, u16 qualità, u8 npcnum, u8 mapnum, u16 objid.
 */
data class MapItem(
    val x: Int = 0,
    val y: Int = 0,
    val z: Int = 0,
    val shape: Int = 0,
    val frame: Int = 0,
    val flags: Int = 0,
    val quality: Int = 0,
    /** Byte 12. Le uova lo usano per il raggio d'azione (x shl 4 or y, in celle da 32). */
    val npcnum: Int = 0,
    /** Byte 13. Le uova lo usano per il numero dell'uovo, la mappa di arrivo, i mostri. */
    val mapnum: Int = 0,
    /** Byte 14 e 15: il numero dell'oggetto nell'originale (serve ai salvataggi). */
    val objid: Int = 0,
    /** Il numero del personaggio (1 = l'Avatar), 0 per le cose. Non sta nel record: lo dà ITEMCACH.DAT. */
    val npc: Int = 0,
) {
    /** Il record da 16 byte; le coordinate fuori dai limiti del formato si fermano ai limiti. */
    fun toRecord(): ByteArray {
        val r = ByteArray(RECORD_SIZE)
        fun u16(at: Int, v: Int) {
            r[at] = v.toByte()
            r[at + 1] = (v shr 8).toByte()
        }
        u16(0, x.coerceIn(0, 0xFFFF))
        u16(2, y.coerceIn(0, 0xFFFF))
        r[4] = z.coerceIn(0, 255).toByte()
        u16(5, shape)
        r[7] = frame.toByte()
        u16(8, flags)
        u16(10, quality)
        r[12] = npcnum.toByte()
        r[13] = mapnum.toByte()
        u16(14, objid)
        return r
    }

    companion object {
        const val RECORD_SIZE = 16

        fun read(bytes: ByteArray, offset: Int) = MapItem(
            x = bytes.readUInt16(offset),
            y = bytes.readUInt16(offset + 2),
            z = bytes.readUInt8(offset + 4),
            shape = bytes.readUInt16(offset + 5),
            frame = bytes.readUInt8(offset + 7),
            flags = bytes.readUInt16(offset + 8),
            quality = bytes.readUInt16(offset + 10),
            npcnum = bytes.readUInt8(offset + 12),
            mapnum = bytes.readUInt8(offset + 13),
            objid = bytes.readUInt16(offset + 14),
        )
    }
}

/** Le flag di un oggetto (campo flags del record), come item_flag del motore del fork. */
object ItemFlag {
    const val DISPOSABLE = 0x0002
    const val OWNED = 0x0004
    const val CONTAINED = 0x0008
    const val INVISIBLE = 0x0010
    /** Disegnato specchiato; l'ingombro scambia x e y. */
    const val FLIPPED = 0x0020
    const val IN_NPC_LIST = 0x0040
    const val FAST_ONLY = 0x0080
    const val GUMP_OPEN = 0x0100
    const val EQUIPPED = 0x0200
    const val ETHEREAL = 0x0800
}
