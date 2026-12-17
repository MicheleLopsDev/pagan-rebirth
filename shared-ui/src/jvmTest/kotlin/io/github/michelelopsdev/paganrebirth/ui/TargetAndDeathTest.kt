package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.game.backpack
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

    /** Una cartella dei salvataggi in memoria. */
    private class Memory : SaveFolder {
        val files = HashMap<String, ByteArray>()
        override fun exists(name: String) = name in files
        override fun read(name: String) = files[name]
        override fun write(name: String, bytes: ByteArray) {
            files[name] = bytes
        }
    }

    private fun view(saves: SaveFolder? = null): WorldView? {
        if (!folder.resolve("catalog.json").isFile) return null
        val opening = ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() }
        return WorldView((opening as Opening.Ready).game, saves = saves)
    }

    /** Uccide l'Avatar (più colpi: può avere "resiste alla morte" una volta). */
    private fun WorldView.killAvatar() {
        val g = session.game!!
        repeat(3) { if (!g.avatarDead) g.receiveHit(AVATAR, 0, 0, 999, Dmg.NORMAL) }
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

    /** La scena iniziale fino alla domanda di Devon, chiusa con "Goodbye.", e la fine della scena: l'Avatar è libero. */
    private fun WorldView.free() {
        assertTrue(until(60) { asking }, "Devon fa la sua domanda")
        assertTrue(answer(1), "Goodbye.")
        assertTrue(until(120) { session.game?.inStasis() == false && session.overlay.isEmpty }, "la scena finisce")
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
        view.killAvatar()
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

    @Test
    fun `F7 salva al volo e F8 ricarica, anche dopo la morte`() {
        val saves = Memory()
        val view = view(saves) ?: return
        view.free()
        view.quickLoad()
        assertEquals("Nessun salvataggio rapido da caricare.", view.notice)
        view.quickSave()
        assertTrue(SaveSlots.fileName(SaveSlots.QUICK) in saves.files, "U8SAVE.999")
        assertTrue("${SaveSlots.fileName(SaveSlots.QUICK)}.ou8" in saves.files, "con il file accanto")
        view.killAvatar()
        assertTrue(view.until(30) { view.tombstone })
        view.closeTombstone()
        view.run(0.1f)
        assertTrue(view.menu.isOpen)
        view.quickLoad()
        assertFalse(view.menu.isOpen, "caricato: il menu si chiude")
        assertEquals(GameSession.Death.ALIVE, view.session.death)
        assertFalse(view.session.game!!.avatarDead, "di nuovo vivo")
    }

    @Test
    fun `I apre lo zaino, Z la paperdoll, K B R usano quello che porta, Backspace chiude tutto`() {
        val view = view() ?: return
        view.free()
        val g = view.session.game!!
        val bag = assertNotNull(g.backpack(), "l'Avatar ha lo zaino")
        assertTrue(view.backpack())
        view.run(0.5f)
        assertTrue(bag in view.session.windows!!.items(), "lo zaino è aperto")
        assertTrue(view.paperdoll())
        view.run(0.5f)
        assertTrue(AVATAR in view.session.windows!!.items(), "la paperdoll è aperta")
        assertTrue(view.closeAll())
        assertTrue(view.session.windows!!.items().isEmpty(), "Backspace chiude le finestre")
        // (Come K con il portachiavi: la prima cosa con quella shape tra quelle che porta, qui lo zaino stesso.)
        assertTrue(view.useCarried(g.world.get(bag)!!.shape))
        view.run(0.5f)
        assertTrue(bag in view.session.windows!!.items())
        assertTrue(view.useCarried(WorldView.RECALL), "senza l'oggetto non succede niente, ma il tasto vale")
    }

    companion object {
        const val WIDTH = 640
        const val HEIGHT = 400
    }
}
