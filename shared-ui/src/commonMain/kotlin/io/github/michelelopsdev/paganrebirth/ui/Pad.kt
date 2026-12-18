package io.github.michelelopsdev.paganrebirth.ui

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

/**
 * Il pad (docs/27), come `pad.rs` del fork: un pad generico con i tasti dell'Xbox. Il pad guida quello che c'è già: i
 * tasti sono comandi della tastiera o i tasti del mouse, lo stick sinistro cammina come la freccia del puntatore (poco
 * inclinato passi cauti, a metà cammina, tutto corre), lo stick destro muove il puntatore, che mouse e pad si
 * dividono (è di chi l'ha mosso per ultimo). Ogni legame è in [BINDS]. Qui solo la logica, senza libreria: la lettura
 * del pad vero sta nella piattaforma ([PadReader]).
 */

/** I tasti del pad (nomi dell'Xbox). */
enum class Btn { A, B, X, Y, LB, RB, LT, RT, START, BACK, L3, R3, D_UP, D_DOWN, D_LEFT, D_RIGHT }

/** I comandi della tastiera che un tasto del pad può dare. */
enum class PadCommand { CLOSE, BACKPACK, PAPERDOLL, COMBAT, MENU, DIARY, RECENTRE }

/** Quello che fa un tasto in gioco. */
sealed interface Act {
    data class Key(val command: PadCommand) : Act

    /** Il sinistro del mouse, tenuto quanto il tasto del pad. */
    data object MouseLeft : Act

    /** Usa quello che c'è sotto il puntatore (un doppio clic); in guardia colpisce e, tenuto, para (docs/35). */
    data object UseOrStrike : Act

    /** Salta; in guardia calcia (docs/35). */
    data object JumpOrKick : Act

    /** Niente (libero per la rimappatura). */
    data object Idle : Act

    /** Comandi moderni (docs/49): usa la cosa vicina (o quella scelta), la cosa prima o dopo, prendi. */
    data object UseNear : Act
    data object PickBack : Act
    data object PickNext : Act
    data object Take : Act

    /** Beve la pozione gialla, se non c'è la rossa (inventario migliore, docs/51). */
    data object HealthPotion : Act

    /** Il diario delle missioni (docs/53). */
    data object Journal : Act
    data object WorldMap : Act

    /** Il puntatore torna sull'Avatar. */
    data object Home : Act

    /** Cammina da questa parte dello schermo, come le frecce. */
    data class Walk(val x: Int, val y: Int) : Act
}

/** Quello che fa un tasto nei menu, nella barra e nelle pagine: conferma, indietro, sposta la scelta. */
sealed interface Nav {
    data object Accept : Nav
    data object Back : Nav
    data class Step(val by: Int) : Nav
}

/** Un legame: il tasto, cosa fa in gioco, cosa fa nei menu. */
data class Bind(val btn: Btn, val act: Act, val nav: Nav?)

/** Ogni legame, in gioco e nei menu: quelli del fork, con X, RB, LT e RT come li ha voluti il maintainer (docs/35). */
val BINDS: List<Bind> = listOf(
    Bind(Btn.A, Act.MouseLeft, Nav.Accept),
    Bind(Btn.B, Act.Key(PadCommand.CLOSE), Nav.Back),
    Bind(Btn.X, Act.UseOrStrike, null),
    Bind(Btn.Y, Act.Key(PadCommand.BACKPACK), null),
    Bind(Btn.LB, Act.Key(PadCommand.PAPERDOLL), null),
    Bind(Btn.RB, Act.JumpOrKick, null),
    Bind(Btn.LT, Act.Key(PadCommand.COMBAT), null),
    Bind(Btn.RT, Act.Idle, null),
    Bind(Btn.START, Act.Key(PadCommand.MENU), Nav.Back),
    Bind(Btn.BACK, Act.Key(PadCommand.DIARY), Nav.Back),
    Bind(Btn.L3, Act.Key(PadCommand.RECENTRE), null),
    Bind(Btn.R3, Act.Home, null),
    Bind(Btn.D_UP, Act.Walk(0, -1), Nav.Step(-1)),
    Bind(Btn.D_DOWN, Act.Walk(0, 1), Nav.Step(1)),
    Bind(Btn.D_LEFT, Act.Walk(-1, 0), Nav.Step(-1)),
    Bind(Btn.D_RIGHT, Act.Walk(1, 0), Nav.Step(1)),
)

