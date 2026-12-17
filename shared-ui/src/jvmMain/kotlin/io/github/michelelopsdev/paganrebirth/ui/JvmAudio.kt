package io.github.michelelopsdev.paganrebirth.ui

import java.io.ByteArrayInputStream
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import javax.sound.midi.MidiSystem
import javax.sound.midi.Sequencer
import javax.sound.midi.Soundbank
import javax.sound.midi.Synthesizer
import javax.sound.midi.SysexMessage
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip
import javax.sound.sampled.FloatControl
import javax.sound.sampled.LineEvent
import kotlin.math.log10

/**
 * Il suono sul PC con Java Sound, senza librerie in più (docs/20, punto 3.3, scelta A): un `Clip` per ogni effetto o
 * voce, il sintetizzatore MIDI del JDK per la musica. Il lavoro si fa su un filo a parte, così la finestra non aspetta.
 * Se il PC non ha una scheda audio (o Java Sound non va) resta in silenzio, senza errori.
 */
class JvmAudio : AudioOut {
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "pagan-audio").apply { isDaemon = true } }

    /** I suoni chiesti e non ancora finiti o fermati. */
    private val live = ConcurrentHashMap.newKeySet<Int>()

    /** I suoni già aperti (solo sul filo dell'audio). */
    private val clips = HashMap<Int, Clip>()
    private val next = AtomicInteger(1)
    private var sequencer: Sequencer? = null
    private var synth: Synthesizer? = null
    private var musicLevel = 1f

    /** La musica col SoundFont (docs/41): voluta, quello letto (una volta sola), gli strumenti caricati adesso. */
    private var fontWanted = false
    private var font: Soundbank? = null
    private var fontTried = false
    private var loaded: Soundbank? = null

    override fun play(wav: ByteArray, looping: Boolean, volume: Float): Int {
        val id = next.getAndIncrement()
        live += id
        onWorker {
            if (id !in live) return@onWorker // fermato prima di partire
            try {
                val clip = AudioSystem.getClip()
                clip.open(AudioSystem.getAudioInputStream(ByteArrayInputStream(wav)))
                gain(clip, volume)
                clip.addLineListener { e -> if (e.type == LineEvent.Type.STOP) onWorker { if (!clip.isRunning) finish(id) } }
                clips[id] = clip
                if (looping) clip.loop(Clip.LOOP_CONTINUOUSLY) else clip.start()
            } catch (e: Exception) {
                live -= id // (niente scheda audio: come se fosse già finito)
            }
        }
        return id
    }

    override fun stop(voice: Int) {
        live -= voice
        onWorker { finish(voice) }
    }

    override fun volume(voice: Int, volume: Float) = onWorker { clips[voice]?.let { gain(it, volume) } }

    override fun playing(voice: Int): Boolean = voice in live

    override fun pan(voice: Int, pan: Float) = onWorker {
        val clip = clips[voice] ?: return@onWorker
        if (clip.isControlSupported(FloatControl.Type.PAN)) (clip.getControl(FloatControl.Type.PAN) as FloatControl).value = pan.coerceIn(-1f, 1f)
    }

    override fun music(midi: ByteArray?, then: ByteArray?) = onWorker {
        val s = sequencer ?: openMusic()
        s.stop()
        after = then
        if (midi == null) return@onWorker
        start(s, midi, if (then == null) Sequencer.LOOP_CONTINUOUSLY else 0)
    }

    /** Il brano che viene dopo quello suonato una volta sola (solo sul filo dell'audio). */
    private var after: ByteArray? = null

    private fun start(s: Sequencer, midi: ByteArray, loops: Int) {
        s.sequence = MidiSystem.getSequence(ByteArrayInputStream(midi))
        s.loopCount = loops
        s.tickPosition = 0
        s.start()
    }

    /** Il volume della musica: il "master volume" del General MIDI mandato al sintetizzatore del JDK. */
    override fun musicVolume(volume: Float) = onWorker {
        musicLevel = volume
        sendVolume()
    }

    /** Il sequencer collegato al nostro sintetizzatore (così il volume va a quello che suona). */
    private fun openMusic(): Sequencer {
        val sy = MidiSystem.getSynthesizer().also { it.open() }
        val s = MidiSystem.getSequencer(false).also { it.open() }
        s.transmitter.receiver = sy.receiver
        // (Un brano suonato una volta sola è finito: parte quello dopo, in ripetizione.)
        s.addMetaEventListener { m ->
            if (m.type == END_OF_TRACK) {
                onWorker {
                    val next = after ?: return@onWorker
                    after = null
                    start(s, next, Sequencer.LOOP_CONTINUOUSLY)
                }
            }
        }
        synth = sy
        sequencer = s
        sendVolume()
        applyFont()
        return s
    }

    override fun betterMusic(on: Boolean) = onWorker {
        if (fontWanted == on) return@onWorker
        fontWanted = on
        applyFont()
    }

    /**
     * Gli strumenti del SoundFont (il primo `.sf2` della cartella `u8.soundfonts.dir`) o quelli di serie del
     * sintetizzatore; cambiati, il brano riparte dal punto dov'era.
     */
    private fun applyFont() {
        val sy = synth ?: return
        if (fontWanted && !fontTried) {
            fontTried = true
            font = SoundFonts.find(System.getProperty(SoundFonts.DIR_PROPERTY)?.let(::File))?.let { MidiSystem.getSoundbank(it) }
        }
        val want = (if (fontWanted) font else null) ?: sy.defaultSoundbank ?: return
        if (want === (loaded ?: sy.defaultSoundbank)) return
        loaded?.let(sy::unloadAllInstruments)
        sy.loadAllInstruments(want)
        loaded = want.takeIf { it !== sy.defaultSoundbank }
        val s = sequencer ?: return
        if (s.isRunning) {
            val at = s.tickPosition
            s.stop()
            s.sequence = s.sequence // (i canali riprendono gli strumenti dai cambi di programma del brano)
            s.tickPosition = at
            s.start()
        }
    }

    private fun sendVolume() {
        val sy = synth ?: return
        val v = (musicLevel.coerceIn(0f, 1f) * 16383).toInt()
        val data = byteArrayOf(0xF0.toByte(), 0x7F, 0x7F, 0x04, 0x01, (v and 0x7F).toByte(), (v shr 7 and 0x7F).toByte(), 0xF7.toByte())
        sy.receiver.send(SysexMessage(data, data.size), -1)
    }

    override fun close() {
        live.clear()
        onWorker {
            clips.values.forEach { it.close() }
            clips.clear()
            sequencer?.close()
            synth?.close()
        }
        worker.shutdown()
    }

    private fun finish(id: Int) {
        live -= id
        clips.remove(id)?.let { it.stop(); it.close() }
    }

    /** Il volume (0-1) come guadagno in decibel, se la linea lo permette. */
    private fun gain(clip: Clip, volume: Float) {
        if (!clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) return
        val c = clip.getControl(FloatControl.Type.MASTER_GAIN) as FloatControl
        val db = if (volume <= 0.0001f) c.minimum else 20f * log10(volume)
        c.value = db.coerceIn(c.minimum, c.maximum)
    }

    /** Fa [work] sul filo dell'audio; un errore di Java Sound (niente scheda, formato strano) si ignora. */
    private fun onWorker(work: () -> Unit) {
        if (worker.isShutdown) return
        worker.execute { runCatching(work) }
    }

    private companion object {
        /** Il meta evento MIDI di fine brano. */
        const val END_OF_TRACK = 0x2F
    }
}
