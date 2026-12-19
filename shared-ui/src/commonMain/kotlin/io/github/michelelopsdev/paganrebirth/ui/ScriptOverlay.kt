// Porting semplificato di crates/u8view/src/ui.rs e ui/readable.rs del fork: solo i caratteri del gioco (scelta A,
// docs/19) e le risposte in elenco numerato.
package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.GameFont
import io.github.michelelopsdev.paganrebirth.engine.render.ScreenRect
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteSheet
import io.github.michelelopsdev.paganrebirth.engine.render.TextPainter
import io.github.michelelopsdev.paganrebirth.engine.usecode.ReadKind
import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent
import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeVm
import kotlin.math.abs

/**
 * Quello che gli script mostrano sopra il mondo: le frasi sopra chi parla, le domande con le risposte da scegliere,
 * libri, pergamene, lapidi e targhe da leggere. Tutto in pixel del gioco, disegnato nel buffer della vista.
 * [fonts] e [gumps] danno i caratteri e le finestre del gioco (null se mancano).
 */
class ScriptOverlay(
    private val fonts: (Int) -> GameFont?,
    private val gumps: (Int) -> SpriteSheet?,
    /** La traduzione dei testi fuori dagli script (gli avvisi), docs/26. */
    private val translate: (String) -> String = { it },
) {

    /** Una pagina di frase con quanti secondi resta. */
    private class Page(val image: FrameBuffer, val seconds: Float)

    private sealed interface Panel

    private class Bark(val pid: Int, val item: Int, var page: Page, val more: ArrayDeque<Page>) : Panel {
        var left = page.seconds

        /** Dov'è finita la pagina rispetto al punto sopra chi parla; null se non è ancora stata messa. */
        var offset: Pair<Int, Int>? = null
    }

    private class Ask(val pid: Int, val options: List<String>, val shown: List<String>, val plain: List<FrameBuffer>, val lit: List<FrameBuffer>) : Panel {
        val rects = mutableListOf<ScreenRect>()
        var hover: Int? = null
        var waited = 0f
    }

    private class Read(
        val pid: Int,
        val gump: Int,
        val boxes: List<Pair<Int, Int>>,
        val pages: List<FrameBuffer>,
        val sign: Boolean,
    ) : Panel {
        var first = 0
    }

    private val panels = mutableListOf<Panel>()

    /** Il riquadro scuro dietro le frasi (opzione "Sfondo delle frasi"). */
    var shaded = true

    /** Il ritmo delle frasi: 0 restano finché non si passano, 1 i tempi dell'originale, 2 il doppio. */
    var pace = 1

    /** Il nome di quello che c'è sotto il puntatore (docs/36): la cosa e l'immagine del nome. Non scade e non è dello script. */
    private var named: Pair<Int, FrameBuffer>? = null

    /** Il nome [text] sopra la cosa [item] (null toglie il nome). */
    fun hoverName(item: Int, text: String?) {
        named = text?.let { t -> item to (fonts(speechFont(item))?.let { f -> big(f.render(f.typeset(t, BARK_WIDTH / textScale, BARK_HEIGHT).first)) } ?: FrameBuffer(1, 1)) }
    }

    /** Etichette temporanee della scansione con Tab (oggetto + immagine del nome). */
    private var scanLabels: List<Pair<Int, FrameBuffer>> = emptyList()

    /** Imposta le etichette di scansione da mostrare sopra gli oggetti indicati (lista vuota: nessuna). */
    fun setScanLabels(labels: List<Pair<Int, String>>) {
        scanLabels = labels.map { (item, text) ->
            val img = fonts(speechFont(item))?.let { f ->
                big(f.render(f.typeset(text, BARK_WIDTH / textScale, BARK_HEIGHT).first))
            } ?: FrameBuffer(1, 1)
            item to img
        }
    }

    /** La grandezza del testo (docs/36): 1 come l'originale, 2 il doppio. Vale per le frasi, i nomi, le risposte e gli avvisi da adesso. */
    var textScale = 1

    /** [image] ingrandita di [textScale] a pixel interi. */
    private fun big(image: FrameBuffer): FrameBuffer {
        val k = textScale
        if (k <= 1) return image
        val out = FrameBuffer(image.width * k, image.height * k)
        for (y in 0 until out.height) for (x in 0 until out.width) out.argb[y * out.width + x] = image.argb[(y / k) * image.width + x / k]
        return out
    }

    /** Il giocatore ha scelto la risposta (processo, posto) di una domanda (docs/38: il sonno). */
    var onAnswer: ((Int, Int) -> Unit)? = null

    /** C'è almeno una frase. */
    val barking: Boolean get() = panels.any { it is Bark }

    /** L'avviso in alto (perché una cosa non si sposta) e quanti secondi resta. */
    private var notice: FrameBuffer? = null
    private var noticeLeft = 0f

    /** Mostra in alto, per due secondi e mezzo, [text] (un rifiuto: "You can't reach that."), al posto di quello di prima. */
    fun notice(text: String) {
        notice = fonts(NOTICE_FONT)?.render(listOf(translate(text)))?.let(::big)
        noticeLeft = NOTICE_SECONDS
    }

    /** L'avviso che si vede adesso (per i test). */
    val showingNotice: Boolean get() = notice != null

    /** Dove sono state disegnate le frasi l'ultima volta (pixel del buffer), per un clic sopra. */
    private val spoken = mutableListOf<ScreenRect>()

    val isEmpty: Boolean get() = panels.isEmpty()

    /** Le risposte, come si vedono, della domanda aperta (null: nessuna). */
    val shownOptions: List<String>? get() = (panels.firstOrNull { it is Ask } as Ask?)?.shown

    /** C'è una domanda o una pagina aperta: il giocatore deve prima rispondere o chiuderla. */
    val blocking: Boolean get() = panels.any { it is Ask || it is Read }

    /** Mostra quello che uno script ha chiesto; il resto (suoni, finestre dei contenitori) non è dell'interfaccia. */
    fun push(event: UiEvent) {
        when (event) {
            is UiEvent.Bark -> {
                val pages = ArrayDeque(barkPages(speechFont(event.item), event.shown.trim()))
                val first = pages.removeFirstOrNull() ?: Page(FrameBuffer(1, 1), 0f)
                panels += Bark(event.pid, event.item, first, pages)
            }
            is UiEvent.Ask -> {
                fun line(font: Int, i: Int, o: String) = fonts(font)?.let { big(it.render(listOf("${i + 1}. ${o.trim()}"))) } ?: FrameBuffer(1, 1)
                val plain = event.shown.mapIndexed { i, o -> line(OPTION_FONT, i, o) }
                val lit = event.shown.mapIndexed { i, o -> line(OPTION_HOVER_FONT, i, o) }
                panels += Ask(event.pid, event.options, event.shown, plain, lit)
            }
            is UiEvent.Read -> panels += readable(event)
            else -> Unit
        }
    }

    /**
     * Passa il tempo del gioco ([seconds]): le frasi scadute vanno alla pagina dopo o finiscono, le domande senza
     * risposta per [ASK_TIMEOUT] ricevono una risposta vuota, come nel DOS. True se è cambiato qualcosa.
     */
    fun expire(vm: UsecodeVm, seconds: Float): Boolean {
        var changed = false
        if (notice != null) {
            noticeLeft -= seconds
            if (noticeLeft <= 0) {
                notice = null
                changed = true
            }
        }
        val it = panels.iterator()
        while (it.hasNext()) {
            when (val p = it.next()) {
                is Bark -> {
                    if (pace == 0) continue
                    p.left -= seconds / pace
                    if (p.left > 0) continue
                    changed = true
                    val next = p.more.removeFirstOrNull()
                    if (next != null) {
                        p.page = next
                        p.left = next.seconds
                        p.offset = null
                    } else {
                        vm.finish(p.pid, 0)
                        it.remove()
                    }
                }
                is Ask -> {
                    p.waited += seconds
                    if (p.waited >= ASK_TIMEOUT) {
                        vm.answer(p.pid, emptyList(), 0)
                        it.remove()
                        changed = true
                    }
                }
                is Read -> Unit
            }
        }
        return changed
    }

    /**
     * Un clic nel punto ([x], [y]) del buffer. Con una domanda aperta sceglie la risposta (e altrove non fa niente);
     * su una pagina la volta, o la chiude dopo l'ultima; su una frase passa alla pagina dopo o la chiude.
     * True se l'interfaccia ha usato il clic (il mondo allora non lo riceve).
     */
    fun click(x: Int, y: Int, vm: UsecodeVm): Boolean {
        panels.firstOrNull { it is Ask }?.let { p ->
            val ask = p as Ask
            val k = ask.rects.indexOfFirst { r -> x >= r.x && x < r.right && y >= r.y && y < r.bottom }
            if (k >= 0) {
                vm.answer(ask.pid, ask.options, k, ask.shown)
                onAnswer?.invoke(ask.pid, k)
                panels.remove(ask)
            }
            return true
        }
        panels.firstOrNull { it is Read }?.let { p ->
            val read = p as Read
            if (read.sign || read.first + read.boxes.size >= read.pages.size) {
                vm.finish(read.pid, 0)
                panels.remove(read)
            } else {
                read.first += read.boxes.size
            }
            return true
        }
        if (spoken.none { r -> x >= r.x && x < r.right && y >= r.y && y < r.bottom }) return false
        skipBarks(vm)
        return true
    }

    /**
     * Backspace: mette via pagine e frasi (le domande restano: lo script aspetta una risposta), come "chiudi tutto"
     * dell'originale. True se c'era qualcosa.
     */
    fun closeAll(vm: UsecodeVm): Boolean {
        val gone = panels.filter { it is Read || it is Bark }
        for (p in gone) {
            when (p) {
                is Read -> vm.finish(p.pid, 0)
                is Bark -> vm.finish(p.pid, 0)
                else -> Unit
            }
        }
        panels.removeAll(gone)
        return gone.isNotEmpty()
    }

    /** Toglie le pagine del processo [pid] senza dirlo a nessuno script (la lapide della morte). */
    fun closeRead(pid: Int) {
        panels.removeAll { it is Read && it.pid == pid }
    }

    /** Le frasi passano alla pagina dopo, o finiscono (BarkGump::onMouseDown di ScummVM). */
    fun skipBarks(vm: UsecodeVm) {
        val it = panels.iterator()
        while (it.hasNext()) {
            val p = it.next() as? Bark ?: continue
            val next = p.more.removeFirstOrNull()
            if (next != null) {
                p.page = next
                p.left = next.seconds
                p.offset = null
            } else {
                vm.finish(p.pid, 0)
                it.remove()
            }
        }
    }

    /** Il numero [n] (da 0) sceglie una risposta, come i tasti 1-9. True se c'era. */
    fun key(n: Int, vm: UsecodeVm): Boolean {
        val ask = panels.firstOrNull { it is Ask } as Ask? ?: return false
        if (n !in ask.options.indices) return false
        vm.answer(ask.pid, ask.options, n, ask.shown)
        onAnswer?.invoke(ask.pid, n)
        panels.remove(ask)
        return true
    }

    /**
     * La croce del pad: illumina la risposta [step] più in là (dalla prima, se nessuna lo è) e dà il punto del buffer
     * sul suo numero, a sinistra della riga (il puntatore non copre il testo, docs/35); null senza domanda.
     */
    fun answerStep(step: Int): Pair<Int, Int>? {
        val ask = panels.firstOrNull { it is Ask } as Ask? ?: return null
        if (ask.rects.isEmpty()) return null
        val k = ask.hover?.let { (it + step).mod(ask.rects.size) } ?: 0
        ask.hover = k
        val r = ask.rects[k]
        return r.x + 2 to r.y + r.height / 2
    }

    /** Il mouse si è mosso: la risposta sotto si illumina. True se è cambiata. */
    fun hover(x: Int, y: Int): Boolean {
        var changed = false
        for (p in panels) if (p is Ask) {
            val h = p.rects.indexOfFirst { r -> x >= r.x && x < r.right && y >= r.y && y < r.bottom }.takeIf { it >= 0 }
            changed = changed || h != p.hover
            p.hover = h
        }
        return changed
    }

    /**
     * Disegna sopra la vista [target]. [rectOf] dà il rettangolo dello sprite di una cosa nel buffer (null se non si
     * vede): la frase va sopra, centrata, e poi si muove con chi parla.
     */
    fun draw(target: FrameBuffer, rectOf: (Int) -> ScreenRect?) {
        val vw = target.width
        val vh = target.height
        val taken = panels.mapNotNull { barkRect(it, rectOf) }.toMutableList()
        for (p in panels) {
            if (p !is Bark || p.offset != null) continue
            val r = rectOf(p.item) ?: continue
            val w = p.page.image.width
            val h = p.page.image.height
            val at = placeBark(r.x + r.width / 2, r.y, r, w, h, vw, vh, taken)
            p.offset = (at.first - r.x - r.width / 2) to (at.second - r.y)
            taken += ScreenRect(at.first, at.second, w, h)
        }
        // Il nome sotto il puntatore, come una frase, se quella cosa non sta già parlando.
        named?.takeIf { (item, _) -> panels.none { it is Bark && it.item == item } }?.let { (item, image) ->
            val r = rectOf(item) ?: return@let
            val at = placeBark(r.x + r.width / 2, r.y, r, image.width, image.height, vw, vh, taken)
            if (shaded) TextPainter.shade(target, at.first - BARK_MARGIN, at.second - BARK_MARGIN / 2, image.width + 2 * BARK_MARGIN, image.height + BARK_MARGIN)
            TextPainter.draw(target, image, at.first, at.second)
        }
        // Etichette della scansione con Tab (evitano frasi e nome sotto il puntatore).
        if (scanLabels.isNotEmpty()) {
            for ((item, image) in scanLabels) {
                if (panels.any { it is Bark && it.item == item } || named?.first == item) continue
                val r = rectOf(item) ?: continue
                val at = placeBark(r.x + r.width / 2, r.y, r, image.width, image.height, vw, vh, taken)
                if (shaded) TextPainter.shade(target, at.first - BARK_MARGIN, at.second - BARK_MARGIN / 2, image.width + 2 * BARK_MARGIN, image.height + BARK_MARGIN)
                TextPainter.draw(target, image, at.first, at.second)
                taken += ScreenRect(at.first, at.second, image.width, image.height)
            }
        }
        spoken.clear()
        for (p in panels) when (p) {
            is Bark -> {
                val r = barkRect(p, rectOf) ?: continue
                if (shaded) TextPainter.shade(target, r.x - BARK_MARGIN, r.y - BARK_MARGIN / 2, r.width + 2 * BARK_MARGIN, r.height + BARK_MARGIN)
                TextPainter.draw(target, p.page.image, r.x, r.y)
                spoken += r
            }
            is Ask -> {
                val h = p.plain.sumOf { it.height + 1 }
                val w = p.plain.maxOfOrNull { it.width } ?: 0
                val x0 = (vw - w) / 2
                var y = low(h, vh)
                TextPainter.shade(target, x0 - 6, y - 4, w + 12, h + 8)
                p.rects.clear()
                p.plain.forEachIndexed { k, image ->
                    TextPainter.draw(target, if (p.hover == k) p.lit[k] else image, x0, y, outlined = true)
                    p.rects += ScreenRect(x0, y, w, image.height + 1)
                    y += image.height + 1
                }
            }
            is Read -> Unit
        }
        notice?.let { n ->
            val x = (vw - n.width) / 2
            TextPainter.shade(target, x - 6, 6, n.width + 12, n.height + 8)
            TextPainter.draw(target, n, x, 10)
        }
        // Le pagine sopra tutto il resto.
        panels.firstOrNull { it is Read }?.let { drawReading(target, it as Read) }
    }

    private fun drawReading(target: FrameBuffer, read: Read) {
        val sheet = gumps(read.gump)
        val frame = sheet?.frames?.getOrNull(0)
        val (x0, y0) = if (sheet != null && frame != null && frame.width > 0) {
            val at = (target.width - frame.width) / 2 to (target.height - frame.height) / 2
            sheet.draw(0, at.first, at.second, false, target)
            at
        } else {
            // Senza la finestra del gioco: il testo su un pannello scuro.
            val w = read.boxes.maxOf { it.first } + (read.pages.maxOfOrNull { it.width } ?: 0)
            val h = read.boxes.maxOf { it.second } + (read.pages.maxOfOrNull { it.height } ?: 0)
            val at = (target.width - w) / 2 to (target.height - h) / 2
            TextPainter.shade(target, at.first - 8, at.second - 6, w + 16, h + 12)
            at
        }
        read.boxes.zip(read.pages.drop(read.first)).forEach { (box, page) ->
            TextPainter.draw(target, page, x0 + box.first, y0 + box.second)
        }
    }

    /**
     * Le pagine di una frase come le impagina l'originale (BarkGump di ScummVM: un riquadro 194 x 55, cinque righe),
     * ognuna con quanto resta: almeno 2,9 secondi più 16 millesimi a lettera, e almeno 70 millesimi a lettera per
     * leggerla, fino a 8 secondi.
     */
    private fun barkPages(font: Int, text: String): List<Page> {
        val f = fonts(font) ?: return listOf(Page(FrameBuffer(1, 1), seconds(text.length)))
        val pages = mutableListOf<Page>()
        var rest = text
        while (rest.isNotEmpty() || pages.isEmpty()) {
            val (lines, used) = f.typeset(rest, BARK_WIDTH / textScale, BARK_HEIGHT)
            val took = used.coerceIn(minOf(1, rest.length), rest.length)
            pages += Page(big(f.render(lines)), seconds(rest.take(took).trim().length))
            rest = rest.drop(took).trimStart()
            if (lines.isEmpty()) break
        }
        return pages
    }

    private fun seconds(letters: Int): Float = maxOf(2900 + 16 * letters, minOf(letters * 70, 8000)) / 1000f

    /** Libri e pergamene a pagine nel carattere 9 dell'originale; lapidi e targhe tutte intere, centrate nella finestra. */
    private fun readable(event: UiEvent.Read): Read {
        if (event.kind == ReadKind.GRAVE || event.kind == ReadKind.PLAQUE) {
            val font = fonts(if (event.kind == ReadKind.GRAVE) GRAVE_FONT else PLAQUE_FONT)
            val frame = gumps(event.gump)?.frames?.getOrNull(0)
            val gw = frame?.width?.takeIf { it > 0 } ?: 200
            val gh = frame?.height?.takeIf { it > 0 } ?: 120
            val w = maxOf(16, gw - 16)
            // (I caratteri di lapidi e targhe non hanno le lettere accentate: l'accento diventa un apostrofo.)
            val text = foldAccents(event.shown)
            val image = font?.let { it.render(it.typeset(text, w, centre = true).first, w, centre = true) } ?: FrameBuffer(1, 1)
            val at = (gw - image.width) / 2 to (gh - image.height) / 2
            return Read(event.pid, event.gump, listOf(at), listOf(image), sign = true)
        }
        val layout = if (event.kind == ReadKind.BOOK) BOOK else SCROLL
        val font = fonts(PAGE_FONT)
        val pages = mutableListOf<FrameBuffer>()
        if (font != null) {
            var rest = event.shown
            while (rest.isNotEmpty()) {
                val (lines, used) = font.typeset(rest, layout.width, layout.height, paging = true)
                pages += font.render(lines, layout.width)
                rest = rest.drop(maxOf(1, used))
            }
        }
        if (pages.isEmpty()) pages += FrameBuffer(1, 1)
        return Read(event.pid, layout.gump, layout.boxes, pages, sign = false)
    }

    /** Come mostra l'originale un libro o una pergamena: la finestra in U8GUMPS, la misura di una pagina, dove vanno. */
    private class Layout(val gump: Int, val width: Int, val height: Int, val boxes: List<Pair<Int, Int>>)

    companion object {
        /** È → e': le lettere accentate per i caratteri che non le hanno (lapidi e targhe, docs/26, scelta 3.2.1 A). */
        fun foldAccents(text: String): String = buildString {
            for (c in text) {
                when (c) {
                    'à' -> append("a'")
                    'è', 'é' -> append("e'")
                    'ì' -> append("i'")
                    'ò', 'ó' -> append("o'")
                    'ù' -> append("u'")
                    else -> append(c)
                }
            }
        }

        /** Dopo quanto una domanda senza risposta riceve una risposta vuota, come nel DOS (ASK_TIMEOUT del fork). */
        const val ASK_TIMEOUT = 30.8f

        /** Le frasi vanno a capo a questa larghezza, e una pagina è alta così (cinque righe). */
        const val BARK_WIDTH = 194
        const val BARK_HEIGHT = 55
        private const val BARK_MARGIN = 4

        private const val NOTICE_FONT = 8
        private const val NOTICE_SECONDS = 2.5f

        private const val OPTION_FONT = 0
        private const val OPTION_HOVER_FONT = 8
        private const val GRAVE_FONT = 11
        private const val PLAQUE_FONT = 10
        private const val PAGE_FONT = 9

        // Le pagine dei libri di ScummVM sono alte 129: qui 3 in meno, come nel fork.
        private val BOOK = Layout(6, 123, 126, listOf(9 to 5, 150 to 5))
        private val SCROLL = Layout(19, 204, 115, listOf(22 to 29))

        /** L'Avatar e il Guardiano in rosso, le altre persone a turno per numero, le cose in giallo (BarkGump di ScummVM). */
        fun speechFont(item: Int): Int = when {
            item == 1 || item == GUARDIAN -> 6
            item >= 257 -> 8
            else -> intArrayOf(0, 5, 7)[item % 3]
        }

        /** Il Guardiano parla dalla cosa 666, che l'originale tiene fuori dalle mappe. */
        const val GUARDIAN = 666

        /** Dove sta adesso una frase già messa: accanto a chi parla, che si muove con lui. */
        private fun barkRect(p: Panel, rectOf: (Int) -> ScreenRect?): ScreenRect? {
            if (p !is Bark) return null
            val off = p.offset ?: return null
            val r = rectOf(p.item) ?: return null
            return ScreenRect(r.x + r.width / 2 + off.first, r.y + off.second, p.page.image.width, p.page.image.height)
        }

        /**
         * Dove va una pagina di frase grande [w] x [h], come la mette l'originale (BARK.C findPlace): di tutti i punti
         * della vista a 8 pixel di distanza, quello il cui centro è più vicino a ([toX], [toY]) (sopra chi parla),
         * lontano dalle altre frasi (prima di tutto) e da chi parla ([item]).
         */
        fun placeBark(toX: Int, toY: Int, item: ScreenRect, w: Int, h: Int, vw: Int, vh: Int, taken: List<ScreenRect>): Pair<Int, Int> {
            var best: Triple<Int, Int, Pair<Int, Int>>? = null
            for (x in 0 until maxOf(1, vw - w) step 8) for (y in 0 until maxOf(1, vh - h) step 8) {
                val r = ScreenRect(x, y, w, h)
                var score = abs(toX - (x + w / 2)) + abs(toY - (y + h / 2))
                if (r.overlaps(item)) score += 500
                val crowded = if (taken.any { r.overlaps(it) }) 1 else 0
                score += crowded * 3000
                val candidate = Triple(crowded, score, x to y)
                if (best == null || better(candidate, best)) best = candidate
            }
            return best?.third ?: (0 to 0)
        }

        /** L'ordine di min() del fork sulle tuple: affollato, punteggio, poi x e y più piccoli. */
        private fun better(a: Triple<Int, Int, Pair<Int, Int>>, b: Triple<Int, Int, Pair<Int, Int>>): Boolean =
            compareValuesBy(a, b, { it.first }, { it.second }, { it.third.first }, { it.third.second }) < 0

        /** Dove comincia un pannello di risposte alto [h]: sotto il centro (dove sta l'Avatar), lontano dal bordo. */
        fun low(h: Int, vh: Int): Int = maxOf(0, minOf(vh * 5 / 8, vh - h - 12))
    }
}