fun bind(b: Btn): Bind = BINDS.first { it.btn == b }

/** Le azioni che si possono mettere sugli otto tasti che si cambiano (docs/37), con la chiave di `opzioni.txt`. */
enum class PadAction(val key: String, val label: String, val act: Act) {
    CLICK("clic", "Clic", Act.MouseLeft),
    CLOSE("chiudi", "Chiudi", Act.Key(PadCommand.CLOSE)),
    USE("usa", "Usa o colpisci", Act.UseOrStrike),
    BACKPACK("zaino", "Zaino", Act.Key(PadCommand.BACKPACK)),
    PAPERDOLL("paperdoll", "Paperdoll", Act.Key(PadCommand.PAPERDOLL)),
    JUMP("salta", "Salta o calcia", Act.JumpOrKick),
    WEAPON("arma", "Arma", Act.Key(PadCommand.COMBAT)),
    USE_NEAR("usa_vicina", "Usa la cosa vicina", Act.UseNear),
    PICK_BACK("cosa_prima", "Cosa prima", Act.PickBack),
    PICK_NEXT("cosa_dopo", "Cosa dopo", Act.PickNext),
    TAKE("prendi", "Prendi", Act.Take),
    HEALTH_POTION("pozione", "Pozione di salute", Act.HealthPotion),
    JOURNAL("diario", "Diario delle missioni", Act.Journal),
    MAP_GUIDE("mappa", "Mappa con guida", Act.WorldMap),
    NOTHING("niente", "Niente", Act.Idle);

    companion object {
        fun of(key: String): PadAction? = entries.firstOrNull { it.key == key }
    }
}

/** I tasti che si cambiano; gli altri (Start, Back, stick, croce, L3, R3) fanno sempre quello di [BINDS]. */
val REMAPPABLE = listOf(Btn.A, Btn.B, Btn.X, Btn.Y, Btn.LB, Btn.RB, Btn.LT, Btn.RT)

/** Lo schema di serie degli otto tasti (quello di [BINDS]). */
val DEFAULT_ACTIONS: Map<Btn, PadAction> = REMAPPABLE.associateWith { b -> PadAction.entries.first { it.act == bind(b).act } }

/** Camminare: direzione dell'Avatar (0 nord-est ... 7 nord), corsa, passi cauti; come la freccia del puntatore. */
data class PadWalk(val dir: Int, val run: Boolean, val careful: Boolean)

/** Uno stick: inclinazione sugli assi dello schermo (y in giù), da -1 a 1. */
data class Stick(val x: Float, val y: Float) {
    val tilt: Float get() = hypot(x, y)

    companion object {
        val STILL = Stick(0f, 0f)
    }
}

/** L'inclinazione con una zona morta rotonda [dz], riscalata in modo che parta da zero al suo bordo. */
fun deadzone(s: Stick, dz: Float): Stick {
    val m = s.tilt
    if (m <= dz || m == 0f) return Stick.STILL
    val k = min((m - dz) / (1f - dz), 1f) / m
    return Stick(s.x * k, s.y * k)
}

/** Inclinazione (oltre la zona morta) fino alla quale lo stick fa passi cauti, e cammina; oltre corre. */
const val PAD_CAREFUL = 0.35f
const val PAD_WALKING = 0.85f

/** Camminare con uno stick (zona morta già tolta): otto direzioni, come le frecce. */
fun stickWalk(s: Stick): PadWalk? {
    val m = s.tilt
    if (m == 0f) return null
    val degrees = atan2(s.y, s.x).toDouble() * 180.0 / PI
    val sector = ((degrees + 360.0 + 22.5) / 45.0).toInt() % 8 // 0 destra, in senso orario
    val (ax, ay) = SECTOR_AXES[sector]
    val dir = Controls.facingOf(ax, ay) ?: return null
    return PadWalk(dir, m >= PAD_WALKING, m < PAD_CAREFUL)
}

