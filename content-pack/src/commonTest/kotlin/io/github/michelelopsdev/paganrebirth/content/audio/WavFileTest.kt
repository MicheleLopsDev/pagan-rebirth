package io.github.michelelopsdev.paganrebirth.content.audio

import io.github.michelelopsdev.paganrebirth.engine.audio.Sample
import kotlin.test.Test
import kotlin.test.assertEquals

class WavFileTest {
    private fun le(bytes: ByteArray, at: Int, n: Int) = (0 until n).sumOf { (bytes[at + it].toInt() and 0xFF) shl (8 * it) }

    @Test
    fun `intestazione di 44 byte con i valori giusti`() {
        val wav = WavFile.bytes(Sample(11111, byteArrayOf(0x80.toByte(), 0x81.toByte(), 0x7F)))
        assertEquals(47, wav.size)
        assertEquals("RIFF", wav.decodeToString(0, 4))
        assertEquals(39, le(wav, 4, 4))
        assertEquals("WAVEfmt ", wav.decodeToString(8, 16))
        assertEquals(listOf(16, 1, 1, 11111, 11111, 1, 8), listOf(le(wav, 16, 4), le(wav, 20, 2), le(wav, 22, 2), le(wav, 24, 4), le(wav, 28, 4), le(wav, 32, 2), le(wav, 34, 2)))
        assertEquals("data", wav.decodeToString(36, 40))
        assertEquals(3, le(wav, 40, 4))
        assertEquals(0x7F, wav[46].toInt())
    }
}
