// Il menu e il diario della finestra del gioco: il libro (Esc, J, Alt-X), salvare e caricare (anche al volo), le
// cose portate con un tasto (zaino, paperdoll, portachiavi, sacco a pelo, richiamo), le frasi e chiudere tutto. Usciti
// da WorldView.kt (docs/52) come funzioni di estensione: chi le chiama scrive come prima, lo stato resta in WorldView.
package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.text.Translation
import io.github.michelelopsdev.paganrebirth.engine.game.Aim
import io.github.michelelopsdev.paganrebirth.engine.game.Extra
import io.github.michelelopsdev.paganrebirth.engine.game.mayOrder
import io.github.michelelopsdev.paganrebirth.engine.game.takeThing
import io.github.michelelopsdev.paganrebirth.engine.game.useThing
import io.github.michelelopsdev.paganrebirth.engine.game.inReach
import io.github.michelelopsdev.paganrebirth.engine.game.cancelOrder
import io.github.michelelopsdev.paganrebirth.engine.game.usable
import io.github.michelelopsdev.paganrebirth.engine.game.orderWalk
import io.github.michelelopsdev.paganrebirth.engine.game.orderUse
import io.github.michelelopsdev.paganrebirth.engine.game.orderFight
import io.github.michelelopsdev.paganrebirth.engine.game.fightRelease
import io.github.michelelopsdev.paganrebirth.engine.game.attackable
import io.github.michelelopsdev.paganrebirth.engine.game.nearestFoe
import io.github.michelelopsdev.paganrebirth.engine.world.Point
import io.github.michelelopsdev.paganrebirth.engine.game.WorldAt
import io.github.michelelopsdev.paganrebirth.engine.game.applyExtra
import io.github.michelelopsdev.paganrebirth.engine.game.backpack
import io.github.michelelopsdev.paganrebirth.engine.game.extra
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.fadeIn
import io.github.michelelopsdev.paganrebirth.engine.game.foesOfAvatar
import io.github.michelelopsdev.paganrebirth.engine.game.glowingSpots
import io.github.michelelopsdev.paganrebirth.engine.game.noteworthy
import io.github.michelelopsdev.paganrebirth.engine.game.puzzleSpot
import io.github.michelelopsdev.paganrebirth.engine.usecode.lookName
import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent
import io.github.michelelopsdev.paganrebirth.engine.usecode.ReadKind
import io.github.michelelopsdev.paganrebirth.engine.game.canPickUp
import io.github.michelelopsdev.paganrebirth.engine.world.Monsters
import io.github.michelelopsdev.paganrebirth.engine.light.Sun
import io.github.michelelopsdev.paganrebirth.engine.light.FigureShadows
import io.github.michelelopsdev.paganrebirth.engine.light.LightFinder
import io.github.michelelopsdev.paganrebirth.engine.light.Lighting
import io.github.michelelopsdev.paganrebirth.engine.light.Look
import io.github.michelelopsdev.paganrebirth.engine.render.PaintMarks
import io.github.michelelopsdev.paganrebirth.engine.light.Sky
import io.github.michelelopsdev.paganrebirth.engine.light.SkyWatch
import io.github.michelelopsdev.paganrebirth.engine.light.Walls
import io.github.michelelopsdev.paganrebirth.engine.render.Camera
import io.github.michelelopsdev.paganrebirth.engine.render.FadePainter
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.GameFont
import io.github.michelelopsdev.paganrebirth.engine.render.MapScene
import io.github.michelelopsdev.paganrebirth.engine.render.Outfit
import io.github.michelelopsdev.paganrebirth.engine.render.Picker
import io.github.michelelopsdev.paganrebirth.engine.render.Projection
import io.github.michelelopsdev.paganrebirth.engine.render.ScreenRect
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteSheet
import io.github.michelelopsdev.paganrebirth.engine.render.WorldPainter
import io.github.michelelopsdev.paganrebirth.engine.render.turn.TurnPeople
import io.github.michelelopsdev.paganrebirth.engine.render.turn.TurnRenderer
import io.github.michelelopsdev.paganrebirth.engine.render.turn.TurnView
import io.github.michelelopsdev.paganrebirth.engine.render.turn.Xform
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.inCombat
import io.github.michelelopsdev.paganrebirth.engine.world.overlay
import io.github.michelelopsdev.paganrebirth.engine.world.container
import io.github.michelelopsdev.paganrebirth.engine.world.contents
import io.github.michelelopsdev.paganrebirth.engine.world.holds
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import io.github.michelelopsdev.paganrebirth.engine.world.root
import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.render.SceneItem
import io.github.michelelopsdev.paganrebirth.engine.world.facing
import kotlin.math.abs
import kotlin.math.floor
import kotlin.time.TimeSource

