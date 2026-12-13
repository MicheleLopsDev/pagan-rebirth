package io.github.michelelopsdev.paganrebirth.engine.audio

/** Un suono decodificato: PCM a 8 bit senza segno (0x80 è il silenzio), mono, a [rate] campioni al secondo. */
class Sample(val rate: Int, val pcm: ByteArray) {
    val seconds: Double get() = pcm.size.toDouble() / maxOf(rate, 1)
}
