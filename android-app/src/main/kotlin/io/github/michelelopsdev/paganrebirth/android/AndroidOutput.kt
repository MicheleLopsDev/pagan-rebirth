package io.github.michelelopsdev.paganrebirth.android

import android.graphics.Bitmap
import io.github.michelelopsdev.paganrebirth.content.graphics.ExtractOutput
import java.io.File

/** L'estrazione nella cartella dell'app (docs/61), come FolderOutput sul PC; i PNG con Bitmap invece di ImageIO. */
class AndroidOutput(private val root: File) : ExtractOutput {
    override fun writePng(path: String, width: Int, height: Int, argb: IntArray) {
        val bitmap = Bitmap.createBitmap(argb, width, height, Bitmap.Config.ARGB_8888)
        fileFor(path).outputStream().buffered().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) { "PNG" } }
        bitmap.recycle()
    }

    override fun writeText(path: String, text: String) = fileFor(path).writeText(text, Charsets.UTF_8)

    override fun writeBytes(path: String, bytes: ByteArray) = fileFor(path).writeBytes(bytes)

    private fun fileFor(path: String): File = root.resolve(path).also { it.parentFile?.mkdirs() }
}
