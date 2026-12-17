// Porting di crates/u8engine/src/fight.rs del fork.
package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.data.ActorAction
import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeEvent
import io.github.michelelopsdev.paganrebirth.engine.world.Dmg
import io.github.michelelopsdev.paganrebirth.engine.world.Geom
import io.github.michelelopsdev.paganrebirth.engine.world.Monsters
import io.github.michelelopsdev.paganrebirth.engine.world.Npc
import io.github.michelelopsdev.paganrebirth.engine.world.Point
import io.github.michelelopsdev.paganrebirth.engine.world.Target
import io.github.michelelopsdev.paganrebirth.engine.world.Walk
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.acting
import io.github.michelelopsdev.paganrebirth.engine.world.facingBy
import io.github.michelelopsdev.paganrebirth.engine.world.fighters
import io.github.michelelopsdev.paganrebirth.engine.world.isActing
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import io.github.michelelopsdev.paganrebirth.engine.world.play
import io.github.michelelopsdev.paganrebirth.engine.world.queue
import io.github.michelelopsdev.paganrebirth.engine.world.queued
import io.github.michelelopsdev.paganrebirth.engine.world.restoreTarget
import io.github.michelelopsdev.paganrebirth.engine.world.retarget
import io.github.michelelopsdev.paganrebirth.engine.world.searchArea
import io.github.michelelopsdev.paganrebirth.engine.world.setInCombat
import io.github.michelelopsdev.paganrebirth.engine.world.setLastDir
import io.github.michelelopsdev.paganrebirth.engine.world.setTarget
import io.github.michelelopsdev.paganrebirth.engine.world.target

/*
 * Chi è in guardia combatte da solo (tutti tranne l'Avatar), come lo legge ScummVM dal CombatProcess dell'originale:
 * va contro la preda che un colpo o uno script gli ha dato, altrimenti il nemico più vicino (per schieramento); si
 * avvicina (il pathfinder dell'originale, al massimo 12 passi alla volta, un gesto tra l'uno e l'altro: COMBATBR.C), si
 * gira verso di lei, colpisce quando è a portata e riprende fiato (di più se è maldestro) prima del colpo dopo.
 * I mutaforma seguono il cervello dell'originale (COMBATBR.C): si nascondono da albero quando l'Avatar è lontano e ne
 * prendono la figura per combattere.
 */

/** Il mutaforma (la sua shape). */
internal const val CHANGELING = 357

/** Fin dove intorno a un fantasma i suoi teschi contano per colpire da lontano (COMBATBR.C). */
private const val GHOST_SKULLS = 1024

/** I passi al massimo di una camminata verso la preda prima di ripensarci. */
private const val CLOSE_STEPS = 12

/** Fin dove (unità del mondo, in x o in y) chi combatte cerca un nemico. */
private const val SEEK = 768

/** Durante la tregua nei dialoghi si riguarda dopo tanti tick. */
private const val TRUCE_WAIT = 10

/** Nessuno da combattere: si riguarda dopo tanti tick. */
private const val IDLE_TICKS = 30

/** Con questa destrezza non c'è pausa tra un colpo e l'altro; ogni punto in meno aggiunge tanti tick. */
private const val DEX_QUICK = 25
private const val PAUSE_PER_DEX = 3

/** Le azioni del mutaforma: in albero e fuori, nell'Avatar e indietro; la shape che prende. */
private const val INTO_TREE = 20
private const val OUT_OF_TREE = 21
private const val INTO_AVATAR = 22
private const val OUT_OF_AVATAR = 23
private const val AVATAR_SHAPE = 1

/** Da così lontano dall'Avatar il mutaforma si fa albero invece che lui; quanto guarda l'albero e quanto il clone. */
private const val FAR = 0x800
private const val TREE_LOOK = 160
private const val CLONE_LOOK = 600

/** I demoni (ScummVM): come i non morti, non si fanno ingannare da chi si finge morto. */
private const val DEMON = 96

