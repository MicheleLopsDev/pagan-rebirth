package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.audio.Sample
import io.github.michelelopsdev.paganrebirth.content.audio.WavFile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Il suono più pulito (docs/41): lunghezza, volume, fruscio, intestazione (le prove di `soundfix.rs`). */
class SoundFixTest {
    private fun samples(wav: ByteArray) = ShortArray((wav.size - 44) / 2) { i ->
        ((wav[44 + 2 * i].toInt() and 0xFF) or (wav[45 + 2 * i].toInt() shl 8)).toShort()
    }

    @Test
    fun `un seno a 11 kHz diventa lungo uguale a 44,1 kHz con lo stesso volume`() {
        val pcm = ByteArray(11025) { i -> (128 + 100 * sin(i * 2 * PI * 1000 / 11025)).toInt().toByte() }
        val out = SoundFix.enhance(WavFile.bytes(Sample(11025, pcm)))
        assertEquals(44100, (0..3).sumOf { (out[24 + it].toInt() and 0xFF) shl (8 * it) })
        assertEquals(16, out[34].toInt())
        val s = samples(out)
        assertTrue(abs(s.size - 44100) < 8, "${s.size}")
        val peak = (10000 until 30000).maxOf { abs(s[it].toInt()) } / 32767f
        assertTrue(abs(peak - 100f / 128f) < 0.05f, "$peak")
    }

    @Test
    fun `il fruscio di un gradino se ne va, un WAV a 16 bit resta com e`() {
        val pcm = ByteArray(5000) { i -> (if (i % 3 == 0) 129 else 128).toByte() }
        val out = SoundFix.enhance(WavFile.bytes(Sample(11025, pcm)))
        val s = samples(out)
        assertTrue((4000 until 16000).all { abs(s[it].toInt()) < 40 })
        assertSame(out, SoundFix.enhance(out))
    }
}
