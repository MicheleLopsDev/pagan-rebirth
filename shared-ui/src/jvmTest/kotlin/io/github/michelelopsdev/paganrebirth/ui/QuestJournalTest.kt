package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.holds
import io.github.michelelopsdev.paganrebirth.engine.game.knowsFlag
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Il diario delle missioni (docs/53) sul gioco vero, con la cartella estratta games/u8/estratto (se manca, non fa
 * niente): i nomi delle condizioni, le condizioni, il testo del libro, l'annuncio, il tasto.
 */
class QuestJournalTest {
    private val folder = File("../games/u8/estratto")

    private fun view(): WorldView? {
        if (!folder.resolve("catalog.json").isFile) return null
        val game = (ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() } as Opening.Ready).game
        return WorldView(game).also { it.render(640, 400) }
    }

    private fun GameTick.set(name: String, v: Int) {
        val g = vm.usecode.globals.first { it.name == name }
        vm.globals.setBits(g.offset, g.size, v)
    }

    private val names = Regex("[A-Za-z][A-Za-z0-9]*")

    @Test
    fun `ogni nome delle condizioni e una variabile del gioco`() {
        val g = view()?.session?.game ?: return
        for (q in QUESTS) for (c in q.stages.map { it.whenCond } + q.done) {
            for (term in c.split('|', '&').map { it.trim().removePrefix("!").trim() }.filter { it.isNotEmpty() }) {
                if (term.startsWith("has:") || term.startsWith("dead:")) continue
                val name = names.find(term)!!.value
                assertTrue(g.knowsFlag(name), "variabile sconosciuta $name in $c")
            }
        }
        assertEquals(74, QUESTS.sumOf { it.stages.size })
    }

    @Test
    fun `condizioni testo e annuncio`() {
        val view = view() ?: return
        val g = view.session.game ?: return
        g.set("devonMet", 0)
        g.set("toranDead", 0)
        assertFalse(g.holds("devonMet"))
        assertTrue(g.holds("!devonMet"))
        assertTrue(g.holds("devonMet | !toranDead"))
        assertTrue(g.holds("acolyteKilled=0"))
        assertFalse(g.holds(""))
        val journal = QuestJournal()
        assertEquals("Ancora nessuna voce.", journal.text(g, italian = true))
        // (La prima volta le voci si notano in silenzio; poi una nuova si annuncia.)
        g.set("devonMet", 1)
        assertTrue(g.holds("devonMet & !toranDead"))
        var said: String? = null
        repeat(60) { said = said ?: journal.step(g, italian = true, busy = false) }
        assertEquals("Diario: Arrivo a Pagan", said)
        g.set("toranDead", 1)
        assertNull(journal.step(g, italian = true, busy = true), "a scena in corso no")
        var later: String? = null
        repeat(60) { later = later ?: journal.step(g, italian = true, busy = false) }
        assertEquals("Diario: Arrivo a Pagan", later)
        val text = journal.text(g, italian = true)
        assertTrue(text.startsWith("ARRIVO A PAGAN\n\nMi sono svegliato"), text)
        assertTrue("- Completata -" in text, text)
        assertTrue("LA VIA DI CASA" in text)
        assertTrue(journal.text(g, italian = false).startsWith("ARRIVAL IN PAGAN"))
    }

    @Test
    fun `il tasto apre il diario nel libro`() {
        val view = view() ?: return
        var seconds = 0
        while (!view.asking && seconds < 60) {
            repeat(30) { view.update(GameSession.TICK) }
            seconds++
        }
        assertTrue(view.answer(1))
        repeat(1200) { view.update(GameSession.TICK) }
        assertTrue(view.openJournal())
        assertTrue(view.session.overlay.blocking, "il libro è aperto")
        System.getenv("PAGAN_SHOT")?.let { shot ->
            val b = view.render(640, 400).buffer
            val img = java.awt.image.BufferedImage(b.width * 2, b.height * 2, java.awt.image.BufferedImage.TYPE_INT_RGB)
            for (y in 0 until b.height * 2) for (x in 0 until b.width * 2) img.setRGB(x, y, b.argb[(y / 2) * b.width + x / 2])
            javax.imageio.ImageIO.write(img, "png", File(shot))
        }
        view.changeOptions(view.options.copy(questJournal = false))
        view.closeAll()
        assertFalse(view.openJournal(), "senza l'opzione il tasto non fa niente")
    }
}
