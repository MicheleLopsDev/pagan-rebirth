package io.github.michelelopsdev.paganrebirth.engine.data

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** La scrittura dei salvataggi nel formato dell'originale (docs/21, blocco 2e-5a): Flex, salvataggio, diario, cache. */
class SaveWritingTest {
    @Test
    fun `un Flex costruito si rilegge con le stesse voci`() {
        val bytes = FlexArchive.build(null, listOf(bytesOf(1, 2), null, ByteArray(0), bytesOf(7)))
        val flex = FlexArchive(bytes)
        assertEquals(4, flex.entryCount)
        assertContentEquals(bytesOf(1, 2), flex.entry(0))
        assertNull(flex.entry(1))
        assertNull(flex.entry(2))
        assertContentEquals(bytesOf(7), flex.entry(3))
        assertEquals(0x1A, bytes[0].toInt())
        // Con la sua intestazione si riscrive uguale.
        assertContentEquals(bytes, FlexArchive.build(flex.header(), (0 until 4).map(flex::entry)))
    }

    @Test
    fun `un salvataggio si riscrive e si rilegge uguale`() {
        val save = SaveGame.parse(SaveGame.parse(bytesOfSave()).toBytes())
        assertEquals(setOf("AVATAR.DAT", "NONFIXED.DAT"), save.names)
        val changed = save.with("nonfixed.dat", bytesOf(5)).withExtra(listOf("clock" to "42", "map" to "3"))
        val again = SaveGame.parse(changed.toBytes())
        assertContentEquals(bytesOf(5), again["NONFIXED.DAT"])
        assertContentEquals(bytesOf(9), again["AVATAR.DAT"])
        assertEquals("42", again.extra("clock"))
        assertEquals("3", again.extra("map"))
        assertNull(again.extra("version"))
        assertContentEquals(bytesOf(1, 2, 3), save["NONFIXED.DAT"]) // (quello di partenza non cambia)
    }

    @Test
    fun `le descrizioni del diario stanno nel loro posto`() {
        val header = SaveHeader.put(SaveHeader.put(null, 1, "Tenebrae, il molo"), 3, "Davanti al palazzo")
        assertEquals(SaveHeader.SLOT_SIZE * SaveHeader.SLOTS, header.size)
        assertEquals("Tenebrae, il molo", SaveHeader.describe(header, 1))
        assertEquals("Davanti al palazzo", SaveHeader.describe(header, 3))
        assertEquals("", SaveHeader.describe(header, 2))
        val long = SaveHeader.put(header, 1, "x".repeat(200))
        assertEquals(SaveHeader.SLOT_SIZE - 1, SaveHeader.describe(long, 1).length)
        assertEquals("Davanti al palazzo", SaveHeader.describe(long, 3))
    }

    @Test
    fun `personaggi e cose portate si scrivono e si rileggono dalla cache`() {
        val cache = ByteArray(ItemCache.OFFSETS[9] + ItemCache.OFFSETS[1])
        ItemCacheEdit.storeActor(cache, 1, 3, MapItem(x = 1000, y = 2000, z = 16, shape = 1, frame = 300, flags = 0x2000, npcnum = 1))
        val (map, avatar) = ItemCache(cache).actor(1)!!
        assertEquals(3, map)
        assertEquals(MapItem(x = 1000, y = 2000, z = 16, shape = 1, frame = 300 and 0xFF, flags = 0x2000, npcnum = 1, mapnum = 3, npc = 1), avatar)
        ItemCacheEdit.storeItem(cache, 300, 1, MapItem(x = 20, y = 30, shape = 529, flags = ItemFlag.CONTAINED or ItemFlag.EQUIPPED))
        val carried = ItemCache(cache).contents().single()
        assertEquals(300, carried.id)
        assertEquals(1, carried.parent)
        assertEquals(20 to 30, carried.item.x to carried.item.y)
        assertFalse(ItemCacheEdit.slotFree(cache, 300))
        ItemCacheEdit.clearItem(cache, 300)
        assertTrue(ItemCacheEdit.slotFree(cache, 300))
        assertTrue(ItemCache(cache).contents().isEmpty())
    }

    @Test
    fun `le liste della zona e quelle libere`() {
        val cache = ByteArray(ItemCache.OFFSETS[9] + ItemCache.OFFSETS[1])
        val area = ByteArray(2 * 8203)
        ItemCacheEdit.storeObject(cache, 256, MapItem(x = 600, y = 700, shape = 10), 0)
        ItemCacheEdit.storeObject(cache, 257, MapItem(x = 610, y = 710, shape = 11), 256)
        val heads = IntArray(64 * 64).also { it[1 * 64 + 1] = 257 }
        ItemCacheEdit.storeArea(area, 3, 1, 1, heads)
        assertEquals(listOf(257, 256), ItemCacheEdit.heldObjects(cache, area))
        assertEquals(listOf(11, 10), CachedArea.parse(cache, area)!!.items.map { it.shape })
        ItemCacheEdit.storeFreeLists(cache, area)
        assertEquals(258, area.readUInt16(2 * 8199)) // (il primo posto libero dopo i due tenuti)
        assertEquals(ItemCacheEdit.OBJECTS - 1, area.readUInt16(2 * 8201))
        assertEquals(1, area.readUInt16(2 * 8200)) // (tutti i personaggi sono liberi)
        assertTrue(ItemCacheEdit.inGlobWindow(5, 5, 2, 2))
        assertFalse(ItemCacheEdit.inGlobWindow(9, 1, 2, 2))
    }

    private fun bytesOfSave(): ByteArray {
        fun le32(v: Int) = bytesOf(v and 0xFF, (v shr 8) and 0xFF, 0, 0)
        val files = listOf("NONFIXED.DAT" to bytesOf(1, 2, 3), "AVATAR.DAT" to bytesOf(9))
        return "Ultima 8 SaveGame File.".encodeToByteArray() + bytesOf(0, files.size, 0) +
            files.fold(ByteArray(0)) { all, (name, data) ->
                val n = name.encodeToByteArray() + bytesOf(0)
                all + le32(n.size) + n + le32(data.size) + data
            }
    }
}
