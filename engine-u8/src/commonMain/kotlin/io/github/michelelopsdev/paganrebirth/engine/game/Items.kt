// Porting di crates/u8engine/src/game/items.rs: il giocatore che sposta le cose tra la mappa, le borse e l'Avatar,
// le indossa, ne divide e ne unisce i mucchi; il peso che l'Avatar porta e fin dove arriva.
// Le funzioni dicono null se è andata, se no il motivo (le frasi del fork, che la finestra mostra).
package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFamily
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFlag
import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeEvent
import io.github.michelelopsdev.paganrebirth.engine.world.Equip
import io.github.michelelopsdev.paganrebirth.engine.world.Geom
import io.github.michelelopsdev.paganrebirth.engine.world.Origin
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.addInside
import io.github.michelelopsdev.paganrebirth.engine.world.canAdd
import io.github.michelelopsdev.paganrebirth.engine.world.canReach
import io.github.michelelopsdev.paganrebirth.engine.world.capacity
import io.github.michelelopsdev.paganrebirth.engine.world.contacts
import io.github.michelelopsdev.paganrebirth.engine.world.container
import io.github.michelelopsdev.paganrebirth.engine.world.contents
import io.github.michelelopsdev.paganrebirth.engine.world.fits
import io.github.michelelopsdev.paganrebirth.engine.world.freeAt
import io.github.michelelopsdev.paganrebirth.engine.world.hasRoom
import io.github.michelelopsdev.paganrebirth.engine.world.holds
import io.github.michelelopsdev.paganrebirth.engine.world.isInside
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import io.github.michelelopsdev.paganrebirth.engine.world.moveInside
import io.github.michelelopsdev.paganrebirth.engine.world.moveToMap
import io.github.michelelopsdev.paganrebirth.engine.world.own
import io.github.michelelopsdev.paganrebirth.engine.world.roomTaken
import io.github.michelelopsdev.paganrebirth.engine.world.root
import io.github.michelelopsdev.paganrebirth.engine.world.slotOf
import io.github.michelelopsdev.paganrebirth.engine.world.testFlight
import io.github.michelelopsdev.paganrebirth.engine.world.usedRoom
import io.github.michelelopsdev.paganrebirth.engine.world.volume
import io.github.michelelopsdev.paganrebirth.engine.world.weight
import io.github.michelelopsdev.paganrebirth.engine.world.worn
import io.github.michelelopsdev.paganrebirth.engine.world.wornZ

/** Fin dove arriva l'Avatar per prendere, usare o posare (lo spazio tra la sua scatola e quella della cosa, con niente di solido in mezzo). */
const val REACH = 160

/** Chi è così vicino all'Avatar (su un asse o l'altro) vede cosa prende (ScummVM). */
private const val SEEN_FROM = 640

/** Il motivo per cui non si prende una cosa che non si sposta (fissa, senza peso, un uovo, un corpo sotto l'Avatar). */
const val CANT_MOVE = "You can't move that."

/** La gravità delle cose lanciate. */
private const val THROW_GRAVITY = 4

/** Il massimo di un mucchio (MAX_QUANTITY di ScummVM). */
private const val MAX_QUANTITY = 666

/** Dove finisce nella finestra di una borsa quello che ci si mette senza un posto. */
internal val STOW_AT = 20 to 20

/** Cosa farebbe lasciare una cosa ([dropKind]). */
enum class DropKind { PUT, THROW, REFUSED }

/** Dove va una cosa spostata. */
sealed interface Place {
    /** Dentro un contenitore (o tra le cose di una persona) a questa posizione della finestra. */
    data class Into(val container: Int, val at: Pair<Int, Int>) : Place

    /** Sulla mappa, con la base in questo punto. */
    data class Map(val x: Int, val y: Int, val z: Int) : Place

    /** Lasciata sulla figura dell'Avatar: indossata o nel suo zaino, se ci va; se no resta dov'era ([ontoAvatar]). */
    data object Avatar : Place
}

