package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Il pannello delle Opzioni (docs/23, blocco 2g-5d): schede, righe, valori che cambiano, chiusura che torna al libro. */
class OptionsPanelTest {

    @Test
    fun `schede e righe si scelgono e i valori girano`() {
        val p = OptionsPanel { null }
        assertEquals(OptionsPanel.Setting.ZOOM, p.settings.first())
        p.turn(1)
        assertEquals(OptionsPanel.Setting.MUSIC, p.settings.first())
        p.step(1)
        assertEquals(OptionsPanel.Out.Change(OptionsPanel.Setting.VOLUME, -1, false), p.change(-1, false))
        p.turn(-2)
        assertEquals(OptionsPanel.PAD_TAB, p.tab, "indietro in giro: il pad")
        assertNull(p.change(1, true), "i tasti del pad non si cambiano")
        p.turn(-1)
        assertEquals(OptionsPanel.KEYS_TAB, p.tab, "i tasti")
        assertNull(p.change(1, true), "i tasti non si cambiano")
    }

    @Test
    fun `dal libro alle Opzioni e ritorno, con i valori che cambiano`() {
        val folder = File("../games/u8/estratto")
        if (!folder.resolve("catalog.json").isFile) return
        val game = (ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() } as Opening.Ready).game
        val view = WorldView(game)
        view.escape()
        view.menuNumber(4)
        val panel = assertNotNull(view.panel, "voce 4: le Opzioni")
        assertTrue(!view.menu.isOpen)
        view.render(640, 400)
        panel.turn(1)
        panel.step(1)
        view.panelOut(panel.change(-1, false))
        assertEquals(0.95f, view.options.volume, 0.001f)
        view.panelOut(panel.change(1, true))
        assertEquals(1f, view.options.volume, 0.001f)
        view.panelOut(panel.change(1, true))
        assertEquals(0f, view.options.volume, 0.001f, "Invio oltre la fine ricomincia")
        view.changeSetting(OptionsPanel.Setting.BRIGHTNESS, 3, false)
        assertEquals(1.3f, view.options.gamma, 0.001f)
        view.changeSetting(OptionsPanel.Setting.CLIMBING, 1, true)
        assertEquals(false, view.session.game!!.world.classic)
        view.render(640, 400)
        // Un clic fuori dal pannello lo chiude e torna al libro.
        view.click(1f, 1f, double = false)
        assertNull(view.panel)
        assertTrue(view.menu.isOpen)
        view.escape()
        view.openOptions()
        assertNotNull(view.panel, "F1 dal gioco")
        view.escape()
        assertNull(view.panel)
        assertTrue(!view.menu.isOpen, "aperte dal gioco, tornano al gioco")
    }
}
