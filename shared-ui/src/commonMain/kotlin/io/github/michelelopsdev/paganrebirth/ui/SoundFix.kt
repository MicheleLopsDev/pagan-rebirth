// Porting di src/soundfix.rs di PaganRebuild (scareglow23, GPL-3.0-or-later): effetti e voci più puliti.
package io.github.michelelopsdev.paganrebirth.ui

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Il suono più pulito (docs/41, opzione `suono_pulito`): un WAV a 8 bit (quasi sempre a 11 kHz) rifatto a 16 bit e
 * 44,1 kHz, senza spostamento dal centro, con le estremità che entrano ed escono piano, il fruscio delle code abbassato
 * e una conversione con un filtro sinc che non lascia passare niente sopra quello che c'è nella registrazione.
 */
object SoundFix {
    const val RATE = 44_100
    private const val TAPS = 24
    private const val CUTOFF = 0.92f
    private const val PHASES = 512
    private const val HEADER = 44

    /** Il WAV [wav] rifatto; un WAV non a 8 bit, o troppo corto, resta com'è. */
    fun enhance(wav: ByteArray): ByteArray {
        if (wav.size <= HEADER || le16(wav, 34) != 8 || le16(wav, 22) != 1) return wav
        val rate = le32(wav, 24)
        val pcm = FloatArray(wav.size - HEADER) { ((wav[HEADER + it].toInt() and 0xFF) - 128) / 128f }
        removeOffset(pcm)
        fadeEnds(pcm, rate)
        quietDownHiss(pcm, rate)
        return wav16(resample(pcm, rate))
    }

    private fun le16(b: ByteArray, at: Int) = (b[at].toInt() and 0xFF) or ((b[at + 1].toInt() and 0xFF) shl 8)
    private fun le32(b: ByteArray, at: Int) = le16(b, at) or (le16(b, at + 2) shl 16)

    /** Uno spostamento fisso dal centro fa un clic quando il suono parte e finisce. */
    private fun removeOffset(x: FloatArray) {
        val mean = x.sum() / x.size
        if (abs(mean) > 0.5f / 128f) for (i in x.indices) x[i] -= mean
    }

    /** I primi e gli ultimi 3 millisecondi entrano ed escono piano. */
    private fun fadeEnds(x: FloatArray, rate: Int) {
        val n = minOf(rate * 3 / 1000, x.size / 4).coerceAtLeast(1)
        for (i in 0 until n) {
            val g = i.toFloat() / n
            x[i] *= g
            x[x.size - 1 - i] *= g
        }
    }

    /** Dove il suono non è più forte dei gradini degli 8 bit si abbassa piano (una porta morbida che segue l'inviluppo). */
    private fun quietDownHiss(x: FloatArray, rate: Int) {
        val closed = 1.2f / 128f
        val open = 4f / 128f
        val r = rate.toFloat()
        val attack = 1 - exp(-1f / (0.001f * r))
        val release = 1 - exp(-1f / (0.080f * r))
        val smooth = 1 - exp(-1f / (0.010f * r))
        var env = 0f
        var gain = 1f
        for (i in x.indices) {
            val a = abs(x[i])
            env += (a - env) * if (a > env) attack else release
            val t = ((env - closed) / (open - closed)).coerceIn(0f, 1f)
            gain += (t * t * (3 - 2 * t) - gain) * smooth
            x[i] *= gain
        }
    }

    private fun sinc(t: Float): Float = if (abs(t) < 1e-6f) 1f else (PI.toFloat() * t).let { sin(it) / it }

    /** La finestra di Blackman su -1..1. */
    private fun window(t: Float): Float {
        if (abs(t) >= 1f) return 0f
        val p = PI.toFloat() * (t + 1)
        return 0.42f - 0.5f * cos(p) + 0.08f * cos(2 * p)
    }

    /** Da [rate] a 44,1 kHz con un passa basso sinc con finestra: i pesi calcolati una volta per ogni fase. */
    private fun resample(x: FloatArray, rate: Int): FloatArray {
        val step = rate.toDouble() / RATE
        val fc = CUTOFF * minOf(1.0, 1.0 / step).toFloat()
        val taps = ceil(TAPS / fc).toInt()
        val width = 2 * taps
        val table = FloatArray((PHASES + 1) * width)
        for (ph in 0..PHASES) {
            val frac = ph.toFloat() / PHASES
            var norm = 0f
            for (k in 0 until width) {
                val t = (k - taps + 1) - frac
                val w = fc * sinc(fc * t) * window(t / taps)
                table[ph * width + k] = w
                norm += w
            }
            for (k in 0 until width) table[ph * width + k] /= norm
        }
        val n = floor(x.size / step).toInt()
        return FloatArray(n) { i ->
            val pos = i * step
            val centre = floor(pos).toInt()
            val row = ((pos - centre) * PHASES).roundToInt() * width
            val first = centre - taps + 1
            var acc = 0f
            for (k in 0 until width) {
                val j = first + k
                if (j in x.indices) acc += table[row + k] * x[j]
            }
            acc
        }
    }

    /** Un WAV mono a 16 bit e 44,1 kHz con i campioni [x] (-1..1). */
    private fun wav16(x: FloatArray): ByteArray {
        val data = x.size * 2
        val out = ByteArray(HEADER + data)
        fun text(at: Int, s: String) = s.encodeToByteArray().copyInto(out, at)
        fun put32(at: Int, v: Int) { for (i in 0..3) out[at + i] = (v shr (8 * i)).toByte() }
        fun put16(at: Int, v: Int) { for (i in 0..1) out[at + i] = (v shr (8 * i)).toByte() }
        text(0, "RIFF"); put32(4, 36 + data); text(8, "WAVE")
        text(12, "fmt "); put32(16, 16); put16(20, 1); put16(22, 1)
        put32(24, RATE); put32(28, RATE * 2); put16(32, 2); put16(34, 16)
        text(36, "data"); put32(40, data)
        for (i in x.indices) put16(HEADER + 2 * i, (x[i] * 32767f).roundToInt().coerceIn(-32768, 32767))
        return out
    }
}
