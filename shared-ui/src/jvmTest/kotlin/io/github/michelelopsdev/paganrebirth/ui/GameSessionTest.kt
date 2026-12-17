package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.data.ActorAction
import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import io.github.michelelopsdev.paganrebirth.engine.game.moveAvatar

/**
 * La finestra con il gioco vero, sulla cartella estratta games/u8/estratto (la crea "estrai tutto"; se manca, questi
 * test non fanno niente). Si clicca come farebbe il giocatore, in pixel della finestra.
 */
class GameSessionTest {
    private val folder = File("../games/u8/estratto")

    private fun view(): WorldView? {
        if (!folder.resolve("catalog.json").isFile) return null
        val opening = ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() }
        return WorldView((opening as Opening.Ready).game)
    }

    private fun WorldView.run(seconds: Float) = repeat((seconds * 30).toInt()) { update(GameSession.TICK) }

    /** Clicca al centro dello sprite della cosa [id] in una finestra 640 x 400. */
    private fun WorldView.clickOn(id: Int, double: Boolean): Boolean {
        val frame = render(WIDTH, HEIGHT)
        val view = camera.view(WIDTH, HEIGHT)
        val r = assertNotNull(session.rectOf(id))
        val x = (r.x + r.width / 2 - view.x) * frame.zoom + frame.offsetX + frame.zoom / 2
        val y = (r.y + r.height / 2 - view.y) * frame.zoom + frame.offsetY + frame.zoom / 2
        return click(x, y, double)
    }

    /** Porta l'Avatar sulla mappa [map] accanto alla prima cosa con la shape [shape], e la vista con lui. */
    private fun WorldView.goTo(map: Int, shape: Int) {
        val g = assertNotNull(session.game)
        val w = assertNotNull(g.elsewhere).built(map)
        val it = w.objects().mapNotNull { w.get(it) }.first { it.shape == shape }
        assertTrue(g.moveAvatar(map, Triple(it.x + 64, it.y + 64, it.z), null))
        update(GameSession.TICK)
        assertEquals(map, this.map)
    }

    private fun WorldView.first(shape: Int): Int =
        (0 until session.world.size).first { session.world.entry(it).item.shape == shape }.let { session.world.id(it) }

    /** La scena iniziale fino alla domanda di Devon, chiusa con "Goodbye." (la seconda risposta, indice 1). */
    private fun WorldView.playOpening() {
        var seconds = 0
        while (!asking && seconds < 60) {
            run(1f)
            seconds++
        }
        assertTrue(asking, "Devon fa la sua domanda entro un minuto ($seconds secondi)")
        assertTrue(answer(1), "Goodbye.")
        // Poi Devon parla ancora della folla sul molo, con la telecamera che va a guardarla e torna sull'Avatar.
        val av = session.world.get(1)!!
        val home = Triple(av.x - 8, av.y - 8, av.z + 20)
        var more = 0
        while ((session.focus() != home || !session.overlay.isEmpty) && more < 120) {
            run(1f)
            more++
        }
        assertTrue(session.focus() == home && session.overlay.isEmpty, "la scena finisce sull'Avatar ($more secondi)")
    }

    @Test
    fun `la partita comincia con la scena di Devon e la vista la segue`() {
        val view = view() ?: return
        assertEquals(3, view.map)
        val start = view.camera.centreX to view.camera.centreY
        view.run(2f)
        assertTrue(view.camera.centreX to view.camera.centreY != start, "la telecamera scivola verso Devon")
        view.playOpening()
        assertTrue(view.session.overlay.isEmpty, "finita la scena, niente frasi aperte")
    }

    @Test
    fun `un clic su Devon lo guarda, un doppio clic fa partire il dialogo`() {
        val view = view() ?: return
        assertEquals(3, view.map)
        view.playOpening()
        assertTrue(view.clickOn(DEVON, double = false))
        view.run(0.5f)
        assertFalse(view.session.overlay.isEmpty, "il suo nome sopra la testa")
        view.run(10f) // (le frasi lente, di serie, durano il doppio)
        assertTrue(view.session.overlay.isEmpty, "la frase se ne va da sola")
        assertTrue(view.clickOn(DEVON, double = true))
        view.run(10f)
        assertTrue(view.asking, "Devon fa la domanda")
        assertTrue(view.answer(1), "Goodbye.")
        assertFalse(view.asking)
    }

    @Test
    fun `finita la scena l'Avatar cammina con i tasti e la vista lo segue`() {
        val view = view() ?: return
        view.playOpening()
        assertTrue(view.guiding, "nella mappa 3 i tasti guidano l'Avatar")
        val before = view.session.world.get(1)!!
        val centre = view.camera.centreX to view.camera.centreY
        view.controls.key(MoveKey.DOWN, true)
        view.run(2f)
        view.controls.key(MoveKey.DOWN, false)
        view.run(1f)
        val after = view.session.world.get(1)!!
        assertTrue(after.x != before.x || after.y != before.y, "l'Avatar si è spostato: ${before.x},${before.y} -> ${after.x},${after.y}")
        assertTrue(view.camera.centreX to view.camera.centreY != centre, "la vista lo segue")
        // Con il tasto destro tenuto e il puntatore lontano a destra corre.
        view.render(WIDTH, HEIGHT)
        val frame = view.render(WIDTH, HEIGHT)
        view.hover(WIDTH - 4f, HEIGHT / 2f + 14 * frame.zoom)
        view.moveButton(true)
        view.run(1f)
        view.moveButton(false)
        view.run(1f)
        val ran = view.session.world.get(1)!!
        assertTrue(ran.x != after.x || ran.y != after.y, "corre verso il puntatore")
    }

    @Test
    fun `targhe e libri si leggono e si chiudono con un clic`() {
        val view = view() ?: return
        view.goTo(12, PLAQUE)
        view.session.use(view.first(PLAQUE))
        view.run(1f)
        assertTrue(view.asking, "la targa è aperta")
        view.render(WIDTH, HEIGHT)
        assertTrue(view.click(10f, 10f, double = false))
        assertFalse(view.asking, "un clic la chiude")
        view.goTo(41, LOGBOOK)
        view.session.use(view.first(LOGBOOK))
        view.run(1f)
        assertTrue(view.asking, "il libro è aperto")
        view.render(WIDTH, HEIGHT)
        var clicks = 0
        while (view.asking && clicks < 50) {
            view.click(10f, 10f, double = false)
            clicks++
        }
        assertTrue(clicks in 2..49, "si sfoglia pagina per pagina e poi si chiude: $clicks clic")
    }

    @Test
    fun `PagSu e PagGiu guardano le altre mappe a gioco fermo e Home torna all Avatar`() {
        val view = view() ?: return
        view.run(1f)
        val ticks = view.session.game!!.tick
        view.nextMap(1)
        assertTrue(view.peeking)
        assertTrue(view.map != 3)
        assertFalse(view.guiding)
        view.run(1f)
        assertEquals(ticks, view.session.game!!.tick, "il gioco è fermo")
        view.render(WIDTH, HEIGHT)
        assertFalse(view.click(WIDTH / 2f, HEIGHT / 2f, double = true), "non si tocca niente")
        view.backToAvatar()
        assertFalse(view.peeking)
        assertEquals(3, view.map)
        view.run(1f)
        assertTrue(view.session.game!!.tick > ticks, "il gioco riparte")
    }

    @Test
    fun `la vista segue l Avatar su un altra mappa`() {
        val view = view() ?: return
        view.run(1f)
        view.goTo(12, PLAQUE)
        assertFalse(view.peeking)
        val av = view.session.world.get(1)!!
        assertEquals(12, view.session.world.map)
        assertTrue(view.session.rectOf(1) != null, "l'Avatar è nella scena nuova (${av.x}, ${av.y})")
    }

    companion object {
        private const val WIDTH = 640
        private const val HEIGHT = 400
        private const val DEVON = 2
        private const val PLAQUE = 599
        private const val LOGBOOK = 378
    }

    @Test
    fun `finita la scena C mette l Avatar in guardia col puntatore rosso e un doppio clic colpisce`() {
        val view = view() ?: return
        view.playOpening()
        val frame = view.render(WIDTH, HEIGHT)
        view.hover(WIDTH - 4f, HEIGHT / 2f + 14 * frame.zoom)
        assertEquals(2 * 8 + 2, view.pointerFrame(), "la freccia blu lunga a destra")
        assertTrue(view.combatKey('C'))
        view.run(1f)
        assertTrue(view.fighting, "in guardia")
        assertEquals(25 + 2, view.pointerFrame(), "la freccia rossa")
        val x = WIDTH - 4f
        val y = HEIGHT / 2f + 14 * frame.zoom
        // (Il primo doppio clic lo gira verso il puntatore, se guardava altrove; il secondo colpisce.)
        var swung = false
        for (t in listOf(1000L, 3000L)) {
            assertTrue(view.combatPress(x, y, t))
            view.leftRelease()
            assertTrue(view.combatPress(x, y, t + 100))
            view.leftRelease()
            repeat(30) {
                view.update(GameSession.TICK)
                swung = swung || view.session.game!!.avatar!!.action() == ActorAction.ATTACK
            }
        }
        assertTrue(swung, "ha colpito")
        assertTrue(view.combatKey('C'))
        view.run(2f)
        assertFalse(view.fighting, "arma riposta")
    }
}