/** Dove va una cosa lasciata sulla figura dell'Avatar: indossata in [at], o nello zaino ([at] null); [why] se non va. */
class OntoAvatar(val at: Pair<Int, Int>?, val why: String? = null)

/** Cosa ha notato [lift] di una cosa presa: dov'era sulla mappa, cosa toccava, cosa ci stava sopra. */
internal class Lifted(val from: Triple<Int, Int, Int>? = null, val touching: List<Int> = emptyList(), val resting: List<Int> = emptyList())

/**
 * Cosa farebbe lasciare [id] in [to]: posarlo, lanciarlo (sulla mappa fuori portata) o niente (non va lì). L'originale
 * lo mostra trascinando: la sagoma dove andrebbe, il mirino per un lancio, la croce rossa (dragItem di WORLD.C).
 */
fun GameTick.dropKind(id: Int, place: Place): DropKind {
    val to = snapped(id, place)
    return when {
        checkMove(id, to) != null -> DropKind.REFUSED
        to is Place.Map && !reaches(to) -> DropKind.THROW
        else -> DropKind.PUT
    }
}

/** Dove va davvero [id] lasciato in [to]: su un pentacolo, al suo posto (docs/40, spento senza finestra). */
private fun GameTick.snapped(id: Int, to: Place): Place =
    (to as? Place.Map)?.let { m -> pentacleSpot(id, m.x, m.y, m.z)?.let { (x, y, z) -> Place.Map(x, y, z) } } ?: to

/** Sposta una cosa che il giocatore ha preso: in un contenitore a una posizione della finestra, o sulla mappa. */
fun GameTick.moveItem(id: Int, to: Place): String? {
    canPickUp(id)?.let { return it }
    letGo(id)
    return putItem(id, to)
}

/** [moveItem] dopo aver avvisato chi ha visto. */
private fun GameTick.putItem(id: Int, place: Place): String? {
    val to = snapped(id, place)
    checkMove(id, to)?.let { return it }
    val onto = if (to == Place.Avatar) ontoAvatar(id).also { o -> o.why?.let { return it } } else null
    val lifted = lift(id)
    when (to) {
        is Place.Into -> world.moveInside(id, to.container, to.at)
        Place.Avatar -> avatarTakes(id, onto)
        is Place.Map -> {
            if (!reaches(to)) {
                fling(id, to, lifted)
                return null
            }
            world.moveToMap(id, to.x, to.y, to.z)
            face(id)
        }
    }
    setDown(id, lifted)
    return null
}

/** Un punto della mappa è abbastanza vicino per posarci qualcosa (più lontano si lancia)? */
private fun GameTick.reaches(at: Place.Map): Boolean {
    val b = world.index(AVATAR)?.let { world.entry(it).bounds() } ?: return false
    fun gap(lo: Int, hi: Int, v: Int) = maxOf(lo - v, v - hi, 0)
    return maxOf(gap(b.x0, b.x1, at.x), gap(b.y0, b.y1, at.y), gap(b.z0, b.z1, at.z)) <= REACH || pentacleReaches(at.x, at.y, at.z)
}

/**
 * Lancia [id] verso un punto fuori portata (DropItem e MissileTracker di ScummVM): da accanto all'Avatar ([throwFrom]),
 * forte quanto permettono 64 − il suo peso + FOR, sbagliando fino a 4 × (30 − DES) (almeno 20); la gravità lo porta giù
 * e atterra con i suoi eventi di contatto.
 */
private fun GameTick.fling(id: Int, at: Place.Map, l: Lifted) {
    for (o in l.touching) trigger(o, UsecodeEvent.RELEASE)
    for (o in l.resting) fall(o)
    val (from, speed) = throwFrom(id, at) ?: return
    world.moveToMap(id, from.first, from.second, from.third)
    keep(id)
    trigger(id, UsecodeEvent.JUST_MOVED)
    val dex = stats[AVATAR]?.dex ?: 10
    val off = maxOf(4 * (30 - dex), 20)
    fun aim(c: Int) = c - off + world.roll(2 * off + 1)
    val ax = aim(at.x)
    val ay = aim(at.y)
    faceSpot(at.x, at.y)
    val v = Geom.missile(from, Triple(ax, ay, throwTarget(ax, ay, at.z)), speed, THROW_GRAVITY)
    hurl(id, v.vx, v.vy, v.vz, THROW_GRAVITY, null)
}

