// Porting della parte "cosa suonare" di crates/u8view/src/audio.rs e frame.rs (sound); il "come" è in AudioOut.
package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.audio.MusicJson
import io.github.michelelopsdev.paganrebirth.content.audio.SpeechJson
import io.github.michelelopsdev.paganrebirth.content.audio.WavFile
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsJson
import io.github.michelelopsdev.paganrebirth.engine.audio.Sample
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent

/**
 * Come si suona su una piattaforma: suoni WAV (anche in ripetizione) con il loro volume, e un brano MIDI alla volta,
 * che ricomincia quando finisce. Sul PC è [JvmAudio]; senza scheda audio non fa niente.
 */
interface AudioOut {
    /** Suona [wav] (0-1 di [volume]); restituisce un numero per ritrovarlo. */
    fun play(wav: ByteArray, looping: Boolean, volume: Float): Int

    fun stop(voice: Int)

    fun volume(voice: Int, volume: Float)

    /** Sta ancora suonando? */
    fun playing(voice: Int): Boolean

    /**
     * Suona [midi] in ripetizione al posto del brano di prima; null ferma la musica. Con [then] suona [midi] una volta
     * sola e poi [then] in ripetizione (la musica della vittoria, poi di nuovo quella del combattimento).
     */
    fun music(midi: ByteArray?, then: ByteArray? = null)

    /** Il volume della musica (0-1), dove la piattaforma lo permette. */
    fun musicVolume(volume: Float) = Unit

    /** Da che lato suona [voice] (-1 sinistra, 0 in mezzo, 1 destra), dove la piattaforma lo permette (docs/42). */
    fun pan(voice: Int, pan: Float) = Unit

    /** La musica con gli strumenti di un SoundFont, se la piattaforma ne trova uno (docs/41). */
    fun betterMusic(on: Boolean) = Unit

    /** L'app in secondo piano (Android, docs/60): tutto tace e poi riprende da dov'era. */
    fun pause(on: Boolean) = Unit

    fun close()

    /** Nessun suono (i test, o un PC senza scheda audio). */
    object Silent : AudioOut {
        override fun play(wav: ByteArray, looping: Boolean, volume: Float) = 0
        override fun stop(voice: Int) = Unit
        override fun volume(voice: Int, volume: Float) = Unit
        override fun playing(voice: Int) = false
        override fun music(midi: ByteArray?, then: ByteArray?) = Unit
        override fun close() = Unit
    }
}

/**
 * Cosa suonare, da quello che chiedono gli script e i fotogrammi (gli `UiEvent` di suono e musica, le frasi con la voce
 * registrata), con i file della cartella estratta: `sounds/NNN.wav`, `music/<nome>.mid` (per numero da `music.json`),
 * `speech/<shape>/NNN.wav` (per frase da `speech.json`). Come il fork: un suono che si ripete sostituisce se stesso,
 * i suoni di sottofondo sono più bassi, i passi pure; un suono che non c'è si salta. Con il suono nello spazio
 * (docs/42) gli effetti delle cose vengono dal loro lato e sono più bassi lontano ([place]).
 */
class GameAudio(private val game: ExtractedGame, private val out: AudioOut) {
    private class Voice(val id: Int, val sfx: Int?, val item: Int, val looping: Boolean, val base: Float = 1f)

    /** Il suono nello spazio (docs/42): l'ultimo lato (-1..1) e volume di distanza (0..1) di ogni cosa. */
    private val spots = HashMap<Int, Pair<Float, Float>>()

    private val voices = mutableListOf<Voice>()
    private val sfxVolume = HashMap<Int, Float>()
    private val sounds = HashMap<Int, ByteArray?>()
    private val cleanSounds = HashMap<Int, ByteArray?>()

    /** Il brano che chiedono gli script (suona quando non si combatte). */
    private var song: Int? = null

    /** Il brano che suona davvero (quello degli script, del combattimento, della morte). */
    private var sounding: Int? = null

    /** L'Avatar combatte (o è morto): suona la musica del combattimento (o della morte), quella degli script aspetta. */
    private var combat = false

    /** Le opzioni del suono (Opzioni, scheda Suono). */
    private var options = GameOptions()

