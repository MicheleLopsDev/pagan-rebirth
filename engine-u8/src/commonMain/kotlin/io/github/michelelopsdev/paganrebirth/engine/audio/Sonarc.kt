// Porting di crates/u8data/src/sound.rs del fork, che lo ha preso da SonarcAudioSample di Pentagram/ScummVM.
package io.github.michelelopsdev.paganrebirth.engine.audio

import io.github.michelelopsdev.paganrebirth.engine.data.readInt16
import io.github.michelelopsdev.paganrebirth.engine.data.readUInt16
import io.github.michelelopsdev.paganrebirth.engine.data.readUInt32

/**
 * La compressione Sonarc di SOUND.FLX (effetti) ed E<shape>.FLX (parlato). Un campione: u32 numero
 * di campioni, u16 frequenza, poi blocchi da 0x20. Un blocco: u16 byte, u16 campioni, u16 di riempimento
 * (tutte le parole del blocco in XOR danno 0xACED), u8 modo + 8, u8 ordine, `ordine` coefficienti i16
 * della predizione lineare (virgola fissa 4.12), poi i residui a lunghezza variabile.
 */
object Sonarc {
    const val CHECKSUM = 0xACED
    const val DATA_START = 0x20
    private const val MAX_LENGTH = 0x100_0000
    private const val LONG_SKIP = 0x100

    /** (numero di campioni, frequenza) dall'intestazione, senza decodificare; null se non è un campione. */
    fun length(bytes: ByteArray): Pair<Int, Int>? {
        if (bytes.size < 6) return null
        val rate = bytes.readUInt16(4)
        return (bytes.readUInt32(0).toInt() to rate).takeIf { rate > 0 }
    }

    /** Il campione decodificato; null se non è un campione o se un blocco è rovinato. */
    fun decode(bytes: ByteArray): Sample? {
        if (bytes.size < DATA_START) return null
        val length = bytes.readUInt32(0)
        val rate = bytes.readUInt16(4)
        if (rate == 0 || length > MAX_LENGTH) return null
        val pcm = ByteArray(length.toInt())
        var filled = 0
        var at = DATA_START
        // I campioni lunghi (oltre 32.767) cominciano con un blocco finto di 0x20 byte e 0x100 byte da saltare,
        // come in SonarcAudioSample di ScummVM. Il fork non lo fa e perde 7 battute del parlato.
        if (bytes.readUInt16(DATA_START) == 0x20 && length > 32_767) at += LONG_SKIP
        while (at + 8 <= bytes.size && filled < pcm.size) {
            val size = bytes.readUInt16(at)
            if (size < 8 || at + size > bytes.size) break
            val frame = decodeFrame(bytes, at, size) ?: return null
            val n = minOf(frame.size, pcm.size - filled)
            for (i in 0 until n) pcm[filled + i] = frame[i].toByte()
            filled += n
            at += size
        }
        if (filled == 0) return null
        return Sample(rate, if (filled == pcm.size) pcm else pcm.copyOf(filled))
    }

    /** Il controllo del blocco: tutte le parole in XOR. */
    fun checksum(bytes: ByteArray, at: Int, size: Int): Int {
        var c = 0
        for (i in 0 until size / 2) c = c xor bytes.readUInt16(at + i * 2)
        return c
    }

    private fun decodeFrame(bytes: ByteArray, at: Int, size: Int): IntArray? {
        if (checksum(bytes, at, size) != CHECKSUM) return null
        val count = bytes.readUInt16(at + 2)
        val mode = ((bytes[at + 6].toInt() and 0xFF) - 8).coerceIn(0, 13)
        val order = bytes[at + 7].toInt() and 0xFF
        val coded = at + 8 + 2 * order
        if (coded > at + size) return null
        val out = residuals(mode, count, bytes, coded, at + size)
        predict(order, out, bytes, at + 8)
        // Ripara i campioni che hanno superato il fondo scala.
        for (i in 1 until out.size) if (out[i] == 0 && out[i - 1] > 192) out[i] = 0xFF
        return out
    }

    /** I residui: per ogni campione, una fila di bit a 1 dice quanti bit seguono. */
    private fun residuals(fullMode: Int, count: Int, src: ByteArray, from: Int, to: Int): IntArray {
        val zeroSpecial = fullMode >= 7
        val mode = if (zeroSpecial) fullMode - 7 else fullMode
        val out = IntArray(count)
        var data = 0
        var bits = 0
        var next = from
        for (i in 0 until count) {
            while (bits <= 24 && next < to) {
                data = data or ((src[next++].toInt() and 0xFF) shl maxOf(bits, 0))
                bits += 8
            }
            if (zeroSpecial) {
                val bit = data and 1
                data = data ushr 1
                bits -= 1
                if (bit == 0) {
                    out[i] = 0x80
                    continue
                }
            }
            val ones = (data and 0xFF).inv().countTrailingZeroBits().coerceAtMost(8)
            val s: Int
            if (ones == 0) {
                data = data ushr 1
                s = (((data and 0xFF) shl (7 - mode)) and 0xFF).toByte().toInt() shr (7 - mode)
                data = data ushr (mode + 1)
                bits -= mode + 2
            } else if (ones < 7 - mode) {
                data = data ushr (ones + 1)
                val sh = 7 - mode - ones
                var v = ((data and 0xFF) shl sh) and 0x7F
                if (v and 0x40 == 0) v = v or 0x80
                data = data ushr (mode + ones)
                bits -= mode + 2 * ones + 1
                s = v.toByte().toInt() shr sh
            } else {
                data = data ushr (7 - mode)
                var v = data and 0x7F
                if (v and 0x40 == 0) v = v or 0x80
                data = data ushr 7
                bits -= 14 - mode
                s = v.toByte().toInt()
            }
            out[i] = (s + 0x80) and 0xFF
        }
        return out
    }

    /**
     * La predizione lineare: ogni campione si corregge con i [order] precedenti pesati. Prima dell'inizio
     * del blocco i campioni valgono -128: è una stranezza del decodificatore originale su cui contava
     * il codificatore (con altri valori si sentono dei clic).
     */
    private fun predict(order: Int, out: IntArray, bytes: ByteArray, factorsAt: Int) {
        val k = IntArray(order) { bytes.readInt16(factorsAt + it * 2) }
        for (i in out.indices) {
            var acc = 0
            for (j in 0 until order) {
                val p = i - (j + 1)
                val prev = if (p >= 0) (out[p] xor 0x80).toByte().toInt() else -128
                acc += prev * k[j]
            }
            out[i] = (out[i] - ((acc + 0x800) shr 12)) and 0xFF
        }
    }
}
