package io.github.michelelopsdev.paganrebirth.engine.data

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShapeReaderTest {
    /** Un fotogramma come lo scrive il gioco: 8 byte non usati, intestazione, posizioni delle righe, dati RLE. */
    private fun frameOf(compression: Int, width: Int, height: Int, xoff: Int, yoff: Int, rows: List<ByteArray>): ByteArray {
        val header = ByteArray(8) + le16(compression) + le16(width) + le16(height) + le16(xoff) + le16(yoff)
        var start = 0
        val lines = rows.mapIndexed { y, row -> le16(start + (height - y) * 2).also { start += row.size } }
        return header + lines.fold(ByteArray(0)) { all, line -> all + line } + rows.fold(ByteArray(0)) { all, row -> all + row }
    }

    /** Una shape: 4 byte non usati, numero di fotogrammi, tabella da 6 byte, poi i fotogrammi; null = posizione 0. */
    private fun shapeOf(vararg frames: ByteArray?): ByteArray {
        val table = ByteArray(frames.size * 6)
        var offset = 6 + table.size
        frames.forEachIndexed { i, frame ->
            if (frame != null) {
                table[i * 6] = offset.toByte()
                table[i * 6 + 1] = (offset shr 8).toByte()
                table[i * 6 + 2] = (offset shr 16).toByte()
                table[i * 6 + 4] = frame.size.toByte()
                table[i * 6 + 5] = (frame.size shr 8).toByte()
                offset += frame.size
            }
        }
        return ByteArray(4) + le16(frames.size) + table + frames.filterNotNull().fold(ByteArray(0)) { all, f -> all + f }
    }

    private fun le16(value: Int) = bytesOf(value and 0xFF, (value shr 8) and 0xFF)

    // Riga 0: salta 1, poi 2 pixel (5, 6), poi salta 1 e finisce. Riga 1: 4 pixel (1, 2, 3, 4).
    private val plainFrame = frameOf(0, 4, 2, 1, 2, listOf(bytesOf(1, 2, 5, 6, 1), bytesOf(0, 4, 1, 2, 3, 4)))

    // Compressione 1: riga 0 riempita con 9; riga 1: 2 pixel (7, 8), poi salta 1.
    private val filledFrame = frameOf(1, 3, 2, 0, 0, listOf(bytesOf(0, (3 shl 1) or 1, 9), bytesOf(0, 2 shl 1, 7, 8, 1)))

    @Test
    fun `fotogramma senza compressione`() {
        val frame = ShapeReader.read(shapeOf(plainFrame)).single()
        assertEquals(4, frame.width)
        assertEquals(2, frame.height)
        assertEquals(1, frame.xoff)
        assertEquals(2, frame.yoff)
        assertFalse(frame.isOpaque(0, 0))
        assertEquals(listOf(5, 6), listOf(frame.index(1, 0), frame.index(2, 0)))
        assertFalse(frame.isOpaque(3, 0))
        assertEquals(listOf(1, 2, 3, 4), (0..3).map { frame.index(it, 1) })
    }

    @Test
    fun `fotogramma con riempimento`() {
        val frame = ShapeReader.read(shapeOf(filledFrame)).single()
        assertEquals(listOf(9, 9, 9), (0..2).map { frame.index(it, 0) })
        assertEquals(listOf(7, 8), listOf(frame.index(0, 1), frame.index(1, 1)))
        assertFalse(frame.isOpaque(2, 1))
    }

    @Test
    fun `fotogrammi vuoti senza errore`() {
        val frames = ShapeReader.read(shapeOf(null, frameOf(0, 0, 5, 3, 4, emptyList()), frameOf(2, 4, 2, 0, 0, emptyList()), plainFrame))
        assertEquals(4, frames.size)
        assertTrue(frames[0].isEmpty)
        assertTrue(frames[1].isEmpty)
        assertEquals(3, frames[1].xoff, "il punto di aggancio resta")
        assertTrue(frames[2].isEmpty, "compressione 2 non esiste: vuoto")
        assertFalse(frames[3].isEmpty)
    }

    @Test
    fun `una riga che esce dai dati è un errore`() {
        val broken = frameOf(0, 4, 1, 0, 0, listOf(bytesOf(0, 4, 1, 2)))
        assertFailsWith<ShapeFormatException> { ShapeReader.read(shapeOf(broken)) }
    }

    @Test
    fun `una tabella dei fotogrammi che esce dai dati è un errore`() {
        assertFailsWith<ShapeFormatException> { ShapeReader.read(bytesOf(0, 0, 0, 0, 3, 0, 1, 2)) }
        assertFailsWith<ShapeFormatException> { ShapeReader.read(bytesOf(0, 0)) }
    }

    @Test
    fun `byte a caso non fanno mai cadere il lettore`() {
        val random = Random(8)
        repeat(500) {
            val bytes = random.nextBytes(random.nextInt(0, 300))
            try {
                ShapeReader.read(bytes)
            } catch (_: ShapeFormatException) {
                // l'unico errore ammesso
            }
        }
    }

    @Test
    fun `pixel ARGB con e senza traslucenza`() {
        val paletteBytes = ByteArray(Palette.FILE_SIZE).also { it[4 + 3 * 9] = 63 } // colore 9: rosso
        val palette = Palette.parse(paletteBytes)
        val frame = ShapeReader.read(shapeOf(filledFrame)).single()
        val plain = frame.toArgb(palette, null)
        assertEquals(palette[9], plain[0])
        assertEquals(0, plain[5], "trasparente")
        // Il 9 sta tra 8 e 14: in una shape traslucida diventa il secondo colore di XForm.
        val translucent = frame.toArgb(palette, XForm.DEFAULT)
        assertEquals(XForm.DEFAULT.blendColor(9), translucent[0])
        assertEquals(0, translucent[5], "trasparente anche qui")
    }

    @Test
    fun `hit e bordo sinistro anche specchiato`() {
        val frame = ShapeReader.read(shapeOf(plainFrame)).single()
        assertTrue(frame.hit(1, 0))
        assertFalse(frame.hit(0, 0))
        assertFalse(frame.hit(4, 0))
        assertFalse(frame.hit(-1, 1))
        assertEquals(-1, frame.left(flip = false))
        assertEquals(-2, frame.left(flip = true))
    }

    @Test
    fun `drawArgb scrive nell'atlante alla posizione data`() {
        val palette = Palette.parse(ByteArray(Palette.FILE_SIZE).also { it[4 + 3 * 5] = 63 })
        val frame = ShapeReader.read(shapeOf(plainFrame)).single()
        val atlas = IntArray(6 * 3)
        frame.drawArgb(palette, null, atlas, 6, 2, 1)
        assertContentEquals(intArrayOf(0, 0, 0, palette[5], palette[6], 0), atlas.copyOfRange(6, 12))
    }
}