/** Esc: apre il menu, o torna indietro di un livello. */
fun WorldView.escape() {
    if (panel != null) return closeOptions()
    if (showing) return skipShow()
    if (closeWorldMap()) return // (la mappa grande, docs/54)
    if (slider != null) return sliderCancel()
    if (peeking) return backToAvatar()
    val live = liveSession() ?: return
    if (live.targeting != null && !menu.isOpen) return live.endTargeting(0) // (il mirino: rinuncia, non apre il menu)
    controls.release() // (l'Avatar si ferma: i tasti tenuti non contano più)
    menuAction(menu.escape())
}

/** J: il diario per scrivere (salvare). */
fun WorldView.diary() {
    if (liveSession() == null) return
    controls.release()
    menu.open(MenuBook.Page.WRITE)
}

/** Alt-X: la domanda per uscire. */
fun WorldView.askQuit() {
    controls.release()
    menu.open(MenuBook.Page.QUIT)
}

/** Un tasto con il menu aperto: i numeri scelgono una voce, S/Y o Invio e N rispondono alla domanda. */
fun WorldView.menuNumber(n: Int) = menuAction(menu.number(n))

fun WorldView.menuYes() = menuAction(menu.yes())

fun WorldView.menuNo() = menuAction(menu.no())

/** Una lettera scritta con il menu aperto (la descrizione di un salvataggio). */
fun WorldView.menuType(c: Char) = menu.type(c)

fun WorldView.menuBackspace() = menu.backspace()

/** Frecce o PagSu e PagGiù con il menu aperto: le doppie pagine del diario. */
fun WorldView.menuTurn(d: Int) = menu.turn(d)

internal fun WorldView.menuAction(a: MenuBook.Action?) {
    when (a) {
        MenuBook.Action.Quit -> onQuit()
        is MenuBook.Action.Save -> save(a.slot, a.description)
        is MenuBook.Action.Load -> {
            choosing = false
            load(a.slot)
        }
        MenuBook.Action.Close -> if (choosing) {
            choosing = false
            if (session.needsName) beginNewGame()
        }
        MenuBook.Action.Intro -> playFilm(WorldView.INTRO, FilmPlayer.After.MENU)
        MenuBook.Action.Credits -> rollCredits()
        MenuBook.Action.Options -> openOptions(fromMenu = true)
        is MenuBook.Action.Name -> {
            session.nameAvatar(a.name)
            menu.avatar = a.name
        }
        else -> Unit
    }
}

/** Salva la partita nel posto [slot] del diario e chiude il menu; se non si può, il diario resta aperto. */
internal fun WorldView.save(slot: Int, description: String) {
    val done = writeSave(slot, description)
    notice = if (done) "Salvato nel posto ${slot + 1}." else notice
    if (done) menu.close() else menu.open(MenuBook.Page.WRITE)
}

/** Scrive il salvataggio nel posto [slot], con il file accanto; se non si può, [notice] dice perché. True se fatto. */
internal fun WorldView.writeSave(slot: Int, description: String): Boolean {
    val save = session.snapshot()
    val folder = slots
    notice = when {
        folder == null -> "Il diario non ha una cartella dove salvare."
        save == null -> "Si salva solo in una partita con l'Avatar."
        else -> runCatching { folder.write(slot, description, save, session.game?.let { g -> { print: Long -> g.extra(print) } }) }
            .exceptionOrNull()?.let { "Salvataggio non riuscito: ${it.message}" }
    }
    return notice == null
}

/**
 * F7: salva al volo nel posto rapido (U8SAVE.999, come il fork), non durante una scena o con una domanda o una
 * pagina aperta (lo stato degli script non si salva).
 */
fun WorldView.quickSave() {
    val live = liveSession() ?: return
    if (menu.isOpen || panel != null || showing || peeking) return
    if (live.game?.inStasis() == true || live.overlay.blocking || live.targeting != null || live.death != GameSession.Death.ALIVE) {
        notice = "Non adesso."
        return
    }
    if (writeSave(SaveSlots.QUICK, "Quick save")) notice = "Salvato al volo (F8 per ricaricare)."
}

/**
 * L'app va in secondo piano ([on]) o torna davanti (docs/60): andando via, se si sta giocando, salva al volo (F7) e
 * fa tacere tutto; tornando, i suoni riprendono.
 */
fun WorldView.pause(on: Boolean) {
    if (on) {
        val live = liveSession()
        if (guiding && worldShown && live != null && live.game?.inStasis() != true && !live.overlay.blocking &&
            live.targeting == null && live.death == GameSession.Death.ALIVE
        ) quickSave()
    }
    audio?.pause(on)
}

