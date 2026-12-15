package io.github.michelelopsdev.paganrebirth.engine.world

import io.github.michelelopsdev.paganrebirth.engine.data.ItemCache
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class StatsTest {
    @Test
    fun `i numeri si leggono e si riscrivono uguali`() {
        val data = ByteArray(Stats.NPCS * ItemCache.NPC_RECORD)
        val at = 7 * ItemCache.NPC_RECORD
        listOf(15, 12, 9, 30).forEachIndexed { k, v -> data[at + k] = v.toByte() }
        data[at + 0x0B] = 0x21
        data[at + 0x2D] = 0x34
        data[at + 0x2E] = 0x01
        data[at + 0x2F] = (0x10 or 0x40).toByte() // morto, più un bit che non usiamo
        data[at + 0x30] = 0x04 // immortale
        val stats = Stats.load(data)
        val n = stats[7]!!
        assertEquals(Npc(str = 15, dex = 12, int = 9, hp = 30, mana = 0x134, dead = true, immortal = true, alignment = 1, enemies = 2, flags = listOf(0, 0x50, 0x04)), n)
        val copy = data.copyOf()
        stats.store(copy)
        assertContentEquals(data, copy)
        stats[7] = n.copy(dead = false, hp = 300)
        stats.store(copy)
        assertEquals(0x40, copy[at + 0x2F].toInt(), "il bit sconosciuto resta")
        assertEquals(255, copy[at + 3].toInt() and 0xFF, "la vita si ferma a 255")
    }
}
