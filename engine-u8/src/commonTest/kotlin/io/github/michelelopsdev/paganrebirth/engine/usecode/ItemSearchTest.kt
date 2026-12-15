package io.github.michelelopsdev.paganrebirth.engine.usecode

import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ItemSearchTest {
    private class TestHost(val items: Map<Int, MapItem> = emptyMap(), val inside: Map<Int, List<Int>> = emptyMap()) : Host {
        override fun item(id: Int) = items[id]
        override fun typeflag(shape: Int) = ByteArray(8)
        override fun container(id: Int) = inside.entries.firstOrNull { id in it.value }?.key
        override fun contents(container: Int) = inside[container].orEmpty()
        override fun searchArea(x: Int, y: Int, range: Int, recurse: Boolean) = listOf(x, y, range)
    }

    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    @Test
    fun searchScriptsReadAsScummvmDoes() {
        val it = MapItem(shape = 124, frame = 2, quality = 7, npc = 3, flags = 0x401)
        fun yes(s: String) = ItemSearch.matches(s.encodeToByteArray(), it, TestHost())
        // Il "Run Pyros" del menu dei trucchi: shape 0x7C e fotogramma 2.
        assertTrue(yes("%|\u0000@=%\u0002\u0000`=&$"))
        assertFalse(yes("%|\u0000@=%\u0003\u0000`=&$"), "un altro fotogramma")
        assertTrue(yes("%\u0003\u0000#=$"), "# e' il numero del personaggio")
        assertTrue(yes("%\u0001\u0004?=$"), "? le flag")
        assertTrue(yes("%\u0007\u0000*=$"))
        assertTrue(yes("C\u0001\u0000|\u0000\u0009\u0000$"), "C: una di tre shape")
        assertFalse(yes("B\u0001\u0000\u0009\u0000$"))
        assertTrue(yes("b\u0005\u0000\u0002\u0000$"), "b: uno di due fotogrammi")
        assertTrue(ItemSearch.matches(bytes(1, '$'.code), it, TestHost()))
        assertFalse(ItemSearch.matches(bytes(0, '$'.code), it, TestHost()))
    }

    @Test
    fun candidatesFollowTheSearchType() {
        val host = TestHost(
            items = mapOf(10 to MapItem(x = 100, y = 200)),
            inside = mapOf(10 to listOf(11, 12), 11 to listOf(13)),
        )
        assertEquals(listOf(100, 200, 64), ItemSearch.candidates(host, 2, 13, 64), "la zona parte dal contenitore piu' esterno")
        assertEquals(listOf(11, 12), ItemSearch.candidates(host, 4, 0, 10))
        assertEquals(listOf(11, 13, 12), ItemSearch.candidates(host, 5, 0, 10))
        assertEquals(emptyList(), ItemSearch.candidates(host, 9, 0, 10))
        assertEquals(52, ItemSearch.frameSize(2))
    }
}
