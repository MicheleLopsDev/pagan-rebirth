package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Il contorno e il nome sotto il puntatore (docs/36), sul gioco vero: Devon sì, l'Avatar no. */
class HoverTest {
    private val folder = File("../games/u8/estratto")

    private companion object {
        const val WIDTH = 640
        const val HEIGHT = 400
        const val DEVON = 2
    }

    private fun view(): WorldView? {
        if (!folder.resolve("catalog.json").isFile) return null
        val opening = ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() }
        return WorldView((opening as Opening.Ready).game)
    }

    private fun WorldView.run(seconds: Float) = repeat((seconds * 30).toInt()) { update(GameSession.TICK) }

    /** Il puntatore al centro dello sprite di [id] in una finestra 640 x 400, poi un'immagine. */
    private fun WorldView.pointOn(id: Int) {
        val frame = render(WIDTH, HEIGHT)
        val view = camera.view(WIDTH, HEIGHT)
        val r = assertNotNull(session.rectOf(id))
        val x = (r.x + r.width / 2 - view.x) * frame.zoom + frame.offsetX + frame.zoom / 2
        val y = (r.y + r.height / 2 - view.y) * frame.zoom + frame.offsetY + frame.zoom / 2
        hover(x, y)
        render(WIDTH, HEIGHT)
    }

    private fun WorldView.free() {
        repeat(60) { if (!asking) run(1f) }
        assertTrue(answer(1), "Goodbye.")
        repeat(120) { if (session.game?.inStasis() != false || !session.overlay.isEmpty) run(1f) }
    }

    @Test
    fun `sopra Devon il contorno e il nome, sopra l'Avatar niente`() {
        val view = view() ?: return
        view.free()
        view.pointOn(DEVON)
        val (id, name) = view.pointedThing
        assertEquals(DEVON, id, "Devon serve a qualcosa")
        println("nome di Devon: $name")
        assertTrue(!name.isNullOrBlank(), "e ha un nome")
        // PAGAN_SHOT=file.png: l'immagine con il contorno e il nome (per i documenti).
        System.getenv("PAGAN_SHOT")?.let { shot ->
            val b = view.render(WIDTH, HEIGHT).buffer
            val img = java.awt.image.BufferedImage(b.width * 2, b.height * 2, java.awt.image.BufferedImage.TYPE_INT_RGB)
            for (y in 0 until b.height * 2) for (x in 0 until b.width * 2) img.setRGB(x, y, b.argb[(y / 2) * b.width + x / 2])
            javax.imageio.ImageIO.write(img, "png", File(shot))
        }
        view.pointOn(AVATAR)
        assertNull(view.pointedThing.first, "l'Avatar no")
        view.changeOptions(view.options.copy(hoverMode = 1))
        view.pointOn(DEVON)
        assertEquals(DEVON to null, view.pointedThing, "solo il contorno: niente nome")
    }

    @Test
    fun `con il testo Grande gli avvisi sono il doppio`() {
        val view = view() ?: return
        fun lit(size: Int): Int {
            view.changeOptions(view.options.copy(textSize = size))
            val overlay = view.session.overlay
            overlay.notice("You can't reach that.")
            val target = io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer(640, 400)
            overlay.draw(target) { null }
            return target.argb.count { it and 0xFFFFFF != 0 }
        }
        val small = lit(1)
        val large = lit(2)
        assertTrue(small > 0)
        assertEquals(4 * small, large, "il doppio in larghezza e in altezza")
    }
}
