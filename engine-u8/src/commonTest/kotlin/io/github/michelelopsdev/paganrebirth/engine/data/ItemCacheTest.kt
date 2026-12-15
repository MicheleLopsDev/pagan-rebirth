package io.github.michelelopsdev.paganrebirth.engine.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ItemCacheTest {
    private val entry0 = ByteArray(ItemCache.OFFSETS[9] + 512)

    private fun put(npc: Int, x: Int, y: Int, z: Int, shape: Int, frame: Int, map: Int) {
        fun word(column: Int, v: Int) {
            entry0[ItemCache.OFFSETS[column] + npc * 2] = v.toByte()
            entry0[ItemCache.OFFSETS[column] + npc * 2 + 1] = (v shr 8).toByte()
        }
        word(0, x)
        word(1, y)
        entry0[ItemCache.OFFSETS[2] + npc] = z.toByte()
        word(3, shape)
        entry0[ItemCache.OFFSETS[4] + npc] = frame.toByte()
        entry0[ItemCache.OFFSETS[8] + npc] = map.toByte()
    }

    @Test
    fun `personaggi per colonne, sulla loro mappa`() {
        put(1, 9000, 12000, 16, 1, 3, 3)
        put(5, 100, 200, 0, 300, 1, 4)
        put(7, 300, 400, 8, 301, 2, 3)
        val npcData = ByteArray(8 * ItemCache.NPC_RECORD).also { it[7 * ItemCache.NPC_RECORD + 7] = 1 }
        val cache = ItemCache(entry0, npcData)
        assertEquals(3 to MapItem(x = 9000, y = 12000, z = 16, shape = 1, frame = 3, mapnum = 3, npc = 1), cache.actor(ItemCache.AVATAR))
        assertEquals(listOf(1, 301), cache.actors(3).map { it.shape })
        assertEquals(256 + 2, cache.actors(3)[1].frame)
        assertEquals(listOf(300), cache.actors(4).map { it.shape })
    }

    @Test
    fun `posti liberi, fuori dal mondo e dati corti`() {
        put(2, 0, 0, 0, 50, 0, 3)
        put(3, 10, 10, 0, 0, 0, 3)
        val cache = ItemCache(entry0)
        assertNull(cache.actor(2))
        assertNull(cache.actor(3))
        assertNull(cache.actor(256))
        assertEquals(emptyList(), cache.actors(3))
        assertNull(ItemCache(ByteArray(100)).actor(1))
    }
}
