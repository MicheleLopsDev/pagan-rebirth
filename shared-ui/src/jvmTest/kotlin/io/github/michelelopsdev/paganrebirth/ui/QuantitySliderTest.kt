package io.github.michelelopsdev.paganrebirth.ui

import kotlin.test.Test
import kotlin.test.assertEquals

/** La barra della quantità senza grafica (docs/23, blocco 2g-4b): passi, limiti, la domanda di uno script. */
class QuantitySliderTest {

    @Test
    fun `la barra di uno script va a passi dentro i limiti`() {
        val s = QuantitySlider.forScript(5, 2, 10, 3)
        assertEquals(2, s.amount)
        assertEquals(QuantitySlider.Dest.Script(5), s.dest)
        s.step(1)
        assertEquals(5, s.amount)
        repeat(3) { s.step(1) }
        assertEquals(10, s.amount, "non oltre il massimo")
        s.toMin()
        assertEquals(2, s.amount)
    }

    @Test
    fun `la barra di un mucchio parte da tutti`() {
        val s = QuantitySlider.forPile(300, 40, QuantitySlider.Dest.Stow)
        assertEquals(40, s.amount)
        s.step(-1)
        assertEquals(39, s.amount)
        s.toMin()
        s.step(-1)
        assertEquals(0, s.amount, "non sotto zero")
        s.toMax()
        assertEquals(40, s.amount)
    }
}
