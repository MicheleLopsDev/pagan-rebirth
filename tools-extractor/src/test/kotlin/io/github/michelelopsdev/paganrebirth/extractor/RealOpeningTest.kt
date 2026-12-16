package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.sha256Hex
import io.github.michelelopsdev.paganrebirth.engine.game.GameCamera
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.OpeningRunner
import io.github.michelelopsdev.paganrebirth.engine.game.WorldAt
import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** L'inizio della partita nuova sulla mappa 3 vera. Senza u8.game.dir i test non fanno nulla. */
class RealOpeningTest {
    @Test
    fun `l'inizio della partita fa le stesse cose del fork`() {
        val game = ExtractedForTests.game ?: return
        val trace = StringBuilder()
        val report = OpeningRunner.run(game.world(OPENING_MAP), game.stats(), game.usecode!!, source = game.worldSource) { trace.append(it).append('\n') }
        assertEquals(listOf(0, 1), listOf(report.errors, report.asks), "nessun errore, la domanda di Devon")
        assertTrue(report.barks >= 2, "Devon saluta e parla")
        assertEquals(FORK_OPENING_TRACE_SHA256, sha256Hex(trace.toString().encodeToByteArray()), "la traccia del fork")
    }

    @Test
    fun `la scena iniziale tiene fermo l'Avatar finche Devon non fa la sua domanda`() {
        val game = ExtractedForTests.game ?: return
        val tick = GameTick(game.world(OPENING_MAP), game.stats(), game.usecode!!)
        var asked: UiEvent.Ask? = null
        while (asked == null && tick.tick < 900) {
            tick.step()
            assertTrue(tick.vm.stasis, "fermo durante la scena (tick ${tick.tick})")
            while (tick.vm.events.isNotEmpty()) when (val e = tick.vm.events.removeFirst()) {
                is UiEvent.Bark -> tick.vm.finish(e.pid, 0)
                is UiEvent.Ask -> asked = e
                else -> Unit
            }
        }
        val ask = asked ?: error("Devon non ha fatto la domanda")
        assertEquals(2, ask.item, "è Devon che chiede")
        assertEquals(2, tick.camera.following(), "la telecamera segue Devon mentre parla")
    }

    @Test
    fun `la telecamera segue l'Avatar e scivola in 25 tick`() {
        val game = ExtractedForTests.game ?: return
        val world = game.world(OPENING_MAP)
        val camera = GameCamera()
        val av = world.get(AVATAR)!!
        assertEquals(WorldAt(av.x - GameCamera.BACK, av.y - GameCamera.BACK, av.z + GameCamera.EYE), camera.focus(world))
        val to = WorldAt(av.x + 100, av.y, av.z)
        assertNull(camera.scrollTo(world, 7, to))
        val arrived = (1..GameCamera.SCROLL_TICKS).map { camera.tick(world) }
        assertEquals(List(GameCamera.SCROLL_TICKS - 1) { null } + 7, arrived)
        assertEquals(to, camera.focus(world))
        assertEquals(null, camera.following())
        camera.reset()
        assertEquals(AVATAR, camera.following())
    }
}
