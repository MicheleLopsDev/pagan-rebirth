// Porting di crates/u8data/src/credits.rs del fork.
package io.github.michelelopsdev.paganrebirth.engine.data

/**
 * STATIC/ECREDITS.DAT (la prima lettera è la lingua) e STATIC/QUOTES.DAT: testo cifrato alla leggera,
 * ogni byte in XOR con un valore che dipende dalla sua posizione; le righe sono separate da zeri.
 * Le righe tengono i segni di impaginazione dell'originale: + titolo, & giallo centrato, } rosso centrato,
 * ~ giallo rientrato, @ fine, * a capo.
 */
object Credits {
    /** Le righe del file, in chiaro. */
    fun decode(bytes: ByteArray): List<String> {
        val plain = ByteArray(bytes.size) { i -> (bytes[i].toInt() xor key(i)).toByte() }
        return GameText.decode(plain).split('\u0000').map { it.replace("%%", "%") }
    }

    /** Il valore con cui il gioco cifra il byte alla posizione [i]. */
    fun key(i: Int): Int = when (i) {
        0, 1 -> 0
        2 -> 0xE1
        else -> (0x20 * (i + 1) + (i shr 1) + (i % 0x40) * ((i and 0xC0) shr 6) * 0x40) and 0xFF
    }
}
