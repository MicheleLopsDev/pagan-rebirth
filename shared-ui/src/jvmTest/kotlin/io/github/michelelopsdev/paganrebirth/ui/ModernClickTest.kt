package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import java.io.File
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** I comandi moderni col mouse (docs/48) sulla scena di Devon, prima che parta: un clic a terra manda l'Avatar lì. */
class ModernClickTest {
    private val folder = File("../games/u8/estratto")

    private fun view(modern: Boolean): WorldView? {
        if (!folder.resolve("catalog.json").isFile) return null
        val v = WorldView((ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() } as Opening.Ready).game)
        v.changeOptions(v.options.copy(modernControls = modern, minimap = false))
        v.render(640, 400)
        return v
    }

    /** Clic in punti intorno all'Avatar finché uno lo manda da qualche parte. */
    private fun WorldView.clickAround(): Boolean {
        val (ax, ay) = assertNotNull(avatarPoint())
        for ((dx, dy) in listOf(80 to 0, -80 to 0, 0 to 60, 0 to -60, 80 to 60, -80 to -60, 80 to -60, -80 to 60)) {
            hover(ax + dx, ay + dy)
            click(ax + dx, ay + dy, false)
            if (session.game?.order != null) return true
        }
        return false
    }

    @Test
    fun `con i comandi moderni un clic a terra fa camminare, senza no`() {
        val modern = view(true) ?: return
        assertTrue(modern.clickAround(), "un clic a terra manda l'Avatar")
        val classic = view(false) ?: return
        classic.clickAround()
        assertNull(classic.session.game?.order, "comandi classici: un clic guarda soltanto")
    }
}
