// Porting di parse_shape e frame_at di crates/u8data/src/shape.rs.
package io.github.michelelopsdev.paganrebirth.engine.data

/**
 * Decodifica le shape: le voci di U8SHAPES.FLX, U8GUMPS.FLX, U8FONTS.FLX e il file U8MOUSE.SHP.
 * Formato in docs/07-analisi-dei-formati.md, punto 3.3.
 */
object ShapeReader {
    private const val FRAME_TABLE = 6
    private const val FRAME_ENTRY_SIZE = 6
    /** Byte non usati prima dell'intestazione di un fotogramma di una shape. */
    private const val FRAME_PREFIX = 8

    /**
     * L'elenco dei fotogrammi. Un fotogramma con posizione 0 o fuori dai dati è vuoto, come nel fork.
     * Lancia [ShapeFormatException] se la tabella o una riga escono dai dati.
     */
    fun read(bytes: ByteArray): List<ShapeFrame> {
        if (bytes.size < FRAME_TABLE) throw ShapeFormatException("shape troppo corta: ${bytes.size} byte")
        val count = bytes.readUInt16(4)
        return List(count) { i ->
            val entry = FRAME_TABLE + i * FRAME_ENTRY_SIZE
            if (entry + FRAME_ENTRY_SIZE > bytes.size) throw ShapeFormatException("la tabella dei fotogrammi esce dai dati")
            val offset = bytes.readUInt24(entry)
            if (offset == 0 || offset >= bytes.size) ShapeFrame.empty() else frameAt(bytes, offset + FRAME_PREFIX)
        }
    }

    /**
     * Un fotogramma la cui intestazione (compressione, larghezza, altezza, xoff, yoff, righe) comincia a [start].
     * I fotogrammi dei filmati hanno prima solo 2 byte di tipo, non 8: per questo [start] si passa da fuori.
     */
    fun frameAt(bytes: ByteArray, start: Int): ShapeFrame {
        if (bytes.size < start + 10) throw ShapeFormatException("intestazione del fotogramma fuori dai dati")
        val compression = bytes.readUInt16(start)
        val width = bytes.readInt16(start + 2)
        val height = bytes.readInt16(start + 4)
        val xoff = bytes.readInt16(start + 6)
        val yoff = bytes.readInt16(start + 8)
        if (width <= 0 || height <= 0 || compression > 1) return ShapeFrame.empty(xoff, yoff)

        val lines = start + 10
        val rle = lines + height * 2
        if (rle > bytes.size) throw ShapeFormatException("le righe del fotogramma escono dai dati")
        val pixels = ByteArray(width * height)
        val opaque = BooleanArray(width * height)
        var p = 0
        fun next(): Int {
            if (p >= bytes.size) throw ShapeFormatException("i dati di una riga escono dal fotogramma")
            return bytes.readUInt8(p++)
        }
        for (y in 0 until height) {
            // La posizione della riga è scritta relativa a dove sta nell'indice delle righe.
            val lineOffset = bytes.readUInt16(lines + y * 2) - (height - y) * 2
            if (lineOffset < 0) throw ShapeFormatException("posizione di riga negativa")
            p = rle + lineOffset
            var x = 0
            while (true) {
                x += next() // salto trasparente
                if (x >= width) break
                var length = next()
                val fill = compression == 1 && length and 1 == 1
                if (compression == 1) length = length shr 1
                val fillValue = if (fill) next() else 0
                repeat(length) {
                    val value = if (fill) fillValue else next()
                    if (x < width) {
                        pixels[y * width + x] = value.toByte()
                        opaque[y * width + x] = true
                    }
                    x++
                }
                if (x >= width) break
            }
        }
        return ShapeFrame(width, height, xoff, yoff, pixels, opaque)
    }
}
