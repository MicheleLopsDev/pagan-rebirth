package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.game.receiveHit
import io.github.michelelopsdev.paganrebirth.engine.usecode.Request
import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent
import io.github.michelelopsdev.paganrebirth.engine.world.Dmg
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Il mirino, la morte dell'Avatar con la lapide e il filmato finale nella finestra (docs/25, blocco 2i-6a), sul gioco
 * vero in games/u8/estratto (se manca, i test non fanno niente).
 */
class TargetAndDeathTest {
    private val folder = File("../games/u8/estratto")

    private fun view(): WorldView? {
        if (!folder.resolve("catalog.json").isFile) return null
        val opening = ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() }
        return WorldView((opening as Opening.Ready).game)
    }

    private fun WorldView.run(seconds: Float) = repeat((seconds * 30).toInt()) { update(GameSession.TICK) }

    /** Lascia passare il tempo finché [done] (al massimo [seconds] secondi); restituisce se è successo. */
    private fun WorldView.until(seconds: Int, done: () -> Boolean): Boolean {
        repeat(seconds * 30) {
            if (done()) return true
            update(GameSession.TICK)
        }
        return done()
    }

    /** Il punto della finestra 640 x 400 al centro dello sprite della cosa [id]. */
    private fun WorldView.pointOn(id: Int): Pair<Float, Float> {
        val frame = render(WIDTH, HEIGHT)
        val view = camera.view(WIDTH, HEIGHT)
        val r = assertNotNull(session.rectOf(id))
        val x = (r.x + r.width / 2 - view.x) * frame.zoom + frame.offsetX + frame.zoom / 2
        val y = (r.y + r.height / 2 - view.y) * frame.zoom + frame.offsetY + frame.zoom / 2
        return x to y
    }

    /** La partita senza la scena iniziale: l'Avatar libero di muoversi. */
    private fun WorldView.free() {
        val g = assertNotNull(session.game)
        g.vm.stasis = false
        until(5) { false }
    }

    @Test
    fun `Grant Peace chiede il bersaglio col mirino, un clic sceglie e Esc rinuncia`() {
        val view = view() ?: return
        view.free()
        val g = view.session.game!!
        g.vm.requests += Request.GrantPeace
        assertTrue(view.until(10) { view.session.targeting != null }, "il gioco chiede il bersaglio")
        assertEquals(WorldView.TARGET_POINTER, view.pointerFrame(), "il puntatore del mirino")
        val (x, y) = view.pointOn(AVATAR)
        assertTrue(view.click(x, y, double = false))
        assertNull(view.session.targeting, "scelto")
        view.run(3f)
        g.vm.requests += Request.GrantPeace
        assertTrue(view.until(10) { view.session.targeting != null })
        view.escape()
        assertNull(view.session.targeting, "rinuncia")
        assertFalse(view.menu.isOpen, "Esc col mirino non apre il menu")
    }

    @Test
    fun `l Avatar muore, poi la lapide che va via con un tasto, poi il menu che resta`() {
        val view = view() ?: return
        view.free()
        val g = view.session.game!!
        // (Più colpi: l'Avatar può avere "resiste alla morte" una volta.)
        repeat(3) { if (!g.avatarDead) g.receiveHit(AVATAR, 0, 0, 999, Dmg.NORMAL) }
        view.run(1f)
        assertTrue(g.avatarDead, "morto")
        assertTrue(view.session.death != GameSession.Death.ALIVE)
        assertTrue(view.until(30) { view.tombstone }, "la lapide dopo la pausa")
        assertFalse(view.click(WIDTH / 2f, HEIGHT / 2f, false), "un clic non la toglie")
        assertTrue(view.tombstone)
        view.closeTombstone()
        view.run(0.1f)
        assertTrue(view.menu.isOpen, "il menu")
        view.escape()
        view.run(0.1f)
        assertTrue(view.menu.isOpen, "resta aperto")
    }

    @Test
    fun `alla fine del gioco parte il filmato finale, poi il menu`() {
        val view = view() ?: return
        view.free()
        view.session.game!!.vm.events.addLast(UiEvent.Endgame)
        view.run(0.1f)
        assertNotNull(view.film, "il filmato finale")
        view.skipShow()
        assertTrue(view.menu.isOpen)
    }

    companion object {
        const val WIDTH = 640
        const val HEIGHT = 400
    }
}