/** I due gesti che una specie può avere (wander di COMBATBR.C: 0x2f, 0x30). */
private const val FIDGET = 0x2f

/** La mappa del pentagramma, dove il mutaforma non si fa albero. */
private const val PENTAGRAM_MAP = 43

/** Dove è un mutaforma nei suoi cambi. Quelli "verso" e "fuori" stanno recitando la loro azione. */
enum class Morph {
    ITSELF, INTO_CLONE, CLONE, BACK, INTO_TREE, TREE, OUT_OF_TREE;

    /** Un albero è morto per il mondo (non si colpisce, si fruga come un corpo), ma pensa ancora. */
    val tree: Boolean get() = this == INTO_TREE || this == TREE
}

/** Cosa sta facendo chi combatte, tra un tick e l'altro. */
internal class Fighter(
    var dir: Int? = null,
    /** Lo script `cast` partito entrando in combattimento: non si combatte finché non ha finito. */
    var cast: Int? = null,
    /** È un mutaforma (la sua shape quando è entrato in combattimento). */
    val changeling: Boolean = false,
) {
    var wait = 0
    var walk: Walk? = null
    var swinging = false
    var struck = false

    /** L'attesa è la pausa dopo un colpo, che corre durante il colpo. */
    var pause = false
    var morph = Morph.ITSELF
    var cloneWait = 0
    var treeWait = 0
}

/** Un tick del combattimento di tutti (solo vicino all'Avatar: altrove il mondo è fermo). */
internal fun GameTick.fight() {
    val fighters = world.fighters()
    fights.keys.retainAll(fighters.toSet())
    if (world.get(AVATAR) == null) return
    for (id in fighters.filter { it != AVATAR }) {
        val tree = fights[id]?.morph?.tree == true
        if (stats[id]?.dead == true && !tree || world.isVoid(id)) continue
        if (id !in fights) joinFight(id)
        // (Solo nell'area veloce, come isInFastArea dell'originale.)
        if (world.isFast(id)) {
            val f = fights.remove(id) ?: Fighter()
            fightTick(id, f)
            fights[id] = f
        }
    }
}

/**
 * Chi combatte da solo contro l'Avatar adesso: vivo, non travestito da albero, con l'Avatar per preda (per la barra
 * della salute dei nemici, docs/33).
 */
fun GameTick.foesOfAvatar(): List<Int> =
    fights.filter { (id, f) -> !f.morph.tree && stats[id]?.dead != true && world.target(id).now == AVATAR }.keys.toList()

/**
 * In combattimento: quello che [id] faceva (il suo giro, la sua camminata) si ferma e parte il suo script `cast`,
 * comunque ci sia arrivato (un colpo, una chiamata d'aiuto, setActivity, un mostro nato), una volta ogni volta che ci
 * entra (setInCombatU8 di ScummVM): le guardie gridano, i paesani chiamano Beren, i Teurgi scappano.
 */
internal fun GameTick.joinFight(id: Int) {
    stopWalking(id)
    stopLoitering(id)
    endProcs(id)
    val cast = trigger(id, UsecodeEvent.CAST, byteArrayOf(0, 0))
    fights[id] = Fighter(dir = facingOf(id), cast = cast, changeling = world.get(id)?.shape == CHANGELING)
}

/** Di nuovo in un combattimento in cui era quando si è salvato: continua, senza rifare lo script `cast`. */
internal fun GameTick.resumeFight(id: Int) {
    fights[id] = Fighter(dir = facingOf(id), changeling = world.get(id)?.shape == CHANGELING)
}

/**
 * Chi combatteva quando si è salvato (o quando si è lasciata la mappa) riprende: in una mappa mai vista ([fresh]) dal
 * flag dei personaggi, poi tutti quelli in guardia tranne l'Avatar.
 */
