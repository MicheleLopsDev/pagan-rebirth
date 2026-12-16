// Porting di crates/u8view/src/slider.rs del fork.
package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.game.Place
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.GameFont
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteSheet
import io.github.michelelopsdev.paganrebirth.engine.render.TextPainter

/**
 * "Quanti?": la barra dell'originale (U8GUMPS 41 la finestra, 42 OK, 43 e 44 meno e più, 45 il cursore, messi come
 * SliderGump di ScummVM). Si apre quando il giocatore lascia un mucchio (quanti portarne) o quando uno script la chiede
 * (getSliderInput: da quanto a quanto, a che passo). I bottoni e le frecce cambiano il numero, il cursore si trascina
 * (e va a scatti del passo), OK o Invio lo prendono, Esc o il tasto destro lasciano il mucchio dov'era (uno script
 * riceve comunque il numero mostrato, come in ScummVM). Disegnata al centro del buffer, in pixel del buffer.
 */
class QuantitySlider private constructor(
    /** Il mucchio da spostare (0 per uno script). */
    val item: Int,
    val dest: Dest,
    private val min: Int,
    private val max: Int,
    private val step: Int,
    value: Int,
) {
    /** Dove va la parte, quando il giocatore dice quanta. */
    sealed interface Dest {
        /** Su un mucchio con cui si unisce. */
        data class Pile(val onto: Int) : Dest
        data class To(val place: Place) : Dest

        /** Nello zaino (lasciata sulla paperdoll). */
        data object Stow : Dest

        /** getSliderInput di uno script: il suo processo finisce con il numero. */
        data class Script(val pid: Int) : Dest
    }

    /** Cosa ha deciso il giocatore. */
    sealed interface Answer {
        data class Take(val amount: Int) : Answer
        data object Cancel : Answer
    }

    /** Il numero scelto adesso. */
    var amount: Int = value
        private set

    /** Dove è disegnata (in alto a sinistra), quanto è largo il cursore, se lo si trascina, il bottone premuto. */
    private var atX = 0
    private var atY = 0
    private var knobWidth = 0
    private var dragging = false
    private var pressed: Int? = null

    private fun knobX(): Int {
        val span = TRACK_END - TRACK_START - knobWidth
        return TRACK_START + span * (amount - min) / maxOf(max - min, 1)
    }

    private fun setFromX(x: Int) {
        val span = maxOf(TRACK_END - TRACK_START - knobWidth, 1)
        val v = (min + (x - atX - TRACK_START - knobWidth / 2) * (max - min) / span).coerceIn(min, max)
        // A scatti del passo come ScummVM (da 0, non dal minimo).
        amount = minOf(min + step * (v / step), max)
    }

    /** Un passo in giù (-1) o in su (+1). */
    fun step(by: Int) {
        amount = (amount + by * step).coerceIn(min, max)
    }

    /** Tutto in giù (Home, PagGiù) o tutto in su (Fine, PagSu). */
    fun toMin() {
        amount = min
    }

    fun toMax() {
        amount = max
    }

    /** Disegna la barra al centro di [target]: finestra, bottoni, cursore e il numero nel riquadro a sinistra. */
    fun draw(target: FrameBuffer, gumps: (Int) -> SpriteSheet?, fonts: (Int) -> GameFont?) {
        val (w, h) = size(gumps, WINDOW)
        atX = (target.width - w) / 2
        atY = (target.height - h) / 2
        knobWidth = size(gumps, KNOB).first
        gumps(WINDOW)?.draw(0, atX, atY, false, target)
        for ((shape, bx) in BUTTONS) gumps(shape)?.draw(if (pressed == shape) 1 else 0, atX + bx, atY + KNOB_Y, false, target)
        gumps(KNOB)?.draw(0, atX + knobX(), atY + KNOB_Y, false, target)
        // Le lettere con i piedi sulla riga di LABEL, come le scrive l'originale (SLIDER.C).
        fonts(LABEL_FONT)?.let { f -> TextPainter.draw(target, f.render(listOf(amount.toString())), atX + LABEL_X, atY + LABEL_Y - f.baseline) }
    }

    /** Il tasto sinistro premuto nel punto ([x], [y]) del buffer: un bottone, o il cursore da trascinare. */
    fun press(x: Int, y: Int, gumps: (Int) -> SpriteSheet?): Answer? {
        val hit = BUTTONS.firstOrNull { (shape, bx) -> on(gumps, shape, bx, x, y) }?.first
        pressed = hit
        when (hit) {
            OK -> return Answer.Take(amount)
            LESS -> step(-1)
            MORE -> step(1)
            else -> {
                val rx = x - atX
                val ry = y - atY
                if (rx in TRACK_START until TRACK_END && ry in KNOB_Y until KNOB_Y + maxOf(size(gumps, KNOB).second, 8)) {
                    dragging = true
                    setFromX(x)
                }
            }
        }
        return null
    }

    /** Il tasto sinistro lasciato. */
    fun release() {
        dragging = false
        pressed = null
    }

    /** Il puntatore è andato alla x [x] del buffer: trascina il cursore se lo si tiene. True se lo si trascinava. */
    fun drag(x: Int): Boolean {
        if (dragging) setFromX(x)
        return dragging
    }

    private fun on(gumps: (Int) -> SpriteSheet?, shape: Int, bx: Int, x: Int, y: Int): Boolean {
        val (w, h) = size(gumps, shape)
        val left = atX + bx
        val top = atY + KNOB_Y
        return x in left until left + w && y in top until top + h
    }

    private fun size(gumps: (Int) -> SpriteSheet?, shape: Int): Pair<Int, Int> =
        gumps(shape)?.frames?.getOrNull(0)?.let { it.width to it.height } ?: (0 to 0)

    companion object {
        const val WINDOW = 41
        const val OK = 42
        const val LESS = 43
        const val MORE = 44
        const val KNOB = 45
        const val KNOB_Y = 17
        const val TRACK_START = 55
        const val TRACK_END = 140
        private val BUTTONS = listOf(OK to 158, LESS to 36, MORE to 141)
        private const val LABEL_X = 17
        private const val LABEL_Y = 25
        private const val LABEL_FONT = 0

        /** Quanti degli [of] nel mucchio [item] spostare in [dest] (all'inizio tutti). */
        fun forPile(item: Int, of: Int, dest: Dest): QuantitySlider {
            val n = of.coerceIn(0, Short.MAX_VALUE.toInt())
            return QuantitySlider(item, dest, 0, n, 1, n)
        }

        /** La domanda di uno script: da [min] a [max] a passi di [step], cominciando da [min]. */
        fun forScript(pid: Int, min: Int, max: Int, step: Int): QuantitySlider =
            QuantitySlider(0, Dest.Script(pid), min, maxOf(max, min), maxOf(step, 1), min)
    }
}
