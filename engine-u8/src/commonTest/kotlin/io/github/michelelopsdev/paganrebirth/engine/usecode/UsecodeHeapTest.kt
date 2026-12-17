package io.github.michelelopsdev.paganrebirth.engine.usecode

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class UsecodeHeapTest {
    @Test
    fun stringListsDedupeAndRemoveByText() {
        val h = UsecodeHeap()
        fun s(t: String) = bytes16(h.newString(t))
        val y = h.newList(2, s("a") + s("b"))
        val x = h.newList(2, s("a") + s("c"))
        h.append(y, x, strings = true)
        assertEquals(listOf("a", "b", "c"), h.stringList(y))
        h.removeAll(y, h.newList(2, s("b")), strings = true)
        assertEquals(listOf("a", "c"), h.stringList(y))
        h.freeList(y, strings = true)
        assertEquals(0 to 0, h.counts())
    }

    @Test
    fun handlesAreNeverZeroAndConcatFreesTheSecond() {
        val h = UsecodeHeap()
        val a = h.newString("Ava")
        val b = h.newString("tar")
        assertNotEquals(0, a)
        h.concat(a, b)
        assertEquals("Avatar", h.string(a))
        assertEquals(1 to 0, h.counts())
        assertTrue(h.stringsEqual(a, h.newString("Avatar")))
        assertEquals(0 to 0, h.counts())
    }

    @Test
    fun containsConsumesTheList() {
        val h = UsecodeHeap()
        val l = h.newList(2, bytes16(7) + bytes16(9))
        assertTrue(h.contains(l, bytes16(9), strings = false))
        assertEquals(0 to 0, h.counts())
        assertFalse(h.contains(h.newList(2, bytes16(7)), bytes16(8), strings = false))
    }

    @Test
    fun translatedStringsKeepBothSides() {
        val h = UsecodeHeap()
        val five = h.newString("5")
        h.concat(five, h.newString(" coins.", " monete."))
        assertEquals("5 coins.", h.string(five))
        assertEquals("5 monete.", h.shownString(five), "unire unisce anche il testo da mostrare")
        val copy = h.dupString(five)
        assertEquals("5 monete.", h.shownString(copy))
        // Due inglesi diversi con la stessa traduzione restano diversi per gli script.
        assertFalse(h.stringsEqual(h.newString("Goodbye. ", "Addio. "), h.newString("Farewell. ", "Addio. ")))
        val list = h.newList(2, bytes16(h.newString("Goodbye. ", "Addio. ")) + bytes16(h.newString("bye")))
        assertEquals(listOf("Goodbye. ", "bye"), h.stringList(list))
        assertEquals(listOf("Addio. ", "bye"), h.shownList(list), "senza traduzione si mostra l'inglese")
        h.freeString(five)
        assertEquals("", h.shownString(five), "liberata, anche il testo da mostrare va via")
    }
}
