package io.github.michelelopsdev.paganrebirth.engine.usecode

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Le dissolvenze e lo schermo capovolto, come i test del fork (fade.rs). */
class FadeTest {
    @Test
    fun `va a nero e torna, e il lampo aspetta la dissolvenza`() {
        val f = Fade()
        assertTrue(f.start(f.matrix, Fade.solid(0, 0, 0, 0), 2, Fade.PRIORITY_FADE))
        repeat(3) { f.tick() }
        assertContentEquals(IntArray(12), f.matrix)
        f.start(Fade.solid(0, 0, 0, 0), f.settled(), 2, Fade.PRIORITY_FADE)
        assertFalse(f.start(Fade.IDENTITY, Fade.IDENTITY, 2, Fade.PRIORITY_LIGHTNING), "il lampo aspetta una dissolvenza")
        repeat(3) { f.tick() }
        assertContentEquals(Fade.IDENTITY, f.matrix)
    }

    @Test
    fun `le tinte sono quelle del fork`() {
        assertContentEquals(intArrayOf(0x2C0, 0x100, 0x40, 0x180, 0xC0, 0x300, 0x40, 0x180, 0xC0, 0x100, 0x240, 0x180), Fade.transform(3))
        assertContentEquals(intArrayOf(-0x300, -0x400, -0x100, 0, -0x300, -0x400, -0x100, 0, -0x300, -0x400, -0x100, 0).also {
            it[0] += 0x1000
            it[5] += 0x1000
            it[10] += 0x1000
        }, Fade.transform(5))
        assertContentEquals(Fade.IDENTITY, Fade.transform(0))
        assertContentEquals(intArrayOf(0x800, 0, 0, 0x800, 0, 0x800, 0, 0x800, 0, 0, 0x800, 0x800), Fade.solid(255, 255, 255, 255))
    }

    @Test
    fun `la tempesta leggera e quella di PaganRebuild, e l'opzione vale subito`() {
        // (I numeri di STORM_SOFT calcolati nel container con palette.rs del riferimento.)
        assertContentEquals(intArrayOf(1285, 219, 54, 0, 175, 1430, 58, 0, 196, 263, 1410, 48), Fade.transform(Fade.STORM_SOFT))
        val f = Fade()
        assertEquals(3, f.shown(3), "di serie come l'originale")
        f.restyle(1)
        assertEquals(Fade.STORM_SOFT, f.shown(3))
        assertEquals(4, f.shown(4), "le altre tinte restano")
        assertContentEquals(Fade.IDENTITY, f.matrix, "senza pioggia non cambia niente")
        f.transform = Fade.RAIN
        f.restyle(2)
        assertEquals(0, f.shown(3))
        assertContentEquals(Fade.IDENTITY, f.matrix, "nessuna tempesta: colori normali")
        f.restyle(0)
        assertContentEquals(Fade.transform(3), f.matrix, "durante la pioggia vale subito")
        assertEquals(Fade.RAIN, f.transform, "resta segnata la tinta chiesta")
    }

    @Test
    fun `lo schermo si capovolge in 60 tick e torna dritto`() {
        val inv = Inverter()
        inv.toggle(turning = false)
        var ticks = 0
        while (!inv.tick()) ticks++
        assertEquals(0x8000, inv.state)
        assertEquals(59, ticks, "30 passi, uno ogni due tick")
        assertEquals(9, Inverter.row(0x8000, 0, 10))
        assertEquals(3, Inverter.row(0, 3, 10))
        inv.toggle(turning = false)
        while (!inv.tick()) Unit
        assertEquals(0, inv.state, "dopo 0x10000 è di nuovo dritto")
    }
}
