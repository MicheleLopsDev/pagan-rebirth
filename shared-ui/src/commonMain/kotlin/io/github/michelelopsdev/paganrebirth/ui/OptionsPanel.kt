// Porting di crates/u8view/src/panel.rs del fork (il pannello delle impostazioni), disegnato nel buffer della vista.
package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.GameFont
import io.github.michelelopsdev.paganrebirth.engine.render.ScreenRect
import io.github.michelelopsdev.paganrebirth.engine.render.TextPainter

/**
 * Le Opzioni (la voce 4 del libro, o F1): un pannello sopra il gioco fermo con una scheda per tipo di opzione e una con
 * i tasti, come quello del fork, disegnato nel buffer con i caratteri del gioco (docs/23, blocco 2g-5d). Frecce su e
 * giù scelgono la riga, sinistra e destra cambiano il valore, Invio o Spazio lo fanno girare, Tab o PagSu e PagGiù (o i
 * numeri da 1 a 5) cambiano scheda, Esc, F1 o un clic fuori lo chiudono. Chi lo apre dà i valori delle righe ([rows]).
 */
class OptionsPanel(private val fonts: (Int) -> GameFont?) {

    /** Le opzioni che il pannello mostra. */
    enum class Setting(val label: String) {
        ZOOM("Zoom"),
        FULLSCREEN("Schermo intero"),
        BRIGHTNESS("Luminosità"),
        FILTER("Filtro"),
        LIGHTS("Luci"),
        LAMP_SHADOWS("Ombre delle lampade"),
        TURN_VIEW("Vista ruotabile"),
        STORM("Tempesta"),
        ENEMY_HEALTH("Salute dei nemici"),
        MINIMAP("Minimappa"),
        SHADOWS("Ombre delle figure"),
        SHOW_ARMOUR("Armatura sull'Avatar"),
        SHOW_HELM("Elmo sull'Avatar"),
        MAGIC_GLOW("Bagliore delle cose magiche"),
        SMOOTH_MOVES("Movimento morbido"),
        AVATAR_OUTLINE("Contorno dell'Avatar"),
        MUSIC("Musica"),
        VOLUME("Volume"),
        EFFECTS("Effetti sonori"),
        FOOTSTEPS("Passi"),
        VOICES("Voci"),
        AMBIENCE("Suoni di sottofondo"),
        FANFARE("Fanfara della vittoria"),
        BETTER_SOUND("Suono più pulito"),
        BETTER_MUSIC("Musica con SoundFont"),
        SPATIAL_SOUND("Suono nello spazio"),
        BUTTONS("Tasti del mouse"),
        ROAD_KEYS("Tasti lungo le strade"),
        AIMED_JUMP("Salto mirato"),
        MODERN_CONTROLS("Comandi moderni"),
        CLICK_WALK("Clic per camminare"),
        HOLD_WALK("Tenere per seguire"),
        PICK_THINGS("Scorrere le cose"),
        CLICK_FIGHT("Combattere a clic"),
        TOUCH_BUTTONS("Bottoni a tocco"),
        TOUCH_CLEAR("Trasparenza tocco"),
        TOUCH_ROW("Bottoni in riga"),
        CLIMBING("Arrampicata"),
        LANGUAGE("Lingua"),
        NOTICE_FAR("Nemici attenti"),
        TALK_TRUCE("Tregua nei dialoghi"),
        MAP_FIXES("Correzioni delle mappe"),
        BARK_SHADE("Sfondo delle frasi"),
        BARK_PACE("Frasi"),
        HOVER("Sotto il puntatore"),
        TEXT_SIZE("Testo"),
        PRACTICE("Allenamento"),
        SLEEP_UNTIL("Dormire fino a un'ora"),
        MONSTER_FADE("Mostri che appaiono piano"),
        AVOID_FLAMES("Evitare le fiamme"),
        PATH_REVEAL("Sentiero invisibile"),
        PUZZLE_SPOTS("Punti dei rompicapi"),
        PENTACLE_REACH("Pentacolo a portata"),
        PENTACLE_SNAP("Pentacolo al posto"),
        HIDDEN_KEYS("Chiavi nascoste"),
        BETTER_INVENTORY("Inventario migliore"),
        QUEST_JOURNAL("Diario delle missioni"),
        MAP_GUIDE("Mappa con guida"),
        RECALL_ABOVE("Domanda del richiamo"),
        PAD("Pad"),
        PAD_SPEED("Velocità del puntatore"),
        PAD_DEADZONE("Zona morta degli stick"),
        PAD_SWAP("Cammina con"),
        PAD_A("Tasto A"),
        PAD_B("Tasto B"),
        PAD_X("Tasto X"),
        PAD_Y("Tasto Y"),
        PAD_LB("Tasto LB"),
        PAD_RB("Tasto RB"),
        PAD_LT("Tasto LT"),
        PAD_RT("Tasto RT"),
        PAD_RESET("Tasti del pad di serie"),
        TAB_SCAN_MODE("Scansione TAB"),
        TOUCH_RESET("Ripristina pad a tocco")
    }

