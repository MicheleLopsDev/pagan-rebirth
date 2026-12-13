package io.github.michelelopsdev.paganrebirth.extractor

import java.io.File
import javax.imageio.ImageIO
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** --map sulla copia del maintainer (docs/13-sessione-3-mappe.md). Senza u8.game.dir il test non fa nulla. */
class RealMapTest {
    private val gameFolder: File? = System.getProperty("u8.game.dir")?.let(::File)?.takeIf { it.isDirectory }

    @Test
    fun `la mappa 3 diventa un PNG della misura attesa`() {
        val game = gameFolder ?: return
        val out = createTempDirectory("u8-mappa").toFile()
        try {
            val png = out.resolve("map-003.png")
            val image = assertNotNull(mapCommand(3, game, png))
            assertEquals(8702 to 4791, image.width to image.height)
            val read = ImageIO.read(png)
            assertEquals(image.width to image.height, read.width to read.height)
        } finally {
            out.deleteRecursively()
        }
    }

    @Test
    fun `una mappa che non esiste non scrive niente`() {
        val game = gameFolder ?: return
        val png = createTempDirectory("u8-mappa").toFile().resolve("map-999.png")
        assertNull(mapCommand(999, game, png))
        assertEquals(false, png.exists())
        png.parentFile.deleteRecursively()
    }
}