internal fun GameTick.resumeFights(fresh: Boolean) {
    for (id in 1 until 256) {
        val here = world.get(id) != null && !world.isVoid(id)
        if (fresh && here && stats[id]?.let { it.inCombat && !it.dead } == true) world.setInCombat(id, true)
    }
    for (id in world.fighters().filter { it != AVATAR }) resumeFight(id)
}

private fun GameTick.facingOf(id: Int): Int? = world.get(id)?.let { world.facingBy(it, true) ?: world.facingBy(it, false) }

private fun GameTick.fightTick(id: Int, f: Fighter) {
    f.cast?.let { pid ->
        if (vm.alive(pid)) return
        f.cast = null
    }
    // (Le attese dell'originale contano su quello che sta recitando.)
    f.cloneWait = maxOf(f.cloneWait - 1, 0)
    f.treeWait = maxOf(f.treeWait - 1, 0)
    // La pausa dopo un colpo corre dall'inizio del colpo (attackTarget di COMBATBR.C).
    val waiting = f.wait > 0
    if (waiting && (f.pause || !world.isActing(id))) f.wait--
    f.pause = f.pause && f.wait > 0
    if ((stats[id]?.stunned ?: 0) > 0) return // stordito da un calcio
    val acting = world.acting(id)
    if (acting != null) {
        // A metà colpo: il colpo arriva col fotogramma che raggiunge.
        val (act, dir, step) = acting
        if (f.swinging && act == ActorAction.ATTACK && !f.struck) {
            val r = strikeRange(id, dir, step)
            f.struck = r > 0 && swing(id, dir, r)
        }
        return
    }
    if (world.isActing(id)) return // (quello in coda parte al prossimo tick)
    if (f.swinging) {
        f.swinging = false
        f.dir?.let { stance(id, it) } // l'arma di nuovo su
    }
    if (waiting) return
    if (f.changeling && changeling(id, f)) return
    val t = quarry(id)
    if (t == null) {
        f.walk = null
        wander(id, f, true) // (nessuno da combattere: process di COMBATBR.C)
        return
    }
    // Tregua nei dialoghi (docs/33): mentre l'Avatar parla con qualcuno, chi lo ha per preda si ferma e lo guarda.
    if (t == AVATAR && talkTruce && talking()) {
        f.walk = null
        val want = dirTo(id, t)
        if (f.dir != want) {
            stance(id, want)
            f.dir = want
        }
        f.wait = TRUCE_WAIT
        return
    }
    // In cammino: la camminata va fino alla fine; poi, con la preda ancora lontana, un gesto (non i teschi di fuoco), e
    // il cervello ci ripensa (interruptHandler di COMBATBR.C).
    val shape = world.get(id)?.shape ?: 0
    f.walk?.let { w ->
        val done = w.step(world)
        f.dir = w.dir
        if (done != null) {
            f.walk = null
            if (shape != Monsters.SKULL && !inReach(id, dirTo(id, t), t)) wander(id, f, false)
        }
        return
    }
    // Una specie che si agita lo fa un turno su dieci (un turno è un colpo, o una camminata intera verso la preda).
    if (Monsters[shape]?.fidgets == true && world.roll(10) == 0) {
        wander(id, f, false)
        return
    }
    val want = dirTo(id, t)
    if (inReach(id, want, t)) {
        val d = f.dir
        when {
            d == want -> if (world.play(id, ActorAction.ATTACK, want) != null) {
                f.swinging = true
                f.struck = false
                f.pause = true
                val dex = stats[id]?.dex ?: 10
                f.wait = maxOf(PAUSE_PER_DEX * (DEX_QUICK - dex), 0)
            } else {
                f.wait = IDLE_TICKS // non sa combattere
            }
            d != null -> {
                // Si gira di un passo alla volta, dalla parte più corta.
                val next = if ((want + 8 - d) % 8 <= 4) (d + 1) % 8 else (d + 7) % 8
                stance(id, next)
                f.dir = next
            }
            else -> {
                stance(id, want)
                f.dir = want
            }
        }
        return
    }
    // Chi non si vede non si insegue (process di COMBATBR.C), tranne per i fantasmi e i loro teschi.
    val unseen = world.get(t)?.let { it.flags and ItemFlag.INVISIBLE != 0 } == true
    if (unseen && shape != Monsters.GHOST && shape != Monsters.SKULL) {
        wander(id, f, true)
        return
    }
    // Lontano: una camminata di al massimo 12 passi verso la preda, col pathfinder dell'originale (gotoTarget di
    // COMBATBR.C): mai una strada pensata intorno, e nessuna pausa tra una camminata e l'altra.
    val to = world.get(t)?.let { Point(it.x, it.y, it.z) } ?: return
    f.walk = Walk.script(world, 0, id, to, t).capped(CLOSE_STEPS)
}

