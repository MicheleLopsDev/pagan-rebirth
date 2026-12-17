package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.game.PathReveal
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Il disegno del sentiero mostrato (docs/39, blocco 27-3), sulla scena di Devon: una mattonella del sentiero messa poco
 * sopra il pavimento davanti all'Avatar e segnata come mostrata colora il pavimento sotto di lei; spenta niente.
 */
class PathShadeTest {
    private val folder = File("../games/u8/estratto")

    @Test
    fun `la mattonella mostrata colora quello che sta sotto, spenta no`() {
        if (!folder.resolve("catalog.json").isFile) return
        val opening = ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() }
        val view = WorldView((opening as Opening.Ready).game).also { it.render(640, 400) }
        view.changeOptions(view.options.copy(lights = false, enemyHealth = false, hoverMode = 0, hiddenKeys = false, avatarOutline = 0))
        val game = view.session.game!!
        val w = game.world
        val av = w.get(AVATAR)!!
        val tile = w.add(MapItem(x = av.x + 128, y = av.y + 128, z = av.z + 8, shape = PathReveal.TILE_SHAPE), onMap = true)
        game.revealedPath[w.map] = hashMapOf(tile to -100)
        view.update(GameSession.TICK)
        view.render(640, 400)
        val shaded = view.shadedPath
        assertTrue(shaded > 100, "pixel del sentiero: $shaded")
        view.changeOptions(view.options.copy(pathReveal = false))
        view.render(640, 400)
        assertEquals(0, view.shadedPath)
    }
}
