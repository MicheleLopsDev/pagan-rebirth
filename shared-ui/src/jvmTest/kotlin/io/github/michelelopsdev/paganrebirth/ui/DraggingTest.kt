package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.game.canPickUp
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.container
import io.github.michelelopsdev.paganrebirth.engine.world.contents
import io.github.michelelopsdev.paganrebirth.engine.world.holds
import io.github.michelelopsdev.paganrebirth.engine.world.root
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Trascinare le cose con il mouse nel gioco vero (docs/23, blocco 2g-4a), sulla cartella estratta games/u8/estratto
 * (se manca, questi test non fanno niente): dalla pentola all'Avatar, dallo zaino al pavimento, una cosa fissa rifiutata.
 */
class DraggingTest {
    private val folder = File("../games/u8/estratto")

    private fun view(): WorldView? {
        if (!folder.resolve("catalog.json").isFile || !folder.resolve("original/GUMPAGE.DAT").isFile) return null
        val game = (ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() } as Opening.Ready).game
        return WorldView(game).also { it.playOpening() }
    }

    private fun WorldView.run(seconds: Float) = repeat((seconds * 30).toInt()) { update(GameSession.TICK) }

    private fun WorldView.playOpening() {
        var seconds = 0
        while (!asking && seconds < 60) {
            run(1f)
            seconds++
        }
        assertTrue(answer(1))
        run(40f)
    }

    private fun WorldView.windowPoint(p: Pair<Int, Int>): Pair<Float, Float> {
        val frame = render(WIDTH, HEIGHT)
        return p.first * frame.zoom + frame.offsetX + frame.zoom / 2 to p.second * frame.zoom + frame.offsetY + frame.zoom / 2
    }

    private fun WorldView.points(): List<Pair<Int, Int>> {
        val frame = render(WIDTH, HEIGHT)
        return (0 until frame.buffer.height).flatMap { y -> (0 until frame.buffer.width).map { x -> x to y } }
    }

    /** Un punto del buffer dove si vede [id] sulla mappa, fuori dalle finestre. */
    private fun WorldView.onMap(id: Int): Pair<Int, Int> = points().first { (x, y) -> session.windowHit(x, y) == null && mapThingAt(x, y) == id }

    private fun WorldView.inWindow(id: Int): Pair<Int, Int> = points().first { (x, y) -> session.windowHit(x, y) == GumpWindows.Hit.Item(id) }

    /** Trascina con il tasto sinistro dal punto [from] al punto [to] del buffer. */
    private fun WorldView.drag(from: Pair<Int, Int>, to: Pair<Int, Int>): Boolean {
        val (x0, y0) = windowPoint(from)
        val (x1, y1) = windowPoint(to)
        val took = grab(x0, y0)
        if (took) {
            dragBy((x1 - x0) / 2, (y1 - y0) / 2)
            dragBy((x1 - x0) / 2, (y1 - y0) / 2)
            render(WIDTH, HEIGHT) // (dove andrebbe, mentre la si porta)
            release()
        }
        return took
    }

    @Test
    fun `dalla pentola all Avatar e dallo zaino al pavimento`() {
        val view = view() ?: return
        val w = view.session.world
        val windows = assertNotNull(view.session.windows)
        val a = w.get(AVATAR)!!
        val chest = w.area(a.x, a.y, 400).first { it >= 256 && w.holds(it) && w.contents(it).isNotEmpty() && w.get(it)!!.npc == 0 }
        val (cx, cy) = view.onMap(chest)
        val (x, y) = view.windowPoint(cx to cy)
        view.click(x, y, double = true)
        view.run(1f)
        assertTrue(chest in windows.items())
        val inside = w.contents(chest).first { windows.itemRect(w, it) != null }
        // Sulla figura dell'Avatar: indossata o nello zaino.
        assertTrue(view.drag(view.inWindow(inside), view.onMap(AVATAR)))
        assertNull(view.carried)
        assertEquals(AVATAR, w.root(inside), "${w.container(inside)}")
        // Dallo zaino al pavimento accanto all'Avatar.
        val pack = w.contents(AVATAR).first { w.holds(it) }
        if (w.container(inside) != pack) return // (indossata: la prova dello zaino non serve)
        view.session.closeWindow(chest)
        val feet = view.onMap(AVATAR)
        val (fx, fy) = view.windowPoint(feet)
        view.click(fx, fy, double = true)
        view.run(1f)
        val doll = view.inWindow(pack)
        view.click(view.windowPoint(doll).first, view.windowPoint(doll).second, double = true)
        view.run(1f)
        assertTrue(pack in windows.items())
        val floor = view.points().filter { (px, py) -> view.session.windowHit(px, py) == null && view.mapThingAt(px, py)?.let { it != AVATAR && it != chest } == true }
            .minBy { (px, py) -> kotlin.math.abs(px - feet.first - 30) + kotlin.math.abs(py - feet.second - 10) }
        assertTrue(view.drag(view.inWindow(inside), floor))
        assertNull(w.container(inside), "sul pavimento")
        assertEquals(0, view.session.game!!.vm.errors, view.session.game!!.vm.lastError)
    }

    @Test
    fun `una cosa che non si sposta resta dov e e lo dice`() {
        val view = view() ?: return
        val g = view.session.game!!
        val w = view.session.world
        val a = w.get(AVATAR)!!
        val fixed = w.area(a.x, a.y, 300).filter { it >= 256 && g.canPickUp(it) == "You can't move that." }
            .firstNotNullOf { id -> runCatching { id to view.onMap(id) }.getOrNull() }
        val was = w.get(fixed.first)
        assertTrue(view.grab(view.windowPoint(fixed.second).first, view.windowPoint(fixed.second).second))
        assertNull(view.carried)
        view.release()
        assertEquals(was, w.get(fixed.first))
        assertTrue(view.session.overlay.showingNotice, "l'avviso in alto")
    }

    private companion object {
        const val WIDTH = 640
        const val HEIGHT = 400
    }
}
