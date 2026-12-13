package io.github.michelelopsdev.paganrebirth.content.audio

import io.github.michelelopsdev.paganrebirth.content.graphics.FakeGame.flexOf
import io.github.michelelopsdev.paganrebirth.content.graphics.FakeGame.le16
import io.github.michelelopsdev.paganrebirth.content.graphics.FakeGame.le32
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsJson
import io.github.michelelopsdev.paganrebirth.content.graphics.MemoryOutput
import io.github.michelelopsdev.paganrebirth.engine.audio.Sonarc
import io.github.michelelopsdev.paganrebirth.engine.data.GameFiles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AudioExtractorTest {
    /** Un campione Sonarc di [count] campioni di silenzio, in un blocco solo (vedi SonarcTest). */
    private fun silence(count: Int, rate: Int = 11111): ByteArray {
        val coded = ByteArray((count + 7) / 8 + 1)
        val size = 8 + coded.size + (coded.size and 1)
        val frame = le16(size) + le16(count) + le16(0) + byteArrayOf(15, 0) + ByteArray(size - 8)
        le16(Sonarc.checksum(frame, 0, size) xor Sonarc.CHECKSUM).copyInto(frame, 4)
        return le32(count) + le16(rate) + ByteArray(Sonarc.DATA_START - 6) + frame
    }

    private fun be32(v: Int) = byteArrayOf((v ushr 24).toByte(), (v ushr 16).toByte(), (v ushr 8).toByte(), v.toByte())

    private val song = run {
        val events = byteArrayOf(0x90.toByte(), 60, 100, 120.toByte(), 0xFF.toByte(), 0x2F, 0)
        val evnt = "EVNT".encodeToByteArray() + be32(events.size) + events
        "FORM".encodeToByteArray() + be32(4 + evnt.size) + "XMID".encodeToByteArray() + evnt
    }

    private val files = mapOf(
        "SOUND/SOUND.FLX" to flexOf("TELEPORT".encodeToByteArray() + "BOOM".encodeToByteArray() + ByteArray(4), silence(100), null),
        "SOUND/MUSIC.FLX" to flexOf("intro.xmi \u0001 10 5\n#\nintro.xmi intro.xmi 0\n".encodeToByteArray(), song),
        "SOUND/E44.FLX" to flexOf("Greetings, Avatar. ".encodeToByteArray() + byteArrayOf(0), silence(50, 11025)),
    )

    @Test
    fun `effetti, parlato e musica con i loro JSON`() {
        val output = MemoryOutput()
        val report = AudioExtractor(GameFiles(files), output).extract()
        assertEquals(setOf("sounds/001.wav", "speech/44/001.wav", "music/intro.mid"), output.binaries.keys)
        assertEquals(WavFile.HEADER_SIZE + 100, output.binaries.getValue("sounds/001.wav").size)
        assertEquals(listOf(1, 1, 1), listOf(report.sounds, report.speechLines, report.songs))
        assertEquals(6, report.filesWritten)
        assertEquals(emptyList(), report.problems + report.warnings)

        val sounds = GraphicsJson.json.decodeFromString<SoundsJson>(output.texts.getValue("sounds.json")).sounds
        assertEquals(listOf(SoundJson(1, "TELEPORT", 11111, 0.01)), sounds)
        val line = GraphicsJson.json.decodeFromString<SpeechJson>(output.texts.getValue("speech.json")).lines.single()
        assertEquals(SpeechLineJson(44, 1, "Greetings, Avatar.", 11025, 0.0, inScript = false), line)
        val music = GraphicsJson.json.decodeFromString<MusicJson>(output.texts.getValue("music.json"))
        assertEquals(listOf(SongJson("intro", 1, 1.0, 2)), music.songs)
        assertEquals(listOf("intro.xmi intro.xmi 0"), music.transitions)
    }

    @Test
    fun `senza parlato un avviso, il resto si estrae`() {
        val output = MemoryOutput()
        val report = AudioExtractor(GameFiles(files - "SOUND/E44.FLX"), output).extract()
        assertEquals(0, report.speechLines)
        assertTrue(report.warnings.single().startsWith("parlato non trovato"))
        assertEquals(1, report.songs)
    }

    @Test
    fun `si può estrarre una parte sola`() {
        val output = MemoryOutput()
        AudioExtractor(GameFiles(files), output).extract(setOf(AudioKind.MUSIC))
        assertEquals(setOf("music.json"), output.texts.keys)
    }
}
