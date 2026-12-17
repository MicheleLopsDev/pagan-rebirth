// Porting di crates/u8engine/src/spawn.rs del fork (tranne il vagare, che è in Schedules.kt dalla sessione 12).
package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.data.ActorAction
import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent
import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeEvent
import io.github.michelelopsdev.paganrebirth.engine.world.Dmg
import io.github.michelelopsdev.paganrebirth.engine.world.Geom
import io.github.michelelopsdev.paganrebirth.engine.world.Monsters
import io.github.michelelopsdev.paganrebirth.engine.world.Npc
import io.github.michelelopsdev.paganrebirth.engine.world.Target
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.clearAt
import io.github.michelelopsdev.paganrebirth.engine.world.facing
import io.github.michelelopsdev.paganrebirth.engine.world.facingBy
import io.github.michelelopsdev.paganrebirth.engine.world.inCombat
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import io.github.michelelopsdev.paganrebirth.engine.world.moveInside
import io.github.michelelopsdev.paganrebirth.engine.world.play
import io.github.michelelopsdev.paganrebirth.engine.world.retarget
import io.github.michelelopsdev.paganrebirth.engine.world.setInCombat
import io.github.michelelopsdev.paganrebirth.engine.world.setTarget
import io.github.michelelopsdev.paganrebirth.engine.world.setVoid
import io.github.michelelopsdev.paganrebirth.engine.world.takeContents
import io.github.michelelopsdev.paganrebirth.engine.world.target

/*
 * I mostri dalle uova. Un uovo di mostri (famiglia 7) ha la shape della creatura nella qualità (gli 11 bit bassi) e un
 * numero e un'attività nel byte della mappa (il numero sopra il bit 3, l'attività sotto). Gli script le fanno schiudere:
 * un uovo di script (MONEGG) o un segno dell'area veloce (MONFAST) chiama `hatch` su quelli col suo numero.
 *
 * Una creatura nata prende un posto libero tra i personaggi, come mostrano i salvataggi dell'originale: i numeri si
 * danno dal più basso, e la creatura viene messa via (nel vuoto, ETHEREAL, il posto libero) quando lascia l'area veloce
 * o l'Avatar cambia mappa. Vita e destrezza si tirano dalla sua specie ([Monsters]); forza e intelligenza 0.
 */

/** Messo via: nel vuoto, e segnato così nei salvataggi. */
private const val PARKED = ItemFlag.ETHEREAL or ItemFlag.FAST_ONLY

/** La qualità dell'uovo: la shape della creatura. */
private const val SHAPE_MASK = 0x7FF

/** Il byte della mappa dell'uovo: l'attività (0 girovaga, 1 combatte, 2 sta ferma). */
private const val ACTIVITY_MASK = 0x07

/** Fin dove intorno a un fantasma si contano i suoi teschi (ANIMCALL.C). */
private const val SKULL_COUNT = 1536

/** La finestra che apre un corpo (quello che portava, da frugare). */
const val BODY_GUMP = 12

/** Dove finisce il bottino nella finestra del corpo: ovunque in questo riquadro. */
private val LOOT_AREA = 60 to 40

/** Chi si rialza lo fa dopo 2-25 secondi (receiveHit di ITEM.C). */
private const val RISE_FROM = 2 * 30
private const val RISE_TO = 25 * 30

/** I focus degli stregoni (bacchetta, verga, simbolo, talismano: carico e scarico) e i reagenti. */
private const val FOCUS = 397
private const val REAGENT = 398

/** La mappa del tesoro del fantasma. */
private const val GHOST_TREASURE_MAP = 54

/** Uno che si rialzerà: fra quanti tick, e chi combatteva. */
internal class Rising(val id: Int, var wait: Int, val target: Target)

private fun parked(it: MapItem) = it.flags and PARKED == PARKED

