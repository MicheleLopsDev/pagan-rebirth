package io.github.michelelopsdev.paganrebirth.ui

import kotlin.math.hypot

/**
 * Il pad nel gioco (docs/27), come `pad/app.rs` del fork: i suoi tasti e stick arrivano negli stessi posti di mouse e
 * tastiera (Opzioni, barra della quantità, menu, risposte, comandi, camminare, puntatore), chiamando le funzioni di
 * [view] che usano già loro. La lettura del pad vero ([reader]) si apre alla prima immagine, dal thread della finestra.
 */
class PadInput(private val view: WorldView, private val reader: () -> PadReader?) {
    /** Lo stato del pad e le sue impostazioni (Opzioni). */
    val pad = Pad()

    private var opened = false
    private var source: PadReader? = null

    /** Il puntatore, in pixel della finestra: è del pad ([ownsPointer]) o del mouse, di chi l'ha mosso per ultimo. */
    var pointer: Pair<Double, Double> = 0.0 to 0.0
        private set
    var ownsPointer = false
        private set

    /** Le misure della finestra all'ultima lettura, e quando è stata. */
    private var width = 0
    private var height = 0
    private var lastPoll: Long? = null

    /** A tenuto come il sinistro del mouse: dove è stato premuto, se è un clic (o un colpo in guardia), se trascina. */
    private var leftAt: Pair<Double, Double>? = null
    private var leftClick = false
    private var dragging = false

    /** L'ultimo clic di A (per il doppio clic): quando e dove. */
    private var lastClick: Pair<Double, Double>? = null
    private var lastClickTime = 0L

    /** X premuto in guardia (il colpo) e quando: tenuto più di [HOLD_MS] para. */
    private var strikeAt: Long? = null

    /** Back tenuto in gioco: con LB/RB, Y, X e Start fa i tasti in più (docs/32); da solo, lasciato, apre il diario. */
    private var backHeld = false
    private var backUsed = false

    /** Le impostazioni del pad dalle Opzioni. */
    fun apply(o: GameOptions) {
        pad.on = o.pad
        pad.speed = o.padSpeed
        pad.deadzone = o.padDeadzone
        pad.swap = o.padSwap
        pad.actions = o.padActions
    }

    /** Il mouse si è mosso nel punto ([x], [y]) della finestra: il puntatore torna suo. */
    fun mouseMoved(x: Float, y: Float) {
        ownsPointer = false
        pointer = x.toDouble() to y.toDouble()
    }

    /**
     * Quello che ha fatto il pad dall'ultima immagine, al tempo [now] (millisecondi), con la finestra di [w]×[h] pixel
     * che ha o no il fuoco ([focused]). True se c'è da ridisegnare.
     */
    fun poll(now: Long, focused: Boolean, w: Int = width, h: Int = height): Boolean {
        width = w
        height = h
        if (!opened) {
            opened = true
            source = reader()
        }
        val r = source ?: return false
        val dt = lastPoll?.let { ((now - it) / 1000f).coerceIn(0f, 0.1f) } ?: 0f
        lastPoll = now
        val (raw, sticks) = r.poll(pad.follow.pad)
        // Spento nelle Opzioni il pad non preme e non muove niente; i tasti tenuti si lasciano lo stesso.
        val passed = if (pad.on) raw else raw.filter { (_, e) -> e is Raw.Release || e == Raw.Gone }
        return handle(pad.input(passed, sticks.takeIf { pad.on }, focused, now), now, dt)
    }

    /** Un tasto del pad disegnato sullo schermo (docs/60) premuto o lasciato al tempo [now]: come quello del pad vero. */
    fun touch(b: Btn, down: Boolean, now: Long): Boolean = handle(listOf(if (down) PadEvent.Press(b) else PadEvent.Release(b)), now)

    /** Gli eventi del pad, con le regole del gioco, al tempo [now], [dt] secondi dopo l'ultima volta. */
    fun handle(events: List<PadEvent>, now: Long = 0L, dt: Float = 0f): Boolean {
        var changed = false
        for (e in events) {
            when (e) {
                is PadEvent.Press -> {
                    press(e.btn, now)
                    changed = true
                }
                is PadEvent.Release -> if (pad.held.remove(e.btn)) {
                    letGo(e.btn, now)
                    changed = true
                }
                PadEvent.Gone -> {
                    backUsed = true // (perdere il pad non apre il diario)
                    pad.held.toList().forEach { letGo(it, now) }
                    pad.held.clear()
                    pad.stop()
                    ownsPointer = false // (torna la freccia del sistema)
                    changed = true
                }
            }
        }
        // X tenuto in guardia para (finché resta in guardia).
        strikeAt?.let { if (now - it >= HOLD_MS) view.controls.blockKey = view.fighting }
        // Camminare: solo guidando l'Avatar con il mondo davanti (con un menu sopra la croce smette).
        if (!view.guiding || view.menu.isOpen || view.panel != null) pad.stop()
        val walk = pad.walk()?.takeIf { view.guiding }
        if (walk != view.controls.padWalk) {
            view.controls.padWalk = walk
            changed = true
        }
        // (Camminando il salto va avanti; mosso il puntatore dopo, mira lì: pad.rs del fork.)
        if (walk != null) pad.pointed = false
        // Lo stick del puntatore: più si inclina più va veloce.
        val s = pad.pointerStick()
        if (s != Stick.STILL && width > 0 && height > 0) {
            val (x, y) = pointer
            point(movePointer(x, y, s, dt, pad.speed, width.toDouble(), height.toDouble()))
            pad.pointed = true
            changed = true
        }
        return changed || walk != null
    }

