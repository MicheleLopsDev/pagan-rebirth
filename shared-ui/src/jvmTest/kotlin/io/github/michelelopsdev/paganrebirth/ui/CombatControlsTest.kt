package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** I comandi del combattimento (docs/24, blocco 2h-5b, scelta 3.3.1 B), senza finestra. */
class CombatControlsTest {
    /** I comandi con il puntatore a ([x], [y]) di una vista 320 x 200 (l'Avatar è al centro, 14 più in giù). */
    private fun controls(x: Int, y: Int) = Controls().also { it.pointAt(x, y, 320, 200) }

    @Test
    fun `doppio clic destro sull'Avatar estrae l'arma, C anche`() {
        val c = controls(160, 114)
        assertFalse(c.rightPress(1000, inCombat = false))
        assertTrue(c.rightPress(1200, inCombat = false))
        assertTrue(c.input().combat)
        assertFalse(c.input().combat, "chiesto una volta sola")
        c.toggleCombat()
        assertTrue(c.input().combat)
        // Troppo lenti: due pressioni, non un doppio clic.
        assertFalse(c.rightPress(3000, false))
        assertFalse(c.rightPress(3000 + Controls.DOUBLE_CLICK_MS, false))
    }

    @Test
    fun `in guardia il sinistro para tenuto e il doppio clic colpisce`() {
        val c = controls(250, 114) // a destra: l'Avatar guarda a est (1)
        c.combatLeftPress(1000, avatarDir = 1, blocking = false)
        assertTrue(c.input(1, false).block)
        c.leftRelease()
        assertFalse(c.input(1, false).block)
        c.combatLeftPress(1100, 1, false)
        val hit = c.input(1, false)
        assertTrue(hit.attack)
        assertNull(hit.face)
    }

    @Test
    fun `col puntatore da un'altra parte si gira invece di parare o calciare`() {
        val c = controls(70, 114) // a sinistra (ovest, 5), l'Avatar guarda a est
        c.combatLeftPress(1000, avatarDir = 1, blocking = false)
        val turn = c.input(1, false)
        assertEquals(5, turn.face)
        assertFalse(turn.block)
        c.leftRelease()
        assertFalse(c.rightPress(2000, inCombat = true))
        assertTrue(c.rightPress(2100, inCombat = true))
        val kick = c.input(1, false)
        assertFalse(kick.kick)
        assertEquals(5, kick.face)
        // I tasti valgono verso dove guarda, dovunque sia il puntatore.
        c.kick()
        c.attack()
        c.blockKey = true
        val keys = c.input(1, false)
        assertTrue(keys.kick && keys.attack && keys.block)
        assertNull(keys.face)
    }

    @Test
    fun `il destro sull'Avatar aspetta un doppio clic prima di camminare`() {
        val c = controls(160, 114)
        c.rightPress(1000, inCombat = false)
        c.moveButton = true
        repeat(Controls.WALK_WAIT_TICKS - 1) { assertNull(c.input().dir) }
        assertEquals(Controls.facing(Controls.aim(160, 114, 320, 200).first), c.input().dir)
    }

    @Test
    fun `il puntatore e rosso in guardia`() {
        assertEquals(25 + 3, Controls.pointerFrame(3, Reach.LONG, combat = true))
        assertEquals(2 * 8 + 3, Controls.pointerFrame(3, Reach.LONG, combat = false))
    }

    @Test
    fun `la scheda Tasti sta nelle sue colonne`() {
        val folder = File("../games/u8/estratto").takeIf { it.isDirectory } ?: return
        val game = (ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() } as Opening.Ready).game
        val font = game.font(0, ::decodePng) ?: return
        // (Sei schede in 314 pixel: ognuna 50, con un po' di margine.)
        for (t in OptionsPanel.TABS) assertTrue(font.width(t) <= 46, "\"$t\" è largo ${font.width(t)}")
        for ((k, does) in (OptionsPanel.KEYS + OptionsPanel.PAD_KEYS).filter { it.first.isNotEmpty() }) {
            assertTrue(font.width(k) <= 104, "\"$k\" è largo ${font.width(k)}")
            assertTrue(font.width(does) <= 200, "\"$does\" è largo ${font.width(does)}")
        }
        for ((_, title) in OptionsPanel.PAD_KEYS.filter { it.first.isEmpty() }) {
            assertTrue(font.width(title) <= 300, "\"$title\" è largo ${font.width(title)}")
        }
    }
}
