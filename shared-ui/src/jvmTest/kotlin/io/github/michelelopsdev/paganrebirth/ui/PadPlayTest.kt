package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.game.backpack
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Il pad nel gioco (docs/27) con un lettore finto, sul gioco vero in games/u8/estratto (se manca, i test non fanno
 * niente).
 */
class PadPlayTest {
    private val folder = File("../games/u8/estratto")

    /** Un pad finto: i tasti da premere e lasciare alla prossima lettura, e i suoi stick. */
    private class FakePad : PadReader {
        val queued = mutableListOf<Raw>()
        var left = Stick.STILL
        var right = Stick.STILL
        override fun poll(followed: Int?): Pair<List<Pair<Int, Raw>>, List<Stick>?> {
            val raw = queued.map { 0 to it }
            queued.clear()
            return raw to listOf(left, right).takeIf { followed == 0 || raw.isNotEmpty() }
        }
    }

    private fun view(pad: FakePad): WorldView? {
        if (!folder.resolve("catalog.json").isFile) return null
        val opening = ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() }
        return WorldView((opening as Opening.Ready).game, pads = { pad })
    }

    private var now = 0L

    /** Un'immagine: il pad letto, poi un tick. */
    private fun WorldView.frame() {
        now += 33
        padInput.poll(now, focused = true)
        update(GameSession.TICK)
    }

    private fun WorldView.run(seconds: Float) = repeat((seconds * 30).toInt()) { frame() }

    private fun WorldView.until(seconds: Int, done: () -> Boolean): Boolean {
        repeat(seconds * 30) {
            if (done()) return true
            frame()
        }
        return done()
    }

    /** Preme e lascia un tasto del pad. */
    private fun WorldView.tap(pad: FakePad, b: Btn) {
        pad.queued += Raw.Press(b)
        frame()
        pad.queued += Raw.Release(b)
        frame()
    }

    /** La scena iniziale fino alla domanda di Devon, chiusa con "Goodbye.", e la fine della scena: l'Avatar è libero. */
    private fun WorldView.free() {
        assertTrue(until(60) { asking }, "Devon fa la sua domanda")
        assertTrue(answer(1), "Goodbye.")
        assertTrue(until(120) { session.game?.inStasis() == false && session.overlay.isEmpty }, "la scena finisce")
    }

    @Test
    fun `lo stick fa camminare l'Avatar e la croce pure`() {
        val pad = FakePad()
        val view = view(pad) ?: return
        view.free()
        val g = view.session.game!!
        pad.queued += Raw.Press(Btn.A) // (il primo tasto: si segue questo pad)
        pad.queued += Raw.Release(Btn.A)
        view.frame()
        val start = g.world.get(AVATAR)!!.let { it.x to it.y }
        pad.left = Stick(0f, 1f) // giù: verso sud-est sullo schermo... in giù
        view.run(1.5f)
        assertEquals(3, view.controls.padWalk?.dir, "giù: direzione 3")
        val moved = g.world.get(AVATAR)!!.let { it.x to it.y }
        assertNotEquals(start, moved, "lo stick fa camminare")
        pad.left = Stick.STILL
        view.frame()
        assertNull(view.controls.padWalk, "lasciato lo stick si ferma")
        pad.queued += Raw.Press(Btn.D_RIGHT)
        view.frame()
        assertEquals(1, view.controls.padWalk?.dir, "la croce a destra: direzione 1")
        pad.queued += Raw.Release(Btn.D_RIGHT)
        view.frame()
        assertNull(view.controls.padWalk)
    }

    @Test
    fun `Y apre lo zaino, LB la paperdoll, B chiude, Start apre e chiude il menu`() {
        val pad = FakePad()
        val view = view(pad) ?: return
        view.free()
        val bag = assertNotNull(view.session.game!!.backpack(), "l'Avatar ha lo zaino")
        view.tap(pad, Btn.Y)
        view.run(0.5f)
        assertTrue(bag in view.session.windows!!.items(), "lo zaino è aperto")
        view.tap(pad, Btn.LB)
        view.run(0.5f)
        assertTrue(AVATAR in view.session.windows!!.items(), "la paperdoll è aperta")
        view.tap(pad, Btn.B)
        assertTrue(view.session.windows!!.items().isEmpty(), "B chiude le finestre")
        view.tap(pad, Btn.START)
        assertTrue(view.menu.isOpen, "Start: il menu")
        view.tap(pad, Btn.B)
        assertTrue(!view.menu.isOpen, "B: indietro")
        view.tap(pad, Btn.BACK)
        assertTrue(view.menu.isOpen, "Back: il diario")
        repeat(3) { if (view.menu.isOpen) view.tap(pad, Btn.START) }
        assertTrue(!view.menu.isOpen, "Start torna indietro fino al gioco")
    }

    @Test
    fun `nelle Opzioni la croce sceglie e cambia, le spalle cambiano scheda, B chiude`() {
        val pad = FakePad()
        val view = view(pad) ?: return
        view.free()
        view.openOptions()
        val panel = assertNotNull(view.panel)
        view.tap(pad, Btn.RB)
        view.tap(pad, Btn.RB)
        assertEquals(2, panel.tab, "due volte RB: la scheda Comandi")
        view.tap(pad, Btn.D_DOWN)
        assertEquals(OptionsPanel.Setting.PAD, panel.settings[panel.row])
        view.tap(pad, Btn.D_RIGHT)
        assertEquals(false, view.options.pad, "la croce a destra spegne il pad")
        view.tap(pad, Btn.A)
        assertEquals(false, view.options.pad, "spento, il pad non preme più")
        view.changeSetting(OptionsPanel.Setting.PAD, 1, true)
        view.tap(pad, Btn.A)
        assertEquals(false, view.options.pad, "riacceso dalla tastiera, A lo fa girare")
        view.changeSetting(OptionsPanel.Setting.PAD, 1, true)
        view.tap(pad, Btn.D_DOWN)
        view.tap(pad, Btn.D_RIGHT)
        assertEquals(0.6f, view.options.padSpeed, "velocità del puntatore più alta")
        assertEquals(0.6f, view.padInput.pad.speed, "e il pad la usa")
        view.tap(pad, Btn.LB)
        assertEquals(1, panel.tab)
        view.tap(pad, Btn.B)
        assertNull(view.panel, "B chiude le Opzioni")
    }

    @Test
    fun `le voci del pad si tengono nel file delle opzioni`() {
        val o = GameOptions(pad = false, padSpeed = 0.8f, padDeadzone = 0.3f, padSwap = true)
        assertEquals(o, GameOptions.parse(o.toText()))
        val clamped = GameOptions.parse("pad_velocita = 7\npad_zona_morta = -1\n")
        assertEquals(1f to 0.05f, clamped.padSpeed to clamped.padDeadzone)
        assertEquals(GameOptions().pad, true)
    }

    @Test
    fun `senza pad o senza lettore niente cambia`() {
        val view = view(FakePad()) ?: return
        assertTrue(!view.padInput.poll(0, focused = true), "nessun evento, niente da ridisegnare")
        // Il lettore vero: nel container non c'è un pad (e magari nemmeno uno schermo), ma non deve rompersi.
        val real = runCatching { platformPads() }
        assertTrue(real.isSuccess)
        real.getOrNull()?.let { assertTrue(it.poll(null).first.isEmpty(), "nessun pad") }
    }
}
