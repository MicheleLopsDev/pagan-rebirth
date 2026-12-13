// Porting di crates/u8data/src/music.rs del fork (la parte che legge i file).
package io.github.michelelopsdev.paganrebirth.engine.audio

import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive

/** Un messaggio MIDI breve (stato, dato 1, dato 2) al suo tick; 120 tick al secondo. */
data class MidiEvent(val tick: Int, val status: Int, val d1: Int, val d2: Int) {
    val isNoteOff: Boolean get() = status and 0xF0 == 0x80
}

/** Un brano dell'indice di MUSIC.FLX: il nome ("tenebrae") e la voce del Flex che lo contiene. */
data class Song(val name: String, val index: Int)

/**
 * SOUND/MUSIC.FLX: la voce 0 è un indice di testo ("tenebrae.xmi 8 51 1": il codice ASCII del secondo
 * campo è la voce del brano), poi una tabella dei passaggi tra brani dopo un "#". I brani sono XMIDI
 * (Miles AIL): come il MIDI ma le pause sono somme di byte sotto 0x80 e le note accese portano la durata.
 */
object XMidi {
    /** L'AIL suona a 120 tick al secondo, fissi. */
    const val TICKS_PER_SECOND = 120

    /** I brani dell'indice, nell'ordine del file; solo quelli con una voce piena. */
    fun songs(flex: FlexArchive): List<Song> = indexLines(flex).takeWhile { !it.startsWith("#") }.mapNotNull { line ->
        val words = line.trim().split(Regex("\\s+"))
        val key = words.getOrNull(1)?.firstOrNull()?.code ?: return@mapNotNull null
        Song(words[0].removeSuffix(".xmi"), key).takeIf { flex.entry(key) != null }
    }

    /** Le righe dell'indice dopo l'elenco dei brani: i passaggi da un brano all'altro, così come sono. */
    fun transitions(flex: FlexArchive): List<String> =
        indexLines(flex).dropWhile { !it.startsWith("#") }.filter { it.isNotBlank() && !it.startsWith("#") }

    private fun indexLines(flex: FlexArchive): List<String> =
        flex.entry(0)?.let { bytes -> CharArray(bytes.size) { (bytes[it].toInt() and 0xFF).toChar() }.concatToString() }
            ?.lines().orEmpty()

    /**
     * Il brano [sequence] di un file XMIDI in messaggi MIDI ordinati nel tempo, con le note spente ricostruite.
     * Sysex e meta si saltano; la fine traccia ferma la lettura. Null se il file è rovinato.
     */
    fun parse(bytes: ByteArray, sequence: Int = 0): List<MidiEvent>? {
        val (from, to) = evntChunk(bytes, sequence) ?: return null
        val out = mutableListOf<MidiEvent>()
        var p = from
        var tick = 0
        fun byte(at: Int): Int? = if (at < to) bytes[at].toInt() and 0xFF else null
        fun vlq(): Int? {
            var v = 0
            repeat(4) {
                val b = byte(p) ?: return null
                p++
                v = (v shl 7) or (b and 0x7F)
                if (b and 0x80 == 0) return v
            }
            return v
        }
        while (p < to) {
            val b = bytes[p].toInt() and 0xFF
            p++
            if (b < 0x80) {
                tick += b
                continue
            }
            val channel = b and 0x0F
            when (b and 0xF0) {
                0x90 -> {
                    val note = byte(p) ?: return null
                    val velocity = byte(p + 1) ?: return null
                    p += 2
                    val duration = vlq() ?: return null
                    out += MidiEvent(tick, b, note, velocity)
                    out += MidiEvent(tick + duration, 0x80 or channel, note, 0)
                }
                0x80, 0xA0, 0xB0, 0xE0 -> {
                    out += MidiEvent(tick, b, byte(p) ?: return null, byte(p + 1) ?: return null)
                    p += 2
                }
                0xC0, 0xD0 -> {
                    out += MidiEvent(tick, b, byte(p) ?: return null, 0)
                    p += 1
                }
                else -> when (b) {
                    0xFF -> {
                        val type = byte(p) ?: return null
                        p++
                        val length = vlq() ?: return null
                        p += length
                        if (type == 0x2F) break
                    }
                    0xF0, 0xF7 -> {
                        val length = vlq() ?: return null
                        p += length
                    }
                    else -> return null
                }
            }
        }
        // A pari tick prima le note spente, così una nota ribattuta non si interrompe subito.
        return out.sortedWith(compareBy({ it.tick }, { if (it.isNoteOff) 0 else 1 }))
    }

    /** Inizio e fine dell'n-esimo blocco EVNT (uno per brano; un file può averne più d'uno in un CAT). */
    private fun evntChunk(bytes: ByteArray, n: Int): Pair<Int, Int>? {
        var found = 0
        var at = 0
        while (at + 8 <= bytes.size) {
            val id = bytes.decodeToString(at, at + 4)
            val length = be32(bytes, at + 4)
            if (length < 0) return null
            when (id) {
                "FORM", "CAT " -> at += 12
                "EVNT" -> {
                    if (found == n) return (at + 8 to at + 8 + length).takeIf { it.second <= bytes.size }
                    found++
                    at += 8 + length + (length and 1)
                }
                else -> at += 8 + length + (length and 1)
            }
        }
        return null
    }

    private fun be32(b: ByteArray, at: Int): Int =
        ((b[at].toInt() and 0xFF) shl 24) or ((b[at + 1].toInt() and 0xFF) shl 16) or ((b[at + 2].toInt() and 0xFF) shl 8) or (b[at + 3].toInt() and 0xFF)
}