    /** Quello che ha fatto il giocatore: cambia una riga di un passo ([wrap]: oltre la fine si ricomincia), o chiude. */
    sealed interface Out {
        data class Change(val setting: Setting, val by: Int, val wrap: Boolean) : Out
        data object Close : Out
    }

    private sealed interface Hit {
        data class Tab(val k: Int) : Hit
        /** Una riga, e quale parte: -1 la freccia "meno", 1 la freccia "più", 0 il resto. */
        data class Row(val k: Int, val part: Int) : Hit
        data object Close : Hit
        data object Panel : Hit
    }

    var tab = 0
        private set

    /** La riga illuminata (nella scheda dei tasti, la prima che si vede). */
    var row = 0
        private set
    private var scroll = 0
    private var lastShown = 1
    private var hits: List<Pair<ScreenRect, Hit>> = emptyList()

    private val onKeys: Boolean get() = tab == KEYS_TAB || tab == PAD_TAB

    /** Le righe della scheda dei tasti aperta (tastiera e mouse, o il pad). */
    private val keyRows: List<Pair<String, String>> get() = if (tab == PAD_TAB) PAD_KEYS else KEYS

    /** Le righe della scheda aperta. */
    val settings: List<Setting> get() = ON_TAB.getOrNull(tab).orEmpty()

    private fun length(): Int = if (onKeys) keyRows.size else settings.size

    fun setTab(t: Int) {
        if (t == tab || t !in TABS.indices) return
        tab = t
        row = 0
        scroll = 0
    }

    /** L'altra scheda, avanti (+1) o indietro (-1), in giro. */
    fun turn(d: Int) = setTab((tab + d).mod(TABS.size))

    /** Su (-1) o giù (+1) di una riga. */
    fun step(d: Int) {
        val n = length()
        row = if (n == 0) 0 else (row + d).coerceIn(0, n - 1)
    }

    /** Scorre la scheda aperta di [deltaRows] righe (positivo = giù, negativo = su) e riallinea la selezione. */
    fun scrollBy(deltaRows: Int) {
        val total = length()
        if (total == 0) {
            scroll = 0
            row = 0
            return
        }
        val shown = lastShown.coerceAtLeast(1)
        val maxScroll = (total - shown).coerceAtLeast(0)
        scroll = (scroll + deltaRows).coerceIn(0, maxScroll)
        if (!onKeys) {
            val visibleEnd = (scroll + shown - 1).coerceAtMost(total - 1)
            row = row.coerceIn(scroll, visibleEnd)
        }
    }

    /** Cambia la riga illuminata di [d] passi. */
    fun change(d: Int, wrap: Boolean): Out? = settings.getOrNull(row)?.takeIf { !onKeys }?.let { Out.Change(it, d, wrap) }

    /** Il mouse sul punto ([x], [y]) del buffer: si illumina la riga sotto. True se è cambiata. */
    fun hover(x: Int, y: Int): Boolean {
        val h = hit(x, y)
        if (h is Hit.Row && h.k != row && !onKeys) {
            row = h.k
            return true
        }
        return false
    }

    /** Un clic: una scheda, le frecce di una riga o la riga; fuori dal pannello (o sulla croce) si chiude. */
    fun click(x: Int, y: Int): Out? {
        when (val h = hit(x, y)) {
            is Hit.Tab -> setTab(h.k)
            is Hit.Row -> if (!onKeys) {
                row = h.k
                return change(if (h.part == 0) 1 else h.part, h.part == 0)
            }
            Hit.Close, null -> return Out.Close
            Hit.Panel -> Unit
        }
        return null
    }

    private fun hit(x: Int, y: Int): Hit? =
        hits.firstOrNull { (r, _) -> x >= r.x && x < r.x + r.width && y >= r.y && y < r.y + r.height }?.second

