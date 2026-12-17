package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.game.PuzzleSpots
import io.github.michelelopsdev.paganrebirth.engine.game.moveAvatar
import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.addInside
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * I punti dei rompicapi nella finestra (docs/40, blocco 28-1): l'Avatar portato accanto all'incavo della necropoli;
 * guardandolo dice il nome, col teschio addosso l'incavo brilla, spento no.
 */
class SpotGlowTest {
    private val folder = File("../games/u8/estratto")

    @Test
    fun `l incavo dice il nome e brilla col teschio`() {
        if (!folder.resolve("catalog.json").isFile) return
        val opening = ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() }
        val view = WorldView((opening as Opening.Ready).game).also { it.render(640, 400) }
        view.changeOptions(view.options.copy(lights = false, enemyHealth = false, hoverMode = 0, hiddenKeys = false, avatarOutline = 0))
        val s = view.session
        val g = s.game!!
        val spot = PuzzleSpots.SPOTS.single()
        g.moveAvatar(spot.map, Triple(spot.x + 96, spot.y + 96, spot.z), null)
        view.update(GameSession.TICK)
        view.render(640, 400)
        assertEquals(spot.map, s.world.map)
        val hollow = s.world.area(spot.x, spot.y, 1).first { s.world.get(it)?.shape == spot.shape }
        s.italian = true
        s.look(hollow)
        val bark = g.vm.events.last() as UiEvent.Bark
        assertEquals("Incavo a forma di teschio", bark.text)
        assertEquals(0, view.glowingPixels, "senza il teschio non brilla")
        g.world.addInside(MapItem(shape = PuzzleSpots.SKULL_OF_QUAKES), AVATAR)
        view.render(640, 400)
        assertTrue(view.glowingPixels > 10, "pixel del bagliore: ${view.glowingPixels}")
        view.changeOptions(view.options.copy(puzzleSpots = false))
        view.render(640, 400)
        assertEquals(0, view.glowingPixels)
    }
}