/**
 * Il turno di pensare di un mutaforma (CombatBrain::process, senza niente che recita). Vero se se ne è occupato; falso:
 * combatte come ogni creatura (ha una preda). Torna sé stesso quando è finito il tempo da Avatar; con una preda
 * combatte, tranne che nella sua figura e con un tiro di 1 su 8, o lontano dall'Avatar; nella sua figura altrimenti
 * albero se lontano (non al pentagramma), se no Avatar per 5-25 secondi; da Avatar senza preda ne cerca una entro 600 o
 * aspetta. Nella sua figura non cerca mai una preda.
 */
private fun GameTick.changeling(id: Int, f: Fighter): Boolean {
    when (f.morph) {
        Morph.INTO_CLONE -> {
            reshape(id, AVATAR_SHAPE) // (TypeChanger: la figura dell'Avatar, primo fotogramma, verso nord)
            f.morph = Morph.CLONE
            f.dir = 0
            return true
        }
        // WaitForVictim: finché qualcosa arriva a portata, o finisce il tempo.
        Morph.INTO_TREE, Morph.TREE -> {
            f.morph = Morph.TREE
            if (f.treeWait > 0 && heldTarget(id) == null && !selectTarget(id, TREE_LOOK)) return true
            stats[id]?.let { stats[id] = it.copy(dead = false) }
            world.play(id, OUT_OF_TREE, 0)
            f.morph = Morph.OUT_OF_TREE
            f.dir = 0
            return true
        }
        Morph.OUT_OF_TREE, Morph.BACK -> f.morph = Morph.ITSELF
        Morph.ITSELF, Morph.CLONE -> Unit
    }
    val me = world.get(id) ?: return true
    val av = world.get(AVATAR) ?: return true
    val far = maxOf(kotlin.math.abs(me.x - av.x), kotlin.math.abs(me.y - av.y)) >= FAR
    if (me.shape == AVATAR_SHAPE && f.cloneWait == 0) {
        stopAll(id, f)
        reshape(id, CHANGELING)
        world.play(id, OUT_OF_AVATAR, 0)
        f.morph = Morph.BACK
        f.dir = 0
        return true
    }
    val held = heldTarget(id) != null
    if (held && me.shape == CHANGELING && f.walk != null) return false // (ancora in cammino)
    if (held && (me.shape != CHANGELING || world.roll(8) != 0 && !far)) return false
    if (me.shape == CHANGELING) {
        stopAll(id, f)
        f.dir = 0 // (i suoi cambi guardano tutti a nord)
        if (far && world.map != PENTAGRAM_MAP) {
            stats[id]?.let { stats[id] = it.copy(dead = true) }
            world.play(id, INTO_TREE, 0)
            f.morph = Morph.INTO_TREE
            f.treeWait = (25 + world.roll(21)) * 30
        } else {
            world.play(id, INTO_AVATAR, 0)
            f.morph = Morph.INTO_CLONE
            f.cloneWait = (5 + world.roll(21)) * 30
        }
        return true
    }
    if (selectTarget(id, CLONE_LOOK)) return false
    wander(id, f, true)
    return true
}

