package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Le opzioni (docs/23, blocco 2g-5c): il file come quello del fork, e quello che cambiano nel gioco. */
class GameOptionsTest {
    private class Memory : SaveFolder {
        val files = HashMap<String, ByteArray>()
        override fun exists(name: String) = name in files
        override fun read(name: String) = files[name]
        override fun write(name: String, bytes: ByteArray) { files[name] = bytes }
    }

    private class Recorder : AudioOut {
        val playing = linkedMapOf<Int, Float>()
        var music: ByteArray? = null
        var musicLevel = -1f
        private var next = 1
        override fun play(wav: ByteArray, looping: Boolean, volume: Float) = next++.also { playing[it] = volume }
        override fun stop(voice: Int) { playing.remove(voice) }
        override fun volume(voice: Int, volume: Float) { if (voice in playing) playing[voice] = volume }
        override fun playing(voice: Int) = voice in playing
        override fun music(midi: ByteArray?, then: ByteArray?) { music = midi }
        override fun musicVolume(volume: Float) { musicLevel = volume }
        override fun close() = Unit
    }

    @Test
    fun `il file si rilegge uguale e i valori strani restano nei limiti`() {
        val o = GameOptions(zoom = 3.5f, fullscreen = true, gamma = 1.4f, music = false, footsteps = false, volume = 0.55f, ambience = 0.3f, leftHanded = true, classicClimbing = false, filter = GameFilter.CRT, lights = false, lampShadows = false, roadKeys = true, fanfare = false, storm = 2, enemyHealth = false, noticeFar = false, talkTruce = false)
        assertEquals(o, GameOptions.parse(o.toText()))
        assertEquals(GameFilter.XBR, GameOptions.parse("filtro = xbr").filter)
        assertEquals(GameFilter.PIXEL, GameOptions.parse("filtro = boh").filter)
        assertEquals(GameFilter.PIXEL, GameFilter.CRT.next(), "F2 ricomincia dal primo")
        val odd = GameOptions.parse("volume = 9\ngamma = 0\nzoom = -2\nnonsense\nwho = me\nclimbing = boh\n")
        assertEquals(GameOptions(volume = 1f, gamma = 0.3f, zoom = 0f), odd)
        assertNull(GameOptions().gammaTable(), "con gamma 1 niente da fare")
        val table = assertNotNull(GameOptions(gamma = 2f).gammaTable())
        assertTrue(table[64] > 64 && table[0] == 0 && table[255] == 255, "più luminoso")
    }

    @Test
    fun `musica spenta, effetti e volume, e il file scritto`() {
        val folder = File("../games/u8/estratto")
        if (!folder.resolve("catalog.json").isFile) return
        val game = (ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() } as Opening.Ready).game
        val out = Recorder()
        val audio = GameAudio(game, out)
        val files = Memory()
        val view = WorldView(game, audio = audio, optionsFolder = files)
        assertEquals(GameOptions(), view.options)
        audio.on(UiEvent.Music(52)) { null }
        assertNotNull(out.music)
        view.changeOptions(view.options.copy(music = false, volume = 0.5f, classicClimbing = false))
        assertNull(out.music, "musica spenta")
        assertEquals(0.5f, out.musicLevel)
        assertEquals(false, view.session.game!!.world.classic)
        audio.on(UiEvent.Sfx(1, 0, false)) { null }
        assertEquals(0.5f, out.playing.values.last(), 0.001f)
        view.changeOptions(view.options.copy(music = true))
        assertNotNull(out.music, "riaccesa riprende il brano")
        view.changeOptions(view.options.copy(effects = false))
        assertTrue(out.playing.isEmpty(), "effetti spenti")
        audio.on(UiEvent.Sfx(1, 0, false)) { null }
        assertTrue(out.playing.isEmpty())
        val again = WorldView(game, optionsFolder = files)
        assertEquals(view.options, again.options, "rilette dal file")
    }

    @Test
    fun `i tasti del pad si scrivono e si rileggono`() {
        val o = GameOptions(padActions = DEFAULT_ACTIONS + (Btn.Y to PadAction.JUMP))
        val text = o.toText()
        assertTrue("pad_y = salta" in text, text)
        assertEquals(o, GameOptions.parse(text))
        assertEquals(DEFAULT_ACTIONS, GameOptions.parse("pad_y = boh").padActions, "una riga sbagliata resta di serie")
    }

    @Test
    fun `un file vecchio con la finestra passa allo schermo intero, una scelta nuova resta`() {
        assertTrue(GameOptions.parse("fullscreen = false\nmusic = true\n").fullscreen, "file scritto prima che lo schermo intero fosse di serie")
        val chosen = GameOptions().copy(fullscreen = false)
        assertEquals(false, GameOptions.parse(chosen.toText()).fullscreen, "la finestra scelta dopo resta")
    }

    @Test
    fun `sul telefono i comandi moderni si accendono una volta sola`() {
        val folder = File("../games/u8/estratto")
        if (!folder.resolve("catalog.json").isFile) return
        val game = (ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() } as Opening.Ready).game
        val files = Memory()
        files.write(GameOptions.FILE, GameOptions(modernControls = false).toText().encodeToByteArray())
        assertEquals(false, WorldView(game, optionsFolder = files).options.modernControls, "sul PC niente cambia")
        val phone = WorldView(game, optionsFolder = files, touch = true)
        assertTrue(phone.options.modernControls && phone.options.touchSetup, "il file vecchio del telefono")
        phone.changeOptions(phone.options.copy(modernControls = false, touchButtons = false))
        val again = WorldView(game, optionsFolder = files, touch = true)
        assertEquals(false, again.options.modernControls, "spenti dalle Opzioni restano spenti")
        assertEquals(false, again.options.touchButtons)
    }

    @Test
    fun `posti e trasparenza dei comandi a tocco si scrivono e si rileggono`() {
        val o = GameOptions(touchClear = 0.7f, stickAt = 0.5f to 0.25f, buttonsAt = 0f to 1f, padButtonsAt = mapOf("x" to (0.25f to 0.75f), "rb" to (1f to 0f)), touchRow = true)
        assertEquals(o, GameOptions.parse(o.toText()))
        val odd = GameOptions.parse("tocco_stick = 9,x\ntocco_bottoni = 2,-1\ntocco_trasparenza = 5\n")
        assertEquals(GameOptions().stickAt, odd.stickAt, "un posto sbagliato resta di serie")
        assertEquals(1f to 0f, odd.buttonsAt, "fuori dallo schermo torna dentro")
        assertEquals(0.9f, odd.touchClear)
    }
}
