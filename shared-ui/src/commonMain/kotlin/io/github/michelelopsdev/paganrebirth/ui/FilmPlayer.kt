// Porting di crates/u8engine/src/film.rs e crates/u8view/src/films.rs del fork, sui filmati già estratti (sessione 6).
package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.film.FilmJson
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.GameFont
import io.github.michelelopsdev.paganrebirth.engine.render.TextPainter

/**
 * Un filmato (l'introduzione, il finale) a tutto schermo sopra il gioco fermo, dai file estratti: le immagini
 * `films/<nome>/NNNN.png` (già schermate intere con i loro colori), gli eventi a numeri di immagine per musica, effetti,
 * battute del Guardiano con i sottotitoli, attese e dissolvenze. Come SKFPlayer di ScummVM, tranne il ritmo: come il
 * fork un'immagine resta `speed`/70 di secondo (gli eventi SetSpeed), le attese contano quindicesimi di secondo.
 * Un tasto o un clic lo salta ([after] dice cosa viene dopo).
 */
class FilmPlayer(
    private val film: FilmJson,
    private val read: (String) -> ByteArray?,
    private val decode: (ByteArray) -> IntArray?,
    val after: After,
    /** La traduzione dei sottotitoli (docs/26). */
    private val translate: (String) -> String = { it },
) {
    /** Cosa viene dopo il filmato: il nome dell'Avatar (partita nuova) o il menu. */
    enum class After { NAME, MENU }

    /** Quello che il filmato chiede, mentre va, a chi lo fa sentire. */
    sealed interface Cue {
        /** Il brano [track] di MUSIC.FLX (0: ferma). */
        data class Music(val track: Int) : Cue
        data class Sfx(val sfx: Int) : Cue
        data class StopSfx(val sfx: Int) : Cue

        /** Una battuta registrata (WAV). */
        data class Line(val wav: ByteArray) : Cue
    }

    private val objects = film.objects.associateBy { it.index }
    private val lastObject = film.objects.maxOfOrNull { it.index } ?: 0
    private val events = film.events

    /** L'immagine che si vede (ARGB, [WIDTH] x [HEIGHT]); null prima della prima. */
    private var screen: IntArray? = null
    private var objectAt = 0
    private var frame = 0
    private var event = 0
    private var speed = SPEED

    /** Secondi al prossimo passo; quindicesimi ancora da aspettare. */
    private var clock = 0f
    private var wait = 0

    /** La dissolvenza: grigio del colore (0 nero, 255 bianco), quanto (0 niente, 1 tutto colore) e dove va. */
    private var fadeGrey = 0
    private var fadeLevel = 0f
    private var fadeTo = 0f
    private var musicFade: Float? = null

    /** Il sottotitolo che si vede: altezza sullo schermo del filmato e testo. */
    var subtitle: Pair<Int, String>? = null
        private set
    private var subtitleImage: Pair<String, FrameBuffer>? = null

    var done = false
        private set

    /** Va avanti di [dt] secondi; restituisce quello che c'è da far sentire. */
    fun tick(dt: Float): List<Cue> {
        val cues = mutableListOf<Cue>()
        val step = dt / FADE_SECS
        fadeLevel = if (fadeTo > fadeLevel) minOf(fadeLevel + step, fadeTo) else maxOf(fadeLevel - step, fadeTo)
        musicFade?.let { left ->
            // Finché la musica non è sparita non succede altro (il volume della musica resta com'è: si ferma alla fine).
            val rest = left - dt
            if (rest > 0f) {
                musicFade = rest
                return cues
            }
            musicFade = null
            cues += Cue.Music(0)
        }
        clock -= dt
        while (clock <= 0f && !done && musicFade == null) clock += step(cues)
        return cues
    }

    /** Un passo: un quindicesimo aspettato, oppure gli eventi di questa immagine e poi la prossima. Quanto al prossimo passo. */
    private fun step(cues: MutableList<Cue>): Float {
        if (wait > 0) {
            wait--
            return WAIT_TICK
        }
        while (event < events.size && events[event].frame <= frame) {
            val e = events[event++]
            when (e.name) {
                "fadeOut" -> fade(0, 0f, 1f)
                "fadeWhite" -> fade(255, 0f, 1f)
                "fadeIn" -> fade(fadeGrey, 1f, 0f)
                "wait" -> {
                    wait = e.data
                    return WAIT_TICK
                }
                "playMusic" -> cues += Cue.Music(e.data)
                "slowStopMusic" -> {
                    musicFade = MUSIC_FADE_SECS
                    return 0f
                }
                "playSfx" -> cues += Cue.Sfx(e.data)
                "stopSfx" -> cues += Cue.StopSfx(e.data)
                "setSpeed" -> speed = maxOf(e.data, 1)
                "playSound" -> {
                    objects[e.data]?.takeIf { it.type == "line" }?.file?.let(read)?.let { cues += Cue.Line(it) }
                    objects[e.data - 1]?.takeIf { it.type == "subtitle" }?.let { s ->
                        subtitle = s.text?.trimEnd('\u0000')?.takeIf { it.isNotEmpty() }?.let { (s.y ?: 0) to translate(it) }
                    }
                }
                "clearSubs" -> subtitle = null
            }
        }
        frame++
        // Alla prossima immagine (le palette nel mezzo sono già dentro le immagini estratte).
        while (true) {
            objectAt++
            if (objectAt > lastObject) {
                done = true
                return 0f
            }
            val o = objects[objectAt] ?: continue
            if (o.type == "picture") {
                o.file?.let(read)?.let(decode)?.takeIf { it.size == WIDTH * HEIGHT }?.let { screen = it }
                break
            }
        }
        return speed / 70f
    }

    private fun fade(grey: Int, from: Float, to: Float) {
        fadeGrey = grey
        fadeLevel = from
        fadeTo = to
    }

    /** Lo salta: finito subito. */
    fun skip() {
        done = true
    }

    /** Disegna il filmato al centro di [target], nero intorno, con il sottotitolo (rosso, centrato in 200 da x 60). */
    fun draw(target: FrameBuffer, fonts: (Int) -> GameFont?) {
        target.argb.fill(BLACK)
        val ox = (target.width - WIDTH) / 2
        val oy = (target.height - HEIGHT) / 2
        val pixels = screen
        if (pixels != null) {
            val k = fadeLevel
            for (y in 0 until HEIGHT) {
                val ty = oy + y
                if (ty !in 0 until target.height) continue
                for (x in 0 until WIDTH) {
                    val tx = ox + x
                    if (tx !in 0 until target.width) continue
                    target.argb[ty * target.width + tx] = mix(pixels[y * WIDTH + x], k)
                }
            }
        }
        val sub = subtitle ?: return
        if (subtitleImage?.first != sub.second) {
            subtitleImage = fonts(SUB_FONT)?.let { f -> sub.second to f.render(f.typeset(sub.second, SUB_W).first, SUB_W, centre = true) }
        }
        subtitleImage?.second?.let { TextPainter.draw(target, it, ox + SUB_X, oy + sub.first, outlined = true) }
    }

    /** Il colore [c] verso il grigio della dissolvenza, di [k] (0: com'è, 1: tutto grigio). */
    private fun mix(c: Int, k: Float): Int {
        if (k <= 0f) return c or BLACK
        fun ch(v: Int) = (v * (1f - k) + fadeGrey * k).toInt()
        return BLACK or (ch(c shr 16 and 0xFF) shl 16) or (ch(c shr 8 and 0xFF) shl 8) or ch(c and 0xFF)
    }

    companion object {
        const val WIDTH = 320
        const val HEIGHT = 200

        /** Il tempo di un'immagine prima di ogni SetSpeed, in settantesimi di secondo. */
        private const val SPEED = 12
        private const val WAIT_TICK = 1f / 15
        private const val FADE_SECS = 16f / 60
        private const val MUSIC_FADE_SECS = 1.5f
        private const val SUB_FONT = 6
        private const val SUB_X = 60
        private const val SUB_W = 200
        private const val BLACK = 0xFF000000.toInt()
    }
}
