package io.github.michelelopsdev.paganrebirth.engine.audio

/**
 * Scrive gli eventi di un brano in un file MIDI standard tipo 0, che si ascolta con qualsiasi lettore.
 * Tempo: 60 tick per semiminima a 500.000 microsecondi = 120 tick al secondo, come l'AIL.
 * Gli strumenti del Roland MT-32 diventano General MIDI (tabella del fork), tranne il canale 10 (percussioni).
 */
object MidiFile {
    const val DIVISION = 60
    const val TEMPO = 500_000

    fun bytes(events: List<MidiEvent>): ByteArray {
        val track = ArrayList<Byte>()
        fun put(vararg v: Int) = v.forEach { track += it.toByte() }
        fun vlq(value: Int) {
            var buffer = value and 0x7F
            var v = value ushr 7
            while (v > 0) {
                buffer = (buffer shl 8) or 0x80 or (v and 0x7F)
                v = v ushr 7
            }
            while (true) {
                put(buffer and 0xFF)
                if (buffer and 0x80 == 0) break
                buffer = buffer ushr 8
            }
        }
        vlq(0); put(0xFF, 0x51, 3, TEMPO shr 16 and 0xFF, TEMPO shr 8 and 0xFF, TEMPO and 0xFF)
        var last = 0
        for (e in events) {
            vlq(e.tick - last)
            last = e.tick
            val command = e.status and 0xF0
            val channel = e.status and 0x0F
            val d1 = if (command == 0xC0 && channel != 9) MT32_TO_GM[e.d1 and 0x7F].toInt() else e.d1
            put(e.status, d1)
            if (command != 0xC0 && command != 0xD0) put(e.d2)
        }
        vlq(0); put(0xFF, 0x2F, 0)
        val header = byteArrayOf(0x4D, 0x54, 0x68, 0x64, 0, 0, 0, 6, 0, 0, 0, 1, (DIVISION shr 8).toByte(), DIVISION.toByte())
        val size = track.size
        val trackHeader = byteArrayOf(0x4D, 0x54, 0x72, 0x6B, (size shr 24).toByte(), (size shr 16).toByte(), (size shr 8).toByte(), size.toByte())
        return header + trackHeader + track.toByteArray()
    }

    /** Durata del brano in secondi. */
    fun seconds(events: List<MidiEvent>): Double = (events.maxOfOrNull { it.tick } ?: 0) / XMidi.TICKS_PER_SECOND.toDouble()

    /** Roland MT-32 → General MIDI: la musica di Ultima VIII è scritta per l'MT-32. Tabella del fork. */
    val MT32_TO_GM: ByteArray = intArrayOf(
        0, 1, 0, 2, 4, 4, 5, 3, 16, 17, 18, 16, 16, 19, 20, 21,
        6, 6, 6, 7, 7, 7, 8, 112, 62, 62, 63, 63, 38, 38, 39, 39,
        88, 95, 52, 98, 97, 99, 14, 54, 102, 96, 53, 102, 81, 100, 14, 80,
        48, 48, 49, 45, 41, 40, 42, 42, 43, 46, 45, 24, 25, 28, 27, 104,
        32, 32, 34, 33, 36, 37, 35, 35, 79, 73, 72, 72, 74, 75, 64, 65,
        66, 67, 71, 71, 68, 69, 70, 22, 56, 59, 57, 57, 60, 60, 58, 61,
        61, 11, 11, 98, 14, 9, 14, 13, 12, 107, 107, 77, 78, 78, 76, 76,
        47, 117, 127, 118, 118, 116, 115, 119, 115, 112, 55, 124, 123, 0, 14, 117,
    ).let { t -> ByteArray(t.size) { t[it].toByte() } }
}