    /** Disegna il pannello al centro di [target], con i valori [values] delle righe della scheda aperta. */
    fun draw(target: FrameBuffer, values: (Setting) -> String) {
        val w = minOf(MAX_W, target.width - 8)
        val h = minOf(MAX_H, target.height - 8)
        val r = ScreenRect((target.width - w) / 2, (target.height - h) / 2, w, h)
        TextPainter.shade(target, 0, 0, target.width, target.height)
        fill(target, r.x - 1, r.y - 1, r.width + 2, r.height + 2, EDGE)
        fill(target, r.x, r.y, r.width, r.height, BACK)
        val found = mutableListOf<Pair<ScreenRect, Hit>>(r to Hit.Panel)
        put(target, GOLD, TITLE, r.x + 10, r.y + 5)
        val close = ScreenRect(r.x + r.width - 18, r.y + 4, 14, 14)
        cross(target, close.x + 3, close.y + 3)
        found += close to Hit.Close
        // Le schede.
        val tw = (r.width - 16) / TABS.size
        TABS.forEachIndexed { t, name ->
            val at = ScreenRect(r.x + 8 + t * tw, r.y + 23, tw - 2, 15)
            val on = t == tab
            fill(target, at.x, at.y, at.width, at.height, if (on) TAB_ON else TAB_OFF)
            putCentred(target, if (on) GOLD else LIGHT, name, at.x + at.width / 2, at.y + 3)
            found += at to Hit.Tab(t)
        }
        // Le righe, scorrendo perché quella illuminata si veda.
        val keys = onKeys
        val shown = maxOf((r.height - TOP - FOOT) / if (keys) KEY_ROW else ROW, 1)
        lastShown = shown
        if (keys) {
            row = minOf(row, maxOf(keyRows.size - shown, 0))
            scroll = row
        } else {
            row = minOf(row, maxOf(settings.size - 1, 0))
            scroll = minOf(scroll, row).coerceAtLeast(row + 1 - shown).coerceAtLeast(0)
        }
        val x0 = r.x + 10
        val x1 = r.x + r.width - 10
        if (keys) {
            for (i in scroll until minOf(keyRows.size, scroll + shown)) {
                val (k, does) = keyRows[i]
                val y = r.y + TOP + (i - scroll) * KEY_ROW
                if (k.isEmpty()) {
                    put(target, GOLD, does, x0, y)
                } else {
                    put(target, LIGHT, k, x0 + 4, y)
                    put(target, LIGHT, does, x0 + 110, y)
                }
            }
        } else {
            for (i in scroll until minOf(settings.size, scroll + shown)) {
                val s = settings[i]
                val y = r.y + TOP + (i - scroll) * ROW
                val line = ScreenRect(x0 - 4, y - 2, x1 - x0 + 8, ROW - 1)
                val on = i == row
                if (on) fill(target, line.x, line.y, line.width, line.height, ROW_ON)
                put(target, LIGHT, s.label, x0, y)
                // "< valore >": le frecce lo cambiano di un passo, il resto della riga lo fa girare.
                val vx = x1 - VALUE_W
                putCentred(target, if (on) GOLD else LIGHT, values(s), vx + VALUE_W / 2, y)
                if (on) {
                    arrow(target, vx + 2, y + 2, -1)
                    arrow(target, x1 - 6, y + 2, 1)
                }
                found += line to Hit.Row(i, 0)
                found += ScreenRect(vx - 4, line.y, 14, line.height) to Hit.Row(i, -1)
                found += ScreenRect(x1 - 10, line.y, 14, line.height) to Hit.Row(i, 1)
            }
        }
        put(target, LIGHT, FOOTER, x0, r.y + r.height - FOOT + 2)
        // (Vince l'ultimo disegnato: le frecce prima della riga, tutto prima del pannello.)
        hits = found.reversed()
    }

    private fun put(target: FrameBuffer, font: Int, text: String, x: Int, y: Int) {
        fonts(font)?.render(listOf(text))?.let { TextPainter.draw(target, it, x, y) }
    }

    private fun putCentred(target: FrameBuffer, font: Int, text: String, cx: Int, y: Int) {
        fonts(font)?.render(listOf(text))?.let { TextPainter.draw(target, it, cx - it.width / 2, y) }
    }

    private fun fill(target: FrameBuffer, x: Int, y: Int, w: Int, h: Int, colour: Int) {
        for (py in maxOf(0, y) until minOf(target.height, y + h)) for (px in maxOf(0, x) until minOf(target.width, x + w)) {
            target.argb[py * target.width + px] = colour
        }
    }