private fun dist(a: MapItem, b: MapItem) =
    maxOf(kotlin.math.abs(a.x - b.x), kotlin.math.abs(a.y - b.y), kotlin.math.abs(a.z - b.z))

/** Fa schiudere l'uovo di mostri [egg]: la sua creatura compare lì, se c'è spazio e un posto libero. */
fun GameTick.hatchMonster(egg: MapItem): Int? {
    val shape = egg.quality and SHAPE_MASK
    if (shape == 0 || !world.clearAt(shape, egg.x, egg.y, egg.z)) return null
    val id = makeMonster(shape, egg.x, egg.y, egg.z, null) ?: return null
    if (monsterFade) {
        fadeIns.entries.removeAll { tick - it.value >= FADE_IN_TICKS }
        fadeIns[id] = tick
    }
    when (egg.mapnum and ACTIVITY_MASK) {
        0 -> startLoitering(id)
        1 -> world.setInCombat(id, true)
        else -> Unit // ferma
    }
    return id
}

/** I tick in cui una creatura nata da un uovo passa da trasparente a piena (docs/39, `eggs.rs` di PaganRebuild). */
const val FADE_IN_TICKS = 24

/** Quanto si vede la creatura [id] che sta comparendo, da 0 a 256; null se non sta comparendo (docs/39). */
fun GameTick.fadeIn(id: Int): Int? {
    val age = tick - (fadeIns[id] ?: return null)
    return if (age in 0 until FADE_IN_TICKS) (age + 1) * 256 / (FADE_IN_TICKS + 1) else null
}

/**
 * Una creatura nuova di [shape] in (x, y, z) che guarda verso [dir] (altrimenti a caso), in un posto libero tra i
 * personaggi, con vita e destrezza tirate per la sua specie; buttata via quando lascia l'area veloce.
 */
internal fun GameTick.makeMonster(shape: Int, x: Int, y: Int, z: Int, dir: Int?): Int? {
    val id = freeNpcs().firstOrNull() ?: return null
    elsewhere?.visited?.values?.forEach { clearSlot(it, id) }
    clearSlot(world, id)
    val d = dir ?: world.roll(8)
    val frame = Avatar.animFrame(world, shape, ActorAction.STAND, d, 0)?.first ?: 0
    val flags = ItemFlag.FAST_ONLY or ItemFlag.DISPOSABLE or ItemFlag.IN_NPC_LIST
    world.putActor(MapItem(x = x, y = y, z = z, shape = shape, frame = frame, flags = flags, npc = id, npcnum = id and 0xFF, mapnum = world.map and 0xFF))
    world.setVoid(id, false)
    val kind = Monsters[shape]
    fun roll(r: Pair<Int, Int>) = r.first + world.roll(maxOf(r.second - r.first, 0) + 1)
    val hp = kind?.let { roll(it.hp) } ?: 1
    val dex = kind?.let { roll(it.dex) } ?: 10
    val align = kind?.alignment ?: 0
    stats[id] = Npc(hp = hp, dex = dex, alignment = align and 0xF, enemies = align shr 4)
    return id
}

/**
 * I fotogrammi speciali delle creature (generalAnimCall di ANIMCALL.C): un fantasma che colpisce si stacca un teschio e
 * lo manda contro chi combatte (al massimo sei intorno); un teschio che arriva vicino all'Avatar scoppia.
 */
internal fun GameTick.animCalls() {
    val calls = world.people.calls.toList()
    world.people.calls.clear()
    for ((id, act) in calls) {
        val dead = stats[id]?.dead == true
        val it = world.get(id)?.takeIf { !world.isVoid(id) && !dead } ?: continue
        when {
            it.shape == Monsters.GHOST && act == ActorAction.ATTACK && near(Monsters.SKULL, it, SKULL_COUNT) < 6 -> {
                val dir = world.facing(id) ?: 0
                val (dx, dy) = Geom.DIRS[dir]
                makeMonster(Monsters.SKULL, it.x + dx * 32, it.y + dy * 32, it.z + 32, dir)?.let { s ->
                    val t = world.target(id).now
                    world.setInCombat(s, true)
                    world.setTarget(s, t)
                }
            }
            it.shape == Monsters.SKULL && world.get(AVATAR)?.let { a -> dist(a, it) <= 96 } == true -> skullBursts(id)
        }
    }
}