/**
 * Da dove l'Avatar lancia [id] verso [to] e quanto forte (64 − il peso in decimi, con quello che ha dentro, + FOR; almeno
 * 1): accanto a lui dalla parte di [to] (sull'asse più lontano), centrato sull'altro, a metà della sua altezza (dragItem).
 */
private fun GameTick.throwFrom(id: Int, to: Place.Map): Pair<Triple<Int, Int, Int>, Int>? {
    val a = world.get(AVATAR) ?: return null
    val it = world.get(id) ?: return null
    val str = stats[AVATAR]?.str ?: 10
    val aDims = world.shapes.typeFlags[a.shape].dims()
    val itDims = world.shapes.typeFlags[it.shape].dims()
    var x = a.x
    var y = a.y
    val z = a.z + (aDims.z shr 1)
    if (kotlin.math.abs(to.x - a.x) > kotlin.math.abs(to.y - a.y)) {
        x += if (to.x > a.x) itDims.x else -aDims.x
        y += (itDims.y - aDims.y) shr 1
    } else {
        y += if (to.y > a.y) itDims.y else -aDims.y
        x += (itDims.x - aDims.x) shr 1
    }
    return Triple(x, y, z) to maxOf(64 - world.weight(id) + str, 1)
}

/** Il centro della scatola di [id] sulla mappa. */
private fun GameTick.middle(id: Int): Pair<Int, Int>? =
    world.index(id)?.let { world.entry(it).bounds() }?.let { (it.x0 + it.x1) / 2 to (it.y0 + it.y1) / 2 }

/** L'Avatar si gira verso [id] (da centro a centro delle scatole: gli ancoraggi sono angoli davanti). */
private fun GameTick.face(id: Int) {
    middle(id)?.let { (x, y) -> faceSpot(x, y) }
}

/** L'Avatar si gira verso il punto (x, y). */
private fun GameTick.faceSpot(x: Int, y: Int) {
    val (ax, ay) = middle(AVATAR) ?: return
    val av = avatar ?: return
    if (x != ax || y != ay) av.turn(world, Geom.dirTowards(x - ax, y - ay))
}

/** [id] andrebbe in [to]? Null se sì, se no perché. */
private fun GameTick.checkMove(id: Int, to: Place): String? {
    val w = world
    when (to) {
        is Place.Into -> {
            val c = w.get(to.container) ?: return "It's gone."
            val someoneElse = c.npc != 0 && to.container != AVATAR
            if (!w.holds(to.container) || someoneElse) return "It won't go in there."
            if (!withinReach(to.container)) return "You can't reach that."
            // Il posto come lo conta l'originale trascinando, e il carico dell'Avatar.
            w.canAdd(id, to.container, false, 0)?.let { return it }
            w.hasRoom(id, to.container, true)?.let { return it }
            checkLoad(id, to.container)?.let { return it }
        }
        // Sull'Avatar: il DOS non mostra niente mentre la si tiene lì e decide quando la si lascia.
        Place.Avatar -> {}
        is Place.Map -> if (reaches(to)) {
            // A portata: deve starci. (WORLD.C chiede anche canReach col punto, ma quella linea parte dentro
            // l'Avatar, che ne è il bersaglio: si prende come sempre libera.)
            if (!w.fits(id, to.x, to.y, to.z)) return "It won't fit there."
        } else {
            // Fuori portata si lancia: da dove può stare accanto all'Avatar, a portata, e solo se un lancio di prova
            // (isPathClear di MISSILE.C) arriva entro 50 dal punto.
            val shape = w.get(id)?.shape ?: return "It's gone."
            val (from, speed) = throwFrom(id, to) ?: return "It won't go there."
            val target = Triple(to.x, to.y, to.z)
            val v = Geom.missile(from, target, speed, THROW_GRAVITY)
            if (!w.freeAt(shape, from.first, from.second, from.third, id) || !v.inRange) return "It won't go there."
            val e = w.testFlight(shape, id, from, Triple(v.vx, v.vy, v.vz), THROW_GRAVITY, target)
            val near = kotlin.math.abs(e.first - to.x) + kotlin.math.abs(e.second - to.y) + kotlin.math.abs(e.third - to.z) < 50
            if (!near) return "It won't go there."
        }
    }
    return null
}

