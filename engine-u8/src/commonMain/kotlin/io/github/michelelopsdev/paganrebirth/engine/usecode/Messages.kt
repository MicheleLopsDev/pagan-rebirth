// Porting di crates/u8engine/src/usecode/vm/messages.rs.
package io.github.michelelopsdev.paganrebirth.engine.usecode

import io.github.michelelopsdev.paganrebirth.engine.data.MapItem

/** Un punto del mondo (x, y, z). */
typealias WorldPoint = Triple<Int, Int, Int>

/**
 * Quello che l'interfaccia deve mostrare. Risponde chiamando [UsecodeVm.finish] (o [UsecodeVm.answer]) con il numero
 * del processo, quando c'è.
 */
sealed interface UiEvent {
    /** Apre la finestra di un contenitore (o dell'Avatar): [gump] è la sua shape in U8GUMPS.FLX. */
    data class OpenGump(val item: Int, val gump: Int) : UiEvent

    data class CloseGump(val item: Int) : UiEvent

    /** Si chiudono tutte le finestre degli oggetti (contenitori, bambola). */
    data object CloseItemGumps : UiEvent

    /** getSliderInput: chiede un numero da [min] a [max] a passi di [step]; finire [pid] con quello. */
    data class Slider(val pid: Int, val min: Int, val max: Int, val step: Int) : UiEvent

    /** Una frase sopra la testa (o sopra la cosa). */
    data class Bark(val pid: Int, val item: Int, val text: String, val shown: String = text) : UiEvent

    /** Una domanda con le risposte possibili. */
    data class Ask(val pid: Int, val item: Int, val options: List<String>, val shown: List<String> = options) : UiEvent

    /** Un testo da leggere: libro, pergamena, o lapide e targa (la cui shape in U8GUMPS è [gump]). */
    data class Read(val pid: Int, val kind: ReadKind, val item: Int, val gump: Int, val text: String, val shown: String = text) : UiEvent

    /** Suona la voce n di MUSIC.FLX (0 = basta). */
    data class Music(val track: Int) : UiEvent

    /** Suona l'effetto [sfx] (dove sta [item], se non è 0); [looping] finché non si ferma. */
    data class Sfx(val sfx: Int, val item: Int, val looping: Boolean) : UiEvent

    /** Un passo ([sfx], secondo cosa c'è sotto [item]), camminando o correndo (ANIMCALL.C). */
    data class Step(val sfx: Int, val item: Int, val run: Boolean) : UiEvent

    /** Ferma un effetto (solo quello di [item], se c'è). */
    data class StopSfx(val sfx: Int, val item: Int?) : UiEvent

    /** Volume di un effetto, 0-255. */
    data class SfxVolume(val sfx: Int, val volume: Int) : UiEvent

    /** Scegliere qualcosa sullo schermo con il mirino; finire [pid] con il suo numero, o 0 se il giocatore rinuncia. */
    data class Target(val pid: Int) : UiEvent

    /** Partita vinta: il filmato finale, poi il menu (Game::playEndgame). */
    data object Endgame : UiEvent

    /** È caduto un nemico dell'Avatar mentre combatteva: la fanfara (MUSIC.FLX 109), poi di nuovo la musica di battaglia. */
    data object Victory : UiEvent
}

/** I tipi di testo da leggere. */
enum class ReadKind { BOOK, SCROLL, GRAVE, PLAQUE }

/** Lavoro che uno script passa al gioco; il gioco finisce [pid] (dove c'è) quando ha fatto (1 = riuscito). */
sealed interface Request {
    /** Un personaggio si è teletrasportato sulla mappa, in [at], per uno script dell'oggetto [by]. */
    data class Teleported(val id: Int, val by: Int, val at: WorldPoint) : Request

    /** Qualcuno di un'altra mappa si è teletrasportato su questa: portato qui, poi finito [pid]. */
    data class Fetch(val id: Int, val at: WorldPoint, val pid: Int) : Request

