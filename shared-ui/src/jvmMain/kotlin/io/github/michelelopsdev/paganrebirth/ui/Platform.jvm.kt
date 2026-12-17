package io.github.michelelopsdev.paganrebirth.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.pointer.PointerIcon
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteSheet
import java.awt.Point
import java.awt.Toolkit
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

actual fun gamePointerIcon(sheet: SpriteSheet, frame: Int, scale: Int): PointerIcon? {
    val f = sheet.frames.getOrNull(frame)?.takeIf { it.width > 0 && it.height > 0 } ?: return null
    // Disegnato con l'aggancio in (xoff, yoff), come il fork (che non lo lascia uscire dall'immagine).
    val hx = f.xoff.coerceIn(0, f.width - 1)
    val hy = f.yoff.coerceIn(0, f.height - 1)
    val small = FrameBuffer(f.width, f.height)
    sheet.draw(frame, hx, hy, false, small)
    val toolkit = runCatching { Toolkit.getDefaultToolkit() }.getOrNull() ?: return null
    // (Il sistema ha una misura massima: oltre, l'immagine verrebbe tagliata.)
    val best = toolkit.getBestCursorSize(f.width * scale, f.height * scale)
    val s = (minOf(best.width / f.width, best.height / f.height)).coerceIn(1, maxOf(scale, 1))
    val image = BufferedImage(maxOf(best.width, f.width * s), maxOf(best.height, f.height * s), BufferedImage.TYPE_INT_ARGB)
    for (y in 0 until f.height * s) for (x in 0 until f.width * s) image.setRGB(x, y, small.argb[(y / s) * f.width + x / s])
    return runCatching { PointerIcon(toolkit.createCustomCursor(image, Point(hx * s, hy * s), "u8-$frame-$s")) }.getOrNull()
}

actual fun platformPads(): PadReader? = GlfwPads.open()

actual fun hiddenPointerIcon(): PointerIcon? = runCatching {
    val image = BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)
    PointerIcon(Toolkit.getDefaultToolkit().createCustomCursor(image, Point(0, 0), "u8-hidden"))
}.getOrNull()