/** Il giocatore prende [id] (chi ha visto è già avvisato: [letGo]): dov'era, cosa toccava lì, cosa ci stava sopra. */
private fun GameTick.lift(id: Int): Lifted {
    val it = world.get(id) ?: return Lifted()
    val onMap = world.container(id) == null
    val top = world.index(id)?.let { world.entry(it).bounds() }
    val resting = if (top != null && onMap) {
        world.area(it.x, it.y, 256).filter { o -> o != id && o >= 256 }.filter { o ->
            world.index(o)?.let { i -> world.entry(i).bounds() }?.let { b -> b.z0 == top.z1 && b.overlapsXy(top) } == true
        }
    } else emptyList()
    return Lifted(if (onMap) Triple(it.x, it.y, it.z) else null, world.contacts(id), resting)
}

/**
 * Il giocatore lascia [id] da qualche parte: se non è dell'Avatar, chi è vicino vede (i suoi script decidono cosa
 * farne), che poi vada o no. Nel DOS il martello di Korick trascinato sull'Avatar con lo zaino pieno fa gridare "Al
 * ladro!" (movedByPlayer di ScummVM, prima di provare). Quello che l'Avatar porta già è suo, flag o no.
 */
fun GameTick.letGo(id: Int) {
    val it = world.get(id) ?: return
    if (it.flags and ItemFlag.OWNED != 0 || world.root(id) == AVATAR) return
    val a = world.get(AVATAR) ?: return
    for (p in world.area(a.x, a.y, SEEN_FROM).filter { it != AVATAR && it < 256 }) {
        if (stats[p]?.dead == false && !world.isVoid(p)) trigger(p, UsecodeEvent.AVATAR_STOLE, byteArrayOf(id.toByte(), (id shr 8).toByte()))
    }
}

/**
 * Prende [n] del mucchio [id] (l'originale chiede quanti) e li porta in [to]; il resto resta dov'è. La parte è un
 * mucchio nuovo (SplitItemProcess di ScummVM); tutto sposta il mucchio stesso. Chi ha visto è stato avvisato quando il
 * giocatore l'ha lasciato, prima della domanda ([letGo]).
 */
fun GameTick.splitTo(id: Int, n: Int, to: Place): String? {
    val it = world.get(id) ?: return "It's gone."
    canPickUp(id)?.let { return it }
    if (n >= it.quality) return putItem(id, to)
    if (n == 0) return null
    val part = partOf(id, n)
    val why = checkMove(part, to)
    val onto = if (why == null && to == Place.Avatar) ontoAvatar(part) else null
    (why ?: onto?.why)?.let {
        world.remove(part)
        return it
    }
    takeFrom(id, n)
    trigger(part, UsecodeEvent.COMBINE)
    when (to) {
        is Place.Into -> world.moveInside(part, to.container, to.at)
        Place.Avatar -> avatarTakes(part, onto)
        is Place.Map -> {
            if (!reaches(to)) {
                fling(part, to, Lifted())
                return null
            }
            world.moveToMap(part, to.x, to.y, to.z)
            face(part)
        }
    }
    val from = world.get(id)?.takeIf { world.container(id) == null }?.let { Triple(it.x, it.y, it.z) }
    setDown(part, Lifted(from))
    return null
}

