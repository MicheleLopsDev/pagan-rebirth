package io.github.michelelopsdev.paganrebirth.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** La scelta delle cose coi tasti (docs/49): il giro intorno all'Avatar, la memoria, le finestre. */
class ThingPickerTest {
    private val angles = mapOf(10 to 0.5f, 20 to 2f, 30 to 4f, 40 to 5.5f)

    @Test
    fun `il giro va in senso orario e torna all'inizio, prima la migliore`() {
        val p = ThingPicker()
        val near = listOf(30, 10, 20, 40) // (la migliore è la 30)
        assertEquals(30, p.pick(1, near, angles::getValue, 0 to 0))
        assertEquals(40, p.pick(1, near, angles::getValue, 0 to 0))
        assertEquals(10, p.pick(1, near, angles::getValue, 0 to 0))
        assertEquals(40, p.pick(-1, near, angles::getValue, 0 to 0))
    }

    @Test
    fun `la scelta si perde fuori portata e riparte da dove era`() {
        val p = ThingPicker()
        p.pick(1, listOf(20, 10), angles::getValue, 0 to 0)
        assertEquals(20, p.picked)
        p.keep(listOf(10, 30))
        assertNull(p.picked)
        // (Fermo nello stesso posto: la 20 non c'è più, si riparte dopo il suo angolo.)
        assertEquals(30, p.pick(1, listOf(10, 30, 40), angles::getValue, 0 to 0))
    }

    @Test
    fun `nelle finestre si scorrono le cose una dopo l'altra`() {
        val p = ThingPicker()
        assertEquals(5, p.pickInWindows(1, listOf(5, 6, 7)))
        assertTrue(p.inWindow)
        assertEquals(6, p.pickInWindows(1, listOf(5, 6, 7)))
        assertEquals(5, p.pickInWindows(-1, listOf(5, 6, 7)))
        assertEquals(7, p.pickInWindows(-1, listOf(5, 6, 7)))
        p.keep(listOf(5))
        assertNull(p.picked)
    }
}
