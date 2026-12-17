package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.addInside
import io.github.michelelopsdev.paganrebirth.engine.world.contents
import io.github.michelelopsdev.paganrebirth.engine.world.holds
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * L'inventario migliore nel gioco vero (docs/51), sulla cartella estratta games/u8/estratto (se manca, non fa niente):
 * lo zaino a caselle, le pile, trascinare su una casella, il tasto della pozione. PAGAN_SHOT=file.png salva l'immagine.
 */
class InventoryGridTest {
    private val folder = File("../games/u8/estratto")

    private fun view(): WorldView? {
        if (!folder.resolve("catalog.json").isFile || !folder.resolve("original/GUMPAGE.DAT").isFile) return null
        val game = (ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() } as Opening.Ready).game
        return WorldView(game).also { it.changeOptions(it.options.copy(minimap = false)); it.playOpening() }
    }

    private fun WorldView.run(seconds: Float) = repeat((seconds * 30).toInt()) { update(GameSession.TICK) }

    private fun WorldView.playOpening() {
        var seconds = 0
        while (!asking && seconds < 60) {
            run(1f)
            seconds++
        }
        assertTrue(answer(1))
        run(40f)
    }

    private fun WorldView.windowPoint(p: Pair<Int, Int>): Pair<Float, Float> {
        val frame = render(WIDTH, HEIGHT)
        return p.first * frame.zoom + frame.offsetX + frame.zoom / 2 to p.second * frame.zoom + frame.offsetY + frame.zoom / 2
    }

    /** Il punto del buffer al centro della casella [slot] della finestra dello zaino [pack]. */
    private fun slotPoint(windows: GumpWindows, pack: Int, slot: Int): Pair<Int, Int> {
        val (wx, wy) = windows.windowAt(pack)!!
        val (sx, sy) = BackpackGrid.slotCorner(slot)
        return wx + sx + BackpackGrid.SLOT / 2 to wy + sy + BackpackGrid.SLOT / 2
    }

    @Test
    fun `lo zaino a caselle con le pile e le pozioni`() {
        val view = view() ?: return
        val w = view.session.world
        val windows = assertNotNull(view.session.windows)
        val pack = w.contents(AVATAR).first { w.holds(it) }
        val bottles = List(2) { w.addInside(MapItem(shape = BackpackGrid.POTION, frame = 0), pack) }
        val yellow = w.addInside(MapItem(shape = BackpackGrid.POTION, frame = 3), pack)
        assertTrue(view.backpack())
        view.run(1f)
        assertTrue(pack in windows.items(), "lo zaino è aperto")
        view.render(WIDTH, HEIGHT)
        // La pozione gialla nel suo posto fisso (riga in basso, prima casella), le due bottiglie su una casella sola.
        val (px, py) = slotPoint(windows, pack, BackpackGrid.PER_PAGE - BackpackGrid.COLS)
        assertEquals(GumpWindows.Hit.Item(yellow), view.session.windowHit(px, py))
        val rect = assertNotNull(windows.itemRect(w, bottles[0]))
        assertEquals(rect, windows.itemRect(w, bottles[1]), "le bottiglie stanno sulla stessa casella")
        System.getenv("PAGAN_SHOT")?.let { shot ->
            val b = view.render(WIDTH, HEIGHT).buffer
            val img = java.awt.image.BufferedImage(b.width * 2, b.height * 2, java.awt.image.BufferedImage.TYPE_INT_RGB)
            for (y in 0 until b.height * 2) for (x in 0 until b.width * 2) img.setRGB(x, y, b.argb[(y / 2) * b.width + x / 2])
            javax.imageio.ImageIO.write(img, "png", File(shot))
        }
        // Trascinata su una casella libera, la pila ci va e la casella si ricorda nella posizione della cosa.
        val from = rect.x + BackpackGrid.SLOT / 2 to rect.y + BackpackGrid.SLOT / 2
        val to = slotPoint(windows, pack, FREE_SLOT)
        val (x0, y0) = view.windowPoint(from)
        val (x1, y1) = view.windowPoint(to)
        assertTrue(view.grab(x0, y0))
        view.dragBy(x1 - x0, y1 - y0)
        view.render(WIDTH, HEIGHT)
        view.release()
        val moved = bottles.first { w.get(it)!!.let { b -> BackpackGrid.slotOf(b.x, b.y) == FREE_SLOT } }
        assertEquals(windows.itemRect(w, moved), windows.itemRect(w, bottles.first { it != moved }), "l'altra bottiglia la segue")
        // Il tasto 1 beve la pozione gialla.
        assertTrue(view.quickPotion(0))
        view.changeOptions(view.options.copy(betterInventory = false))
        assertTrue(!view.quickPotion(0), "senza l'opzione i tasti non bevono")
    }

    private companion object {
        const val WIDTH = 640
        const val HEIGHT = 400
        const val FREE_SLOT = 11
    }
}