    private val songs: Map<Int, String> by lazy {
        game.read(MUSIC_FILE)?.decodeToString()?.let { GraphicsJson.json.decodeFromString<MusicJson>(it) }?.songs.orEmpty()
            .associate { it.index to it.name }
    }

    /** Le frasi registrate di ogni shape, nell'ordine dei file (la frase n è il file n). */
    private val phrases: Map<Int, List<Pair<Int, String>>> by lazy {
        game.read(SPEECH_FILE)?.decodeToString()?.let { GraphicsJson.json.decodeFromString<SpeechJson>(it) }?.lines.orEmpty()
            .groupBy({ it.shape }, { it.number to it.phrase })
    }

    /** Il lato sonoro di un evento degli script; [shapeOf] dà la shape di chi parla (per le voci registrate). */
    fun on(event: UiEvent, shapeOf: (Int) -> Int?) {
        when (event) {
            is UiEvent.Sfx -> sfx(event.sfx, event.item, event.looping, 1f)
            is UiEvent.Step -> if (options.footsteps) sfx(event.sfx, event.item, false, if (event.run) RUN_STEP else WALK_STEP)
            is UiEvent.StopSfx -> stopSfx(event.sfx, event.item)
            is UiEvent.SfxVolume -> setSfxVolume(event.sfx, event.volume)
            is UiEvent.Music -> music(event.track)
            UiEvent.Victory -> fanfare()
            // 666 è sempre il Guardiano, che si sente da nessun posto in particolare (DSFXMAN.C playSpeech).
            is UiEvent.Bark -> speak(if (event.item == GUARDIAN) GUARDIAN else shapeOf(event.item) ?: return, event.text)
            else -> Unit
        }
    }

    /** Un suono di un fotogramma (passo o altro), dalle azioni dei personaggi. */
    fun frameSound(sfx: Int, item: Int, step: Boolean?) = when (step) {
        null -> sfx(sfx, item, false, 1f)
        else -> if (options.footsteps) sfx(sfx, item, false, if (step) RUN_STEP else WALK_STEP) else Unit
    }

    /**
     * Le opzioni del suono: musica, effetti, passi, voci, volume e sottofondo. La musica spenta si ferma e ricomincia
     * quando si riaccende; i suoni che suonano già prendono il volume nuovo.
     */
    fun apply(o: GameOptions) {
        val was = options
        options = o
        out.musicVolume(o.volume)
        out.betterMusic(o.betterMusic)
        if (was.music != o.music) {
            val track = sounding
            sounding = null
            if (o.music) {
                track?.let(::sound)
            } else {
                out.music(null)
                sounding = track
            }
        }
        if (!o.effects) voices.filter { it.sfx != null }.forEach { stop(it) }
        if (!o.spatialSound) for (v in voices) out.pan(v.id, 0f)
        for (v in voices) out.volume(v.id, if (v.sfx != null) v.base * level(v.sfx, v.looping) * distance(v.item) else o.volume)
    }

    /**
     * Il suono nello spazio (docs/42): [where] dà il lato e il volume di distanza di una cosa (null se non si sa); gli
     * effetti delle cose che suonano li prendono. Spento, tutto in mezzo e pieno.
     */
    fun place(where: (Int) -> Pair<Float, Float>?) {
        if (!options.spatialSound) return
        voices.removeAll { !it.looping && !out.playing(it.id) }
        for (v in voices) {
            if (v.sfx == null || v.item == 0) continue
            val at = (if (v.item == World.AVATAR) null else where(v.item)) ?: (0f to 1f)
            spots[v.item] = at
            out.pan(v.id, at.first)
            out.volume(v.id, v.base * level(v.sfx, v.looping) * at.second)
        }
        if (spots.size > 256) spots.clear()
    }

    /** Il volume di distanza di un effetto di [item] (1 senza il suono nello spazio). */
    private fun distance(item: Int): Float = if (options.spatialSound) spots[item]?.second ?: 1f else 1f

    /** Il brano degli script (0: nessuno), per tornarci dopo un filmato o i titoli di coda. */
    val playing: Int get() = song ?: 0

