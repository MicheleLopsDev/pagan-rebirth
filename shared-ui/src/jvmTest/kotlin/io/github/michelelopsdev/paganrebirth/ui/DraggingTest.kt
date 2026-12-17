package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFamily
import io.github.michelelopsdev.paganrebirth.engine.game.canPickUp
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.addInside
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

    private var extracted: ExtractedGame? = null

    private fun view(): WorldView? {
        if (!folder.resolve("catalog.json").isFile || !folder.resolve("original/GUMPAGE.DAT").isFile) return null
        val game = (ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() } as Opening.Ready).game
        extracted = game
        // (Senza la minimappa, docs/43: i punti del mondo che le prove cercano possono stare sotto di lei.)
        return WorldView(game).also { it.changeOptions(it.options.copy(minimap = false)); it.playOpening() }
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
    fun `un mucchio dallo zaino al pavimento chiede quanti`() {
        val view = view() ?: return
        val game = extracted!!
        val w = view.session.world
        val windows = assertNotNull(view.session.windows)
        val pack = w.contents(AVATAR).first { w.holds(it) }
        val coin = (0 until 1024).first { game.typeFlags[it].family == ShapeFamily.QUANTITY && game.typeFlags[it].weight > 0 }
        val pile = w.addInside(MapItem(shape = coin, quality = 10), pack)
        // La paperdoll e lo zaino aperti (i piedi dell'Avatar prima: le finestre lo coprono).
        val feet = view.points().filter { (px, py) -> view.mapThingAt(px, py) == AVATAR }.maxBy { it.second }
        val (fx, fy) = view.windowPoint(view.onMap(AVATAR))
        view.click(fx, fy, double = true)
        view.run(1f)
        val doll = view.inWindow(pack)
        view.click(view.windowPoint(doll).first, view.windowPoint(doll).second, double = true)
        view.run(1f)
        assertTrue(pack in windows.items())
        val floor = view.points().filter { (px, py) -> view.session.windowHit(px, py) == null && view.mapThingAt(px, py)?.let { it != AVATAR } == true }
            .minBy { (px, py) -> kotlin.math.abs(px - feet.first - 30) + kotlin.math.abs(py - feet.second) }
        assertTrue(view.drag(view.inWindow(pile), floor))
        // La barra chiede quanti (all'inizio tutti), e il gioco è fermo.
        val slider = assertNotNull(view.slider)
        assertEquals(10, slider.amount)
        assertTrue(!view.update(1f), "gioco fermo")
        // Tre volte "meno" con il bottone, poi OK.
        val frame = view.render(WIDTH, HEIGHT)
        val window = game.gump(QuantitySlider.WINDOW, ::decodePng)!!.frames[0]
        val atX = (frame.buffer.width - window.width) / 2
        val atY = (frame.buffer.height - window.height) / 2
        val less = view.windowPoint(atX + 36 + 2 to atY + QuantitySlider.KNOB_Y + 2)
        repeat(3) {
            assertTrue(view.press(less.first, less.second))
            view.release()
        }
        assertEquals(7, slider.amount)
        val ok = view.windowPoint(atX + 158 + 2 to atY + QuantitySlider.KNOB_Y + 2)
        assertTrue(view.press(ok.first, ok.second))
        assertNull(view.slider)
        assertEquals(3, w.get(pile)!!.quality, "nello zaino ne restano 3")
        val part = w.area(w.get(AVATAR)!!.x, w.get(AVATAR)!!.y, 400).first { w.get(it)!!.shape == coin && w.container(it) == null }
        assertEquals(7, w.get(part)!!.quality, "per terra 7")
        assertEquals(0, view.session.game!!.vm.errors, view.session.game!!.vm.lastError)
    }

    @Test
    fun `una cosa che non si sposta resta dov e senza avvisi`() {
        val view = view() ?: return
        val g = view.session.game!!
        val w = view.session.world
        val a = w.get(AVATAR)!!
        val fixed = w.area(a.x, a.y, 300).filter { it >= 256 && g.canPickUp(it) == "You can't move that." }
            .firstNotNullOf { id -> runCatching { id to view.onMap(id) }.getOrNull() }
        val was = w.get(fixed.first)
        view.grab(view.windowPoint(fixed.second).first, view.windowPoint(fixed.second).second)
        assertNull(view.carried)
        view.release()
        assertEquals(was, w.get(fixed.first))
        assertTrue(!view.session.overlay.showingNotice, "nessun avviso: si stava solo guardando (docs/35)")
    }

    private companion object {
        const val WIDTH = 640
        const val HEIGHT = 400
    }
}