/**
 * wander di COMBATBR.C: girovagando ([roam]), senza gesti della sua specie (azioni 47, 48) o una volta su 2, aspetta 2-3
 * secondi; altrimenti, o non girovagando, fa un gesto (se ne ha).
 */
private fun GameTick.wander(id: Int, f: Fighter, roam: Boolean) {
    val shape = world.get(id)?.shape ?: 0
    fun has(a: Int) = world.shapes.anim(shape, a)?.frames?.any { it.isNotEmpty() } == true
    val fidgets = listOf(has(FIDGET), has(FIDGET + 1))
    if (roam && (fidgets == listOf(false, false) || world.roll(2) == 0)) {
        f.wait = (2 + world.roll(2)) * 30
        return
    }
    val a = if (fidgets[0] && (!fidgets[1] || world.roll(2) == 0)) FIDGET else FIDGET + 1
    if (world.queued(id) <= 5) world.queue(id, a, 8, 0) // (dopo l'ultima svolta di una camminata: dove guarda allora)
}

/** [id] prende la figura [shape], primo fotogramma, verso nord (setType e TypeChanger dell'originale). */
private fun GameTick.reshape(id: Int, shape: Int) {
    val it = world.get(id) ?: return
    world.set(id, it.copy(shape = shape, frame = 0))
    world.setLastDir(id, 0)
}

/** Tutto quello che [id] faceva tranne combattere si ferma (camminate, script). */
private fun GameTick.stopAll(id: Int, f: Fighter) {
    f.walk = null
    stopWalking(id)
    endProcs(id)
}

/**
 * La preda di [id] se c'è ancora, altrimenti quella contro cui era stato mandato per primo; nessuno, e le dimentica
 * tutte e due (CombatBrain::hasTarget: non cerca mai qualcuno di nuovo).
 */
private fun GameTick.heldTarget(id: Int): Int? {
    var now = world.target(id).now
    var fixed = world.target(id).fixed
    var held: Int? = null
    while (true) {
        if (now == 0) now = fixed
        if (now == 0) break
        if (fairGame(id, now)) {
            held = now
            break
        }
        if (now == fixed) {
            now = 0
            fixed = 0
            break
        }
        now = fixed
    }
    world.restoreTarget(id, Target(now, fixed))
    return held
}

/** Il primo nemico di [id] entro [range], nell'ordine della ricerca, ma non il primo che inseguiva: la sua preda. */
private fun GameTick.selectTarget(id: Int, range: Int): Boolean {
    val me = world.get(id) ?: return false
    val mine = stats[id] ?: return false
    val fixed = world.target(id).fixed
    val found = world.searchArea(me.x, me.y, range).firstOrNull { t ->
        t != fixed && fairGame(id, t) && stats[t]?.let { mine.isEnemy(it) } == true
    } ?: return false
    world.setTarget(id, found)
    return true
}

/** Contro chi va [id]: la sua preda finché c'è, altrimenti il nemico più vicino (null: nessuno). */
private fun GameTick.quarry(id: Int): Int? {
    val tg = world.target(id)
    if (tg.now != 0 && fairGame(id, tg.now)) return tg.now
    val t = if (tg.fixed != 0 && fairGame(id, tg.fixed)) tg.fixed else seek(id)
    world.retarget(id, t ?: 0)
    return t
}

/**
 * [t] è un bersaglio per [id]: una persona viva (non sé stesso) nell'area veloce; chi si finge morto non lo è per i non
 * morti e i demoni.
 */
internal fun GameTick.fairGame(id: Int, t: Int): Boolean {
    val item = world.get(t) ?: return false
    val s = stats[t]?.takeIf { item.npc != 0 && t != id } ?: return false
    val seesThrough = defenceType(id) and Dmg.UNDEAD != 0 || world.get(id)?.shape == DEMON
    return !s.dead && !(s.feigning > 0 && seesThrough) && world.isFast(t)
}