    /** Quello che chiede un filmato: musica, effetti, battute registrate. */
    fun film(cue: FilmPlayer.Cue) {
        when (cue) {
            is FilmPlayer.Cue.Music -> music(cue.track)
            is FilmPlayer.Cue.Sfx -> sfx(cue.sfx, 0, false, 1f)
            is FilmPlayer.Cue.StopSfx -> stopSfx(cue.sfx, null)
            is FilmPlayer.Cue.Line -> voices += Voice(out.play(clean(cue.wav), false, options.volume), null, 0, false)
        }
    }

    /** Il brano [track] di MUSIC.FLX (0 ferma), dal menu (titoli di coda) o dopo un filmato. */
    fun playTrack(track: Int) = music(track)

    /**
     * L'Avatar entra in guardia o ne esce: la musica del combattimento (MUSIC.FLX 98, come MainActor::setInCombat di
     * ScummVM), poi di nuovo quella degli script.
     */
    fun combat(on: Boolean) {
        if (on == combat) return
        combat = on
        sound(if (on) COMBAT_SONG else song ?: 0)
    }

    /** Un nemico è caduto mentre l'Avatar combatte: la musica della vittoria (109) una volta, poi quella del combattimento. */
    fun fanfare() {
        if (!combat || !options.music || !options.fanfare) return
        val fanfare = songs[FANFARE_SONG]?.let { game.read("music/$it.mid") } ?: return
        val back = songs[COMBAT_SONG]?.let { game.read("music/$it.mid") } ?: return
        sounding = COMBAT_SONG
        out.music(fanfare, then = back)
    }

    /** L'Avatar è morto: il suo lamento (44); la musica degli script aspetta. */
    fun death() {
        combat = true
        sound(DEATH_SONG)
    }

    /** Ferma tutto (si cambia mappa: gli script della nuova scelgono la loro musica). */
    fun stopAll() {
        voices.forEach { out.stop(it.id) }
        voices.clear()
        song = null
        sounding = null
        combat = false
        out.music(null)
    }

    /** L'app in secondo piano o di nuovo davanti (docs/60). */
    fun pause(on: Boolean) = out.pause(on)

    fun close() {
        stopAll()
        out.close()
    }

    private fun sfx(sfx: Int, item: Int, looping: Boolean, level: Float) {
        if (!options.effects) return
        // (Rifatti col suono più pulito, docs/41, si tengono a parte: l'opzione si può cambiare giocando.)
        val wav = (if (options.betterSound) cleanSounds.getOrPut(sfx) { sounds.getOrPut(sfx) { game.read("sounds/${pad(sfx)}.wav") }?.let(SoundFix::enhance) }
        else sounds.getOrPut(sfx) { game.read("sounds/${pad(sfx)}.wav") }) ?: return
        voices.removeAll { !it.looping && !out.playing(it.id) }
        if (looping) voices.filter { it.sfx == sfx && it.item == item }.forEach { stop(it) }
        val id = out.play(wav, looping, level * level(sfx, looping) * distance(item))
        if (options.spatialSound) spots[item]?.let { out.pan(id, it.first) }
        voices += Voice(id, sfx, item, looping, level)
    }

    /** [wav] col suono più pulito, se l'opzione è accesa (docs/41). */
    private fun clean(wav: ByteArray): ByteArray = if (options.betterSound) SoundFix.enhance(wav) else wav

    private fun stopSfx(sfx: Int, item: Int?) = voices.filter { it.sfx == sfx && (item == null || it.item == item) }.forEach { stop(it) }

    private fun setSfxVolume(sfx: Int, volume: Int) {
        sfxVolume[sfx] = volume / 255f
        for (v in voices) if (v.sfx == sfx) out.volume(v.id, level(sfx, v.looping))
    }

    private fun stop(v: Voice) {
        out.stop(v.id)
        voices.remove(v)
    }

    /**
     * Il volume di un effetto: quello degli script (1 se niente) per il volume scelto, più basso per un suono di
     * sottofondo (secondo l'opzione: a metà, il normale, è un quarto).
     */
    private fun level(sfx: Int, looping: Boolean): Float =
        (sfxVolume[sfx] ?: 1f) * options.volume * if (looping || sfx in QUIETER) AMBIENT * options.ambience / 0.5f else 1f

