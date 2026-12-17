package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.data.GameText
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.GameFont
import io.github.michelelopsdev.paganrebirth.engine.render.ScreenRect
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteSheet
import io.github.michelelopsdev.paganrebirth.engine.render.TextPainter

/**
 * Le pagine del diario dentro il libro del menu (docs/21, blocco 2e-5b; la parte Diary di `menu.rs` del fork): dodici
 * posti, sei per doppia pagina, tre per pagina, ognuno con "Entry" e il suo numero e sotto la descrizione. Leggi carica
 * un posto che c'è, Scrivi chiede la descrizione e salva (il posto 1, "The Beginning...", non si sovrascrive). Gli
 * angoli delle pagine girano le doppie pagine. Le misure sono quelle del DOS, dall'angolo del libro.
 */
class DiaryBook(private val gumps: (Int) -> SpriteSheet?, private val fonts: (Int) -> GameFont?) {
    /** Leggi (carica) o Scrivi (salva). */
    var writing = false
        private set

    /** La doppia pagina che si vede (0: i posti da 1 a 6). */
    var spread = 0
        private set

    /** I posti com'erano all'apertura. */
    var slots: List<SaveSlots.Slot> = emptyList()
        private set

    /** Il posto di cui si scrive la descrizione, e il testo scritto finora; null se non si scrive. */
    var editing: Pair<Int, String>? = null
        private set

    val typing: Boolean get() = editing != null

    private var hits: List<Pair<ScreenRect, Hit>> = emptyList()
    private var hover: Hit? = null

    private sealed interface Hit {
        data class Slot(val slot: Int) : Hit
        data class Turn(val d: Int) : Hit
    }

    /** Dove sono, nell'ultima immagine, gli angoli e i posti (prima gli angoli). */
    val targets: List<ScreenRect> get() = hits.map { it.first }

    fun open(writing: Boolean, slots: List<SaveSlots.Slot>) {
        this.writing = writing
        this.slots = slots
        spread = 0
        editing = null
        hover = null
    }

    /** Esc mentre si scrive: si smette di scrivere. False se non si stava scrivendo. */
    /** Scrivendo un nome vuoto, mette quello pronto per lo spazio che si scrive ([name]). True se l'ha messo. */
    fun suggest(name: (Int) -> String): Boolean {
        val (slot, text) = editing ?: return false
        if (text.isNotBlank()) return false
        editing = slot to name(slot)
        return true
    }

    fun stopTyping(): Boolean = (editing != null).also { editing = null }

    fun hover(x: Int, y: Int): Boolean {
        val h = hit(x, y)
        val changed = h != hover
        hover = h
        return changed
    }

    /** Un clic: un posto (Leggi: si carica; Scrivi: si comincia a scrivere) o un angolo. */
    fun click(x: Int, y: Int): MenuBook.Action? = when (val h = hit(x, y)) {
        is Hit.Turn -> null.also { turn(h.d) }
        is Hit.Slot -> pick(h.slot)
        null -> null
    }

    /** Il posto [slot] scelto: Leggi lo carica se c'è, Scrivi comincia la descrizione (quella di prima se c'era). */
    fun pick(slot: Int): MenuBook.Action? {
        val s = slots.getOrNull(slot) ?: return null
        if (!writing) return if (s.exists) MenuBook.Action.Load(slot) else null
        if (slot == 0) return null // (il principio resta)
        editing = slot to if (s.exists) s.description else ""
        return null
    }

    /** L'altra doppia pagina (in giro: sono due). */
    fun turn(d: Int) {
        spread = (spread + d).mod(SPREADS)
        hover = null
    }

    /** Una lettera scritta: entra se il gioco la sa scrivere e se la descrizione ci sta ancora. */
    fun type(c: Char) {
        val (slot, text) = editing ?: return
        if (c.code < 32 || !GameText.canEncode(c)) return
        val font = fonts(DESC_FONT)
        if (font != null && font.width("$text$c-") >= DESC_W) return
        editing = slot to text + c
    }

    fun backspace() {
        val (slot, text) = editing ?: return
        editing = slot to text.dropLast(1)
    }

