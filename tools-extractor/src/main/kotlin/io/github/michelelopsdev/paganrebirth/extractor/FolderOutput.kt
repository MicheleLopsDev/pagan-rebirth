package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.graphics.ExtractOutput
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** Scrive l'estrazione in una cartella del PC; i PNG con ImageIO di Java. */
class FolderOutput(private val root: File) : ExtractOutput {

    override fun writePng(path: String, width: Int, height: Int, argb: IntArray) {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        image.setRGB(0, 0, width, height, argb, 0, width)
        check(ImageIO.write(image, "png", fileFor(path))) { "ImageIO non sa scrivere PNG" }
    }

    override fun writeText(path: String, text: String) {
        fileFor(path).writeText(text, Charsets.UTF_8)
    }

    override fun writeBytes(path: String, bytes: ByteArray) {
        fileFor(path).writeBytes(bytes)
    }

    private fun fileFor(path: String): File = root.resolve(path).also { it.parentFile.mkdirs() }
}
