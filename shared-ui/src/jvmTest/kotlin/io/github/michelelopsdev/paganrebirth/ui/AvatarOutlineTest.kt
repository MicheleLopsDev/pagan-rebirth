package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Il contorno dell'Avatar coperto (docs/38, blocco 26-1), sulla scena di Devon con un albero messo davanti a lui. */
class AvatarOutlineTest {
    private val folder = File("../games/u8/estratto")

    private fun view(): WorldView? {
        if (!folder.resolve("catalog.json").isFile) return null
        val opening = ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() }
        return WorldView((opening as Opening.Ready).game).also { it.render(640, 400) }
    }

    /** [n] tick con un'immagine ciascuno; quanti pixel del contorno nell'ultima. */
    private fun WorldView.frames(n: Int): Int {
        repeat(n) {
            update(GameSession.TICK)
            render(640, 400)
        }
        return outlinedPixels
    }

    @Test
    fun `dietro un albero si vede il contorno, spento no, scoperto se ne va`() {
        val view = view() ?: return
        // (L'albero lo copre per poco più della metà: si chiede il 50%.)
        view.changeOptions(view.options.copy(lights = false, enemyHealth = false, hoverMode = 0, hiddenKeys = false, avatarOutline = 2))
        val w = view.session.world
        val av = w.get(AVATAR)!!
        // La cosa più alta lì intorno (un albero), copiata davanti all'Avatar.
        val tall = w.area(av.x, av.y, 600).filter { it >= 256 }.mapNotNull { w.get(it) }
            .maxBy { view.session.rectOf(w.area(it.x, it.y, 1).firstOrNull() ?: 0)?.height ?: 0 }
        val tree = w.add(tall.copy(x = av.x + 48, y = av.y + 48, z = av.z), onMap = true)
        assertEquals(0, view.frames(3), "non subito: dopo un attimo")
        val blue = view.frames(20)
        assertTrue(blue > 20, "pixel del contorno attraverso l'albero: $blue")
        view.changeOptions(view.options.copy(avatarOutline = 0))
        assertEquals(0, view.frames(1), "spento niente")
        view.changeOptions(view.options.copy(avatarOutline = 2))
        w.remove(tree)
        assertEquals(0, view.frames(20), "scoperto, niente contorno")
    }
}
