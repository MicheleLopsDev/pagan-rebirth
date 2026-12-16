package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Il menu del gioco nella vista vera (docs/21, blocco 2e-4), sulla cartella estratta games/u8/estratto (se manca,
 * questi test non fanno niente): Esc apre e chiude il libro, Esci e Alt-X chiedono prima di uscire.
 */
class MenuBookTest {
    private val folder = File("../games/u8/estratto")

    private fun view(): WorldView? {
        if (!folder.resolve("catalog.json").isFile) return null
        val opening = ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() }
        return WorldView((opening as Opening.Ready).game)
    }

    /** Un clic al centro del rettangolo [k] del menu, in pixel di una finestra 640 x 400. */
    private fun WorldView.clickTarget(k: Int) {
        val frame = render(WIDTH, HEIGHT)
        val r = menu.targets[k]
        val x = (r.x + r.width / 2) * frame.zoom + frame.offsetX + frame.zoom / 2
        val y = (r.y + r.height / 2) * frame.zoom + frame.offsetY + frame.zoom / 2
        click(x, y, false)
    }

    @Test
    fun `Esc apre il libro come l'originale, e il gioco si ferma`() {
        val v = view() ?: return
        v.escape()
        assertEquals(MenuBook.Page.MAIN, v.menu.page)
        v.render(WIDTH, HEIGHT)
        val entries = v.menu.targets
        assertEquals(MenuBook.ENTRIES, entries.size, "sei voci")
        assertTrue(entries.zipWithNext().all { (a, b) -> b.y - a.y == 14 && a.x == b.x }, "una sotto l'altra, a 14 di distanza: $entries")
        assertTrue(entries.all { it.width > 20 && it.height > 5 }, "con la grafica delle voci: $entries")
        repeat(60) { assertFalse(v.update(GameSession.TICK), "con il menu aperto il gioco è fermo") }
        // Le Opzioni (voce 4) si chiudono con Esc tornando al libro.
        v.menuNumber(4)
        assertTrue(v.panel != null && !v.menu.isOpen, "le Opzioni")
        v.escape()
        assertEquals(MenuBook.Page.MAIN, v.menu.page)
        v.escape()
        assertFalse(v.menu.isOpen, "Esc lo chiude")
    }

    @Test
    fun `Esci chiede prima di uscire`() {
        val v = view() ?: return
        var quit = false
        v.onQuit = { quit = true }
        v.escape()
        v.render(WIDTH, HEIGHT)
        v.clickTarget(MenuBook.QUIT_ENTRY)
        assertEquals(MenuBook.Page.QUIT, v.menu.page, "la voce Esci apre la domanda")
        v.render(WIDTH, HEIGHT)
        assertEquals(2, v.menu.targets.size, "Sì e No")
        v.clickTarget(1) // No: torna al libro
        assertEquals(MenuBook.Page.MAIN, v.menu.page)
        assertFalse(quit)
        v.menuNumber(6)
        v.menuYes()
        assertTrue(quit, "Sì esce")
    }

    @Test
    fun `Alt-X chiede di uscire, No torna al gioco`() {
        val v = view() ?: return
        v.askQuit()
        assertEquals(MenuBook.Page.QUIT, v.menu.page)
        v.menuNo()
        assertFalse(v.menu.isOpen, "venuta da Alt-X, No chiude tutto")
        v.askQuit()
        v.escape()
        assertFalse(v.menu.isOpen, "anche Esc")
    }

    private companion object {
        const val WIDTH = 640
        const val HEIGHT = 400
    }
}