    /** Una freccia di 4 pixel verso sinistra (-1) o destra (+1). */
    private fun arrow(target: FrameBuffer, x: Int, y: Int, d: Int) {
        for (k in 0 until 4) fill(target, if (d < 0) x + k else x + 3 - k, y + 3 - k, 1, 2 * k + 1, ARROW)
    }

    private fun cross(target: FrameBuffer, x: Int, y: Int) {
        for (k in 0 until 8) {
            fill(target, x + k, y + k, 1, 1, ARROW)
            fill(target, x + 7 - k, y + k, 1, 1, ARROW)
        }
    }

    companion object {
        /** Le righe dei tasti del pad che si cambiano (docs/37). */
        val PAD_BUTTONS: Map<Setting, Btn> = mapOf(
            Setting.PAD_A to Btn.A, Setting.PAD_B to Btn.B, Setting.PAD_X to Btn.X, Setting.PAD_Y to Btn.Y,
            Setting.PAD_LB to Btn.LB, Setting.PAD_RB to Btn.RB, Setting.PAD_LT to Btn.LT, Setting.PAD_RT to Btn.RT,
        )

        val TABS = listOf("Grafica", "Suono", "Comandi", "Gioco", "Tasti", "Pad")
        val ON_TAB: List<List<Setting>> = listOf(
            listOf(Setting.ZOOM, Setting.FULLSCREEN, Setting.BRIGHTNESS, Setting.FILTER, Setting.LIGHTS, Setting.LAMP_SHADOWS, Setting.TURN_VIEW, Setting.STORM, Setting.ENEMY_HEALTH, Setting.AVATAR_OUTLINE, Setting.MINIMAP, Setting.SHADOWS, Setting.SHOW_ARMOUR, Setting.SHOW_HELM, Setting.MAGIC_GLOW, Setting.SMOOTH_MOVES),
            listOf(Setting.MUSIC, Setting.VOLUME, Setting.EFFECTS, Setting.FOOTSTEPS, Setting.VOICES, Setting.AMBIENCE, Setting.FANFARE, Setting.BETTER_SOUND, Setting.BETTER_MUSIC, Setting.SPATIAL_SOUND),
            listOf(Setting.BUTTONS, Setting.PAD, Setting.PAD_SPEED, Setting.PAD_DEADZONE, Setting.PAD_SWAP, Setting.ROAD_KEYS, Setting.AIMED_JUMP, Setting.MODERN_CONTROLS, Setting.CLICK_WALK, Setting.HOLD_WALK, Setting.PICK_THINGS, Setting.CLICK_FIGHT, Setting.TOUCH_BUTTONS, Setting.TOUCH_CLEAR, Setting.TOUCH_ROW) + PAD_BUTTONS.keys + listOf(Setting.PAD_RESET, Setting.TOUCH_RESET),
            listOf(Setting.CLIMBING, Setting.LANGUAGE, Setting.NOTICE_FAR, Setting.TALK_TRUCE, Setting.MAP_FIXES, Setting.HIDDEN_KEYS, Setting.BETTER_INVENTORY, Setting.QUEST_JOURNAL, Setting.MAP_GUIDE, Setting.RECALL_ABOVE, Setting.BARK_SHADE, Setting.BARK_PACE, Setting.HOVER, Setting.TAB_SCAN_MODE,Setting.TEXT_SIZE, Setting.PRACTICE, Setting.SLEEP_UNTIL, Setting.MONSTER_FADE, Setting.AVOID_FLAMES, Setting.PATH_REVEAL, Setting.PUZZLE_SPOTS, Setting.PENTACLE_REACH, Setting.PENTACLE_SNAP),
            listOf(Setting.BUTTONS, Setting.PAD, Setting.PAD_SPEED, Setting.PAD_DEADZONE, Setting.PAD_SWAP, Setting.ROAD_KEYS, Setting.AIMED_JUMP, Setting.MODERN_CONTROLS, Setting.CLICK_WALK, Setting.HOLD_WALK, Setting.PICK_THINGS, Setting.CLICK_FIGHT, Setting.TOUCH_BUTTONS, Setting.TOUCH_CLEAR, Setting.TOUCH_ROW) + PAD_BUTTONS.keys + listOf(Setting.PAD_RESET, Setting.TOUCH_RESET),
        )
        const val KEYS_TAB = 4
        const val PAD_TAB = 5

        /** I comandi di questa versione (un titolo non ha tasto). */
        val KEYS: List<Pair<String, String>> = listOf(
            "" to "Tastiera",
            "Frecce o WASD" to "cammina (Maiuscolo corre)",
            "Spazio" to "salta",
            "C" to "estrae o ripone l'arma",
            "1-9" to "sceglie una risposta",
            "1-5" to "bevono le pozioni (inventario)",
            "Q" to "il diario delle missioni",
            "O" to "la mappa con guida",
            "Esc" to "il menu del gioco",
            "J" to "il diario: salvare e caricare",
            "F7, F8" to "salva e carica al volo",
            "F2" to "filtro grafico: Pixel, xBR, CRT",
            "F11, Alt+Invio" to "finestra o tutto schermo",
            "L" to "luci accese o spente",
            "Virgola, Punto" to "girano la vista (se accesa)",
            "I" to "apre lo zaino",
            "Z" to "la paperdoll",
            "K" to "usa il portachiavi",
            "B" to "usa il sacco a pelo",
            "R" to "usa l'oggetto del richiamo",
            "Backspace" to "chiude pagine e finestre",
            "F1" to "queste opzioni",
            "T" to "tetti",
            "PagSu o PagGiù" to "guarda le altre mappe",
            "Home" to "torna all'Avatar",
            "+ e -" to "zoom",
            "Alt-X" to "esci",
            "" to "Mouse",
            "Destro tenuto" to "cammina verso il puntatore",
            "Due tasti" to "salta",
            "Clic, doppio clic" to "guarda, usa",
            "Doppio destro" to "sull'Avatar: l'arma",
            "Trascinare" to "sposta una cosa o la vista",
            "Rotella" to "zoom",
            "" to "In guardia",
            "Doppio sinistro, F" to "colpisce",
            "Sinistro o Ctrl" to "para, finché è tenuto",
            "Doppio destro, G" to "calcia",
            "" to "Comandi moderni",
            "E" to "usa la cosa vicina",
            "U, H" to "scelgono la cosa prima o dopo",
            "V" to "equipaggia la cosa scelta",
            "P" to "prende la cosa scelta",
            "F" to "attacca il nemico più vicino",
            "Tab" to "evidenzia oggetti e contenitori vicini",
        )

        /** La scheda del pad (docs/27): i tasti come nel fork; le sue voci stanno nella scheda Comandi. */
        val PAD_KEYS: List<Pair<String, String>> = listOf(
            "" to "In gioco",
            "Stick sinistro" to "cammina (poco, a metà, tutto)",
            "Croce" to "cammina al passo",
            "Stick destro" to "muove il puntatore",
            "A" to "sinistro del mouse",
            " " to "(guarda, usa, trascina)",
            "X" to "usa quello sotto il puntatore",
            " " to "(in guardia colpisce, tenuto para)",
            "RB" to "salta (in guardia calcia)",
            "LT" to "estrae o ripone l'arma",
            "B" to "chiude pagine e finestre",
            "Y" to "apre lo zaino",
            "LB" to "la paperdoll",
            "Start" to "il menu del gioco",
            "Back" to "il diario",
            "Back + LB, RB" to "girano la vista",
            "Back + Y" to "luci accese o spente",
            "Back + X" to "filtro grafico",
            "Back + Start" to "finestra o tutto schermo",
            "L3" to "la vista torna all'Avatar",
            "R3" to "il puntatore sull'Avatar",
            "" to "Nei menu",
            "A" to "sceglie (nome pronto nel diario)",
            "B, Start, Back" to "indietro",
            "Croce" to "risposte, valori, pagine",
            "LB, RB" to "scheda delle Opzioni",
            "" to "Lo schema di serie: i tasti",
            "" to "si cambiano nella scheda Comandi",
        )

        private const val TITLE = "Opzioni"
        private const val FOOTER = "Frecce: scegli e cambia; Tab: scheda; Esc: chiudi"

        /** Misure in pixel del gioco: il pannello al massimo così grande, le righe. */
        private const val MAX_W = 330
        private const val MAX_H = 236
        private const val ROW = 15
        private const val KEY_ROW = 12
        private const val TOP = 46
        private const val FOOT = 16
        private const val VALUE_W = 96

        /** I caratteri: giallo per i titoli e il valore scelto, bianco per il resto. */
        private const val GOLD = 8
        private const val LIGHT = 0

        private val EDGE = 0xFF785830.toInt()
        private val BACK = 0xF016131C.toInt() or 0xFF000000.toInt()
        private val TAB_ON = 0xFF563E22.toInt()
        private val TAB_OFF = 0xFF24202C.toInt()
        private val ROW_ON = 0xFF3E2E1E.toInt()
        private val ARROW = 0xFFECC478.toInt()
    }
}
