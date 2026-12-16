package io.github.michelelopsdev.paganrebirth.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO

actual fun decodePng(bytes: ByteArray): IntArray? {
    val image = ImageIO.read(ByteArrayInputStream(bytes)) ?: return null
    return image.getRGB(0, 0, image.width, image.height, null, 0, image.width)
}

actual fun FrameBuffer.toImageBitmap(): ImageBitmap {
    val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
    image.setRGB(0, 0, width, height, argb, 0, width)
    return image.toComposeImageBitmap()
}

actual fun platformAudio(): AudioOut = JvmAudio()