/** Un teschio scoppia: morto, esploso, sparito (setDead, explode di ANIMCALL.C). */
internal fun GameTick.skullBursts(id: Int) {
    stats[id]?.let { stats[id] = it.copy(dead = true) }
    explode(id, false)
    putAway(id)
}

/** Quanti [shape] vivi ci sono entro [range] da [it]. */
internal fun GameTick.near(shape: Int, it: MapItem, range: Int): Int = world.area(it.x, it.y, range).count { o ->
    val t = world.get(o)
    t != null && t.shape == shape && dist(t, it) <= range && stats[o]?.dead != true && !world.isVoid(o)
}

/** Uno script ha creato il personaggio [id] (createActor): quello che teneva il suo posto sulle altre mappe sparisce. */
internal fun GameTick.madeActor(id: Int) {
    elsewhere?.visited?.values?.forEach { clearSlot(it, id) }
}

/**
 * I numeri dei personaggi che nessuno tiene, dal più basso: mai usati, o creature messe via. Uno che non è in nessuna
 * mappa che abbiamo è come lo dice il salvataggio (in una mappa che abbiamo senza di lui: sparito). Il 255 è la coda
 * della lista libera dell'originale: non si dà mai.
 */
internal fun GameTick.freeNpcs(): List<Int> {
    val worlds = listOf(world) + elsewhere?.visited?.values.orEmpty()
    fun loaded(m: Int) = worlds.any { it.map == m }
    return (AVATAR + 1 until 255).filter { n ->
        val here = worlds.mapNotNull { it.get(n) }
        if (here.isNotEmpty()) return@filter here.all(::parked)
        val saved = elsewhere?.source?.savedRow(n) ?: return@filter true
        parked(saved.second) || (loaded(saved.first) && (saved.second.x != 0 || saved.second.y != 0))
    }
}

/** Libera il posto [id] in [w] (una creatura messa via), con le sue cose. */
private fun clearSlot(w: World, id: Int) {
    if (w.index(id) != null) {
        w.takeContents(id)
        w.remove(id)
    }
}

/**
 * È morto qualcuno ([kind]: cosa l'ha ucciso; [target]: chi combatteva, da riprendere se si rialza). Una creatura nata
 * perde quello che aveva preso; poi quello che lascia la sua shape (deathAnimCall di ANIMCALL.C); uno scheletro non
 * bruciato si rialza più tardi, e non lascia niente.
 */
