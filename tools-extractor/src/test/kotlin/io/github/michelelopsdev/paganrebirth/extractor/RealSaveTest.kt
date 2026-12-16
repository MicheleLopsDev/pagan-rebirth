package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.sha256Hex
import io.github.michelelopsdev.paganrebirth.engine.data.SaveGame
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.OpeningRunner
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.root
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * I salvataggi sul gioco vero (docs/21, blocco 2e-5a): dopo la prova dell'Avatar il salvataggio è uguale byte per byte
 * a quello del fork, e riletto dà lo stesso mondo e gli stessi numeri; anche una partita appena cominciata si salva e si
 * rilegge uguale. Senza u8.game.dir i test non fanno nulla.
 */
class RealSaveTest {
    @Test
    fun `dopo la prova Avatar il salvataggio e uguale al fork e si rilegge uguale`() {
        val game = ExtractedForTests.game ?: return
        val world = game.world(OPENING_MAP)
        var save: SaveGame? = null
        var tick: GameTick? = null
        OpeningRunner.run(world, game.stats(), game.usecode!!, OpeningRunner.AVATAR_TICKS, newGame = false, input = OpeningRunner::scriptAt, source = game.worldSource, finished = {
            tick = it
            save = game.saveWriter.save(game.save!!, it)
        })
        val bytes = assertNotNull(save).toBytes()
        assertEquals(FORK_SAVE_AVATAR_SHA256, sha256Hex(bytes))
        val reloaded = game.withSave(bytes)
        assertEquals(emptyList(), differences(world, reloaded.world(OPENING_MAP), game::animates))
        assertEquals(emptyList(), differences(assertNotNull(tick).stats, reloaded.stats()))
        assertEquals("${tick!!.clock}", reloaded.save!!.extra("clock"))
        assertEquals(OPENING_MAP, reloaded.avatar()?.first)
    }

    @Test
    fun `una partita appena cominciata si salva e si rilegge uguale`() {
        val game = ExtractedForTests.game ?: return
        val world = game.world(OPENING_MAP)
        val tick = GameTick(world, game.stats(), game.usecode!!) // (la partita nuova veste l'Avatar subito)
        val bytes = game.saveWriter.save(game.save!!, tick).toBytes()
        val again = game.withSave(bytes)
        assertEquals(emptyList(), differences(world, again.world(OPENING_MAP), game::animates))
        // L'Avatar vestito porta le sue cose anche nel mondo riletto.
        val carried = again.world(OPENING_MAP).let { w -> (0 until w.size).map(w::id).count { it != World.AVATAR && w.get(it) != null && w.root(it) == World.AVATAR } }
        assertTrue(carried > 0)
    }
}
