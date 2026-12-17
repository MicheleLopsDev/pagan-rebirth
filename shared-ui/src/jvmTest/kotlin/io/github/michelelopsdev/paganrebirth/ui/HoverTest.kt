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
        view.pointOn(AVATAR)
        assertNull(view.pointedThing.first, "l'Avatar no")
        view.changeOptions(view.options.copy(hoverMode = 1))
        view.pointOn(DEVON)
        assertEquals(DEVON to null, view.pointedThing, "solo il contorno: niente nome")
    }
}