    /** Porta [actor] a [target] (una cosa), se no al punto [to], come il pathfinder dell'originale. */
    data class Walk(val pid: Int, val actor: Int, val to: WorldPoint, val target: Int?) : Request

    /** La telecamera segue una cosa, o (null) sta ferma. */
    data class CameraFollow(val id: Int?) : Request

    /** La telecamera scivola fino a un punto; [pid] finisce all'arrivo. */
    data class CameraScroll(val pid: Int, val to: WorldPoint) : Request

    /** Camera::moveTo: guarda subito quel punto (e resta lì). */
    data class CameraMove(val to: WorldPoint) : Request

    /** Item::receiveHit: [target] colpito da [by] dalla direzione [dir] (danno 0: quello solito di chi colpisce). */
    data class Hit(val target: Int, val by: Int, val dir: Int, val damage: Int, val kind: Int) : Request

    /** resetRef delle animazioni di un personaggio: smette quello che sta recitando. */
    data class StopActing(val id: Int) : Request

    /** Actor::setDead / clrDead dietro un colpo sullo stesso ancora da arrivare. */
    data class SetDead(val id: Int, val dead: Boolean) : Request

    /** hurl(xs, ys, zs, gravity): manda una cosa in volo; [pid] finisce quando si ferma. */
    data class Hurl(val id: Int, val v: WorldPoint, val gravity: Int, val pid: Int) : Request

    /** fall: cade, se niente la regge. */
    data class Fall(val id: Int) : Request

    /** resetRef della gravità di una cosa: si ferma in aria dov'è (un dardo nel bersaglio). */
    data class StopFlight(val id: Int) : Request

    /** explode: scoppia (e sparisce, se [destroy]), ferendo chi è vicino. */
    data class Explode(val id: Int, val destroy: Boolean) : Request

    /** igniteChaos(x, y): accende le fiasche d'olio lì intorno. */
    data class Ignite(val x: Int, val y: Int) : Request

    /** Uno script ha creato un personaggio nel posto n (il gioco libera quel posto sulle altre mappe). */
    data class Created(val id: Int) : Request

    /** teleportToEgg(map, id): l'Avatar all'uovo di teletrasporto [id] della mappa [map]. */
    data class TeleportToEgg(val map: Int, val id: Int) : Request

    /** Actor::teleport dell'Avatar su un'altra mappa, in [at]; lo script [by] aspetta (su [pid]) e continua là. */
    data class AvatarTo(val map: Int, val at: WorldPoint, val by: Int, val pid: Int) : Request

    /** TonysBalls(type, variety, x, y, z): una palla di fuoco di quel tipo vicino al punto, dietro all'Avatar. */
    data class Fireball(val kind: Int, val variety: Int, val at: WorldPoint) : Request

    /** castGrantPeace: l'Avatar lancia Grant Peace (il gioco chiede il bersaglio). */
    data object GrantPeace : Request

    /** Uno script ha spostato [id] e i suoi contatti sono girati: quello che tocca ora è dove poggia. */
    data class Moved(val id: Int) : Request

    /** MonsterEgg::hatch: porta nel mondo il mostro dell'uovo (l'uovo com'era). */
    data class Hatch(val egg: MapItem) : Request

    /** Actor::setActivity(0): gironzola. */
    data class Loiter(val id: Int) : Request

    /** accumulateStr/Int/Dex: verso il prossimo punto dell'Avatar (0 forza, 1 destrezza, 2 intelligenza). */
    data class Grow(val stat: Int, val amount: Int) : Request

    /** feedAvatar: cibo mangiato (toglie la fame, che guarisce). */
    data class Feed(val food: Int) : Request

    /** setTimeInGameHours: l'orologio salta a tante ore di gioco dall'inizio. */
    data class SetHour(val hours: Int) : Request

    /** createSprite: un effetto (fotogrammi [first]..[last] di [shape], [repeats] volte, uno ogni [delay] tick); [pid] finisce con lui. */
    data class Sprite(val pid: Int, val shape: Int, val first: Int, val last: Int, val repeats: Int, val delay: Int, val at: WorldPoint) : Request
}
