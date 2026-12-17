package io.github.michelelopsdev.paganrebirth.ui

import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Il filtro CRT (docs/29-sessione-18-filtri-grafici.md): lo shader si compila e scurisce tra le righe. */
class CrtTest {
    @Test
    fun `lo shader si compila e scurisce tra le righe`() {
        assertNotNull(Crt.effect, "lo shader SkSL non si compila")
        // Un'immagine bianca di 8x6 pixel, disegnata quattro volte più grande.
        val bitmap = Bitmap().apply { allocPixels(ImageInfo.makeN32(8, 6, ColorAlphaType.OPAQUE)) }
        bitmap.erase(0xFFFFFFFF.toInt())
        val picture = Image.makeFromBitmap(bitmap)
        val surface = Surface.makeRasterN32Premul(32, 24)
        val shader = assertNotNull(Crt.shader(picture, 0f, 0f, 32f, 24f))
        surface.canvas.drawRect(Rect.makeWH(32f, 24f), Paint().apply { this.shader = shader })
        val out = Bitmap().apply { allocN32Pixels(32, 24) }
        surface.readPixels(out, 0, 0)
        /** La luce di una riga della finestra, sommata su tre colonne (una striscia per colore). */
        fun light(y: Int) = (12 until 15).sumOf { x ->
            val c = out.getColor(x, y)
            ((c shr 16) and 0xFF) + ((c shr 8) and 0xFF) + (c and 0xFF)
        }
        // Riga 1 della figura: in mezzo alle righe della finestra 4-7 (y 6 è vicino al centro, y 8 al bordo).
        assertTrue(light(6) > light(8) + 30, "tra le righe deve essere più buio: ${light(6)} contro ${light(8)}")
        // Le strisce: la colonna rossa ha più rosso della verde.
        val red = out.getColor(12, 6)
        val green = out.getColor(13, 6)
        assertTrue(((red shr 16) and 0xFF) >= ((green shr 16) and 0xFF))
        assertEquals(0xFF, (out.getColor(12, 6) ushr 24))
    }
}