    /** Il brano [track] di MUSIC.FLX chiesto dagli script (0 ferma); combattendo aspetta la fine del combattimento. */
    private fun music(track: Int) {
        if (track != 0 && songs[track] == null) return
        song = track
        if (!combat) sound(track)
    }

    /** Suona il brano [track] (0 ferma); se suona già, resta com'è. */
    private fun sound(track: Int) {
        val name = songs[track]
        if (track != 0 && name == null) return
        if (sounding == track) return
        sounding = track
        if (!options.music) return // (spenta: si ricorda il brano, per quando si riaccende)
        out.music(name?.let { game.read("music/$it.mid") })
    }

    /** La voce registrata di una frase, se la shape [shape] ha frasi che la compongono tutta. */
    private fun speak(shape: Int, text: String) {
        if (!options.voices) return
        val mine = phrases[shape] ?: return
        val lines = matchPhrases(mine.map { it.second }, text).map { mine[it].first }
        if (lines.isEmpty()) return
        val clips = lines.mapNotNull { game.read("speech/$shape/${pad(it)}.wav") }
        if (clips.isEmpty()) return
        val id = out.play(clean(joinWavs(clips)), false, options.volume)
        voices += Voice(id, null, 0, false)
    }

    companion object {
        const val MUSIC_FILE = "music.json"
        const val SPEECH_FILE = "speech.json"
        const val GUARDIAN = 666

        /** I brani del combattimento, della vittoria e della morte in MUSIC.FLX (come il fork). */
        const val COMBAT_SONG = 98
        const val FANFARE_SONG = 109
        const val DEATH_SONG = 44

        /** Quanto sono bassi i suoni di sottofondo (che si ripetono) e i passi, camminando e correndo. */
        const val AMBIENT = 0.25f
        const val WALK_STEP = 0.5f
        const val RUN_STEP = 0.8f

        /** Effetti che si ripetono da soli e stancano: anche loro di sottofondo (la clessidra, le gocce). */
        private val QUIETER = setOf(0x7A, 0xA3)

        private fun pad(n: Int) = n.toString().padStart(3, '0')

        private fun norm(s: String) = s.split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ").lowercase()

        /**
         * Le frasi registrate di cui è fatta una frase, in ordine: ogni volta la più lunga con cui comincia il resto
         * del testo. Vuoto se il testo non è coperto tutto.
         */
        fun matchPhrases(phrases: List<String>, text: String): List<Int> {
            val normed = phrases.map(::norm)
            var rest = norm(text)
            val out = mutableListOf<Int>()
            while (rest.isNotEmpty()) {
                val best = normed.withIndex().filter { (_, p) -> p.isNotEmpty() && rest.startsWith(p) }.maxByOrNull { it.value.length }
                    ?: return emptyList()
                out += best.index
                rest = rest.substring(best.value.length).trimStart()
            }
            return out
        }

        /** Unisce WAV a 8 bit mono della stessa frequenza, con un respiro (un ottavo di secondo) tra uno e l'altro. */
        fun joinWavs(clips: List<ByteArray>): ByteArray {
            val first = clips.first()
            val rate = (0..3).sumOf { (first[24 + it].toInt() and 0xFF) shl (8 * it) }
            val breath = ByteArray(rate / 8) { 0x80.toByte() }
            val pcm = clips.flatMapIndexed { i, c ->
                val data = c.copyOfRange(WavFile.HEADER_SIZE, c.size).toList()
                if (i < clips.size - 1) data + breath.toList() else data
            }.toByteArray()
            return WavFile.bytes(Sample(rate, pcm))
        }
    }
}

/**
 * Copia in [dst] da [offset] al massimo [size] byte di [src] a partire da [position], come chiede `MediaDataSource`
 * di Android (docs/59): quanti ne ha copiati, -1 oltre la fine.
 */
fun readSlice(src: ByteArray, position: Long, dst: ByteArray, offset: Int, size: Int): Int {
    if (position >= src.size) return -1
    val n = minOf(size.toLong(), src.size - position).toInt()
    if (n <= 0) return 0
    src.copyInto(dst, offset, position.toInt(), position.toInt() + n)
    return n
}
