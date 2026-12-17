package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.text.EngineTexts
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.GameFont
import io.github.michelelopsdev.paganrebirth.engine.render.ScreenRect
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteSheet
import io.github.michelelopsdev.paganrebirth.engine.render.TextPainter

/**
 * Il menu del gioco disegnato con la grafica originale (docs/21, blocchi 2e-4 e 2e-5b; `menu.rs` del fork rifatto sul
 * nostro buffer): il libro con le sue voci (Esc), il diario per caricare (Leggi) e salvare (Scrivi, o il tasto J) e la
 * domanda per uscire (Alt-X, o la voce Esci). Le altre voci arrivano con la sessione 12 (scelta 3.3.2 A). Senza
 * Compose, così si prova nei test. Tutte le misure sono in pixel del gioco, come nel DOS a 320 x 200. [slots] dà i
 * posti del diario a ogni apertura.
 */
class MenuBook(
    private val gumps: (Int) -> SpriteSheet?,
    private val fonts: (Int) -> GameFont?,
    private val slots: () -> List<SaveSlots.Slot> = { emptyList() },
    /** La traduzione dei testi del gioco fuori dagli script (la domanda del nome). */
    private val translate: (String) -> String = { it },
) {
    /** Le pagine: il libro, il diario per leggere o per scrivere, la domanda per uscire, il nome dell'Avatar. */
    enum class Page { MAIN, READ, WRITE, QUIT, NAME }

    /** Quello che ha scelto il giocatore. */
    sealed interface Action {
        data object Close : Action
        data object Quit : Action
        data class Save(val slot: Int, val description: String) : Action
        data class Load(val slot: Int) : Action

        /** Il filmato iniziale (voce 1). */
        data object Intro : Action

        /** I titoli di coda (voce 5). */
        data object Credits : Action

        /** Le Opzioni (voce 4). */
        data object Options : Action

        /** Il nome dato all'Avatar alla partita nuova. */
        data class Name(val name: String) : Action
    }

    /** Le pagine del diario. */
    val diary = DiaryBook(gumps, fonts)

    /** La pagina aperta; null: il menu è chiuso. */
    var page: Page? = null
        private set

    /** Il nome dell'Avatar, sotto il logo. */
    var avatar: String = ""

    /** La domanda per uscire è venuta dal libro (No torna lì, non fuori). */
    private var quitFromBook = false

    /** Dove sono le voci e i bottoni nell'ultima immagine, e quello sotto il mouse. */
    private var hits: List<Pair<ScreenRect, Hit>> = emptyList()
    private var hover: Hit? = null

    private sealed interface Hit {
        data class Entry(val k: Int) : Hit
        data object Yes : Hit
        data object No : Hit
    }

    val isOpen: Boolean get() = page != null

    /** Il nome che si sta scrivendo nella pagina del nome. */
    var name: String = ""
        private set

    /** Si sta scrivendo la descrizione di un salvataggio, o il nome dell'Avatar: i tasti sono lettere. */
    val typing: Boolean get() = inDiary && diary.typing || page == Page.NAME

    private val inDiary: Boolean get() = page == Page.READ || page == Page.WRITE

    /** Dove sono, nell'ultima immagine, le voci del libro (o Sì e No, o angoli e posti del diario), in pixel del buffer. */
    val targets: List<ScreenRect> get() = if (inDiary) diary.targets else hits.map { it.first }

    /** Apre [p] (dal libro la domanda per uscire si disegna sopra il libro; il diario rilegge i posti). */
    fun open(p: Page) {
        if (p == Page.QUIT) quitFromBook = page == Page.MAIN
        if (p == Page.READ || p == Page.WRITE) diary.open(p == Page.WRITE, slots())
        if (p == Page.NAME) name = ""
        page = p
        hover = null
    }

    fun close() {
        page = null
        hover = null
    }

    /** Indietro di un livello (Esc, tasto destro): scrittura → diario → libro; domanda → libro (se veniva da lì) → chiuso. */
    fun back() {
        when {
            page == Page.NAME -> Unit // (per cominciare serve un nome)
            inDiary && diary.stopTyping() -> Unit
            inDiary -> open(Page.MAIN)
            page == Page.QUIT && quitFromBook -> open(Page.MAIN)
            else -> close()
        }
    }

    /** Esc: apre il libro se il menu è chiuso, se no torna indietro. Restituisce [Action.Close] se si è chiuso. */
    fun escape(): Action? {
        if (!isOpen) {
            open(Page.MAIN)
            return null
        }
        back()
        return if (isOpen) null else Action.Close
    }

    /** Il mouse sul punto ([x], [y]) del buffer. True se la voce illuminata è cambiata. */
    fun hover(x: Int, y: Int): Boolean {
        if (inDiary) return diary.hover(x, y)
        val h = hit(x, y)
        val changed = h != hover
        hover = h
        return changed
    }

    /** Un clic nel punto ([x], [y]) del buffer. */
    fun click(x: Int, y: Int): Action? = if (inDiary) diary.click(x, y) else hit(x, y)?.let(::act)

    /**
     * I tasti da 1 a 6 nel libro scelgono una voce; nel diario da 1 a 6 un posto della doppia pagina; S/Y o Invio e N
     * nella domanda per uscire.
     */
    fun number(n: Int): Action? = when {
        page == Page.MAIN && n in 1..ENTRIES -> entry(n - 1)
        inDiary && !diary.typing && n in 1..DiaryBook.PER_SPREAD -> diary.pick(diary.spread * DiaryBook.PER_SPREAD + n - 1)
        else -> null
    }

    fun yes(): Action? = when {
        page == Page.QUIT -> Action.Quit
        page == Page.NAME -> name.trim().takeIf { it.isNotEmpty() }?.let { close(); Action.Name(it) }
        typing -> diary.enter()
        else -> null
    }

    fun no(): Action? = if (page == Page.QUIT) act(Hit.No) else null

    /** Una lettera scritta (nel diario, mentre si scrive la descrizione). */
    fun type(c: Char) {
        when {
            page == Page.NAME -> {
                // Lettere che il gioco sa scrivere, finché il nome con il trattino ci sta nella pagina.
                val font = fonts(NAME_PAGE_FONT)
                if (c.code < 32 || !io.github.michelelopsdev.paganrebirth.engine.data.GameText.canEncode(c)) return
                if (font == null || font.width("$name$c-") < NAME_ROOM) name += c
            }
            typing -> diary.type(c)
        }
    }

    /**
     * Il pad non scrive: se il nome da scrivere (un salvataggio, l'Avatar) è vuoto, ne mette uno pronto, che A poi
     * conferma, come il fork. True se l'ha messo.
     */
    fun suggest(): Boolean {
        if (page == Page.NAME) return name.isBlank().also { if (it) name = AVATAR_NAME }
        return inDiary && diary.suggest { slot -> "$SAVE_NAME $slot" }
    }

    fun backspace() {
        when {
            page == Page.NAME -> name = name.dropLast(1)
            typing -> diary.backspace()
        }
    }

    /** Frecce o PagSu e PagGiù nel diario: l'altra doppia pagina. */
    fun turn(d: Int) {
        if (inDiary && !diary.typing) diary.turn(d)
    }

    private fun hit(x: Int, y: Int): Hit? = hits.firstOrNull { (r, _) -> x >= r.x && x < r.x + r.width && y >= r.y && y < r.y + r.height }?.second

    private fun act(h: Hit): Action? = when (h) {
        is Hit.Entry -> entry(h.k)
        Hit.Yes -> Action.Quit
        Hit.No -> {
            back()
            if (isOpen) null else Action.Close
        }
    }

    /**
     * Una voce del libro (da 0, numerate nel libro da 1): Filmato iniziale (0), Leggi (1), Scrivi (2), Opzioni (3),
     * Titoli di coda (4), Esci (5).
     */
    private fun entry(k: Int): Action? {
        when (k) {
            INTRO_ENTRY -> return Action.Intro
            READ_ENTRY -> open(Page.READ)
            WRITE_ENTRY -> open(Page.WRITE)
            OPTIONS_ENTRY -> return Action.Options
            CREDITS_ENTRY -> return Action.Credits
            QUIT_ENTRY -> open(Page.QUIT)
        }
        return null
    }

    /** Disegna il menu sopra la vista [target]. */
    fun draw(target: FrameBuffer) {
        val p = page ?: return
        val vw = target.width
        val vh = target.height
        if (p == Page.NAME) {
            drawName(target, vw, vh)
            return
        }
        if (p == Page.QUIT) {
            // Sopra il libro quando viene da lì, come lo disegna l'originale.
            if (quitFromBook) drawBook(target, vw, vh, lit = false) else TextPainter.shade(target, 0, 0, vw, vh)
            drawQuit(target, vw, vh)
            return
        }
        drawBook(target, vw, vh, lit = true, diaryPage = p != Page.MAIN)
    }

    /** Il libro centrato (un po' più su e più a destra, come nel DOS), con il logo, il nome e le voci. */
    private fun drawBook(target: FrameBuffer, vw: Int, vh: Int, lit: Boolean, diaryPage: Boolean = false) {
        TextPainter.shade(target, 0, 0, vw, vh)
        val bx = (vw - BOOK_W) / 2 + BOOK_RIGHT
        val by = maxOf((vh - BOOK_H) / 2 - BOOK_LIFT, 0)
        draw(target, BOOK, 0, bx, by)
        if (diaryPage) {
            diary.draw(target, bx, by)
            return
        }
        // Come il MenuGump di ScummVM: il logo in cima alla pagina sinistra con il nome sotto, le voci a 14 di distanza
        // da 18 in giù sulla destra.
        val logoX = bx + LEFT_X + (LEFT_W - LOGO_W) / 2
        draw(target, LOGO, 0, logoX, by + 10)
        if (avatar.isNotEmpty()) {
            fonts(NAME_FONT)?.render(listOf(avatar))?.let { TextPainter.draw(target, it, logoX + (LOGO_W - it.width) / 2, by + 117) }
        }
        val found = mutableListOf<Pair<ScreenRect, Hit>>()
        for (k in 0 until ENTRIES) {
            val h = Hit.Entry(k)
            val on = lit && hover == h
            found += draw(target, ENTRY_ART, 2 * k + if (on) 1 else 0, bx + BOOK_W / 2 + 13, by + 18 + k * 14) to h
        }
        hits = found
    }

    /** "Give thy name:": il libro con il logo a sinistra e, a destra, la domanda e il nome che si scrive con il trattino. */
    private fun drawName(target: FrameBuffer, vw: Int, vh: Int) {
        TextPainter.shade(target, 0, 0, vw, vh)
        val bx = (vw - BOOK_W) / 2 + BOOK_RIGHT
        val by = maxOf((vh - BOOK_H) / 2 - BOOK_LIFT, 0)
        draw(target, BOOK, 0, bx, by)
        draw(target, LOGO, 0, bx + LEFT_X + (LEFT_W - LOGO_W) / 2, by + PAGE_TOP + (PAGE_H - LOGO_H) / 2)
        hits = emptyList()
        val font = fonts(NAME_PAGE_FONT) ?: return
        val ask = font.render(listOf(translate(ASK_NAME)))
        TextPainter.draw(target, ask, bx + RIGHT_X + 4, by + PAGE_TOP + 6)
        TextPainter.draw(target, font.render(listOf("$name-")), bx + RIGHT_X + 4, by + PAGE_TOP + 6 + ask.height + 2)
    }

    /** "Uscire dal gioco?": la finestra al centro, la domanda in cima, Sì e No sotto. */
    private fun drawQuit(target: FrameBuffer, vw: Int, vh: Int) {
        val window = size(QUIT_WINDOW)
        val x = (vw - window.first) / 2
        val y = (vh - window.second) / 2
        draw(target, QUIT_WINDOW, 0, x, y)
        draw(target, QUIT_ASK, 0, x + (window.first - size(QUIT_ASK).first) / 2, y + 5)
        val yes = draw(target, QUIT_YES, if (hover == Hit.Yes) 1 else 0, x + BUTTON_IN, y + BUTTON_DOWN)
        val no = draw(target, QUIT_NO, if (hover == Hit.No) 1 else 0, x + window.first - BUTTON_IN - size(QUIT_NO).first, y + BUTTON_DOWN)
        hits = listOf(yes to Hit.Yes, no to Hit.No)
    }

    /** Disegna il fotogramma [frame] del gump [gump] con l'origine in ([x], [y]); il rettangolo che copre. */
    private fun draw(target: FrameBuffer, gump: Int, frame: Int, x: Int, y: Int): ScreenRect {
        val sheet = gumps(gump)
        val f = sheet?.frames?.getOrNull(frame)?.takeUnless { it.isEmpty } ?: return ScreenRect(x, y, 0, 0)
        sheet.draw(frame, x, y, false, target)
        return ScreenRect(x - f.xoff, y - f.yoff, f.width, f.height)
    }

    private fun size(gump: Int): Pair<Int, Int> = gumps(gump)?.frames?.getOrNull(0)?.let { it.width to it.height } ?: (0 to 0)

    companion object {
        /** I nomi pronti del pad (vedi [suggest]). */
        const val SAVE_NAME = "Salvataggio"
        const val AVATAR_NAME = "Avatar"

        /** I gump di U8GUMPS.FLX: il libro, il logo, le voci (il fotogramma 2k è la voce k, 2k + 1 la stessa illuminata). */
        const val BOOK = 35
        const val LOGO = 32
        const val ENTRY_ART = 37

        /** La domanda per uscire: finestra, domanda, Sì e No (fotogramma 0 su, 1 premuto). */
        const val QUIT_WINDOW = 17
        const val QUIT_ASK = 18
        const val QUIT_YES = 47
        const val QUIT_NO = 50

        /** Le voci del libro (sei: le altre due compaiono solo a gioco finito) e quella di Esci. */
        const val ENTRIES = 6
        const val INTRO_ENTRY = 0
        const val READ_ENTRY = 1
        const val WRITE_ENTRY = 2
        const val OPTIONS_ENTRY = 3
        const val CREDITS_ENTRY = 4
        const val QUIT_ENTRY = 5

        /** Misure del libro e della pagina sinistra, e di quanto l'originale lo disegna più su e più a destra (DOS). */
        private const val BOOK_W = 307
        private const val BOOK_H = 158
        private const val BOOK_LIFT = 11
        private const val BOOK_RIGHT = 4
        private const val LEFT_X = 36
        private const val LEFT_W = 110
        private const val LOGO_W = 99
        private const val LOGO_H = 94

        /** La pagina destra e l'altezza delle pagine (MENU.C), per la pagina del nome. */
        private const val RIGHT_X = 158
        private const val PAGE_TOP = 8
        private const val PAGE_H = 132

        /** La domanda del nome, il suo carattere e quanto può essere largo il nome (la pagina destra meno 8). */
        const val ASK_NAME = EngineTexts.ASK_NAME
        private const val NAME_PAGE_FONT = 6
        private const val NAME_ROOM = 102

        /** I bottoni Sì e No: quanto dentro dai lati e quanto giù dalla cima. */
        private const val BUTTON_IN = 18
        private const val BUTTON_DOWN = 41

        /** Il carattere del nome dell'Avatar. */
        private const val NAME_FONT = 6
    }
}
