package io.github.michelelopsdev.paganrebirth.engine.data

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class MapReaderTest {
    // Shape 1 contenitore (famiglia 6), shape 2 uovo di glob (famiglia 3), shape 3 generica.
    private val typeFlags = TypeFlags(ByteArray(8) + bytesOf(0, 0x60, 0, 0, 0, 0, 0, 0) + bytesOf(0, 0x30, 0, 0, 0, 0, 0, 0) + ByteArray(8))

    private fun records(vararg items: MapItem) = items.fold(ByteArray(0)) { all, item -> all + item.toRecord() }

    @Test
    fun `un record si legge e si riscrive uguale`() {
        val record = bytesOf(0x34, 0x12, 0x78, 0x56, 48, 0xEB, 0x01, 2, 0x82, 0, 17, 0, 0x23, 5, 0xCD, 0xAB)
        val item = MapItem.read(record, 0)
        assertEquals(MapItem(0x1234, 0x5678, 48, 491, 2, 0x82, 17, 0x23, 5, 0xABCD), item)
        assertContentEquals(record, item.toRecord())
    }

    @Test
    fun `le coordinate fuori dal formato si fermano ai limiti`() {
        val back = MapItem.read(MapItem(x = 70_000, y = -5, z = 300).toRecord(), 0)
        assertEquals(Triple(0xFFFF, 0, 255), Triple(back.x, back.y, back.z))
    }

    @Test
    fun `un record a metà in fondo si ignora`() {
        assertEquals(1, MapReader.records(records(MapItem(shape = 3)) + ByteArray(7)).size)
    }

    @Test
    fun `il contenuto dei contenitori, anche annidati, non è sulla mappa`() {
        val all = MapReader.records(
            records(
                MapItem(x = 100, shape = 1), // contenitore sulla mappa
                MapItem(x = 1, shape = 3), // dentro
                MapItem(x = 1, shape = 1), // contenitore dentro
                MapItem(x = 2, shape = 3), // dentro quello dentro
                MapItem(x = 1, shape = 3), // di nuovo nel primo
                MapItem(x = 200, shape = 3), // sulla mappa
            ),
        )
        assertEquals(listOf(100, 200), MapReader.onMap(all, typeFlags).map { it.x })
    }

    @Test
    fun `un uovo di glob è preceduto dagli oggetti del glob`() {
        val glob = bytesOf(2, 0, 3, 4, 8, 3, 0, 7, 0, 0, 0, 3, 0, 0)
        val globs = Globs(FlexArchive(flexOf(null, glob)))
        val egg = MapItem(x = 1000, y = 2000, z = 16, shape = 2, quality = 1)
        val items = MapReader.fixed(records(egg), globs, typeFlags)
        assertEquals(3, items.size)
        assertEquals(MapItem(x = 512 + 7, y = 1536 + 9, z = 24, shape = 3, frame = 7, flags = MapReader.GLOB_FLAGS), items[0])
        assertEquals(MapItem(x = 513, y = 1537, z = 16, shape = 3, flags = MapReader.GLOB_FLAGS), items[1])
        assertEquals(egg, items[2])
    }

    @Test
    fun `un glob che non esiste non aggiunge nulla`() {
        val egg = MapItem(shape = 2, quality = 99)
        assertEquals(listOf(egg), MapReader.fixed(egg.toRecord(), Globs(FlexArchive(flexOf())), typeFlags))
    }

    @Test
    fun `un glob dice più oggetti di quanti ne contiene`() {
        assertEquals(1, Globs(FlexArchive(flexOf(bytesOf(5, 0, 1, 1, 1, 3, 0, 0))))[0].size)
    }

    @Test
    fun `byte a caso non fanno cadere i lettori della mappa`() {
        val random = Random(16)
        repeat(300) {
            val bytes = random.nextBytes(random.nextInt(0, 400))
            MapReader.fixed(bytes, Globs(FlexArchive(flexOf(bytes))), typeFlags)
        }
    }
}
