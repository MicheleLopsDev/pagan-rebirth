package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.game.load
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.contents
import io.github.michelelopsdev.paganrebirth.engine.world.holds
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Le finestre dei contenitori e la paperdoll con il gioco vero (docs/23, blocco 2g-3a), sulla cartella estratta
 * games/u8/estratto (se manca, questi test non fanno niente). Si clicca come il giocatore, in pixel della finestra.
 */
class GumpWindowsTest {
    private val folder = File("../games/u8/estratto")

    private fun game(): ExtractedGame? {
        if (!folder.resolve("catalog.json").isFile || !folder.resolve("original/GUMPAGE.DAT").isFile) return null
        return (ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() } as Opening.Ready).game
    }

    private fun WorldView.run(seconds: Float) = repeat((seconds * 30).toInt()) { update(GameSession.TICK) }

    /** La scena di Devon fino alla fine (la domanda chiusa con "Goodbye."). */
    private fun WorldView.playOpening() {
        var seconds = 0
        while (!asking && seconds < 60) {
            run(1f)
            seconds++
        }
        assertTrue(answer(1))
        run(40f)
    }

    /** Il punto della finestra 640 x 400 dove cade il pixel ([bx], [by]) del buffer. */
    private fun WorldView.windowPoint(bx: Int, by: Int): Pair<Float, Float> {
        val frame = render(WIDTH, HEIGHT)
        return bx * frame.zoom + frame.offsetX + frame.zoom / 2 to by * frame.zoom + frame.offsetY + frame.zoom / 2
    }

    /** Clicca sulla cosa [id] sulla mappa. */
    private fun WorldView.clickOnMap(id: Int, double: Boolean) {
        render(WIDTH, HEIGHT)
        val view = camera.view(WIDTH, HEIGHT)
        val r = assertNotNull(session.rectOf(id))
        // (Un pixel della cosa che il clic prende davvero.)
        val (bx, by) = (r.y until r.bottom).flatMap { y -> (r.x until r.right).map { x -> x to y } }
            .sortedBy { (x, y) -> kotlin.math.abs(x - r.x - r.width / 2) + kotlin.math.abs(y - r.y - r.height / 2) }
            .first { (x, y) -> session.windowHit(x - view.x, y - view.y) == null }
        val (x, y) = windowPoint(bx - view.x, by - view.y)
        click(x, y, double)
    }

    /** Un punto del buffer dove le finestre danno [hit]. */
    private fun WorldView.pointOf(hit: GumpWindows.Hit): Pair<Int, Int> {
        val frame = render(WIDTH, HEIGHT)
        return (0 until frame.buffer.height).flatMap { y -> (0 until frame.buffer.width).map { x -> x to y } }
            .first { (x, y) -> session.windowHit(x, y) == hit }
    }

    private fun WorldView.clickAt(p: Pair<Int, Int>, double: Boolean) {
        val (x, y) = windowPoint(p.first, p.second)
        click(x, y, double)
    }

    @Test
    fun `il baule si apre in una finestra e si richiude con un doppio clic sulla cornice`() {
        val game = game() ?: return
        val view = WorldView(game)
        view.playOpening()
        val w = view.session.world
        val windows = assertNotNull(view.session.windows)
        val a = w.get(AVATAR)!!
        val chest = w.area(a.x, a.y, 400).first { it >= 256 && w.holds(it) && w.contents(it).isNotEmpty() && w.get(it)!!.npc == 0 }
        view.clickOnMap(chest, double = true)
        view.run(1f)
        assertTrue(chest in windows.items(), "la finestra del baule $chest è aperta")
        assertTrue(w.get(chest)!!.flags and ItemFlag.GUMP_OPEN != 0)
        // Dentro, un clic guarda la cosa (il suo nome sopra di lei).
        val inside = w.contents(chest).first { windows.itemRect(w, it) != null }
        view.clickAt(view.pointOf(GumpWindows.Hit.Item(inside)), double = false)
        view.run(0.5f)
        assertTrue(!view.session.overlay.isEmpty, "guardare $inside dice qualcosa")
        view.run(10f)
        // Doppio clic sulla cornice: si usa il baule, che si richiude.
        view.clickAt(view.pointOf(GumpWindows.Hit.Window(windows.items().indexOf(chest))), double = true)
        view.run(1f)
        assertTrue(chest !in windows.items(), "il baule si è richiuso")
        assertEquals(0, w.get(chest)!!.flags and ItemFlag.GUMP_OPEN)
        assertEquals(0, view.session.game!!.vm.errors, view.session.game!!.vm.lastError)
    }

    @Test
    fun `doppio clic sull Avatar apre la paperdoll e dallo zaino la sua finestra accanto`() {
        val game = game() ?: return
        val view = WorldView(game)
        view.playOpening()
        val w = view.session.world
        val windows = assertNotNull(view.session.windows)
        view.clickOnMap(AVATAR, double = true)
        view.run(1f)
        assertTrue(AVATAR in windows.items(), "la paperdoll è aperta")
        val pack = w.contents(AVATAR).first { w.holds(it) }
        // La figura fa da zaino: un doppio clic lo apre.
        view.clickAt(view.pointOf(GumpWindows.Hit.Item(pack)), double = true)
        view.run(1f)
        assertTrue(pack in windows.items(), "lo zaino $pack è aperto")
        val doll = assertNotNull(windows.windowAt(AVATAR))
        assertNotEquals(doll, windows.windowAt(pack), "lo zaino si apre accanto alla paperdoll")
        assertEquals(0, view.session.game!!.vm.errors, view.session.game!!.vm.lastError)
    }

    @Test
    fun `il bottone delle statistiche mostra vita e mana e le finestre si spostano col mouse`() {
        val game = game() ?: return
        val view = WorldView(game)
        view.playOpening()
        val windows = assertNotNull(view.session.windows)
        val g = view.session.game!!
        view.clickOnMap(AVATAR, double = true)
        view.run(1f)
        assertTrue(AVATAR in windows.items())
        // I numeri della paperdoll: quelli dell'Avatar, con il peso che porta.
        val stats = assertNotNull(view.session.paperdollStats(AVATAR))
        assertEquals(g.stats[AVATAR]!!.str, stats.str)
        assertEquals(g.load().first, stats.weight)
        assertTrue(stats.armour >= 0)
        // Il bottone: un punto della paperdoll dove lo è.
        val index = windows.items().indexOf(AVATAR)
        val frame = view.render(WIDTH, HEIGHT)
        val button = (0 until frame.buffer.height).flatMap { y -> (0 until frame.buffer.width).map { x -> x to y } }
            .first { (x, y) -> windows.onStatsButton(index, x, y) && view.session.windowHit(x, y) == GumpWindows.Hit.Window(index) }
        view.clickAt(button, double = false)
        assertNotNull(windows.gauge, "l'indicatore si vede")
        // La paperdoll si sposta trascinandola dalla cornice.
        val before = assertNotNull(windows.windowAt(AVATAR))
        val corner = view.pointOf(GumpWindows.Hit.Window(windows.items().indexOf(AVATAR)))
        val (wx, wy) = view.windowPoint(corner.first, corner.second)
        assertTrue(view.grab(wx, wy))
        assertTrue(view.dragBy(40 * frame.zoom, 20 * frame.zoom))
        view.release()
        assertEquals(before.first + 40 to before.second + 20, windows.windowAt(AVATAR))
        // Chiusa la paperdoll, un doppio clic sull'indicatore lo chiude e la riapre.
        assertTrue(view.session.closeWindow(AVATAR))
        view.clickAt(view.pointOf(GumpWindows.Hit.Gauge), double = true)
        view.run(1f)
        assertEquals(null, windows.gauge)
        assertTrue(AVATAR in windows.items(), "la paperdoll si è riaperta")
        assertEquals(0, g.vm.errors, g.vm.lastError)
    }

    @Test
    fun `una finestra chiusa si riapre dove era e la mappa nuova tiene solo i posti dell Avatar`() {
        val game = game() ?: return
        val world = game.world(3)
        val windows = GumpWindows(game.typeFlags, { game.gump(it, ::decodePng) }, { game.spriteSheet(it, ::decodePng) }, game::gumpArea)
        val pack = world.contents(AVATAR).first { world.holds(it) }
        val chest = world.objects().first { it >= 256 && world.holds(it) && world.contents(it).isNotEmpty() && world.get(it)!!.npc == 0 }
        windows.open(world, pack, 10, 640, 400)
        windows.open(world, chest, 9, 640, 400)
        windows.moveBy(pack, 100, 50)
        windows.moveBy(chest, -60, -40)
        val p = windows.windowAt(pack)
        val c = windows.windowAt(chest)
        assertTrue(windows.close(pack) && windows.close(chest))
        windows.open(world, chest, 9, 640, 400)
        windows.open(world, pack, 10, 640, 400)
        assertEquals(p to c, windows.windowAt(pack) to windows.windowAt(chest))
        windows.newMap()
        windows.open(world, pack, 10, 640, 400)
        windows.open(world, chest, 9, 640, 400)
        assertEquals(p, windows.windowAt(pack), "lo zaino dell'Avatar tiene il posto")
        assertNotEquals(c, windows.windowAt(chest), "il baule di una mappa nuova si apre da capo")
    }

    private companion object {
        const val WIDTH = 640
        const val HEIGHT = 400
    }
}
