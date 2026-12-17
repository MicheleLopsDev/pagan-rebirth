package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.ScreenRect
import io.github.michelelopsdev.paganrebirth.engine.usecode.Host
import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent
import io.github.michelelopsdev.paganrebirth.engine.usecode.Usecode
import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeVm
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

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

    private val vm = UsecodeVm(Usecode(FlexArchive(ByteArray(0x80))), object : Host {
        override fun item(id: Int) = null
        override fun typeflag(shape: Int) = ByteArray(8)
    })

    /** Una frase corta (dura circa 3 secondi ai tempi dell'originale) con il ritmo [pace]. */
    private fun barking(pace: Int) = ScriptOverlay({ null }, { null }).also {
        it.pace = pace
        it.push(UiEvent.Bark(7, 300, "Ciao"))
    }

    @Test
    fun `il ritmo delle frasi allunga il tempo o aspetta un tasto`() {
        val normal = barking(1)
        normal.expire(vm, 3.1f)
        assertFalse(normal.barking, "ai tempi dell'originale dopo 3 secondi la frase e finita")

        val slow = barking(2)
        slow.expire(vm, 3.1f)
        assertTrue(slow.barking, "lenta dura il doppio")
        slow.expire(vm, 3.1f)
        assertFalse(slow.barking)

        val waiting = barking(0)
        waiting.expire(vm, 100f)
        assertTrue(waiting.barking, "a tasto non scade")
        waiting.skipBarks(vm)
        assertFalse(waiting.barking, "Invio la passa")
    }

    @Test
    fun `dietro la frase c'e il riquadro scuro, se l'opzione e accesa`() {
        for (shaded in listOf(true, false)) {
            val overlay = barking(1).also { it.shaded = shaded }
            val target = FrameBuffer(320, 200).also { it.argb.fill(0xFFFFFFFF.toInt()) }
            overlay.draw(target) { ScreenRect(150, 120, 20, 40) }
            val dark = target.argb.count { it != 0xFFFFFFFF.toInt() }
            if (shaded) assertTrue(dark > 0, "pixel scuri intorno alla frase") else assertEquals(0, dark)
        }
    }
}
