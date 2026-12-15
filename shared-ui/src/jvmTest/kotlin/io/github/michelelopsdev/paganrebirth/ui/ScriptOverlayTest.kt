package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.render.ScreenRect
import kotlin.test.Test
import kotlin.test.assertEquals

class ScriptOverlayTest {
    @Test
    fun `i colori delle frasi vanno con chi parla`() {
        assertEquals(6, ScriptOverlay.speechFont(1), "l'Avatar in rosso")
        assertEquals(6, ScriptOverlay.speechFont(ScriptOverlay.GUARDIAN))
        assertEquals(7, ScriptOverlay.speechFont(2), "Devon in verde")
        assertEquals(0, ScriptOverlay.speechFont(3))
        assertEquals(5, ScriptOverlay.speechFont(4))
        assertEquals(8, ScriptOverlay.speechFont(300), "le cose in giallo")
    }

    @Test
    fun `la frase va sopra chi parla, lontano dalle altre`() {
        val speaker = ScreenRect(100, 100, 20, 40)
        // Sopra la testa: il centro più vicino al punto (110, 100) senza coprire chi parla.
        val at = ScriptOverlay.placeBark(110, 100, speaker, 40, 10, 320, 200, emptyList())
        assertEquals(88 to 88, at)
        // Con quel posto già preso, la seconda frase va altrove senza toccarla.
        val taken = listOf(ScreenRect(at.first, at.second, 40, 10))
        val second = ScriptOverlay.placeBark(110, 100, speaker, 40, 10, 320, 200, taken)
        assertEquals(false, ScreenRect(second.first, second.second, 40, 10).overlaps(taken[0]))
    }

    @Test
    fun `le risposte stanno sotto il centro, lontano dal bordo`() {
        assertEquals(125, ScriptOverlay.low(20, 200))
        assertEquals(108, ScriptOverlay.low(80, 200), "un pannello alto sale per non uscire dal fondo")
        assertEquals(0, ScriptOverlay.low(300, 200))
    }
}
