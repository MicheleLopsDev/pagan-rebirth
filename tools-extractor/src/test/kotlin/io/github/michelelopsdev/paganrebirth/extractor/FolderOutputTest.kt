package io.github.michelelopsdev.paganrebirth.extractor

import javax.imageio.ImageIO
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class FolderOutputTest {
    private val folder = createTempDirectory("u8-uscita").toFile()

    @AfterTest
    fun cleanUp() {
        folder.deleteRecursively()
    }

    @Test
    fun `il PNG si rilegge con gli stessi pixel, anche semitrasparenti`() {
        val pixels = intArrayOf(0xFFFF0000.toInt(), 0, 0x8000FF00.toInt(), 0xFF0000FF.toInt())
        FolderOutput(folder).writePng("shapes/0001.png", 2, 2, pixels)
        val image = ImageIO.read(folder.resolve("shapes/0001.png"))
        assertEquals(2, image.width)
        assertEquals(pixels.toList(), image.getRGB(0, 0, 2, 2, null, 0, 2).toList())
    }

    @Test
    fun `il testo si scrive in UTF-8 nelle sottocartelle`() {
        FolderOutput(folder).writeText("fonts/fonts.json", "àèìòù")
        assertEquals("àèìòù", folder.resolve("fonts/fonts.json").readText(Charsets.UTF_8))
    }
}
