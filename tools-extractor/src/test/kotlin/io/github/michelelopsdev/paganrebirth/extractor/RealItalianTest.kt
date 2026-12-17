package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * La scena di Devon con il foglio tradotto (docs/26, blocco 3a-2): gli script vedono l'inglese, il giocatore l'italiano.
 * Servono il gioco (u8.game.dir) e il foglio tradotto in games/u8/traduzione.csv; senza, il test non fa nulla.
 */
class RealItalianTest {
    @Test
    fun `le frasi e le risposte di Devon hanno il testo da mostrare in italiano`() {
        val game = ExtractedForTests.game ?: return
        val translation = sheetTranslation(java.io.File("../games/u8/traduzione.csv")) ?: return
        val g = GameTick(game.world(OPENING_MAP), game.stats(), game.usecode!!, source = game.worldSource)
        g.vm.translator = translation
        var bark: UiEvent.Bark? = null
        var ask: UiEvent.Ask? = null
        repeat(60 * 30) {
            if (ask != null) return@repeat
            g.step()
            while (g.vm.events.isNotEmpty()) {
                when (val e = g.vm.events.removeFirst()) {
                    is UiEvent.Bark -> {
                        bark = bark ?: e
                        g.vm.finish(e.pid, 0)
                    }
                    is UiEvent.Ask -> ask = e
                    is UiEvent.Read -> g.vm.finish(e.pid, 0)
                    else -> Unit
                }
            }
        }
        val b = assertNotNull(bark, "Devon parla")
        assertNotEquals(b.text, b.shown, "la frase si mostra tradotta")
        val q = assertNotNull(ask, "Devon fa la sua domanda")
        assertEquals(q.options.map { translation.show(it) ?: it }, q.shown, "le risposte si mostrano tradotte")
        assertTrue(q.shown.any { it != q.options[q.shown.indexOf(it)] })
        // La risposta scelta torna allo script in inglese, con il suo testo da mostrare.
        g.vm.answer(q.pid, q.options, 1, q.shown)
        repeat(30) { g.step() }
        assertEquals(0, g.vm.errors)
    }
}