    /** Invio mentre si scrive: si salva con la descrizione scritta. */
    fun enter(): MenuBook.Action? {
        val (slot, text) = editing ?: return null
        editing = null
        return MenuBook.Action.Save(slot, text.trim())
    }

    /** Disegna le pagine nel libro che ha l'angolo in ([bx], [by]). */
    fun draw(target: FrameBuffer, bx: Int, by: Int) {
        val found = mutableListOf<Pair<ScreenRect, Hit>>()
        // Titoli e descrizioni, poi gli angoli sopra (quello per tornare copre la prima "E", come nel DOS).
        for (i in 0 until PER_SPREAD) {
            val slot = spread * PER_SPREAD + i
            if (slot >= slots.size) break
            val at = ENTRY_AT[i / 3]
            val x = bx + at.first
            val y = by + at.second + (i % 3) * ENTRY_ROW
            val word = drawGump(target, ENTRY_WORD, 0, x, y)
            drawGump(target, ENTRY_NUMBERS, slot, x + word.width + 2, y)
            val h = Hit.Slot(slot)
            val s = slots[slot]
            val can = if (writing) slot != 0 else s.exists
            val edit = editing?.takeIf { it.first == slot }
            val text = edit?.let { "${it.second}-" } ?: s.description
            val lit = edit != null || (can && hover == h)
            if (text.isNotEmpty()) {
                fonts(DESC_FONT)?.render(listOf(text))?.let { image ->
                    if (lit) tint(image)
                    TextPainter.draw(target, image, x, y + if (slot == 0) BEGINNING_DOWN else DESC_DOWN)
                }
            }
            found += ScreenRect(x, y, DESC_W + 10, ENTRY_ROW - 2) to h
        }
        val corners = listOf(-1 to TURN_AT[0], 1 to TURN_AT[1]).mapIndexed { f, (d, at) ->
            drawGump(target, TURN, f, bx + at.first, by + at.second) to Hit.Turn(d)
        }
        hits = corners + found
    }

    private fun hit(x: Int, y: Int): Hit? =
        hits.firstOrNull { (r, _) -> x >= r.x && x < r.x + r.width && y >= r.y && y < r.y + r.height }?.second

    /** Le lettere (nere) prendono il colore di ciò che si indica. */
    private fun tint(image: FrameBuffer) {
        for (i in image.argb.indices) if (image.argb[i] ushr 24 != 0) image.argb[i] = (image.argb[i] and 0xFF000000.toInt()) or LIT_RGB
    }

    private fun drawGump(target: FrameBuffer, gump: Int, frame: Int, x: Int, y: Int): ScreenRect {
        val sheet = gumps(gump)
        val f = sheet?.frames?.getOrNull(frame)?.takeUnless { it.isEmpty } ?: return ScreenRect(x, y, 0, 0)
        sheet.draw(frame, x, y, false, target)
        return ScreenRect(x - f.xoff, y - f.yoff, f.width, f.height)
    }

    companion object {
        /** "Entry" (fotogramma 0 inglese), i numeri da 1 a 12 (fotogramma n - 1), gli angoli (0 indietro, 1 avanti). */
        const val ENTRY_WORD = 46
        const val ENTRY_NUMBERS = 36
        const val TURN = 34

        const val PER_SPREAD = 6
        private const val SPREADS = 2

        /** Dove stanno nel libro (misurati nel DOS): il primo titolo di ogni pagina, le righe, la descrizione, gli angoli. */
        private val ENTRY_AT = listOf(46 to 10, 166 to 10)
        private const val ENTRY_ROW = 40
        private const val DESC_DOWN = 15
        private const val BEGINNING_DOWN = 22
        private val TURN_AT = listOf(34 to 3, 245 to 3)

        /** Il carattere delle descrizioni (nero, piccolo), quanto può essere larga una, e il colore di ciò che si indica. */
        private const val DESC_FONT = 4
        private const val DESC_W = 95
        private const val LIT_RGB = (170 shl 16) or (30 shl 8) or 30
    }
}
