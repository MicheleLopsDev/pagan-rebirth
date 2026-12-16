package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.content.audio.WavFile
import io.github.michelelopsdev.paganrebirth.engine.audio.Sample
import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Cosa si suona, con un'uscita finta che annota tutto. I test sul gioco vero usano games/u8/estratto, se c'è. */
class GameAudioTest {
    private class Recorder : AudioOut {
        val playing = linkedMapOf<Int, Pair<Boolean, Float>>()
        val started = mutableListOf<Int>()
        var music: ByteArray? = null
        var musicCalls = 0
        private var next = 1
        override fun play(wav: ByteArray, looping: Boolean, volume: Float) = next++.also { playing[it] = looping to volume; started += wav.size }
        override fun stop(voice: Int) { playing.remove(voice) }
        override fun volume(voice: Int, volume: Float) { playing[voice]?.let { playing[voice] = it.first to volume } }
        override fun playing(voice: Int) = voice in playing
        override fun music(midi: ByteArray?) { music = midi; musicCalls++ }
        override fun close() = Unit
    }

    private val folder = File("../games/u8/estratto")

    private fun game(): ExtractedGame? {
        if (!folder.resolve("catalog.json").isFile) return null
        return (ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() } as Opening.Ready).game
    }

    @Test
    fun `una frase si divide nelle frasi registrate piu lunghe`() {
        val phrases = listOf("Hello", "Hello there.", "friend.")
        assertEquals(listOf(1, 2), GameAudio.matchPhrases(phrases, "hello  there. Friend."))
        assertEquals(emptyList(), GameAudio.matchPhrases(phrases, "Hello stranger."), "un pezzo che manca: niente voce")
    }

    @Test
    fun `i WAV si uniscono con un respiro in mezzo`() {
        val a = WavFile.bytes(Sample(8000, ByteArray(10) { 1 }))
        val b = WavFile.bytes(Sample(8000, ByteArray(5) { 2 }))
        val joined = GameAudio.joinWavs(listOf(a, b))
        assertEquals(WavFile.HEADER_SIZE + 10 + 1000 + 5, joined.size)
        assertEquals(0x80.toByte(), joined[WavFile.HEADER_SIZE + 10])
    }

    @Test
    fun `musica, effetti che si ripetono, passi e volumi come il fork`() {
        val game = game() ?: return
        val out = Recorder()
        val audio = GameAudio(game, out)
        audio.on(UiEvent.Music(52)) { null }
        assertContentEquals(game.read("music/docks.mid"), out.music, "il brano 52 è docks")
        audio.on(UiEvent.Music(52)) { null }
        assertEquals(1, out.musicCalls, "se suona già resta com'è")
        audio.on(UiEvent.Sfx(134, 14796, true)) { null }
        audio.on(UiEvent.Sfx(134, 14796, true)) { null }
        assertEquals(listOf(true to GameAudio.AMBIENT), out.playing.values.toList(), "il fuoco si sostituisce, ed è di sottofondo")
        audio.on(UiEvent.StopSfx(134, null)) { null }
        assertTrue(out.playing.isEmpty())
        audio.on(UiEvent.Step(1, 1, true)) { null }
        assertEquals(GameAudio.RUN_STEP, out.playing.values.single().second)
        audio.on(UiEvent.SfxVolume(1, 51)) { null }
        assertEquals(0.2f, out.playing.values.single().second, 0.001f)
        audio.on(UiEvent.Music(0)) { null }
        assertNull(out.music, "0 ferma la musica")
        audio.on(UiEvent.Sfx(9999, 0, false)) { null }
        assertEquals(1, out.playing.size, "un suono che non c'è si salta")
    }

    @Test
    fun `le frasi dei Titani hanno la loro voce registrata`() {
        val game = game() ?: return
        val out = Recorder()
        val audio = GameAudio(game, out)
        audio.on(UiEvent.Bark(1, 500, "And we wish to help you. You must become your destiny.")) { 44 }
        assertEquals(1, out.started.size, "una voce")
        audio.on(UiEvent.Bark(2, 2, "Hello there.")) { 137 }
        assertEquals(1, out.started.size, "Devon non ha voce registrata")
    }

    @Test
    fun `l'inizio della partita fa partire musica e fuoco`() {
        val game = game() ?: return
        val out = Recorder()
        val session = GameSession(game, 3, ScriptOverlay({ null }, { null }), GameAudio(game, out))
        repeat(60) { session.update(GameSession.TICK) }
        assertContentEquals(game.read("music/docks.mid"), out.music)
        assertTrue(out.playing.values.any { it.first }, "il fuoco del campo, in ripetizione")
    }
}
