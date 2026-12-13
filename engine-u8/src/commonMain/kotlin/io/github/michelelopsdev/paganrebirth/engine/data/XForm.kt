// Porting di crates/u8data/src/palette.rs (XForm).
package io.github.michelelopsdev.paganrebirth.engine.data

/**
 * I colori traslucidi, STATIC/XFORMPAL.DAT. Nelle shape traslucide (flag TRANSL) gli indici 8-14
 * non si disegnano col colore della palette ma mescolano uno di questi colori con lo sfondo
 * (vetri, bagliori, ombre). La tabella [unseenIndex] serve a disegnare l'Avatar "non visto":
 * ogni colore dietro di lui diventa un altro colore della palette.
 */
class XForm private constructor(private val blendColors: IntArray, private val unseenTable: IntArray) {

    /** Il colore ARGB, semitrasparente, che sostituisce l'indice in una shape traslucida; null fuori da 8-14. */
    fun blendColor(index: Int): Int? = if (index in FIRST_INDEX until FIRST_INDEX + COUNT) blendColors[index - FIRST_INDEX] else null

    /** L'indice della palette che si vede al posto di [index] dietro l'Avatar non visto. */
    fun unseenIndex(index: Int): Int = unseenTable[index]

    /** Il colore ARGB mostrato al posto di [argb] dietro l'Avatar non visto: il colore più vicino della palette, ricolorato. */
    fun unseen(palette: Palette, argb: Int): Int {
        val nearest = (0 until Palette.SIZE).minBy { distance(palette[it], argb) }
        return palette[unseenTable[nearest]]
    }

    private fun distance(a: Int, b: Int): Int {
        val r = (a shr 16 and 0xFF) - (b shr 16 and 0xFF)
        val g = (a shr 8 and 0xFF) - (b shr 8 and 0xFF)
        val bl = (a and 0xFF) - (b and 0xFF)
        return r * r + g * g + bl * bl
    }

    companion object {
        const val FIRST_INDEX = 8
        const val COUNT = 7

        /** I valori del file, per quando manca (dal fork). La tabella dell'Avatar non visto non cambia nulla. */
        val DEFAULT = XForm(
            intArrayOf(
                Palette.argb(109, 109, 109, 101),
                Palette.argb(36, 36, 36, 142),
                Palette.argb(190, 195, 105, 93),
                Palette.argb(255, 255, 255, 81),
                Palette.argb(255, 81, 81, 146),
                Palette.argb(60, 60, 255, 215),
                Palette.argb(0, 0, 121, 134),
            ),
            IntArray(Palette.SIZE) { it },
        )

        /**
         * Voce 1: per ogni indice da 8 a 14, rosso, verde, blu e alfa a 6 bit (alfa su 63).
         * Voce 0: la tabella di 256 byte dell'Avatar non visto.
         * Restituisce null se manca la voce 1: chi chiama usa [DEFAULT].
         */
        fun parse(flex: FlexArchive): XForm? {
            val colors = flex.entry(1)?.takeIf { it.size >= COUNT * 4 } ?: return null
            val unseen = flex.entry(0)?.takeIf { it.size >= Palette.SIZE }
                ?.let { table -> IntArray(Palette.SIZE) { table.readUInt8(it) } }
                ?: IntArray(Palette.SIZE) { it }
            val blend = IntArray(COUNT) { i ->
                val at = i * 4
                val alpha = (minOf(colors.readUInt8(at + 3), 63) * 255 + 31) / 63
                Palette.argb(
                    Palette.sixBitTo8(colors.readUInt8(at)),
                    Palette.sixBitTo8(colors.readUInt8(at + 1)),
                    Palette.sixBitTo8(colors.readUInt8(at + 2)),
                    alpha,
                )
            }
            return XForm(blend, unseen)
        }
    }
}