internal fun GameTick.monsterDied(id: Int, kind: Int, target: Target) {
    if (fastOnly(id)) world.takeContents(id) // quello che una creatura nata ha raccolto se ne va con lei
    val m = monster(id)
    val rises = m?.resurrects == true && kind and Dmg.FIRE == 0
    if (rises) rising += Rising(id, RISE_FROM + world.roll(RISE_TO - RISE_FROM + 1), target)
    val it = world.get(id) ?: return
    // Cosa lascia ogni shape, a bit: 1 monete, 2 fiaschi d'olio (592), 4 la shape 579, 0x10 un'arma, 0x20 il 537 del
    // torax, 0x40 un 766, 0x80 reagenti e focus dello stregone, 0x100 reagenti del demone. Le quantità secondo la
    // ricchezza della specie.
    val drops = when (it.shape) {
        119 -> if (!rises) 0x5f else 0
        83 -> 0x5f
        214 -> 3
        357 -> 7
        574 -> 0x1f
        Monsters.GHOST -> {
            if (world.map == GHOST_TREASURE_MAP) {
                // (Il tesoro del posto, fatto semplice: resta quando si va via.)
                val thing = lootItem(id, 821, 0, 0)
                world.get(thing)?.let { t -> world.set(thing, t.copy(flags = t.flags and ItemFlag.DISPOSABLE.inv())) }
            }
            0x43
        }
        120 -> 0x20
        187, 191, 192, 200, 315, 316 -> 0xc0
        269 -> 0x41
        96 -> 0x102 or (if (id == 57) 0x80 else 0)
        else -> 0
    }
    val wealth = m?.wealth ?: 0
    fun roll(n: Int) = world.roll(maxOf(n, 1))
    fun range(lo: Int, hi: Int) = lo + world.roll(hi - lo + 1)
    val made = mutableListOf<Triple<Int, Int, Int>>()
    if (drops and 1 != 0 && roll(2) == 0) made += Triple(143, 0, (wealth / 5 + roll(wealth / 4 + 1)) and 0xFFFF)
    if (drops and 2 != 0 && roll(3) == 0) {
        repeat(roll(minOf(wealth / 25 + 2, 3)) + 1) { made += Triple(592, if (roll(2) == 0) 0 else 4, 0) }
    }
    if (drops and 4 != 0 && roll(3) == 0) {
        repeat(roll(wealth / 10 + 2)) { made += Triple(579, if (roll(2) == 0) 0 else 4, 0) }
    }
    if (drops and 0x10 != 0) {
        // Ogni arma con la sua probabilità su cento, in quest'ordine; dopo una, metà delle volte non altre.
        for ((shape, chance) in listOf(540 to 7, 541 to 5, 542 to 3, 420 to 2, 419 to 1, 418 to 15, 417 to 9)) {
            if (roll(100) < chance) {
                made += Triple(shape, 0, 0)
                if (roll(2) == 0) break
            }
        }
    }
    if (drops and 0x20 != 0) made += Triple(537, 2, 0)
    if (drops and 0x80 != 0) {
        repeat(roll(9)) { made += Triple(REAGENT, roll(14), 0) }
        repeat(roll(5)) { made += Triple(REAGENT, range(14, 20), 0) }
        // I focus: con la loro probabilità, quello carico (qualità: cariche in basso, incantesimo in alto) con un'altra,
        // altrimenti quello scarico; il simbolo sempre, in un modo o nell'altro.
        val foci = listOf(
            Focus(80, 40, 0, 15, 3 to 6, 1 to 4),
            Focus(60, 20, 3, 16, 3 to 6, 1 to 7),
            Focus(20, 10, 9, 18, 1 to 2, 10 to 11),
        )
        for (f in foci) {
            if (roll(100) < f.odds) {
                made += if (roll(100) < f.live) {
                    val charges = range(f.lo.first, f.lo.second)
                    val spell = range(f.hi.first, f.hi.second)
                    Triple(FOCUS, f.charged, (charges or (spell shl 8)) and 0xFFFF)
                } else {
                    Triple(FOCUS, f.spent, 0)
                }
            }
        }
        made += if (roll(100) < 50) Triple(FOCUS, 12, 1 or (range(10, 11) shl 8)) else Triple(FOCUS, 19, 0)
    }
    if (drops and 0x100 != 0) {
        for ((frame, odds) in listOf(18 to 80, 19 to 70, 20 to 50, 20 to 50)) if (roll(100) < odds) made += Triple(REAGENT, frame, 0)
    }
    if (drops and 0x40 != 0 && roll(2) == 0) made += Triple(766, world.roll(maxOf(world.shapes.frameCount(766), 1)), 0)
    for ((shape, frame, q) in made) {
        val thing = lootItem(id, shape, frame, q)
        if (shape == 143) trigger(thing, UsecodeEvent.COMBINE) // il fotogramma mostra la quantità
    }
}

