package io.github.michelelopsdev.paganrebirth.ui

/**
 * Il pad nel gioco (docs/27), come `pad/app.rs` del fork: i suoi tasti e stick arrivano negli stessi posti di mouse e
 * tastiera (Opzioni, barra della quantità, menu, comandi, camminare), chiamando le funzioni di [view] che usano già
 * loro. La lettura del pad vero ([reader]) si apre alla prima immagine, dal thread della finestra.
 */
class PadInput(private val view: WorldView, private val reader: () -> PadReader?) {
    /** Lo stato del pad e le sue impostazioni (Opzioni). */
    val pad = Pad()

    private var opened = false
    private var source: PadReader? = null

    /** Le impostazioni del pad dalle Opzioni. */
    fun apply(o: GameOptions) {
        pad.on = o.pad
        pad.speed = o.padSpeed
        pad.deadzone = o.padDeadzone
        pad.swap = o.padSwap
    }

    /**
     * Quello che ha fatto il pad dall'ultima immagine, al tempo [now] (millisecondi), con la finestra che ha o no il
     * fuoco ([focused]). True se c'è da ridisegnare.
     */
    fun poll(now: Long, focused: Boolean): Boolean {
        if (!opened) {
            opened = true
            source = reader()
        }
        val r = source ?: return false
        val (raw, sticks) = r.poll(pad.follow.pad)
        // Spento nelle Opzioni il pad non preme e non muove niente; i tasti tenuti si lasciano lo stesso.
        val passed = if (pad.on) raw else raw.filter { (_, e) -> e is Raw.Release || e == Raw.Gone }
        return handle(pad.input(passed, sticks.takeIf { pad.on }, focused, now))
    }

    /** Gli eventi del pad, con le regole del gioco. True se c'è da ridisegnare. */
    fun handle(events: List<PadEvent>): Boolean {
        var changed = false
        for (e in events) {
            when (e) {
                is PadEvent.Press -> {
                    press(e.btn)
                    changed = true
                }
                is PadEvent.Release -> if (pad.held.remove(e.btn)) letGo(e.btn)
                PadEvent.Gone -> {
                    pad.held.toList().forEach(::letGo)
                    pad.held.clear()
                    pad.stop()
                }
            }
        }
        // Camminare: solo guidando l'Avatar con il mondo davanti (con un menu sopra la croce smette).
        if (!view.guiding || view.menu.isOpen || view.panel != null) pad.stop()
        val walk = pad.walk()?.takeIf { view.guiding }
        if (walk != view.controls.padWalk) {
            view.controls.padWalk = walk
            changed = true
        }
        return changed || walk != null
    }

    /** Un tasto lasciato la cui pressione era andata al gioco. */
    private fun letGo(b: Btn) {
        when (val act = bind(b).act) {
            is Act.Walk -> pad.dpad(act.x, act.y, false)
            else -> Unit
        }
    }

    private fun press(b: Btn) {
        val (_, act, nav) = bind(b)
        if (view.tombstone) return view.closeTombstone().let {}
        if (view.showing) return view.skipShow() // (un filmato o i titoli: un tasto li salta, come la tastiera)
        view.slider?.let { s ->
            when (nav) {
                Nav.Accept -> view.sliderTake()
                Nav.Back -> view.sliderCancel()
                is Nav.Step -> s.step(nav.by)
                null -> Unit
            }
            return
        }
        view.panel?.let { p ->
            // Le Opzioni: la croce sceglie e cambia, A fa girare il valore, le spalle cambiano scheda, B, Start e
            // Back le chiudono.
            when (b) {
                Btn.D_UP -> p.step(-1)
                Btn.D_DOWN -> p.step(1)
                Btn.D_LEFT -> view.panelOut(p.change(-1, false))
                Btn.D_RIGHT -> view.panelOut(p.change(1, false))
                Btn.A -> view.panelOut(p.change(1, true))
                Btn.LB -> p.turn(-1)
                Btn.RB -> p.turn(1)
                Btn.B, Btn.START, Btn.BACK -> view.closeOptions()
                else -> Unit
            }
            return
        }
        if (view.menu.isOpen) {
            if (nav == Nav.Back) view.escape()
            return
        }
        if (act is Act.Walk) pad.dpad(act.x, act.y, true)
        pad.held += b
        if (act is Act.Key) command(act.command)
    }

    /** Un comando della tastiera dato dal pad. */
    private fun command(c: PadCommand) {
        when (c) {
            PadCommand.CLOSE -> view.closeAll()
            PadCommand.BACKPACK -> view.backpack()
            PadCommand.PAPERDOLL -> view.paperdoll()
            PadCommand.COMBAT -> view.combatKey('C')
            PadCommand.MENU -> view.escape()
            PadCommand.DIARY -> view.diary()
            PadCommand.RECENTRE -> view.backToAvatar()
        }
    }
}