private val SECTOR_AXES = listOf(1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0, -1 to -1, 0 to -1, 1 to -1)

/** Velocità del puntatore a stick tutto inclinato con la velocità 1: altezze della finestra al secondo. */
private const val POINTER_SPEED = 3000.0 / 800.0

/** Il puntatore [dt] secondi dopo, spinto da uno stick (più veloce più si inclina), dentro una finestra [w]×[h]. */
fun movePointer(atX: Double, atY: Double, s: Stick, dt: Float, speed: Float, w: Double, h: Double): Pair<Double, Double> {
    val v = POINTER_SPEED * h * speed * s.tilt * dt
    return (atX + s.x * v).coerceIn(0.0, maxOf(w - 1.0, 0.0)) to (atY + s.y * v).coerceIn(0.0, maxOf(h - 1.0, 0.0))
}

/** Da dove si cammina: il pad (stick o croce), altrimenti la freccia del puntatore, ma solo col tasto tenuto. */
fun steer(pad: PadWalk?, pointer: PadWalk?, held: Boolean): PadWalk? = pad ?: pointer?.takeIf { held }

/** Verso dove va un'azione partita dal pad (salto, colpo, calcio). */
enum class Aim { WALK, POINTER, FACING }

/** Dove si cammina, altrimenti il puntatore se lo stick destro l'ha mosso da quando si è camminato, altrimenti avanti. */
fun aim(walking: Boolean, pointed: Boolean): Aim = when {
    walking -> Aim.WALK
    pointed -> Aim.POINTER
    else -> Aim.FACING
}

/** Quello che ha fatto un pad, prima delle regole del gioco. */
sealed interface Raw {
    data class Press(val btn: Btn) : Raw
    data class Release(val btn: Btn) : Raw

    /** Uno stick si è mosso ([far]: oltre metà). */
    data class Axis(val far: Boolean) : Raw

    /** Pad staccato. */
    data object Gone : Raw
}

/** Quello che ha fatto il pad dall'ultima volta, con le regole del gioco. */
sealed interface PadEvent {
    data class Press(val btn: Btn) : PadEvent
    data class Release(val btn: Btn) : PadEvent

    /** Lascia tutto (pad staccato, ne ha preso il posto un altro, la finestra ha perso il fuoco). */
    data object Gone : PadEvent
}

/** Silenzio dopo il quale la pressione di un altro pad ne prende il posto (millisecondi). */
private const val QUIET_MS = 2000L

/**
 * Un pad alla volta: Steam può mostrare al gioco il pad vero e la sua copia, e tutti e due mandano ogni pressione.
 * Si segue il pad che ha preso il posto per ultimo; un altro lo prende quando il seguito è staccato, o tace da
 * [QUIET_MS], e l'altro preme un tasto.
 */
class Follow {
    var pad: Int? = null
        private set
    private var last: Long? = null

    /** I tasti giù sul pad seguito (una pressione di uno già giù si scarta). */
    internal val down = mutableListOf<Btn>()

    fun event(pad: Int, e: Raw, now: Long): List<PadEvent> {
        val out = mutableListOf<PadEvent>()
        if (this.pad != pad) {
            val free = this.pad == null || last.let { it == null || now - it >= QUIET_MS }
            val takes = e is Raw.Press || (this.pad == null && e is Raw.Axis && e.far)
            if (!(free && takes)) return out
            if (this.pad != null) {
                down.clear()
                out += PadEvent.Gone
            }
            this.pad = pad
        }
        last = now
        when (e) {
            is Raw.Press -> if (e.btn !in down) {
                down += e.btn
                out += PadEvent.Press(e.btn)
            }
            is Raw.Release -> if (e.btn in down) {
                down -= e.btn
                out += PadEvent.Release(e.btn)
            }
            Raw.Gone -> {
                this.pad = null
                down.clear()
                out += PadEvent.Gone
            }
            is Raw.Axis -> Unit
        }
        return out
    }
}

