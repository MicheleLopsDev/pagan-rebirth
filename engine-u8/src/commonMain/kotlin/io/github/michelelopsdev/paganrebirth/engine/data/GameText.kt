// Porting di crates/u8data/src/text.rs del fork.
package io.github.michelelopsdev.paganrebirth.engine.data

/**
 * Il testo del gioco è nel set di caratteri del DOS (code page 437): un byte per lettera,
 * le lettere accentate da 0x80 in su (à 0x85, è 0x8A, é 0x82, ì 0x8D, ò 0x95, ù 0x97).
 * I caratteri del gioco hanno un disegno per byte, quindi una traduzione può usare solo queste lettere.
 */
object GameText {
    /** Le lettere della code page 437 da 0x80 a 0xFF. */
    private const val HIGH =
        "ÇüéâäàåçêëèïîìÄÅ" + "ÉæÆôöòûùÿÖÜ¢£¥₧ƒ" + "áíóúñÑªº¿⌐¬½¼¡«»" + "░▒▓│┤╡╢╖╕╣║╗╝╜╛┐" +
            "└┴┬├─┼╞╟╚╔╩╦╠═╬╧" + "╨╤╥╙╘╒╓╫╪┘┌█▄▌▐▀" + "αßΓπΣσµτΦΘΩδ∞φε∩" + "≡±≥≤⌠⌡÷≈°∙·√ⁿ²■ "

    /** I byte del gioco come testo. */
    fun decode(bytes: ByteArray, from: Int = 0, to: Int = bytes.size): String = buildString(to - from) {
        for (i in from until to) {
            val b = bytes[i].toInt() and 0xFF
            append(if (b < 0x80) b.toChar() else HIGH[b - 0x80])
        }
    }

    /** Il byte del gioco per una lettera, o null se il gioco non ce l'ha. */
    fun byteOf(c: Char): Int? = when {
        c.code < 0x80 -> c.code
        else -> HIGH.indexOf(c).takeIf { it >= 0 }?.plus(0x80)
    }

    /** Il gioco sa scrivere [c]? */
    fun canEncode(c: Char): Boolean = byteOf(c) != null

    /** Il testo come byte del gioco; le lettere che il gioco non ha diventano '?'. */
    fun encode(text: String): ByteArray = ByteArray(text.length) { (byteOf(text[it]) ?: '?'.code).toByte() }
}