/** Prende [n] del mucchio [id] e li mette sul mucchio [onto] (fino a 666 lì). Chi ha visto è avvisato come per [splitTo]. */
fun GameTick.splitOnto(id: Int, n: Int, onto: Int): String? {
    val it = world.get(id) ?: return "It's gone."
    canPickUp(id)?.let { return it }
    if (n >= it.quality) return mergeInto(id, onto)
    if (!canMerge(id, onto)) return "They don't go together."
    if (!withinReach(onto)) return "You can't reach that."
    val pile = world.get(onto) ?: return "It's gone."
    val k = minOf(n, maxOf(MAX_QUANTITY - pile.quality, 0))
    if (k == 0) return null
    world.container(onto)?.let { c ->
        val part = partOf(id, k)
        val heavy = checkLoad(part, c)
        world.remove(part)
        heavy?.let { return it }
    }
    world.set(onto, pile.copy(quality = pile.quality + k))
    takeFrom(id, k)
    combined(onto)
    return null
}

/** Il mucchio [onto] è cresciuto: il suo aspetto secondo la quantità, dell'Avatar se lo porta, e l'Avatar si gira se è per terra. */
private fun GameTick.combined(onto: Int) {
    trigger(onto, UsecodeEvent.COMBINE)
    when {
        world.container(onto) == null -> face(onto)
        world.root(onto) == AVATAR -> world.own(onto)
    }
}

/**
 * Un mucchio nuovo di [n] come [id], accanto a lui nella sua borsa (quello che porta l'Avatar resta portato, per il
 * peso), o fuori dalla mappa per uno che sta sulla mappa (per spostarlo o pesarlo).
 */
private fun GameTick.partOf(id: Int, n: Int): Int {
    val it = world.get(id) ?: MapItem()
    val keep = ItemFlag.DISPOSABLE or ItemFlag.OWNED or ItemFlag.INVISIBLE or ItemFlag.FLIPPED
    val part = MapItem(shape = it.shape, frame = it.frame, quality = n, flags = it.flags and keep)
    return world.container(id)?.let { bag -> world.addInside(part, bag) } ?: world.add(part, false)
}

/** [n] in meno nel mucchio [id] (il suo aspetto secondo quello che resta). */
private fun GameTick.takeFrom(id: Int, n: Int) {
    val it = world.get(id) ?: return
    world.set(id, it.copy(quality = it.quality - minOf(n, it.quality)))
    trigger(id, UsecodeEvent.COMBINE)
}

/** [id] è un mucchio di cui il giocatore potrebbe prendere una parte (più di uno, contati)? */
fun GameTick.isPile(id: Int): Boolean = world.get(id)?.let {
    val f = world.shapes.typeFlags[it.shape].family
    (f == ShapeFamily.QUANTITY || f == ShapeFamily.REAGENT) && it.quality > 1
} == true

/**
 * [id] è dove il giocatore l'ha messo: gli eventi di contatto lì (una piastra premuta, una lasciata), quello che ci
 * stava sopra cade, il suo `justMoved`, e tra le cose dell'Avatar è dell'Avatar.
 */
private fun GameTick.setDown(id: Int, l: Lifted) {
    keep(id)
    val to = world.get(id)?.takeIf { world.container(id) == null }?.let { Triple(it.x, it.y, it.z) }
    val f = l.from
    // (Da una borsa o in una borsa: nessuna forza, come ScummVM.)
    val force = if (f != null && to != null) Geom.force(to.first - f.first, to.second - f.second, to.third - f.third) else 0
    touched(id, l.touching, force)
    for (o in l.resting) fall(o)
    trigger(id, UsecodeEvent.JUST_MOVED)
    if (world.root(id) == AVATAR) world.own(id)
    if (to != null) pathLanding(id)
}

/** I tipi di reagente che si uniscono anche con fotogrammi diversi (negromanzia 395, stregoneria 398). */
private val REAGENT_KINDS = mapOf(
    395 to listOf(0..5, 6..7, 10..12, 14..15, 16..20),
    398 to listOf(0..1, 2..5, 6..9, 10..13, 14..17, 18..20),
)

/**
 * [id] si può ammucchiare su [onto] (monete su monete, un reagente sullo stesso reagente)? Come canMergeWith di
 * ScummVM: la stessa shape contata a quantità, o un reagente dello stesso tipo (alcuni tipi hanno più fotogrammi).
 */
