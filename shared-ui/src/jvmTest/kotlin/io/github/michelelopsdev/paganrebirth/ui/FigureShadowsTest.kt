package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.light.Sun
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Le ombre delle figure (docs/44, blocco 32-1): il sole a ore diverse e le ombre sulla scena di Devon, spente niente. */
class FigureShadowsTest {
    private val folder = File("../games/u8/estratto")

    @Test
    fun `il sole a mezzogiorno e alto, la sera basso, di notte la luna debole`() {
        val noon = Sun.at(12f)
        val evening = Sun.at(17.5f)
        val night = Sun.at(23f)
        assertTrue(noon.down < evening.down || kotlin.math.abs(noon.across) < kotlin.math.abs(evening.across), "a mezzogiorno ombre più corte")
        assertEquals(Sun.DARK, noon.dark, 0.001f)
        assertTrue(night.dark < noon.dark)
    }

    @Test
    fun `sulla scena di Devon le figure fanno ombra, spente no`() {
        if (!folder.resolve("catalog.json").isFile) return
        val opening = ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() }
        val view = WorldView((opening as Opening.Ready).game)
        view.changeOptions(view.options.copy(lights = false, minimap = false))
        view.render(640, 400)
        assertTrue(view.shadowPixels > 20, "pixel in ombra: ${view.shadowPixels}")
        // PAGAN_SHOT=file.png: l'immagine con le ombre (per i documenti).
        System.getenv("PAGAN_SHOT")?.let { shot ->
            val b = view.render(640, 400).buffer
            val img = java.awt.image.BufferedImage(b.width * 2, b.height * 2, java.awt.image.BufferedImage.TYPE_INT_RGB)
            for (y in 0 until b.height * 2) for (x in 0 until b.width * 2) img.setRGB(x, y, b.argb[(y / 2) * b.width + x / 2])
            javax.imageio.ImageIO.write(img, "png", File(shot))
        }
        view.changeOptions(view.options.copy(shadows = false))
        view.render(640, 400)
        assertEquals(0, view.shadowPixels)
    }
}
