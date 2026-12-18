package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * La mappa con guida (docs/54) sul gioco vero, con la cartella estratta games/u8/estratto (se manca, non fa niente):
 * il tasto O, l'elenco, la scelta di un luogo, la strada, "Ferma la guida", l'opzione.
 */
class WorldMapTest {
    private val folder = File("../games/u8/estratto")

    /** Il gioco dopo la scena d'inizio, con l'Avatar libero sul molo. */
    private fun playing(): WorldView? {
        if (!folder.resolve("catalog.json").isFile) return null
        val game = (ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() } as Opening.Ready).game
        val view = WorldView(game).also { it.render(640, 400) }
        var seconds = 0
        while (!view.asking && seconds < 60) {
            repeat(30) { view.update(GameSession.TICK) }
            seconds++
        }
        view.answer(1)
        repeat(1200) { view.update(GameSession.TICK) }
        return view
    }

    private fun WorldView.rowOf(text: (WorldMap.Row) -> Boolean): Pair<Int, Int> {
        val m = worldMap!!
        val i = m.shownRows.indexOfFirst(text)
        assertTrue(i >= 0)
        return assertNotNull(m.rowPoint(i))
    }

    @Test
    fun `si sceglie un luogo e la strada si vede`() {
        val view = playing() ?: return
        assertTrue(view.toggleWorldMap(), "O apre la mappa")
        view.render(640, 400)
        val tick = view.session.game!!.tick
        repeat(30) { view.update(GameSession.TICK) }
        assertEquals(tick, view.session.game!!.tick, "con la mappa aperta il gioco è fermo")
        // (Un luogo di un'altra mappa non si sceglie.)
        val (lx, ly) = view.rowOf { it is WorldMap.Row.Place && !it.here }
        view.worldMapClick(lx, ly)
        assertNull(view.guide)
        val (px, py) = view.rowOf { it is WorldMap.Row.Place && it.place.en == "Execution pier" }
        view.worldMapClick(px, py)
        val guide = assertNotNull(view.guide)
        assertEquals(if (view.session.italian) "Pontile delle esecuzioni" else "Execution pier", guide.name)
        assertTrue(guide.way.isNotEmpty(), "c'è la strada")
        view.render(640, 400)
        System.getenv("PAGAN_SHOT")?.let { shot -> save(view, shot) }
        assertTrue(view.worldMap!!.shownRows.first() == WorldMap.Row.Stop, "ora c'è Ferma la guida")
        assertTrue(view.closeWorldMap())
        repeat(30) { view.update(GameSession.TICK) }
        assertTrue(view.session.game!!.tick > tick, "chiusa la mappa il gioco riparte")
        assertNotNull(view.guide, "la guida resta")
        view.render(640, 400)
        System.getenv("PAGAN_SHOT")?.let { shot -> save(view, shot.replace(".png", "-a-terra.png")) }
        // "Ferma la guida".
        assertTrue(view.toggleWorldMap())
        view.render(640, 400)
        val (sx, sy) = view.rowOf { it == WorldMap.Row.Stop }
        view.worldMapClick(sx, sy)
        assertNull(view.guide)
        assertTrue(view.toggleWorldMap(), "O di nuovo la chiude")
        assertNull(view.worldMap)
    }

    @Test
    fun `senza l'opzione il tasto non fa niente`() {
        val view = playing() ?: return
        view.changeOptions(view.options.copy(mapGuide = false))
        assertFalse(view.toggleWorldMap())
        assertNull(view.worldMap)
    }

    private fun save(view: WorldView, shot: String) {
        val b = view.render(640, 400).buffer
        val img = java.awt.image.BufferedImage(b.width * 2, b.height * 2, java.awt.image.BufferedImage.TYPE_INT_RGB)
        for (y in 0 until b.height * 2) for (x in 0 until b.width * 2) img.setRGB(x, y, b.argb[(y / 2) * b.width + x / 2])
        javax.imageio.ImageIO.write(img, "png", File(shot))
    }
}