fun GameTick.canMerge(id: Int, onto: Int): Boolean {
    val a = world.get(id) ?: return false
    val b = world.get(onto) ?: return false
    if (id == onto || a.shape != b.shape) return false
    return when (world.shapes.typeFlags[a.shape].family) {
        ShapeFamily.QUANTITY -> true
        ShapeFamily.REAGENT -> a.frame == b.frame ||
            REAGENT_KINDS[a.shape].orEmpty().any { a.frame in it && b.frame in it }
        else -> false
    }
}

/**
 * Il giocatore lascia [id] su un mucchio con cui si unisce ([canMerge]): un mucchio solo, fino a 666; quello che non
 * ci sta resta dov'era. Il `combine` del mucchio sceglie l'aspetto secondo la quantità.
 */
fun GameTick.merge(id: Int, onto: Int): String? {
    canPickUp(id)?.let { return it }
    letGo(id)
    return mergeInto(id, onto)
}

/** [merge] dopo aver avvisato chi ha visto. */
private fun GameTick.mergeInto(id: Int, onto: Int): String? {
    if (!canMerge(id, onto)) return "They don't go together."
    if (!withinReach(onto)) return "You can't reach that."
    world.container(onto)?.let { c ->
        checkLoad(id, c)?.let { return it }
        // Un mucchio più grande prende più posto (monete a centinaia): deve starci ancora, a meno che i due non
        // fossero già in quella borsa.
        val a = world.get(id) ?: return "It's gone."
        val b = world.get(onto) ?: return "It's gone."
        val grown = b.copy(quality = minOf(a.quality + b.quality, MAX_QUANTITY))
        val more = maxOf(world.volume(grown) - world.volume(b), 0)
        val cap = world.get(c)?.let { world.capacity(it) } ?: 0
        val roomy = c < 256 || world.container(id) == c
        if (!roomy && world.usedRoom(c) + more > cap) return "There's no room for that."
    }
    val lifted = lift(id)
    val a = world.get(id) ?: return "It's gone."
    val b = world.get(onto) ?: return "It's gone."
    val total = a.quality + b.quality
    world.set(onto, b.copy(quality = minOf(total, MAX_QUANTITY)))
    if (total > MAX_QUANTITY) {
        world.set(id, a.copy(quality = total - MAX_QUANTITY))
        trigger(id, UsecodeEvent.COMBINE) // (l'aspetto del resto)
    } else {
        world.remove(id)
        // Sparito da dove stava: quello che toccava è lasciato, quello che c'era sopra cade.
        for (o in lifted.touching) trigger(o, UsecodeEvent.RELEASE)
        for (o in lifted.resting) fall(o)
    }
    combined(onto)
    return null
}

/**
 * Dove va [id] lasciato sulla figura dell'Avatar (postDragItem di WORLD.C, can_hold di CONTAIN.C): una cosa da indossare
 * nel suo posto se è libero, altrimenti (e ogni altra cosa) nello zaino, con la sua misura intera. Troppo pesante,
 * niente posto o un corpo: il motivo, e resta dov'era. Senza zaino l'Avatar ne riceve uno prima, comunque vada.
 */
fun GameTick.ontoAvatar(id: Int): OntoAvatar {
    val pack = backpack() ?: world.add(MapItem(shape = Equip.BACKPACK), false).also { p ->
        world.moveInside(p, AVATAR, Equip.BACKPACK_SPOT)
        markWorn(p)
    }
    if (id < 256) return OntoAvatar(null, "It won't go there.") // (una persona non va mai dentro niente)
    val shape = world.get(id)?.shape ?: return OntoAvatar(null, "It's gone.")
    world.slotOf(shape)?.let { slot ->
        checkLoad(id, AVATAR)?.let { return OntoAvatar(null, it) }
        val worn = world.worn(AVATAR, slot)
        if (worn == null || worn == id) return OntoAvatar(slot.spot)
    }
    world.hasRoom(id, pack, false)?.let { return OntoAvatar(null, it) }
    checkLoad(id, pack)?.let { return OntoAvatar(null, it) }
    return OntoAvatar(null)
}

