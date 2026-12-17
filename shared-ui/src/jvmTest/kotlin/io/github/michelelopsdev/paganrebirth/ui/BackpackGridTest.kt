package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Lo zaino a caselle (docs/51): caselle e posizioni, pile, posti fissi, pagine. */
class BackpackGridTest {
    private fun same(a: MapItem, b: MapItem) = a.shape == b.shape && a.frame == b.frame && a.quality == b.quality

    @Test
    fun `casella e posizione si convertono avanti e indietro`() {
        for (s in 0 until BackpackGrid.PER_PAGE * BackpackGrid.MAX_PAGES) {
            val (x, y) = BackpackGrid.spotOf(s)
            assertEquals(s, BackpackGrid.slotOf(x, y))
            assert(x in 0 until 77 && y in 0 until 39) { "dentro l'area originale: $x,$y" }
        }
        assertNull(BackpackGrid.slotOf(20, 20), "il posto delle cose appena messe non è una casella")
    }

    @Test
    fun `pile e posti fissi`() {
        val sword = MapItem(shape = 500)
        val (sx, sy) = BackpackGrid.spotOf(7)
        val things = listOf(
            1 to sword.copy(x = sx, y = sy),
            2 to MapItem(shape = BackpackGrid.POTION, frame = 1, x = 20, y = 20),
            3 to sword.copy(x = 20, y = 20),
            4 to MapItem(shape = BackpackGrid.COINS, quality = 30, x = 20, y = 20),
            5 to MapItem(shape = 600, x = sx, y = sy), // (casella già presa: va nella prima libera)
            6 to MapItem(shape = 601, x = 20, y = 20),
        )
        val piles = BackpackGrid.piles(things, ::same)
        assertEquals(
            listOf(BackpackGrid.Pile(0, listOf(4)), BackpackGrid.Pile(1, listOf(5)), BackpackGrid.Pile(2, listOf(6)), BackpackGrid.Pile(7, listOf(1, 3)), BackpackGrid.Pile(19, listOf(2))),
            piles,
        )
        assertEquals(3, BackpackGrid.freeSlot(piles))
    }

    @Test
    fun `le pagine arrivano all'ultima cosa e una in piu se sono piene`() {
        assertEquals(1, BackpackGrid.pages(emptyList()))
        val one = (0 until BackpackGrid.PER_PAGE).map { BackpackGrid.Pile(it, listOf(it)) }
        assertEquals(2, BackpackGrid.pages(one))
        assertEquals(2, BackpackGrid.pages(listOf(BackpackGrid.Pile(30, listOf(1)))))
    }
}
