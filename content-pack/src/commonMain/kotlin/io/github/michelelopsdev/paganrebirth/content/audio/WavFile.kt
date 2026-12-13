package io.github.michelelopsdev.paganrebirth.content.audio

import io.github.michelelopsdev.paganrebirth.engine.audio.Sample

/** Un WAV PCM 8 bit mono: 44 byte di intestazione e i campioni così come sono. */
object WavFile {
    const val HEADER_SIZE = 44

    fun bytes(sample: Sample): ByteArray {
        val out = ByteArray(HEADER_SIZE + sample.pcm.size)
        fun text(at: Int, s: String) = s.encodeToByteArray().copyInto(out, at)
        fun le32(at: Int, v: Int) { for (i in 0..3) out[at + i] = (v shr (8 * i)).toByte() }
        fun le16(at: Int, v: Int) { for (i in 0..1) out[at + i] = (v shr (8 * i)).toByte() }
        text(0, "RIFF"); le32(4, 36 + sample.pcm.size); text(8, "WAVE")
        text(12, "fmt "); le32(16, 16); le16(20, 1); le16(22, 1) // PCM, mono
        le32(24, sample.rate); le32(28, sample.rate); le16(32, 1); le16(34, 8) // byte al secondo, allineamento, bit
        text(36, "data"); le32(40, sample.pcm.size)
        sample.pcm.copyInto(out, HEADER_SIZE)
        return out
    }
}