/** Mette [id] dove ha detto [ontoAvatar]: indossato, o in alto a sinistra nello zaino. */
private fun GameTick.avatarTakes(id: Int, onto: OntoAvatar?) {
    val at = onto?.at
    if (at != null) {
        world.moveInside(id, AVATAR, at)
        markWorn(id)
    } else {
        backpack()?.let { world.moveInside(id, it, 0 to 0) }
    }
}

/** Indossa o impugna [id] (deve avere un posto); quello che c'era in quel posto va nello zaino. */
fun GameTick.equip(id: Int): String? {
    canPickUp(id)?.let { return it }
    letGo(id)
    val shape = world.get(id)?.shape ?: return "It's gone."
    val slot = world.slotOf(shape) ?: return "You can't wear that."
    checkLoad(id, AVATAR)?.let { return it } // (prima che qualcosa si muova)
    val old = world.worn(AVATAR, slot)?.takeIf { it != id }
    if (old != null) {
        // Quello che sostituisce va nello zaino, se c'è posto (l'originale non mette una cosa sopra un'altra:
        // setEquip di ScummVM rifiuta un posto occupato).
        val pack = backpack() ?: return "Take that off first."
        if (world.container(id) == pack) {
            // (Scambiato con una dello zaino stesso: lo zaino non deve finire più pieno di quanto può, o di com'era.)
            val used = world.usedRoom(pack)
            val cap = world.get(pack)?.let { world.capacity(it) } ?: 0
            if (used - world.roomTaken(id) + world.roomTaken(old) > maxOf(cap, used)) return "There's no room for that."
        } else {
            world.hasRoom(old, pack, false)?.let { return it }
        }
        world.moveInside(old, pack, STOW_AT)
    }
    return wear(id, slot.spot)
}

/** Mette [id] nello zaino dell'Avatar (una borsa, senza zaino: la indossa come zaino). */
fun GameTick.stow(id: Int): String? {
    val pack = backpack()
    return when {
        pack == id -> null
        pack != null -> {
            // (La sua misura intera, come sulla figura dell'Avatar. Chi ha visto è avvisato prima, che vada o no.)
            canPickUp(id)?.let { return it }
            letGo(id)
            world.hasRoom(id, pack, false)?.let { return it }
            putItem(id, Place.Into(pack, STOW_AT))
        }
        world.holds(id) -> {
            canPickUp(id)?.let { return it }
            letGo(id)
            wear(id, Equip.BACKPACK_SPOT)
        }
        else -> "You have no backpack."
    }
}

/** Mette [id] sull'Avatar al posto [at] della bambola, indossato. */
internal fun GameTick.wear(id: Int, at: Pair<Int, Int>): String? {
    checkLoad(id, AVATAR)?.let { return it }
    val lifted = lift(id)
    world.moveInside(id, AVATAR, at)
    markWorn(id)
    setDown(id, lifted)
    return null
}

/** [id], sull'Avatar, è indossato. */
private fun GameTick.markWorn(id: Int) {
    val it = world.get(id) ?: return
    world.set(id, it.copy(flags = it.flags or ItemFlag.EQUIPPED, z = world.wornZ(it.shape)))
}

/** Il giocatore ha spostato [id]: il bottino preso da un corpo non sparisce più con lui. */
internal fun GameTick.keep(id: Int) {
    val it = world.get(id) ?: return
    world.set(id, it.copy(flags = it.flags and (ItemFlag.DISPOSABLE or ItemFlag.FAST_ONLY).inv()))
}

/** Lo zaino dell'Avatar (la borsa che porta). */
fun GameTick.backpack(): Int? = world.contents(AVATAR).firstOrNull { world.holds(it) }

/** Quanto porta l'Avatar e il massimo che può, come li mostra la bambola. */
fun GameTick.load(): Pair<Int, Int> {
    val (carried, most) = loadTenths()
    return (carried + 9) / 10 to most / 10
}