/** Lo stato del pad come lo vede il gioco, e le sue impostazioni. */
class Pad {
    /** Impostazioni: in uso; velocità del puntatore (0,1-1); zona morta; lo stick destro cammina. */
    var on = true
    var speed = 0.5f
    var deadzone = 0.2f
    var swap = false

    /** Quello che fanno in gioco gli otto tasti che si cambiano (docs/37). */
    var actions: Map<Btn, PadAction> = DEFAULT_ACTIONS

    /** Quello che fa il tasto [b] in gioco (nei menu conta [Bind.nav], che non cambia). */
    fun act(b: Btn): Act = actions[b]?.act ?: bind(b).act

    /** Gli stick (assi dello schermo, grezzi) e le direzioni della croce tenute per camminare. */
    internal var sticks = listOf(Stick.STILL, Stick.STILL)
    private val dpad = mutableListOf<Pair<Int, Int>>()

    /** Tasti la cui pressione è andata al gioco (anche il loro rilascio ci va). */
    val held = mutableListOf<Btn>()

    /** Lo stick destro ha mosso il puntatore da quando l'Avatar ha camminato col pad (vedi [aim]). */
    var pointed = false

    val follow = Follow()

    /** La finestra aveva il fuoco l'ultima volta (perderlo lascia tutto, una volta). */
    private var focused = true

    /**
     * Le regole del gioco per quello che hanno mandato i pad ([sticks]: quelli del pad seguito, adesso). Senza il
     * fuoco della finestra non passa niente, e perderlo lascia tutto.
     */
    fun input(raw: List<Pair<Int, Raw>>, sticks: List<Stick>?, focused: Boolean, now: Long): List<PadEvent> {
        val lost = this.focused && !focused
        this.focused = focused
        if (!focused) {
            this.sticks = listOf(Stick.STILL, Stick.STILL)
            dpad.clear()
            follow.down.clear()
            return if (lost) listOf(PadEvent.Gone) else emptyList()
        }
        val out = raw.flatMap { (p, e) -> follow.event(p, e, now) }
        this.sticks = sticks ?: listOf(Stick.STILL, Stick.STILL)
        if (PadEvent.Gone in out) dpad.clear()
        return out
    }

    /** Lo stick che cammina e quello del puntatore, zona morta tolta. */
    private fun stick(pointer: Boolean): Stick = deadzone(sticks[if (pointer != swap) 1 else 0], deadzone)

    fun pointerStick(): Stick = stick(true)

    /** Camminare con lo stick, altrimenti con la croce (al passo). */
    fun walk(): PadWalk? {
        stickWalk(stick(false))?.let { return it }
        val x = dpad.sumOf { it.first }.coerceIn(-1, 1)
        val y = dpad.sumOf { it.second }.coerceIn(-1, 1)
        return Controls.facingOf(x, y)?.let { PadWalk(it, run = false, careful = false) }
    }

    /** Smette di camminare con la croce (un menu si è aperto sopra il gioco). */
    fun stop() = dpad.clear()

    /** La croce cammina ([down]) o smette di camminare da questa parte. */
    fun dpad(x: Int, y: Int, down: Boolean) {
        dpad.remove(x to y)
        if (down) dpad += x to y
    }

    /** Il pad sta facendo qualcosa che vuole un'immagine dopo l'altra (cammina, muove il puntatore)? */
    fun active(): Boolean = walk() != null || pointerStick() != Stick.STILL
}

/**
 * La lettura del pad vero, dalla piattaforma: quello che hanno fatto i pad dall'ultima volta (numero del pad,
 * evento) e gli stick del pad [followed] adesso (sinistro, destro; null se non c'è).
 */
interface PadReader {
    fun poll(followed: Int?): Pair<List<Pair<Int, Raw>>, List<Stick>?>
}