/** Un focus che uno stregone può lasciare: probabilità, probabilità che sia carico, i due fotogrammi, cariche e incantesimo. */
private class Focus(val odds: Int, val live: Int, val charged: Int, val spent: Int, val lo: Pair<Int, Int>, val hi: Pair<Int, Int>)

/** Una cosa nuova tra quelle di [id] (buttata via con lui, se se ne va). */
private fun GameTick.lootItem(id: Int, shape: Int, frame: Int, quality: Int): Int {
    val thing = world.add(MapItem(shape = shape, frame = frame, quality = quality, flags = ItemFlag.DISPOSABLE), onMap = false)
    val at = world.roll(LOOT_AREA.first) to world.roll(LOOT_AREA.second)
    world.moveInside(thing, id, at)
    return thing
}

/**
 * Un tick dei morti che si rialzano: in piedi, nuovi (i numeri e lo schieramento della loro specie: insertNpcData di
 * NPC.C), e contro chi combattevano (ITEM.C: il cervello del combattimento resta).
 */
internal fun GameTick.rise() {
    val up = mutableListOf<Rising>()
    rising.removeAll { r ->
        r.wait = maxOf(r.wait - 1, 0)
        if (r.wait == 0) up += r
        r.wait == 0
    }
    for (r in up) {
        val id = r.id
        val dead = stats[id]?.dead == true
        val it = world.get(id)?.takeIf { dead && !world.isVoid(id) } ?: continue
        if (it.flags and ItemFlag.GUMP_OPEN != 0) closeWindow(id) // qualcuno frugava tra le sue cose
        Monsters[it.shape]?.let { m ->
            fun roll(x: Pair<Int, Int>) = x.first + world.roll(maxOf(x.second - x.first, 0) + 1)
            val hp = roll(m.hp)
            val dex = roll(m.dex)
            stats[id]?.let { s ->
                stats[id] = s.copy(hp = hp, dex = dex, dead = false, withstandDeath = false, alignment = m.alignment and 0xF, enemies = m.alignment shr 4)
            }
        }
        world.setInCombat(id, true)
        if (r.target.fixed != 0) world.setTarget(id, r.target.fixed)
        world.retarget(id, r.target.now)
        val dir = world.facingBy(it, true) ?: world.facingBy(it, false) ?: 0
        world.play(id, ActorAction.STAND_UP, dir)
    }
}

/**
 * Doppio clic su [id]: un corpo si apre (o si chiude) per frugarlo; il resto si usa, tranne chi combatte (non gli si
 * parla allora: Item::use di ITEM.C). Vero se è successo qualcosa.
 */
fun GameTick.useItem(id: Int): Boolean {
    val body = id != AVATAR && world.get(id)?.let { it.npc != 0 } == true && stats[id]?.dead == true
    if (!body) {
        if (id != AVATAR && id < World.FIRST_ITEM && world.inCombat(id)) return false
        return trigger(id, UsecodeEvent.USE) != null
    }
    val it = world.get(id) ?: return false
    if (it.flags and ItemFlag.GUMP_OPEN != 0) {
        closeWindow(id)
    } else {
        world.set(id, it.copy(flags = it.flags or ItemFlag.GUMP_OPEN))
        vm.events.addLast(UiEvent.OpenGump(id, BODY_GUMP))
    }
    return true
}

/** Chiude la finestra di [id] (e lo dice alla finestra). */
private fun GameTick.closeWindow(id: Int) {
    world.get(id)?.let { world.set(id, it.copy(flags = it.flags and ItemFlag.GUMP_OPEN.inv())) }
    vm.events.addLast(UiEvent.CloseGump(id))
}

/** [id] è una cosa che si butta quando lascia l'area veloce (una creatura nata)? */
internal fun GameTick.fastOnly(id: Int): Boolean =
    id != AVATAR && world.get(id)?.let { it.flags and ItemFlag.FAST_ONLY != 0 && it.npc != 0 } == true
