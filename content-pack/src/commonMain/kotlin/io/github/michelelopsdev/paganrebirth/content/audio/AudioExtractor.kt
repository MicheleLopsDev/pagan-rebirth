package io.github.michelelopsdev.paganrebirth.content.audio

import io.github.michelelopsdev.paganrebirth.content.graphics.ExtractOutput
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsJson
import io.github.michelelopsdev.paganrebirth.content.text.TextExtractor
import io.github.michelelopsdev.paganrebirth.engine.audio.MidiFile
import io.github.michelelopsdev.paganrebirth.engine.audio.Sonarc
import io.github.michelelopsdev.paganrebirth.engine.audio.SoundArchive
import io.github.michelelopsdev.paganrebirth.engine.audio.XMidi
import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.data.GameFiles
import io.github.michelelopsdev.paganrebirth.engine.usecode.Usecode
import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeStrings
import kotlinx.serialization.encodeToString
import kotlin.math.roundToInt

/** Le parti dell'audio che si possono estrarre una alla volta (--extract-only). */
enum class AudioKind(val id: String) {
    SOUNDS("sounds"),
    SPEECH("speech"),
    MUSIC("music"),
}

/** Com'è andata: file scritti, effetti, battute, brani, secondi di ciascuno, e cosa non si è potuto leggere. */
data class AudioReport(
    val filesWritten: Int,
    val sounds: Int,
    val speechLines: Int,
    val songs: Int,
    val soundSeconds: Double,
    val speechSeconds: Double,
    val musicSeconds: Double,
    val problems: List<String>,
    val warnings: List<String>,
)

/** Estrae effetti, parlato e musica (docs/15-sessione-5-suoni-parlato-musica.md, punto 5). */
class AudioExtractor(private val files: GameFiles, private val output: ExtractOutput) {
    private var filesWritten = 0
    private var sounds = 0
    private var speechLines = 0
    private var songs = 0
    private var soundSeconds = 0.0
    private var speechSeconds = 0.0
    private var musicSeconds = 0.0
    private val problems = mutableListOf<String>()
    private val warnings = mutableListOf<String>()

    fun extract(kinds: Set<AudioKind> = AudioKind.entries.toSet()): AudioReport {
        if (AudioKind.SOUNDS in kinds) extractSounds()
        if (AudioKind.SPEECH in kinds) extractSpeech()
        if (AudioKind.MUSIC in kinds) extractMusic()
        return AudioReport(filesWritten, sounds, speechLines, songs, soundSeconds, speechSeconds, musicSeconds, problems, warnings)
    }

    private fun extractSounds() {
        val flex = FlexArchive(require(SOUND_FILE))
        val names = SoundArchive.names(flex)
        val list = mutableListOf<SoundJson>()
        for (n in 1 until flex.entryCount) {
            val bytes = flex.entry(n) ?: continue
            val sample = Sonarc.decode(bytes) ?: run { problems += "$SOUND_FILE: effetto $n non decodificato"; null } ?: continue
            write("sounds/${pad(n)}.wav", WavFile.bytes(sample))
            list += SoundJson(n, names.getOrElse(n) { "" }, sample.rate, round(sample.seconds))
            sounds++
            soundSeconds += sample.seconds
        }
        writeJson("sounds.json", SoundsJson(list))
    }

    private fun extractSpeech() {
        val speechFiles = files.paths().mapNotNull { path -> SPEECH_FILE.matchEntire(path)?.let { it.groupValues[1].toInt() to path } }
            .sortedBy { it.first }
        if (speechFiles.isEmpty()) {
            warnings += "parlato non trovato: copia i file E*.FLX del CD del parlato nella cartella SOUND"
            return
        }
        val scriptTexts = files.read(TextExtractor.USECODE_FILE)
            ?.let { UsecodeStrings.scan(Usecode(FlexArchive(it))).strings.map { s -> s.text.trim() }.toSet() }.orEmpty()
        val lines = mutableListOf<SpeechLineJson>()
        for ((shape, path) in speechFiles) {
            val flex = FlexArchive(files.read(path)!!)
            val phrases = SoundArchive.phrases(flex)
            for (n in 1 until flex.entryCount) {
                val bytes = flex.entry(n) ?: continue
                val sample = Sonarc.decode(bytes) ?: run { problems += "$path: battuta $n non decodificata"; null } ?: continue
                write("speech/$shape/${pad(n)}.wav", WavFile.bytes(sample))
                val phrase = phrases.getOrElse(n - 1) { "" }
                lines += SpeechLineJson(shape, n, phrase, sample.rate, round(sample.seconds), phrase in scriptTexts)
                speechLines++
                speechSeconds += sample.seconds
            }
        }
        writeJson("speech.json", SpeechJson(lines))
    }

    private fun extractMusic() {
        val flex = FlexArchive(require(MUSIC_FILE))
        val list = mutableListOf<SongJson>()
        for (song in XMidi.songs(flex)) {
            val events = XMidi.parse(flex.entry(song.index)!!) ?: run { problems += "$MUSIC_FILE: brano ${song.name} non letto"; null } ?: continue
            write("music/${song.name}.mid", MidiFile.bytes(events))
            val seconds = MidiFile.seconds(events)
            list += SongJson(song.name, song.index, round(seconds), events.size)
            songs++
            musicSeconds += seconds
        }
        writeJson("music.json", MusicJson(list, XMidi.transitions(flex)))
    }

    private fun pad(n: Int) = n.toString().padStart(3, '0')

    private fun round(seconds: Double) = (seconds * 100).roundToInt() / 100.0

    private fun require(path: String): ByteArray = files.read(path) ?: error("manca $path")

    private fun write(path: String, bytes: ByteArray) {
        output.writeBytes(path, bytes)
        filesWritten++
    }

    private inline fun <reified T> writeJson(path: String, value: T) {
        output.writeText(path, GraphicsJson.json.encodeToString(value))
        filesWritten++
    }

    companion object {
        const val SOUND_FILE = "SOUND/SOUND.FLX"
        const val MUSIC_FILE = "SOUND/MUSIC.FLX"
        /** I file del parlato: SOUND/E<shape>.FLX. */
        val SPEECH_FILE = Regex("SOUND/E(\\d+)\\.FLX", RegexOption.IGNORE_CASE)
    }
}
