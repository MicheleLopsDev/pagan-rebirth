package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.data.AnimDat
import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.WeaponOverlays
import io.github.michelelopsdev.paganrebirth.engine.game.AvatarInput
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.inCombat
import io.github.michelelopsdev.paganrebirth.engine.world.addInside
import io.github.michelelopsdev.paganrebirth.engine.world.overlay
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * L'arma impugnata disegnata sopra l'Avatar in guardia (docs/24, blocco 2h-5a), sul gioco vero nella mappa 3.
 * Senza u8.game.dir i test non fanno nulla.
 */
class RealWieldTest {
    /** Un file del gioco, cercato senza badare a maiuscole e minuscole. */
    private fun read(path: String): ByteArray = path.split('/').fold(File(System.getProperty("u8.game.dir"))) { parent, name ->
        parent.listFiles()?.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: File(parent, name)
    }.readBytes()

    /**
     * La partita con l'Avatar che impugna una spada nuova (541), con WPNOVLAY.DAT letto dal gioco (l'estrazione dei
     * test non scrive weapon-overlay.json) e le shape delle impugnature del fork.
     */
    private fun armed(): GameTick? {
        val game = ExtractedForTests.game ?: return null
        val g = GameTick(game.world(OPENING_MAP), game.stats(), game.usecode!!, newGame = false, source = game.worldSource)
        g.overlays = WeaponOverlays(FlexArchive(read("STATIC/WPNOVLAY.DAT")), AnimDat(read("STATIC/ANIM.DAT")))
        g.world.addInside(MapItem(shape = SWORD, flags = ItemFlag.EQUIPPED, quality = 1), AVATAR)
        repeat(3) { g.step() }
        return g
    }

    @Test
    fun `in guardia l'arma si vede, a riposo no`() {
        val g = armed() ?: return
        assertNull(g.world.overlay(AVATAR))
        g.step(AvatarInput(combat = true))
        repeat(30) { g.step() }
        assertTrue(g.world.inCombat(AVATAR))
        val o = assertNotNull(g.world.overlay(AVATAR))
        assertEquals(243, o.shape) // (la spada disegnata)
    }

    @Test
    fun `riposta l'arma non si vede piu`() {
        val g = armed() ?: return
        g.step(AvatarInput(combat = true))
        repeat(30) { g.step() }
        g.step(AvatarInput(combat = true))
        repeat(30) { g.step() }
        assertFalse(g.world.inCombat(AVATAR))
        assertNull(g.world.overlay(AVATAR))
    }

    private companion object {
        const val SWORD = 541
    }
}
