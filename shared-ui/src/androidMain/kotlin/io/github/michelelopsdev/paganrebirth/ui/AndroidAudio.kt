package io.github.michelelopsdev.paganrebirth.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaDataSource
import android.media.MediaPlayer
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Il suono su Android (docs/57): un `AudioTrack` statico per ogni effetto o voce (i WAV PCM del gioco), con volume,
 * lato e ripetizione; la musica con `MediaPlayer`, il sintetizzatore MIDI del telefono (docs/59, scelta 5.2 A). Il
 * lavoro si fa su un filo a parte; se qualcosa non va resta in silenzio, senza errori.
 */
class AndroidAudio : AudioOut {
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "pagan-audio").apply { isDaemon = true } }
    private val live = ConcurrentHashMap.newKeySet<Int>()
    private val tracks = HashMap<Int, Voice>()
    private val next = AtomicInteger(1)

    private class Voice(val track: AudioTrack, val frames: Int, val looping: Boolean, var volume: Float, var pan: Float = 0f, var set: Pair<Float, Float>? = null)

    /** Il formato e i campioni di un WAV PCM: canali, frequenza, bit, dove iniziano e quanti byte. */
    private class Pcm(val channels: Int, val rate: Int, val bits: Int, val start: Int, val size: Int)

    private fun parse(wav: ByteArray): Pcm? {
        fun le(at: Int, n: Int): Int = (0 until n).sumOf { (wav[at + it].toInt() and 0xFF) shl (8 * it) }
        if (wav.size < 12 || wav.decodeToString(0, 4) != "RIFF" || wav.decodeToString(8, 12) != "WAVE") return null
        var at = 12
        var fmt: Triple<Int, Int, Int>? = null
        while (at + 8 <= wav.size) {
            val id = wav.decodeToString(at, at + 4)
            val len = le(at + 4, 4)
            if (id == "fmt ") fmt = Triple(le(at + 10, 2), le(at + 12, 4), le(at + 22, 2))
            if (id == "data") {
                val (ch, rate, bits) = fmt ?: return null
                return Pcm(ch, rate, bits, at + 8, minOf(len, wav.size - at - 8))
            }
            at += 8 + len + (len and 1)
        }
        return null
    }

    override fun play(wav: ByteArray, looping: Boolean, volume: Float): Int {
        val id = next.getAndIncrement()
        live += id
        onWorker {
            if (id !in live) return@onWorker
            try {
                val p = parse(wav) ?: error("WAV")
                val bytes = p.size / (p.channels * p.bits / 8) * (p.channels * p.bits / 8)
                val track = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(if (p.bits == 16) AudioFormat.ENCODING_PCM_16BIT else AudioFormat.ENCODING_PCM_8BIT)
                            .setSampleRate(p.rate)
                            .setChannelMask(if (p.channels == 2) AudioFormat.CHANNEL_OUT_STEREO else AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(maxOf(bytes, 2))
                    .build()
                track.write(wav, p.start, bytes)
                val frames = bytes / (p.channels * p.bits / 8)
                if (looping && frames > 1) track.setLoopPoints(0, frames, -1)
                val v = Voice(track, frames, looping, volume)
                tracks[id] = v
                apply(v)
                if (!looping) {
                    track.notificationMarkerPosition = maxOf(frames - 1, 1)
                    track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                        override fun onMarkerReached(t: AudioTrack) = onWorker { finish(id) }
                        override fun onPeriodicNotification(t: AudioTrack) = Unit
                    })
                }
                track.play()
            } catch (e: Exception) {
                live -= id
            }
        }
        return id
    }

    /** Volume e lato: il lato abbassa il canale opposto, come la versione per PC. */
    @Suppress("DEPRECATION")
    private fun apply(v: Voice) {
        val left = (v.volume * minOf(1f, 1f - v.pan)).coerceIn(0f, 1f)
        val right = (v.volume * minOf(1f, 1f + v.pan)).coerceIn(0f, 1f)
        if (v.set == left to right) return // (il gioco lo chiede a ogni immagine: solo quando cambia)
        v.set = left to right
        v.track.setStereoVolume(left, right)
    }

    override fun stop(voice: Int) {
        live -= voice
        onWorker { finish(voice) }
    }

    override fun volume(voice: Int, volume: Float) = onWorker { tracks[voice]?.let { it.volume = volume; apply(it) } }

    override fun pan(voice: Int, pan: Float) = onWorker { tracks[voice]?.let { it.pan = pan.coerceIn(-1f, 1f); apply(it) } }

    override fun playing(voice: Int): Boolean = voice in live

    /** Il brano che suona (solo sul filo dell'audio), il volume della musica e il numero del brano (per scartare i vecchi). */
    private var player: MediaPlayer? = null
    private var musicLevel = 1f
    private var song = 0
    private var prepared = false
    private var musicPaused = false

    override fun music(midi: ByteArray?, then: ByteArray?) = onWorker {
        song++
        stopMusic()
        if (midi != null) startMusic(midi, then, song)
    }

    /** Suona [midi] (in ripetizione se non c'è [then]); finito, [then] in ripetizione. */
    private fun startMusic(midi: ByteArray, then: ByteArray?, number: Int) {
        try {
            val p = MediaPlayer()
            p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            p.setDataSource(BytesSource(midi))
            p.isLooping = then == null
            p.setVolume(musicLevel, musicLevel)
            prepared = false
            p.setOnPreparedListener {
                onWorker {
                    if (player !== p || song != number) return@onWorker
                    prepared = true
                    if (!musicPaused) p.start()
                }
            }
            if (then != null) p.setOnCompletionListener {
                onWorker {
                    if (player !== p || song != number) return@onWorker
                    stopMusic()
                    startMusic(then, null, number)
                }
            }
            p.setOnErrorListener { _, _, _ -> onWorker { if (player === p) stopMusic() }; true }
            player = p
            p.prepareAsync()
        } catch (e: Exception) {
            stopMusic()
        }
    }

    private fun stopMusic() {
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        prepared = false
    }

    /** In secondo piano tutto si ferma; tornando riprende da dov'era (docs/60). */
    override fun pause(on: Boolean) = onWorker {
        for (v in tracks.values) runCatching { if (on) v.track.pause() else v.track.play() }
        musicPaused = on
        player?.takeIf { prepared }?.let { p -> runCatching { if (on) { if (p.isPlaying) p.pause() } else p.start() } }
    }

    override fun musicVolume(volume: Float) = onWorker {
        musicLevel = volume.coerceIn(0f, 1f)
        player?.let { runCatching { it.setVolume(musicLevel, musicLevel) } }
    }

    /** Il MIDI in memoria letto da `MediaPlayer`, senza file. */
    private class BytesSource(private val bytes: ByteArray) : MediaDataSource() {
        override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int) = readSlice(bytes, position, buffer, offset, size)
        override fun getSize() = bytes.size.toLong()
        override fun close() = Unit
    }

    override fun close() {
        onWorker {
            stopMusic()
            for (id in tracks.keys.toList()) finish(id)
        }
        worker.shutdown()
    }

    private fun finish(id: Int) {
        live -= id
        tracks.remove(id)?.track?.let { t -> runCatching { t.stop() }; t.release() }
    }

    private fun onWorker(job: () -> Unit) {
        runCatching { worker.execute(job) }
    }
}
