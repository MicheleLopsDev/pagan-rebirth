// Porting di crates/u8data/src/palette.rs (Palette).
package io.github.michelelopsdev.paganrebirth.engine.data

/**
 * La palette del gioco, STATIC/U8PAL.PAL: 4 byte di intestazione, poi 256 colori RGB a 6 bit.
 * I colori sono Int ARGB (0xAARRGGBB), il formato di Bitmap su Android e di BufferedImage sul PC.
 */
class Palette private constructor(private val colors: IntArray) {

    /** Il colore ARGB dell'indice (0-255), sempre opaco. */
    operator fun get(index: Int): Int = colors[index]

    companion object {
        const val SIZE = 256
        private const val HEADER_SIZE = 4
        const val FILE_SIZE = HEADER_SIZE + SIZE * 3

        fun parse(bytes: ByteArray): Palette {
            require(bytes.size >= FILE_SIZE) { "palette troppo corta: ${bytes.size} byte invece di $FILE_SIZE" }
            return Palette(IntArray(SIZE) { i ->
                val at = HEADER_SIZE + i * 3
                argb(sixBitTo8(bytes[at].toInt()), sixBitTo8(bytes[at + 1].toInt()), sixBitTo8(bytes[at + 2].toInt()))
            })
        }

        /** Un canale VGA a 6 bit portato a 8 bit: 0 resta 0, 63 diventa 255. */
        fun sixBitTo8(value: Int): Int {
            val v = value and 63
            return (v shl 2) or (v shr 4)
        }

        fun argb(red: Int, green: Int, blue: Int, alpha: Int = 255): Int =
            (alpha shl 24) or (red shl 16) or (green shl 8) or blue
    }
}
