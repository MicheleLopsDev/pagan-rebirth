package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** La minimappa (docs/43, blocco 31-1), sulla scena di Devon: in alto a destra, l'Avatar giallo in mezzo, la terra intorno. */
class MinimapTest {
    private val folder = File("../games/u8/estratto")

    @Test
    fun `in alto a destra con l Avatar in mezzo e la terra intorno, spenta niente`() {
        if (!folder.resolve("catalog.json").isFile) return
        val opening = ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() }
        val view = WorldView((opening as Opening.Ready).game)
        val b = view.render(640, 400).buffer
        val area = assertNotNull(view.minimap.area)
        assertEquals(b.width - 3, area[2], "accanto al bordo destro")
        val x0 = area[0] + 3
        val y0 = area[1] + 3
        fun at(x: Int, y: Int) = b.argb[y * b.width + x] and 0xFFFFFF
        assertEquals(0xFFE040, at(x0 + Minimap.WIDTH / 2, y0 + Minimap.HEIGHT / 2), "l'Avatar")
        val land = (0 until Minimap.HEIGHT).sumOf { y -> (0 until Minimap.WIDTH).count { x -> at(x0 + x, y0 + y) != 0x0C0804 } }
        assertTrue(land > Minimap.WIDTH * Minimap.HEIGHT / 3, "punti di terra: $land")
        assertTrue(view.minimap.contains(x0 + 5, y0 + 5))
        // PAGAN_SHOT=file.png: l'immagine con la minimappa (per i documenti).
        System.getenv("PAGAN_SHOT")?.let { shot ->
            val img = java.awt.image.BufferedImage(b.width * 2, b.height * 2, java.awt.image.BufferedImage.TYPE_INT_RGB)
            for (y in 0 until b.height * 2) for (x in 0 until b.width * 2) img.setRGB(x, y, b.argb[(y / 2) * b.width + x / 2])
            javax.imageio.ImageIO.write(img, "png", File(shot))
        }
        view.changeOptions(view.options.copy(minimap = false))
        view.render(640, 400)
        assertNull(view.minimap.area)
    }
}
