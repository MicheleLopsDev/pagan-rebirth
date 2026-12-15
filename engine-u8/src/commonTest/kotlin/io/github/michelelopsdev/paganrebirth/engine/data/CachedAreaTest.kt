package io.github.michelelopsdev.paganrebirth.engine.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CachedAreaTest {
    private val entry0 = ByteArray(ItemCache.OFFSETS[9] + ItemCache.OFFSETS[1])
    private val entry1 = ByteArray(2 * (4101 + 4096))

    private fun word(bytes: ByteArray, at: Int, v: Int) {
        bytes[at] = v.toByte()
        bytes[at + 1] = (v shr 8).toByte()
    }

    /** L'oggetto numero [o] nella voce 0, seguito da [next] nella catena. */
    private fun put(o: Int, item: MapItem, next: Int) {
        val off = ItemCache.OFFSETS
        word(entry0, off[0] + o * 2, item.x)
        word(entry0, off[1] + o * 2, item.y)
        entry0[off[2] + o] = item.z.toByte()
        word(entry0, off[3] + o * 2, item.shape)
        entry0[off[4] + o] = item.frame.toByte()
        word(entry0, off[5] + o * 2, item.flags)
        word(entry0, off[9] + o * 2, next)
    }

    // Blocco tenuto: (0, 0), cioè x e y sotto 512. Dentro: A (fisso, uguale), C (nuovo, con la flag della memoria).
    private val a = MapItem(x = 10, y = 10, shape = 5)
    private val b = MapItem(x = 20, y = 20, shape = 6)
    private val c = MapItem(x = 30, y = 30, shape = 7)
    private val area = run {
        word(entry1, 0, 3)
        word(entry1, 2 * (5 + CachedArea.chunkOf(0, 0)), 300)
        put(300, a, 301)
        put(301, c.copy(flags = CachedArea.IN_CACHE or 0x20), 1)
        put(1, MapItem(x = 15, y = 15, shape = 1), 0)
        CachedArea.parse(entry0, entry1)!!
    }

    @Test
    fun `la zona dalle due voci, senza personaggi e senza la flag della memoria`() {
        assertEquals(3, area.map)
        assertEquals(setOf(0), area.chunks)
        assertEquals(listOf(a, c.copy(flags = 0x20)), area.items)
    }

    @Test
    fun `nella zona valgono gli oggetti in memoria`() {
        val outside = MapItem(x = 2000, y = 2000, shape = 8)
        val movedAway = MapItem(x = 40, y = 40, shape = 9)
        val (fixed, movable) = area.merge(
            plain = listOf(a, b, outside),
            fixed = listOf(a, b, outside),
            movable = listOf(movedAway, outside.copy(shape = 10)),
            animates = { false },
        )
        // B non è più in memoria: è cambiato e sparisce; A resta fisso; fuori dalla zona non cambia niente.
        assertEquals(listOf(a, outside), fixed)
        assertEquals(listOf(outside.copy(shape = 10), c.copy(flags = 0x20)), movable)
    }

    @Test
    fun `lo scenario animato si confronta senza fotogramma`() {
        val saved = a.copy(frame = 3)
        val zone = CachedArea(3, setOf(0), listOf(saved, saved))
        val (fixed, movable) = zone.merge(listOf(a), listOf(a), emptyList(), animates = { it == a.shape })
        assertEquals(listOf(a), fixed)
        assertEquals(emptyList(), movable)
    }

    @Test
    fun `voci corte o zona vuota`() {
        assertNull(CachedArea.parse(ByteArray(10), entry1))
        assertNull(CachedArea.parse(ByteArray(ItemCache.OFFSETS[9] + ItemCache.OFFSETS[1]), ByteArray(2 * (4101 + 4096))))
    }
}
