package io.github.michelelopsdev.paganrebirth.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteSheet

// Le parti della piattaforma su Android (docs/57).

actual fun decodePng(bytes: ByteArray): IntArray? {
    val options = BitmapFactory.Options().apply { inPremultiplied = false }
    val image = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
    val pixels = IntArray(image.width * image.height)
    image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
    image.recycle()
    return pixels
}

actual fun FrameBuffer.toImageBitmap(): ImageBitmap {
    val image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    image.setPixels(argb, 0, width, 0, 0, width, height)
    return image.asImageBitmap()
}

actual fun platformAudio(): AudioOut = AndroidAudio()

/** Sul telefono non c'è un puntatore da disegnare (con un mouse collegato resta la freccia di sistema). */
actual fun gamePointerIcon(sheet: SpriteSheet, frame: Int, scale: Int): PointerIcon? = null

/** Il pad Android arriva nella sessione A4; i suoi tasti intanto arrivano come tasti. */
actual fun platformPads(): PadReader? = AndroidPads.state

actual fun hiddenPointerIcon(): PointerIcon? = null

/** Il filtro CRT su Android arriva più avanti: false, e si disegna come Pixel. */
actual fun DrawScope.drawCrt(image: ImageBitmap, offset: IntOffset, size: IntSize): Boolean = false
