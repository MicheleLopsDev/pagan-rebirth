package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.game.AvatarInput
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
    private companion object {
        const val WIDTH = 640
        const val HEIGHT = 400
    }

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

    /** Una cartella dei salvataggi in memoria. */
    private class Memory : SaveFolder {
        val files = HashMap<String, ByteArray>()
        override fun exists(name: String) = name in files
        override fun read(name: String) = files[name]
        override fun write(name: String, bytes: ByteArray) {
            files[name] = bytes
        }
    }

    private fun view(pad: FakePad, saves: SaveFolder? = null): WorldView? {
        if (!folder.resolve("catalog.json").isFile) return null
        val opening = ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() }
        return WorldView((opening as Opening.Ready).game, saves = saves, pads = { pad }).also { it.render(WIDTH, HEIGHT) }
    }

    private var now = 0L

    /** Un'immagine: il pad letto, poi un tick. */
    private fun WorldView.frame() {
        now += 33
        padInput.poll(now, focused = true, WIDTH, HEIGHT)
        update(GameSession.TICK)
        render(WIDTH, HEIGHT)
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
    fun `la croce porta il puntatore sulle risposte e A sceglie`() {
        val pad = FakePad()
        val view = view(pad) ?: return
        assertTrue(view.until(60) { view.asking }, "Devon fa la sua domanda")
        view.tap(pad, Btn.D_DOWN)
        assertTrue(view.padInput.ownsPointer, "il puntatore è del pad")
        view.tap(pad, Btn.D_DOWN)
        view.tap(pad, Btn.A)
        assertTrue(!view.asking, "A sulla seconda risposta (Goodbye.) chiude la domanda")
        assertTrue(view.until(120) { view.session.game?.inStasis() == false && view.session.overlay.isEmpty }, "la scena finisce")
    }

    @Test
    fun `lo stick destro muove il puntatore, R3 lo porta sull'Avatar, X lo usa, il mouse se lo riprende`() {
        val pad = FakePad()
        val view = view(pad) ?: return
        view.free()
        view.tap(pad, Btn.A) // (si segue questo pad; un clic nel vuoto)
        val start = view.padInput.pointer
        pad.right = Stick(1f, 0f)
        view.run(0.3f)
        pad.right = Stick.STILL
        view.frame()
        assertTrue(view.padInput.ownsPointer)
        assertTrue(view.padInput.pointer.first > start.first + 50, "a destra: ${view.padInput.pointer}")
        view.tap(pad, Btn.R3)
        val (ax, ay) = assertNotNull(view.avatarPoint())
        assertEquals(ax.toDouble() to ay.toDouble(), view.padInput.pointer, "R3: sull'Avatar")
        view.tap(pad, Btn.X)
        view.run(0.5f)
        assertTrue(AVATAR in view.session.windows!!.items(), "X sull'Avatar: la sua paperdoll")
        pad.queued += Raw.Press(Btn.RT)
        view.frame()
        assertTrue(!view.controls.moveButton, "RT non fa più camminare verso il puntatore")
        pad.queued += Raw.Release(Btn.RT)
        view.frame()
        view.padInput.mouseMoved(10f, 10f)
        assertTrue(!view.padInput.ownsPointer, "il mouse se lo riprende")
    }

    @Test
    fun `nel diario il pad mette un nome pronto e A salva`() {
        val pad = FakePad()
        val saves = Memory()
        val view = view(pad, saves) ?: return
        view.free()
        view.tap(pad, Btn.BACK)
        assertTrue(view.menu.isOpen, "il diario")
        view.menuNumber(2) // (lo spazio 1, come se A l'avesse preso sotto il puntatore; lo 0 è "The Beginning")
        assertTrue(view.menu.typing, "si scrive il nome")
        view.tap(pad, Btn.A)
        assertEquals("${MenuBook.SAVE_NAME} 1", view.menu.diary.editing?.second, "il nome pronto")
        view.tap(pad, Btn.A)
        assertTrue(!view.menu.isOpen, "salvato, il libro si chiude")
        assertTrue(saves.files.isNotEmpty(), "c'è il salvataggio")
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

    @Test
    fun `Back tenuto con un tasto fa i tasti in piu e non apre il diario`() {
        val pad = FakePad()
        val view = view(pad) ?: return
        view.free()
        view.changeOptions(view.options.copy(turnView = true))
        val lights = view.options.lights
        val filter = view.options.filter
        pad.queued += Raw.Press(Btn.BACK)
        view.frame()
        view.tap(pad, Btn.Y)
        view.tap(pad, Btn.X)
        view.tap(pad, Btn.RB)
        pad.queued += Raw.Release(Btn.BACK)
        view.frame()
        assertTrue(view.options.lights != lights, "Back + Y: luci")
        assertTrue(view.options.filter != filter, "Back + X: filtro")
        assertTrue(view.turn.target == 1, "Back + RB: la vista gira")
        assertTrue(!view.menu.isOpen, "il diario non si apre")
        assertTrue(view.session.windows!!.items().isEmpty(), "Y non apre lo zaino")
    }

    /** Il pad letto senza far passare il tick: quello che chiederebbe l'Avatar resta nei comandi. */
    private fun WorldView.read(pad: FakePad, raw: Raw): AvatarInput {
        pad.queued += raw
        now += 33
        padInput.poll(now, focused = true, WIDTH, HEIGHT)
        return controls.input()
    }

    @Test
    fun `RB salta e in guardia calcia, X in guardia colpisce e tenuto para, LT estrae l'arma`() {
        val pad = FakePad()
        val view = view(pad) ?: return
        view.free()
        view.tap(pad, Btn.A) // (si segue questo pad)
        assertTrue(view.read(pad, Raw.Press(Btn.RB)).jump, "RB fuori dal combattimento: salto")
        view.read(pad, Raw.Release(Btn.RB))
        view.run(2f)
        view.tap(pad, Btn.LT)
        assertTrue(view.until(3) { view.fighting }, "LT: arma estratta")
        val kick = view.read(pad, Raw.Press(Btn.RB))
        assertTrue(kick.kick && !kick.jump, "RB in guardia: calcio")
        view.read(pad, Raw.Release(Btn.RB))
        view.run(1f)
        val strike = view.read(pad, Raw.Press(Btn.X))
        assertTrue(strike.attack && !strike.block, "X in guardia: colpo")
        view.run(0.5f)
        assertTrue(view.controls.blockKey, "X tenuto: para")
        pad.queued += Raw.Release(Btn.X)
        view.frame()
        assertTrue(!view.controls.blockKey, "X lasciato: smette di parare")
    }

    @Test
    fun `nelle Opzioni Y diventa il salto, A nei menu conferma ancora, di serie rimette tutto`() {
        val pad = FakePad()
        val view = view(pad) ?: return
        view.free()
        view.tap(pad, Btn.A) // (si segue questo pad)
        // Y: da Zaino, due passi avanti (Paperdoll, Salta o calcia).
        repeat(2) { view.changeSetting(OptionsPanel.Setting.PAD_Y, 1, true) }
        assertEquals(PadAction.JUMP, view.options.padActions[Btn.Y])
        assertTrue(view.read(pad, Raw.Press(Btn.Y)).jump, "Y salta")
        view.read(pad, Raw.Release(Btn.Y))
        view.run(1f)
        assertTrue(view.session.windows!!.items().isEmpty(), "e non apre lo zaino")
        view.changeSetting(OptionsPanel.Setting.PAD_A, 1, true)
        assertEquals(PadAction.CLOSE, view.options.padActions[Btn.A])
        view.tap(pad, Btn.START)
        assertTrue(view.menu.isOpen, "Start: il menu")
        view.tap(pad, Btn.B)
        assertTrue(!view.menu.isOpen, "B nel menu torna indietro come sempre")
        view.changeSetting(OptionsPanel.Setting.PAD_RESET, 1, true)
        assertEquals(DEFAULT_ACTIONS, view.options.padActions, "di serie")
        assertEquals(DEFAULT_ACTIONS, view.padInput.pad.actions, "e il pad le usa")
    }
}
