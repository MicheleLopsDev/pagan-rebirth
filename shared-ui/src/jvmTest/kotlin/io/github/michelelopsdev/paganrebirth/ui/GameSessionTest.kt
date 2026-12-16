package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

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
        view.run(5f)
        assertTrue(view.session.overlay.isEmpty, "la frase se ne va da sola")
        assertTrue(view.clickOn(DEVON, double = true))
        view.run(10f)
        assertTrue(view.asking, "Devon fa la domanda")
        assertTrue(view.answer(1), "Goodbye.")
        assertFalse(view.asking)
    }

    @Test
    fun `targhe e libri si leggono e si chiudono con un clic`() {
        val view = view() ?: return
        while (view.map != 12) view.nextMap(1)
        view.session.use(view.first(PLAQUE))
        view.run(1f)
        assertTrue(view.asking, "la targa è aperta")
        view.render(WIDTH, HEIGHT)
        assertTrue(view.click(10f, 10f, double = false))
        assertFalse(view.asking, "un clic la chiude")
        while (view.map != 41) view.nextMap(1)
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

    companion object {
        private const val WIDTH = 640
        private const val HEIGHT = 400
        private const val DEVON = 2
        private const val PLAQUE = 599
        private const val LOGBOOK = 378
    }
}