    /** Il pad mette il puntatore nel punto [p] della finestra (A tenuto trascina quello che ha preso). */
    private fun point(p: Pair<Double, Double>) {
        val before = pointer
        ownsPointer = true
        pointer = p
        view.hover(p.first.toFloat(), p.second.toFloat())
        val start = leftAt?.takeIf { leftClick } ?: return
        if (!dragging && hypot(p.first - start.first, p.second - start.second) > CLICK_SLOP) {
            dragging = view.grab(start.first.toFloat(), start.second.toFloat())
            if (dragging) view.dragBy((p.first - start.first).toFloat(), (p.second - start.second).toFloat())
            else leftAt = null // (niente da prendere: non è più un clic)
        } else if (dragging) {
            view.dragBy((p.first - before.first).toFloat(), (p.second - before.second).toFloat())
        }
    }

    private fun pointAt(p: Pair<Float, Float>?) {
        if (p != null) point(p.first.toDouble() to p.second.toDouble())
    }

    /** Un tasto lasciato la cui pressione era andata al gioco. */
    private fun letGo(b: Btn, now: Long) {
        val x = pointer.first.toFloat()
        val y = pointer.second.toFloat()
        if (b == Btn.BACK) {
            backHeld = false
            if (!backUsed) view.diary()
            return
        }
        if (backHeld && b in BACK_COMBOS) return
        when (val act = pad.act(b)) {
            is Act.Walk -> pad.dpad(act.x, act.y, false)
            Act.MouseLeft -> {
                view.leftRelease()
                val start = leftAt
                leftAt = null
                if (dragging) {
                    dragging = false
                    view.release()
                } else if (start != null && leftClick) {
                    val previous = lastClick
                    val double = previous != null && now - lastClickTime <= Controls.DOUBLE_CLICK_MS &&
                        hypot(pointer.first - previous.first, pointer.second - previous.second) <= CLICK_SLOP
                    lastClick = if (double) null else pointer
                    lastClickTime = now
                    view.click(x, y, double)
                }
            }
            Act.UseOrStrike -> if (strikeAt != null) {
                strikeAt = null
                view.controls.blockKey = false
            }
            else -> Unit
        }
    }

    private fun press(b: Btn, now: Long) {
        val act = pad.act(b)
        val nav = bind(b).nav
        val x = pointer.first.toFloat()
        val y = pointer.second.toFloat()
        if (view.tombstone) {
            view.closeTombstone()
            return
        }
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
            // Il libro: A prende la voce sotto il puntatore (o conferma il nome, pronto se vuoto), la croce volta le
            // pagine del diario, B, Start e Back tornano indietro.
            when (nav) {
                Nav.Back -> view.escape()
                Nav.Accept -> if (view.menu.typing) {
                    if (!view.menu.suggest()) view.menuYes()
                } else {
                    view.click(x, y, false)
                    view.menu.suggest()
                }
                is Nav.Step -> view.menuTurn(nav.by)
                null -> Unit
            }
            return
        }
        // Back tenuto più un tasto: girare la vista, luci, filtro; Back da solo apre il diario quando si lascia.
        if (b == Btn.BACK) {
            backHeld = true
            backUsed = false
            pad.held += b
            return
        }
        if (backHeld && b in BACK_COMBOS) {
            backUsed = true
            pad.held += b
            when (b) {
                Btn.LB -> view.turnView(-1)
                Btn.RB -> view.turnView(1)
                Btn.Y -> view.toggleLights()
                Btn.START -> view.toggleFullscreen()
                else -> view.nextFilter()
            }
            return
        }
        view.worldMap?.takeIf { act is Act.Walk }?.let { m ->
            m.move((act as Act.Walk).x, act.y) // (la croce sposta la mappa grande)
            return
        }
        if (act is Act.Walk) {
            // Con una domanda la croce porta il puntatore sulle risposte; altrimenti cammina.
            if (view.asking) return pointAt(view.answerStep(act.x + act.y))
            pad.dpad(act.x, act.y, true)
        }
        pad.held += b
        when (act) {
            is Act.Key -> command(act.command)
            Act.MouseLeft -> {
                // (Con il ritmo "A tasto" A passa la frase che aspetta.)
                if (view.waitingBark && view.skipBarks()) return
                leftAt = pointer
                dragging = false
                // (In guardia A para e, due volte, colpisce: non è un clic né un trascinamento.)
                leftClick = !view.combatPress(x, y, now)
            }
            Act.UseOrStrike -> if (view.fighting && view.combatKey('F')) strikeAt = now else view.click(x, y, true) // (col mirino sceglie)
            Act.JumpOrKick -> if (view.guiding && !view.asking) {
                if (view.fighting) view.combatKey('G') else view.controls.jump(view.options.aimedJump && pad.pointed)
            }
            Act.Idle -> Unit
            Act.UseNear -> view.useThing()
            Act.PickBack -> view.pickThing(-1)
            Act.PickNext -> view.pickThing(1)
            Act.Take -> view.takeThing()
            Act.HealthPotion -> view.quickPotion(0) || view.quickPotion(1)
            Act.Journal -> view.openJournal()
            Act.WorldMap -> view.toggleWorldMap()
            Act.Home -> pointAt(view.avatarPoint())
            is Act.Walk -> Unit
        }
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

    private companion object {
        /** Di quanto (pixel della finestra) si può muovere il puntatore in un clic: di più è un trascinamento. */
        const val CLICK_SLOP = 8.0

        /** Quanto tenere X in guardia perché pari invece di colpire soltanto (millisecondi). */
        const val HOLD_MS = 250L

        /** I tasti che con Back tenuto fanno i tasti in più. */
        val BACK_COMBOS = setOf(Btn.LB, Btn.RB, Btn.Y, Btn.X, Btn.START)
    }
}
