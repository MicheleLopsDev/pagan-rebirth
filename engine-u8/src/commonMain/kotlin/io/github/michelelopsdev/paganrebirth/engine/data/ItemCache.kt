// Porting di load_actors, actor_row e npc_frame_high di crates/u8data/src/map.rs.
package io.github.michelelopsdev.paganrebirth.engine.data

/**
 * I personaggi di una partita, dalla voce 0 di ITEMCACH.DAT: i primi 256 oggetti, che sono i personaggi
 * (1 = l'Avatar), scritti per colonne (tutte le x, poi tutte le y, ...). La parte alta del fotogramma
 * sta nella voce 0 di NPCDATA.DAT ([npcData]): molte pose dei personaggi passano il fotogramma 255.
 */
class ItemCache(private val entry0: ByteArray, private val npcData: ByteArray? = null) {

    /** Il personaggio numero [npc] con la sua mappa; null se il posto è libero o se è a (0, 0), cioè fuori dal mondo. */
    fun actor(npc: Int, atOrigin: Boolean = false): Pair<Int, MapItem>? {
        if (npc !in 0 until NPCS || entry0.size < OFFSETS[9] + NPCS * 2) return null
        fun word(column: Int) = entry0.readUInt16(OFFSETS[column] + npc * 2)
        fun byte(column: Int) = entry0.readUInt8(OFFSETS[column] + npc)
        if (word(3) == 0 || (!atOrigin && word(0) == 0 && word(1) == 0)) return null
        val high = npcData?.let { if (npc * NPC_RECORD + 7 < it.size) it.readUInt8(npc * NPC_RECORD + 7) shl 8 else 0 } ?: 0
        val item = MapItem(
            x = word(0),
            y = word(1),
            z = byte(2),
            shape = word(3),
            frame = byte(4) or high,
            flags = word(5),
            quality = word(6),
            npcnum = byte(7),
            mapnum = byte(8),
            objid = word(9),
            npc = npc,
        )
        return byte(8) to item
    }

    /** I personaggi che stanno sulla mappa [map], in ordine di numero (dall'1 al 255). */
    fun actors(map: Int): List<MapItem> = (1 until NPCS).mapNotNull { actor(it) }.filter { it.first == map }.map { it.second }

    /** Tutto quello che sta dentro qualcosa (oggetti dal 256 in su con la flag CONTAINED): quello che i personaggi portano e che c'è nelle loro borse. */
    fun contents(): List<Contained> {
        if (entry0.size < OFFSETS[9]) return emptyList()
        val n = minOf(OFFSETS[1] / 2, (entry0.size - OFFSETS[9]) / 2)
        return (NPCS until n).mapNotNull { i ->
            fun word(column: Int) = entry0.readUInt16(OFFSETS[column] + i * 2)
            fun byte(column: Int) = entry0.readUInt8(OFFSETS[column] + i)
            if (word(3) == 0 || word(5) and ItemFlag.CONTAINED == 0) return@mapNotNull null
            val record = MapItem(
                x = word(0), y = word(1), z = byte(2), shape = word(3), frame = byte(4), flags = word(5),
                quality = word(6), npcnum = byte(7), mapnum = byte(8), objid = i,
            )
            Contained.of(i, record)
        }
    }

    companion object {
        const val NPCS = 256
        const val AVATAR = 1
        /** Byte di un personaggio in NPCDATA.DAT. */
        const val NPC_RECORD = 0x31
        /** Dove comincia ogni colonna: x, y (u16), z (u8), shape (u16), fotogramma (u8), flag, qualità (u16), npcnum, mappa (u8), next (u16). */
        val OFFSETS = intArrayOf(0x0, 0x4800, 0x9000, 0xB400, 0xFC00, 0x12000, 0x16800, 0x1B000, 0x1D400, 0x1F800)
    }
}