/** Il nemico di [id] più vicino. */
private fun GameTick.seek(id: Int): Int? {
    val me = world.get(id) ?: return null
    val mine = stats[id] ?: return null
    // (Nemici attenti, docs/33: una volta e mezza più lontano, ma non mentre una scena tiene fermo l'Avatar.)
    val reach = if (noticeFar && !vm.stasis) SEEK * 3 / 2 else SEEK
    return world.area(me.x, me.y, reach)
        .filter { t -> fairGame(id, t) && stats[t]?.let { mine.isEnemy(it) } == true }
        .mapNotNull { t -> world.get(t)?.let { maxOf(kotlin.math.abs(it.x - me.x), kotlin.math.abs(it.y - me.y)) to t } }
        .minWithOrNull(compareBy({ it.first }, { it.second }))?.second
}

/** La direzione dal centro di [id] a quello di [t]. */
internal fun GameTick.dirTo(id: Int, t: Int): Int {
    fun mid(o: Int) = world.index(o)?.let { world.entry(it).bounds() }?.let { (it.x0 + it.x1) / 2 to (it.y0 + it.y1) / 2 }
    val a = mid(id) ?: return 0
    val b = mid(t) ?: return 0
    return Geom.dirTowards(b.first - a.first, b.second - a.second)
}

/**
 * Un colpo verso [dir] arriverebbe a [t]? Un fantasma colpisce da lontano una volta su dieci, finché intorno ha meno di
 * tre dei suoi teschi (canHitTarget di COMBATBR.C).
 */
private fun GameTick.inReach(id: Int, dir: Int, t: Int): Boolean {
    if ((1..reach(id, dir)).any { swingTarget(id, dir, it) == t }) return true
    val it = world.get(id)?.takeIf { it.shape == Monsters.GHOST } ?: return false
    return world.roll(10) == 0 && near(Monsters.SKULL, it, GHOST_SKULLS) < 3
}

/** Fin dove arriva l'attacco di [id] verso [dir] (1 se i fotogrammi non lo dicono). */
private fun GameTick.reach(id: Int, dir: Int): Int {
    val it = world.get(id) ?: return 0
    val frames = world.shapes.anim(it.shape, ActorAction.ATTACK)?.frames?.getOrNull(dir) ?: return 0
    return maxOf(frames.maxOfOrNull { it.attackRange } ?: 0, 1)
}

/** La portata del fotogramma [step] dell'attacco di [id] (0: non colpisce); se i fotogrammi non lo dicono, a metà. */
private fun GameTick.strikeRange(id: Int, dir: Int, step: Int): Int {
    val it = world.get(id) ?: return 0
    val frames = world.shapes.anim(it.shape, ActorAction.ATTACK)?.frames?.getOrNull(dir) ?: return 0
    if (frames.all { it.attackRange == 0 }) return if (step == frames.size / 2) 1 else 0
    return frames.getOrNull(step)?.attackRange ?: 0
}

/** In guardia verso [dir] (la posizione di combattimento, se [id] ce l'ha). */
private fun GameTick.stance(id: Int, dir: Int) {
    if (world.play(id, ActorAction.COMBAT_STAND, dir) == null) world.play(id, ActorAction.STAND, dir)
}

/** Un tick di chi si finge morto (Actor::setFeignDeath): caduto, si rialza; e degli storditi che rinvengono. */
internal fun GameTick.feign() {
    for (id in 1 until 256) {
        var s: Npc = stats[id] ?: continue
        if (s.stunned == 0 && s.feigning == 0) continue
        s = s.copy(stunned = maxOf(s.stunned - 1, 0))
        if (s.feigning != 0) {
            s = s.copy(feigning = s.feigning - 1)
            if (s.feigning == Npc.FEIGN_TICKS && !s.dead) {
                val dir = facingOf(id) ?: 0
                stats[id] = s
                world.play(id, ActorAction.STAND_UP, dir)
                continue
            }
        }
        stats[id] = s
    }
}
