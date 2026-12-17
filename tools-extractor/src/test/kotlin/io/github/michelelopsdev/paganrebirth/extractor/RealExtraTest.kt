package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.game.Extra
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.Recovery
import io.github.michelelopsdev.paganrebirth.engine.game.applyExtra
import io.github.michelelopsdev.paganrebirth.engine.game.extra
import io.github.michelelopsdev.paganrebirth.engine.world.Target
import io.github.michelelopsdev.paganrebirth.engine.world.inCombat
import io.github.michelelopsdev.paganrebirth.engine.world.restoreTarget
import io.github.michelelopsdev.paganrebirth.engine.world.target
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Il file accanto al salvataggio (docs/25, blocco 2i-4), sul gioco vero. Senza u8.game.dir i test non fanno nulla. */
class RealExtraTest {
    private fun open(): GameTick? {
        val game = ExtractedForTests.game ?: return null
        return GameTick(game.world(OPENING_MAP), game.stats(), game.usecode!!, newGame = false, source = game.worldSource)
    }

    @Test
    fun `il file tiene quello che il salvataggio non puo, solo per il suo salvataggio`() {
        val g = open() ?: return
        g.extraSetup()
        val text = g.extra(42)
        assertTrue(text.startsWith("open-ultima8 1\nsave 000000000000002a\ngrowth 5 7 1\nrecovery 100 33\n"), text)
        assertTrue("restored hasHeart 9" in text, "le righe del fork restano")
        val h = open()!!
        assertFalse(h.applyExtra(text, 43), "non per un altro salvataggio")
        assertContentEquals(intArrayOf(0, 0, 0), h.growthNow())
        assertTrue(h.applyExtra(text, 42))
        assertContentEquals(intArrayOf(5, 7, 1), h.growthNow())
        assertEquals(100 to 33, h.recovery.ticks to h.recovery.hunger)
        assertEquals(Target(1, 1), h.world.target(g.someone()))
        assertTrue(h.world.inCombat(g.someone()))
        assertEquals(text, h.extra(42), "riscritto uguale")
    }

    @Test
    fun `l impronta e quella FNV-1a del fork`() {
        assertEquals("cbf29ce484222325", Extra.hex(Extra.fingerprint(ByteArray(0))))
        assertEquals("af63dc4c8601ec8c", Extra.hex(Extra.fingerprint("a".encodeToByteArray())))
    }

    private fun GameTick.extraSetup() {
        val text = "open-ultima8 1\nsave 000000000000002a\ngrowth 5 7 1\nrecovery 100 33\nrestored hasHeart 9\n"
        applyExtra(text, 42)
        world.restoreTarget(someone(), Target(1, 1))
        recovery = Recovery(100, 33)
    }

    /** Una persona che c'è sulla mappa. */
    private fun GameTick.someone(): Int = (2 until 256).first { world.get(it) != null }

    private fun GameTick.growthNow(): IntArray = extra(0).lines().first { it.startsWith("growth") }.split(" ").drop(1).map { it.toInt() }.toIntArray()
}