/** [load] in decimi. */
internal fun GameTick.loadTenths(): Pair<Int, Int> =
    world.contents(AVATAR).sumOf { world.weight(it) } to Equip.maxWeight(stats[AVATAR]?.str ?: 15)

/** Rifiuta di caricare l'Avatar oltre quanto porta (spostando [id] in [into]). */
internal fun GameTick.checkLoad(id: Int, into: Int): String? {
    val toAvatar = into == AVATAR || world.isInside(into, AVATAR)
    if (!toAvatar || id == AVATAR || world.isInside(id, AVATAR)) return null
    val (carried, most) = loadTenths()
    return if (carried + world.weight(id) > most) "That's too heavy." else null
}

/** Il giocatore potrebbe prendere [id] (prima di decidere dove va)? Null se sì, se no perché. */
fun GameTick.canPickUp(id: Int): String? {
    val w = world
    val it = w.get(id) ?: return "It's gone."
    val e = w.entry(w.index(id) ?: return "It's gone.")
    val tf = w.shapes.typeFlags[it.shape]
    // (Niente di peso zero: tavoli, letti, porte, troni; canDrag di ScummVM. I morti si spostano come cose, ma non da
    // sotto l'Avatar (preDragItem di WORLD.C); i vivi per niente.)
    val dead = e.traits.actor && id != AVATAR && stats[id]?.dead == true
    val movable = dead || (!e.traits.actor && e.origin == Origin.MOVABLE)
    if (!movable || e.traits.egg || tf.has(ShapeFlag.FIXED) || tf.weight == 0) return CANT_MOVE
    val a = w.index(AVATAR)?.let { w.entry(it).bounds() }
    if (dead && a != null && e.bounds().overlapsXy(a) && e.bounds().z1 <= a.z0) return CANT_MOVE
    if (!withinReach(id)) return "You can't reach that."
    return null
}

/** [id] (sulla mappa, in qualcosa lì, o dell'Avatar) è abbastanza vicino da maneggiare: entro [REACH], niente di solido in mezzo? */
fun GameTick.withinReach(id: Int): Boolean {
    val root = world.root(id)
    if (root == AVATAR) return world.get(id) != null
    val shown = world.index(root)?.let { world.entry(it).present() } == true
    return shown && world.canReach(AVATAR, root, REACH)
}

/**
 * [id] (o quello in cui sta) è entro [xy] unità dall'Avatar di traverso e [z] in su o in giù? Le cose dell'Avatar sempre;
 * quelle sparite, o dentro qualcosa che non è sulla mappa, mai.
 */
fun GameTick.nearAvatar(id: Int, xy: Int, z: Int): Boolean {
    val root = world.root(id)
    if (root == AVATAR) return world.get(id) != null
    val shown = world.index(root)?.let { world.entry(it).present() } == true
    val a = world.get(AVATAR) ?: return false
    val it = world.get(root)?.takeIf { shown } ?: return false
    return maxOf(kotlin.math.abs(a.x - it.x), kotlin.math.abs(a.y - it.y)) <= xy && kotlin.math.abs(a.z - it.z) <= z
}

/** Il giocatore ha chiuso la finestra di [item]: toglie la flag "finestra aperta" (i suoi script la guardano). */
fun GameTick.windowClosed(item: Int) {
    val it = world.get(item) ?: return
    world.set(item, it.copy(flags = it.flags and ItemFlag.GUMP_OPEN.inv()))
}

/**
 * [id] serve a qualcosa e merita il contorno e il nome sotto il puntatore (docs/36): una persona o una creatura (non
 * l'Avatar), una cosa che si può prendere (anche lontana), una cosa che si può usare.
 */
fun GameTick.noteworthy(id: Int): Boolean {
    if (id == AVATAR || id == 0) return false
    val index = world.index(id) ?: return false
    if (world.entry(index).traits.actor) return true
    return canPickUp(id) != CANT_MOVE || vm.hasEvent(id, UsecodeEvent.USE)
}