/** F8: ricarica il salvataggio rapido (anche dopo la morte); se non c'è, un avviso. */
fun WorldView.quickLoad() {
    if (showing || panel != null) return
    if (slots?.read(SaveSlots.QUICK) == null) {
        notice = "Nessun salvataggio rapido da caricare."
        return
    }
    load(SaveSlots.QUICK)
}

/** La partita, se l'Avatar si può guidare adesso (mondo libero, nessuno script lo tiene fermo). */
internal fun WorldView.handsFree(): GameSession? =
    liveSession()?.takeIf { guiding && worldFree && it.game?.inStasis() == false && it.death == GameSession.Death.ALIVE }

/** I: apre lo zaino dell'Avatar (il suo script apre la finestra). */
fun WorldView.backpack(): Boolean {
    val live = handsFree() ?: return false
    val bag = live.game?.backpack()
    if (bag == null) notice = "Nessuno zaino." else live.use(bag)
    return true
}

/** Z: la paperdoll (lo script dell'Avatar la apre). */
fun WorldView.paperdoll(): Boolean {
    val live = handsFree() ?: return false
    live.use(AVATAR)
    return true
}

/**
 * K, B, R: usa la prima cosa con la shape [shape] che porta l'Avatar, guardando dentro ogni borsa quando la
 * incontra (WORLD.C, il tasto K), come con un doppio clic: il portachiavi, il sacco a pelo, l'oggetto del richiamo.
 */
fun WorldView.useCarried(shape: Int): Boolean {
    val live = handsFree() ?: return false
    val w = live.world
    val todo = ArrayDeque(w.contents(AVATAR))
    while (todo.isNotEmpty()) {
        val id = todo.removeFirst()
        if (w.get(id)?.shape == shape) {
            live.use(id)
            return true
        }
        w.contents(id).asReversed().forEach(todo::addFirst)
    }
    return true
}

/** Invio (o A del pad con una frase che aspetta): le frasi passano alla pagina dopo o finiscono. True se c'erano. */
fun WorldView.skipBarks(): Boolean {
    val live = liveSession()?.takeIf { worldShown && slider == null && !peeking && !it.overlay.blocking } ?: return false
    val vm = live.game?.vm ?: return false
    if (!live.overlay.barking) return false
    live.overlay.skipBarks(vm)
    return true
}

/** Q, o l'azione del pad: il diario delle missioni nel libro del gioco (docs/53). True se si è aperto. */
fun WorldView.openJournal(): Boolean {
    if (!options.questJournal) return false
    val live = liveSession()?.takeIf { guiding && worldFree && !it.overlay.blocking } ?: return false
    val g = live.game ?: return false
    live.overlay.push(UiEvent.Read(0, ReadKind.BOOK, 0, 0, journal.text(g, live.italian)))
    return true
}

/** Una frase aspetta un tasto (ritmo "A tasto") e non c'è una domanda. */
val WorldView.waitingBark: Boolean get() = session.overlay.let { it.pace == 0 && it.barking && !it.blocking }

/** Backspace: mette via pagine e frasi (non le domande) e chiude le finestre, come "chiudi tutto" dell'originale. */
fun WorldView.closeAll(): Boolean {
    if (closeWorldMap()) return true
    val live = liveSession()?.takeIf { worldShown && slider == null && !peeking } ?: return false
    val vm = live.game?.vm ?: return false
    val closed = live.overlay.closeAll(vm)
    return live.closeWindows() || closed
}

/** Carica la partita del posto [slot] (il primo: la partita nuova) e la riapre sulla mappa dell'Avatar. */
internal fun WorldView.load(slot: Int) {
    val loaded = if (slot == 0) {
        newGame
    } else {
        val bytes = slots?.read(slot)
        bytes?.let { runCatching { newGame.withSave(it) }.getOrNull() }
    }
    menu.close()
    guide = null // (la guida è della partita che si lascia)
    if (loaded == null) {
        notice = "Il posto ${slot + 1} non si può caricare."
        return
    }
    game = loaded
    notice = if (slot == SaveSlots.QUICK) "Caricato il salvataggio rapido." else "Caricato il posto ${slot + 1}."
    start()
    // Quello che il salvataggio dell'originale non tiene, dal file accanto (se va con questo salvataggio).
    val bytes = if (slot == 0) null else slots?.read(slot)
    val text = if (slot == 0) null else slots?.readExtra(slot)
    if (bytes != null && text != null) session.game?.applyExtra(text, Extra.fingerprint(bytes))
}
