package io.github.michelelopsdev.paganrebirth.engine.audio

import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.data.bytesOf
import io.github.michelelopsdev.paganrebirth.engine.data.flexOf
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

class XMidiTest {
    private fun be32(v: Int) = bytesOf(v ushr 24, v ushr 16, v ushr 8, v)

    /** Un file XMIDI minimo: FORM XMID con un blocco EVNT. */
    private fun xmidi(events: ByteArray): ByteArray {
        val evnt = "EVNT".encodeToByteArray() + be32(events.size) + events
        return "FORM".encodeToByteArray() + be32(4 + evnt.size) + "XMID".encodeToByteArray() + evnt
    }

    // Programma 48 sul canale 1; pausa 10+5; nota 60 per 200 tick (durata a lunghezza variabile: 0x81 0x48);
    // pausa 1; nota spenta esplicita; meta fine traccia; un evento dopo la fine, che non si legge.
    private val song = xmidi(
        bytesOf(0xC0, 48, 10, 5, 0x90, 60, 100, 0x81, 0x48, 1, 0x80, 61, 0, 0xFF, 0x2F, 0, 0xC0, 1),
    )

    @Test
    fun `pause, note con durata e fine traccia`() {
        assertEquals(
            listOf(
                MidiEvent(0, 0xC0, 48, 0),
                MidiEvent(15, 0x90, 60, 100),
                MidiEvent(16, 0x80, 61, 0),
                MidiEvent(215, 0x80, 60, 0),
            ),
            XMidi.parse(song),
        )
    }

    @Test
    fun `a pari tick prima le note spente`() {
        val events = XMidi.parse(xmidi(bytesOf(0x90, 60, 100, 10, 10, 0x90, 60, 90, 5)))!!
        assertEquals(listOf(0x90, 0x80, 0x90, 0x80), events.map { it.status })
        assertEquals(listOf(0, 10, 10, 15), events.map { it.tick })
    }

    @Test
    fun `indice dei brani e passaggi`() {
        val index = "intro.xmi 1 10 5\ntenebrae.xmi 2 51 1\nmissing.xmi 9 1 1\n#\ntrans.xmi\n#\nintro.xmi tenebrae.xmi 0 0\n"
        // Il secondo campo è un carattere: '1' è la voce 49, '2' la 50.
        val flex = FlexArchive(flexOf(index.encodeToByteArray(), *arrayOfNulls(48), song, song))
        assertEquals(listOf(Song("intro", 49), Song("tenebrae", 50)), XMidi.songs(flex))
        assertEquals(listOf("trans.xmi", "intro.xmi tenebrae.xmi 0 0"), XMidi.transitions(flex))
    }

    @Test
    fun `il file MIDI ha intestazione, tempo e strumenti General MIDI`() {
        val midi = MidiFile.bytes(XMidi.parse(song)!!)
        assertEquals("MThd", midi.decodeToString(0, 4))
        assertContentEquals(bytesOf(0, 0, 0, 6, 0, 0, 0, 1, 0, 60), midi.copyOfRange(4, 14))
        assertEquals("MTrk", midi.decodeToString(14, 18))
        val track = midi.copyOfRange(22, midi.size)
        assertContentEquals(bytesOf(0, 0xFF, 0x51, 3, 0x07, 0xA1, 0x20), track.copyOfRange(0, 7))
        // Programma MT-32 48 → General MIDI 48 (archi); nota a 15 tick; nota spenta a 215 (delta 199 = 0x81 0x47).
        assertContentEquals(bytesOf(0, 0xC0, 48, 15, 0x90, 60, 100, 1, 0x80, 61, 0, 0x81, 0x47, 0x80, 60, 0, 0, 0xFF, 0x2F, 0), track.copyOfRange(7, track.size))
        assertEquals(midi.size - 22, (midi[18].toInt() shl 24) or (midi[19].toInt() shl 16) or (midi[20].toInt() and 0xFF shl 8) or (midi[21].toInt() and 0xFF))
        assertEquals(215 / 120.0, MidiFile.seconds(XMidi.parse(song)!!))
    }

    @Test
    fun `le percussioni non si convertono`() {
        val midi = MidiFile.bytes(listOf(MidiEvent(0, 0xC9, 5, 0), MidiEvent(0, 0xC0, 5, 0)))
        val track = midi.copyOfRange(22 + 7, midi.size)
        assertEquals(5, track[2].toInt())
        assertEquals(MidiFile.MT32_TO_GM[5], track[5])
    }

    @Test
    fun `un file rovinato non fa cadere niente`() {
        assertNull(XMidi.parse(ByteArray(3)))
        assertNull(XMidi.parse(xmidi(bytesOf(0x90, 60))))
        val random = Random(6)
        repeat(500) {
            val events = XMidi.parse(xmidi(random.nextBytes(random.nextInt(0, 300))))
            if (events != null) MidiFile.bytes(events)
            XMidi.parse(random.nextBytes(random.nextInt(0, 100)))
        }
    }
}
