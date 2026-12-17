// Porting di crates/u8engine/src/combat.rs del fork e di flame_sting/effect/tick_flares di sprites.rs.
package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.data.ActorAction
import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFamily
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFlag
import io.github.michelelopsdev.paganrebirth.engine.data.Weapon
import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent
import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeEvent
import io.github.michelelopsdev.paganrebirth.engine.world.Dmg
import io.github.michelelopsdev.paganrebirth.engine.world.Geom
import io.github.michelelopsdev.paganrebirth.engine.world.Monster
import io.github.michelelopsdev.paganrebirth.engine.world.Monsters
import io.github.michelelopsdev.paganrebirth.engine.world.Slot
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.acting
import io.github.michelelopsdev.paganrebirth.engine.world.armourClass
import io.github.michelelopsdev.paganrebirth.engine.world.armourDefence
import io.github.michelelopsdev.paganrebirth.engine.world.contents
import io.github.michelelopsdev.paganrebirth.engine.world.destroy
import io.github.michelelopsdev.paganrebirth.engine.world.facing
import io.github.michelelopsdev.paganrebirth.engine.world.inCombat
import io.github.michelelopsdev.paganrebirth.engine.world.isActing
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import io.github.michelelopsdev.paganrebirth.engine.world.kickBonus
import io.github.michelelopsdev.paganrebirth.engine.world.lastAnim
import io.github.michelelopsdev.paganrebirth.engine.world.play
import io.github.michelelopsdev.paganrebirth.engine.world.playBackwards
import io.github.michelelopsdev.paganrebirth.engine.world.setInCombat
import io.github.michelelopsdev.paganrebirth.engine.world.setOverlay
import io.github.michelelopsdev.paganrebirth.engine.world.setTarget
import io.github.michelelopsdev.paganrebirth.engine.world.startSprite
import io.github.michelelopsdev.paganrebirth.engine.world.stopActing
import io.github.michelelopsdev.paganrebirth.engine.world.target
import io.github.michelelopsdev.paganrebirth.engine.world.thenPlay
import io.github.michelelopsdev.paganrebirth.engine.world.worn

/*
 * Colpire persone e cose: cosa raggiunge un colpo, quanto fa male, essere feriti e morire. Le regole seguono la lettura
 * che ScummVM fa dell'originale (Actor::receiveHitU8, calculateAttackDamage). I numeri dell'Avatar vengono da quello
 * che indossa e impugna (la tabella delle armi di U8.EXE, i valori delle armature); quelli degli altri da [Monsters].
 */

/** Unità del mondo che un colpo raggiunge per ogni passo della portata del fotogramma (ANIM.DAT). */
const val REACH_STEP = 32

/** Le caratteristiche crescono con l'uso fino a qui. */
internal const val STAT_MAX = 25

/** Punti d'uso che fanno crescere una caratteristica (prima, a caso, più ci si avvicina). */
internal const val STAT_GROWTH = 650

/** Un colpo così forte non fa barcollare l'Avatar, lo ferma soltanto; una caduta così non lo stordisce (ITEM.C). */
internal const val HEAVY = 6

/** Armi con un effetto loro (U8SHAPES). */
private const val BONE_CRUSHER = 815
private const val SLAYER = 816
private const val FLAME_STING = 817

/** Il sangue (U8SHAPES). */
private const val BLOOD = 620

/** La fiammata della Flame Sting, il fuoco che lascia e come si spegne (U8SHAPES). */
private const val FLARE = 480
private const val FIELD = 400
private const val FIELD_OUT = 381
private const val FIELD_AFTER = 3
private const val FIELD_FOR = 90

/** Le guardie (chiamano solo guardie) e i bambini (le altre persone non li chiamano). */
private const val GUARD = 574
private val KIDS = setOf(707, 708, 835, 836)
private const val CALL_RANGE = 1024

/** Un fuoco della Flame Sting: dove, da quanti tick, il fuoco lasciato a terra. */
internal class Flare(val at: Triple<Int, Int, Int>, var ticks: Int = 0, var field: Int? = null)

/**
 * [who] colpisce guardando verso [dir] fino a [range] passi: la prima persona lì, altrimenti la prima cosa che non è
 * fissa (weaponCheck di ANIMPRIM.C). Vero se ha preso qualcosa.
 */
fun GameTick.swing(who: Int, dir: Int, range: Int): Boolean {
    val target = swingTarget(who, dir, range) ?: return false
    receiveHit(target, who, dir, 0, 0)
    // (hitAnimCall di ANIMCALL.C: il teschio che va a segno scoppia; l'arma dell'Avatar, non col calcio, ha il suo
    // effetto.)
    when (world.get(who)?.shape) {
        Monsters.SKULL -> skullBursts(who)
        1 -> if (avatar?.lastAction() != ActorAction.KICK) weaponStrikes(who, target, dir)
    }
    return true
}

/** L'effetto dell'arma di [who] quando il colpo arriva a [struck] (hitAnimCall di ANIMCALL.C). */
private fun GameTick.weaponStrikes(who: Int, struck: Int, dir: Int) {
    when (world.worn(who, Slot.WEAPON)?.let { world.get(it) }?.shape) {
        BONE_CRUSHER -> sfx(0x17, who)
        SLAYER -> if (isPerson(struck) && stats[struck]?.dead == true) {
            vm.callIntrinsic(0xE1, ByteArray(0)) // (lightningBolt)
            sfx(listOf(0x5b, 0x5e, 0x60)[world.roll(3)], who)
        }
        FLAME_STING -> flameSting(who, dir)
    }
}

/** Cosa raggiunge un colpo di [who]: la sua scatola spinta di [range] passi dove guarda. */
fun GameTick.swingTarget(who: Int, dir: Int, range: Int): Int? {
    val b = world.index(who)?.let { world.entry(it).bounds() } ?: return null
    val (ux, uy) = Geom.DIRS[dir]
    val reach = b.shifted(ux * range * REACH_STEP, uy * range * REACH_STEP, 0)
    val (people, things) = world.touching(reach).filter { it != who }.partition { isPerson(it) }
    fun loose(id: Int) = world.get(id)?.let { !world.shapes.typeFlags[it.shape].has(ShapeFlag.FIXED) } == true
    return people.firstOrNull { stats[it]?.dead == false && loose(it) } ?: things.firstOrNull(::loose)
}

internal fun GameTick.isPerson(id: Int): Boolean = world.get(id)?.let { it.npc != 0 } == true

/**
 * [target] è colpito da [by] (da [dir], dove guarda [by]), come lo legge ScummVM dall'originale. [damage] 0: quello di
 * chi colpisce; [kind] 0: il suo tipo di danno. Per una persona difese, armatura e destrezza decidono cosa passa;
 * ferita barcolla (e risponde) o muore. Una cosa colpita fa girare il suo `gotHit`, o si rompe, o vola via.
 */
fun GameTick.receiveHit(target: Int, by: Int, dir: Int, damage: Int, kind: Int) {
    val s = stats[target]?.takeIf { isPerson(target) } ?: return thingHit(target, by, damage)
    if (s.dead) return
    // Combatteva già qualcuno (COMBATBR.C: il suo cervello ha un bersaglio) quando è stato colpito.
    val fighting = world.inCombat(target)
    val engaged = fighting && world.target(target).now != 0
    val kicked = isPerson(by) && world.lastAnim(by) == ActorAction.KICK
    val dealt = if (damage == 0 && isPerson(by)) damageBy(by) else damage
    val type = if (kind == 0) damageType(by) else kind
    if (by == AVATAR) grow(0, maxOf(dealt, 0) / 4) // i colpi fanno crescere la forza, anche i calci (ITEM.C)
    val blow = type and (Dmg.BLADE or Dmg.BLUNT or Dmg.NORMAL) != 0
    val hurt = attackDamage(target, by, dealt, type)
    if (target == AVATAR && hurt >= 4 && by != 0 && blow) bleed(dir)
    if (hurt > 0 && !s.immortal && !s.invincible) {
        val now = stats[target] ?: s
        if (hurt >= now.hp) {
            if (now.withstandDeath) {
                stats[target] = now.copy(hp = now.maxHp(), withstandDeath = false) // salvato, una volta
            } else {
                die(target, (dir + 4) % 8, type)
                return
            }
        } else {
            stats[target] = now.copy(hp = now.hp - hurt)
        }
    }
    if (target == AVATAR && type and Dmg.FALLING != 0 && hurt > 0) {
        // Ferito da una caduta (ITEM.C): sulla schiena, poi in piedi (caduta leggera: stordito).
        avatar?.knockDown(hurt < HEAVY)
        return
    }
    if (target != AVATAR && type and Dmg.FALLING == 0) fightBack(target, by, engaged)
    if (target == AVATAR && world.lastAnim(AVATAR) == ActorAction.START_BLOCK) {
        // Preso sull'arma: un clangore (un tonfo se è passato lo stesso), niente barcollare.
        avatar?.parry()
        val sfx = if (hurt > 0) 50 + world.roll(2) else 20 + world.roll(3)
        vm.events.addLast(UiEvent.Sfx(sfx, AVATAR, false))
    } else if (hurt > 0) {
        if (target == AVATAR) avatar?.hurt(hurt >= HEAVY) else if (staggers(target, fighting, engaged, kicked)) stagger(target, dir, kicked, hurt)
    }
}

/**
 * Risponde (receiveHit di ITEM.C): a chi l'ha colpito, di qualunque parte sia; colpito da niente (un'esplosione,
 * l'acqua) è stato l'Avatar; da una cosa (un fuoco da campo) nessuno in particolare. Se combatte già qualcuno resta su
 * quello (COMBATBR.C), e non chiama aiuto (solo chi non combatteva ancora nessuno lo fa).
 */
private fun GameTick.fightBack(target: Int, by: Int, engaged: Boolean) {
    val at = when {
        by == 0 -> AVATAR
        isPerson(by) -> by
        else -> 0
    }
    val now = world.target(target).now
    val busyFighting = world.inCombat(target) && now != 0 && now != at && fairGame(target, now)
    if (!busyFighting) {
        if (at == 0) world.setInCombat(target, true) else world.setTarget(target, at)
        // Subito (receiveHit dell'originale): il suo script parte prima di quelli di chi chiama.
        if (target !in fights) joinFight(target)
    }
    if (!engaged) callForHelp(target)
}

/** Barcolla, poi torna in piedi (in guardia se combatte) dove guardava; un calcio lo stordisce un po'. */
private fun GameTick.stagger(target: Int, dir: Int, kicked: Boolean, hurt: Int) {
    val facing = world.facing(target) ?: ((dir + 4) % 8)
    val stumble = world.play(target, ActorAction.STUMBLE, (dir + 4) % 8)
    val stand = if (world.inCombat(target)) ActorAction.COMBAT_STAND else ActorAction.STAND
    // (Addosso a qualcosa subito: niente barcollare, solo in piedi.)
    if (stumble == 0) world.play(target, stand, facing) else world.thenPlay(target, stand, facing)
    // Un calcio lo stordisce per un po', secondo la forza; quelli con le spine (una volta su tre) la metà, chi ha i
    // gambali magici una volta e mezza.
    val spiked = defenceType(target) and Dmg.PIERCE != 0
    if (kicked && (!spiked || world.roll(3) == 0)) {
        val legs = world.worn(target, Slot.LEGS)?.let { world.get(it) }?.let { kickBonus(it.shape) > 0 } == true
        val ticks = 22 + 8 * hurt
        val stun = when {
            legs && !spiked -> ticks + ticks / 2
            !legs && spiked -> ticks / 2
            else -> ticks
        }
        stats[target]?.let { stats[target] = it.copy(stunned = stun and 0xFFFF) }
    }
}

/**
 * [id], ferito, barcolla (receiveHit di ITEM.C)? In combattimento quello che fa si interrompe, ma non una caduta o un
 * rialzarsi. Chi ha le spine e combatte qualcuno lo fa solo una volta su dieci, o se calciato, altrimenti fa solo i
 * rumori; senza nessuno da combattere sì. Fuori dal combattimento solo se non è occupato.
 */
private fun GameTick.staggers(id: Int, fighting: Boolean, engaged: Boolean, kicked: Boolean): Boolean {
    if (!fighting) return !world.isActing(id)
    val doing = world.acting(id)?.first
    if (doing == ActorAction.DIE || doing == ActorAction.STAND_UP) return false
    val spiked = engaged && monster(id)?.let { it.defence and Dmg.PIERCE != 0 } == true
    if (spiked && !kicked && world.roll(10) != 0) {
        val it = world.get(id) ?: return false
        val dir = world.facing(id) ?: 0
        val frames = world.shapes.anim(it.shape, ActorAction.STUMBLE)?.frames?.getOrNull(dir).orEmpty()
        for (f in frames.filter { it.sfx != 0 }) sfx(f.sfx, id)
        return false
    }
    world.stopActing(id)
    return true
}

/**
 * [struck], appena entrato in combattimento, chiama aiuto (callForHelp di NPC.C): chi è vivo dalla sua parte entro
 * 1024, tranne l'Avatar e chi insegue, va anche lui contro quello. Una guardia chiama solo guardie; gli altri non
 * chiamano i bambini.
 */
internal fun GameTick.callForHelp(struck: Int) {
    val target = world.target(struck).now
    val me = world.get(struck) ?: return
    val side = stats[struck]?.alignment ?: return
    if (target == 0) return
    fun near(it: MapItem) = maxOf(kotlin.math.abs(it.x - me.x), kotlin.math.abs(it.y - me.y)) <= CALL_RANGE
    fun answers(shape: Int) = if (me.shape == GUARD) shape == GUARD else shape !in KIDS
    val helpers = (2 until 256).filter { id ->
        id != struck && id != target && !world.isVoid(id) &&
            world.get(id)?.let { near(it) && answers(it.shape) } == true &&
            stats[id]?.let { !it.dead && it.alignment == side } == true
    }
    for (id in helpers) {
        val joining = !world.inCombat(id)
        world.setTarget(id, target)
        if (joining) joinFight(id)
    }
}

/**
 * Una cosa (non una persona) colpita: il suo `gotHit` se ce l'ha; altrimenti una cosa che si rompe si rompe e una cosa
 * libera vola via. (Le cose che esplodono arrivano con le esplosioni, nella sessione 15.)
 */
private fun GameTick.thingHit(target: Int, by: Int, damage: Int) {
    if (trigger(target, UsecodeEvent.GOT_HIT, contactArgs(by, 0)) != null) return
    val it = world.get(target) ?: return
    val tf = world.shapes.typeFlags[it.shape]
    if (explosive(target)) {
        // (Esplode: sessione 15.)
    } else if (tf.family == ShapeFamily.BREAKABLE) {
        world.destroy(target)
    } else if (!tf.has(ShapeFlag.FIXED) && tf.weight != 0) {
        // Spinta a caso: le cose leggere più lontano, i colpi forti più in alto (receiveHit di ITEM.C).
        val weight = when (tf.family) {
            ShapeFamily.QUANTITY -> (tf.weight * it.quality + 9) / 10
            ShapeFamily.REAGENT -> tf.weight * it.quality
            else -> tf.weight * 10
        }
        val lift = maxOf(damage shr 3, 1)
        val speed = maxOf((255 - weight) shr 6, 1) * lift
        val vx = (world.roll(11) - 5) * speed
        val vy = (world.roll(11) - 5) * speed
        val vz = world.roll(10) * lift
        hurl(target, vx, vy, vz, 2, null)
    }
}

/** [id] è una cosa che esplode se colpita (TYPEFLAG)? */
internal fun GameTick.explosive(id: Int): Boolean =
    world.get(id)?.let { (world.shapes.typeFlags.raw(it.shape).getOrElse(5) { 0 }.toInt() and 0x20) != 0 } == true

/**
 * Quanto di un colpo arriva a [target]: le difese possono fermare il tipo di danno (o tutto tranne la magia), Slayer può
 * uccidere subito, chi è protetto dai perforanti dimezza i contundenti; poi il 3% in meno per punto d'armatura (la metà
 * contro il fuoco), poi un tiro di destrezza per colpire (che fa crescere quella dell'Avatar).
 */
private fun GameTick.attackDamage(target: Int, by: Int, damage: Int, kind: Int): Int {
    val defence = defenceType(target)
    val stunned = (stats[target]?.stunned ?: 0) > 0
    val blocking = !stunned && world.lastAnim(target).let { it == ActorAction.START_BLOCK || it == ActorAction.STOP_BLOCK }
    // Solo lame, botte e colpi semplici si possono mancare (receiveHit di ITEM.C).
    val blockable = kind and (Dmg.BLADE or Dmg.BLUNT or Dmg.NORMAL) != 0
    val type = kind and (defence and (Dmg.MAGIC or Dmg.UNDEAD or Dmg.PIERCE).inv()).inv()
    var hurt = if (defence and Dmg.MAGIC != 0 && type and Dmg.MAGIC == 0) 0 else damage
    var slain = false
    if (hurt != 0 && type != 0) {
        if (defence and Dmg.PIERCE != 0 && type and (Dmg.BLADE or Dmg.FIRE or Dmg.PIERCE) == 0) hurt /= 2
        if (type and Dmg.SLAYER != 0 && world.roll(10) == 0) {
            slain = true
            hurt = 255
        }
        // (L'originale vorrebbe raddoppiare i colpi contro i non morti, ma non lo fa.)
    } else {
        hurt = 0
    }
    if (hurt != 0 && type and Dmg.PIERCE == 0 && !slain) {
        // Parare toglie un quinto della forza; l'armatura una parte, dimezzata contro il fuoco e da storditi, con la
        // frazione arrotondata in su a caso.
        if (blocking) hurt -= (stats[target]?.str ?: 0) / 5
        var ac = 3 * maxOf(armour(target), 0)
        if (type and Dmg.FIRE != 0) ac = ac shr 1
        if (stunned) ac = ac shr 1
        ac = 100 - minOf(ac, 100)
        val total = ac * hurt
        hurt = total / 100
        if (total % 100 != 0 && world.roll(ac) >= world.roll(100)) hurt++
        hurt = maxOf(hurt, 0)
    }
    if (hurt != 0 && type and Dmg.PIERCE == 0 && blockable && isPerson(by)) {
        // Per colpire (getAttackingDex/getDefendingDex di NPC.C): destrezza e bonus dell'arma, e un quinto di destrezza
        // in più a chi para. Gli storditi sono sempre colpiti; una bestia con le spine va a segno una volta su quattro.
        val attack = dex(by) + (held(by)?.dexAttack ?: 0)
        val d = dex(target)
        val defend = d + (if (blocking) d / 5 else 0) + (held(target)?.dexDefend ?: 0)
        var hit = stunned || world.roll(maxOf(attack, 0)) + 3 > world.roll(maxOf(defend, 0))
        if (!hit && monster(by)?.let { it.defence and Dmg.PIERCE != 0 } == true) hit = world.roll(4) == 0
        if (!hit) hurt = 0 else if (by == AVATAR) grow(1, 2 * maxOf(defend - attack, 1))
    }
    return hurt
}

private fun GameTick.dex(id: Int): Int = stats[id]?.dex ?: 10

/** I numeri di combattimento del tipo di [id] (non dell'Avatar: lui ha il suo equipaggiamento). */
internal fun GameTick.monster(id: Int): Monster? = world.get(id)?.takeIf { id != AVATAR }?.let { Monsters[it.shape] }

/** La classe d'armatura: quella dell'Avatar da quello che indossa, degli altri dal loro tipo. */
private fun GameTick.armour(who: Int): Int =
    if (who == AVATAR) world.armourClass(AVATAR) { weapon(it)?.armour ?: 0 } else monster(who)?.armour ?: 0

/** Contro cosa è protetto [who]: l'Avatar dalle armature (lo scudo magico: il fuoco), gli altri dal loro tipo. */
internal fun GameTick.defenceType(who: Int): Int {
    if (who != AVATAR) return monster(who)?.defence ?: 0
    return world.contents(who).mapNotNull { world.get(it) }
        .filter { it.flags and ItemFlag.EQUIPPED != 0 }
        .fold(0) { d, it -> d or armourDefence(it.shape) }
}

/** Che tipo di danno fa [by]: l'arma dell'Avatar (se no semplice), gli altri dal tipo; una cosa come l'arma della sua shape. */
private fun GameTick.damageType(by: Int): Int {
    if (!isPerson(by)) return world.get(by)?.let { weapon(it.shape)?.damageType } ?: 0
    return avatarWeapon(by)?.damageType ?: monster(by)?.damageType ?: Dmg.NORMAL
}

/** L'arma dell'Avatar (le armi degli altri sono parte della figura: il tipo dice come colpiscono). */
private fun GameTick.avatarWeapon(who: Int): Weapon? = if (who == AVATAR) held(who) else null

/** L'arma che impugna [who], con i suoi numeri. */
private fun GameTick.held(who: Int): Weapon? = world.worn(who, Slot.WEAPON)?.let { world.get(it) }?.let { weapon(it.shape) }

/**
 * I numeri di un'arma: dalla tabella di U8.EXE se c'è, altrimenti numeri approssimati secondo come si impugna (senza
 * bonus né magia), come il fork.
 */
internal fun GameTick.weapon(shape: Int): Weapon? {
    if (weapons.isNotEmpty()) return weapons.firstOrNull { it.shape == shape }
    val (hold, modifier, base, type) = when (shape) {
        417, 540, 815, 816 -> listOf(0, 9, 4, Dmg.BLUNT) // mazze, martello, Bone Crusher, Slayer
        420, 541, 542, 817, 818, 819, 821 -> listOf(1, 12, 5, Dmg.BLADE) // spade
        419, 822 -> listOf(2, 14, 6, Dmg.BLADE or Dmg.BLUNT) // asce
        418, 820 -> listOf(3, 7, 3, Dmg.BLADE) // pugnali
        else -> return null
    }
    return Weapon(shape, hold, modifier, base, 0, 0, 0, type)
}

/**
 * Quanto forte colpisce [by]: l'Avatar la base dell'arma + da 0 al modificatore + un quinto della forza, a pugni 1 + da
 * 0 a metà forza; gli altri come il loro tipo, altrimenti 1.
 */
private fun GameTick.damageBy(by: Int): Int {
    val str = stats[by]?.str ?: 10
    if (by == AVATAR && world.lastAnim(AVATAR) == ActorAction.KICK) {
        // Un calcio: fino a metà della forza, e quello che aggiungono le gambe.
        val bonus = world.worn(AVATAR, Slot.LEGS)?.let { world.get(it) }?.let { kickBonus(it.shape) } ?: 0
        return world.roll(str / 2 + 1) + 4 + bonus
    }
    monster(by)?.let { m ->
        val lo = m.damage.first
        val hi = maxOf(m.damage.second, m.damage.first)
        return lo + world.roll(hi - lo + 1)
    }
    val w = avatarWeapon(by)
    return when {
        w != null -> w.base + world.roll(w.modifier + 1) + str / 5
        by == AVATAR -> 1 + world.roll(str / 2 + 1)
        else -> 1
    }
}

/**
 * [id] muore (per un colpo di tipo [kind]): cade, smette di camminare e combattere. La morte dell'Avatar finisce la
 * partita (la schermata arriva nella sessione 15). Lascia quello che lascia la sua specie (Spawn.kt).
 */
internal fun GameTick.die(id: Int, facing: Int, kind: Int) {
    stats[id]?.let { stats[id] = it.copy(dead = true, hp = 0) }
    // Ogni suo processo finisce (killAllButDeathAnim di ITEM.C); quello che recita è sostituito dalla caduta.
    endProcs(id)
    stopWalking(id)
    val target = world.target(id) // (chi si rialza torna contro di lui)
    world.setInCombat(id, false)
    world.setOverlay(id, null)
    // Un tipo senza morte in ANIM.DAT ma con un rialzarsi (shape 209): quello all'indietro lo stende.
    val shape = world.get(id)?.shape ?: 0
    fun frames(action: Int) = world.shapes.anim(shape, action)?.frames?.getOrNull(facing).orEmpty()
    val up = frames(ActorAction.STAND_UP)
    if (frames(ActorAction.DIE).isEmpty() && up.size > 1 && up.all { world.shapes.frameWidth(shape, it.frame) > 1 }) {
        world.playBackwards(id, ActorAction.STAND_UP, facing, ActorAction.DIE)
    } else {
        world.play(id, ActorAction.DIE, facing)
    }
    if (id == AVATAR) {
        avatarDead = true
        return
    }
    // Un nemico dell'Avatar a terra mentre lui combatte: una fanfara.
    val foe = stats[id]?.let { s -> stats[AVATAR]?.let { s.isEnemy(it) } } == true
    if (foe && world.inCombat(AVATAR)) vm.events.addLast(UiEvent.Victory)
    monsterDied(id, kind, target)
    // A terra per sempre, non recita più niente (receiveHit di ITEM.C: non chi si rialza).
    if (rising.none { it.id == id }) stats[id]?.let { stats[id] = it.copy(animLock = true) }
    monster(id)?.burstsInto?.let { burst(id, it) }
}

/** L'Avatar prende un colpo vero: sangue (fotogrammi 0-12 da nord e da est, 13-25 dagli altri lati), sul corpo. */
private fun GameTick.bleed(dir: Int) {
    val a = world.get(AVATAR) ?: return
    val (first, last) = if (dir > 2) 13 to 25 else 0 to 12
    val z = a.z + world.roll(24)
    world.startSprite(vm.spawnExternal(0, 0), BLOOD, first, last, 1, 1, Triple(a.x, a.y, z))
}

/** [id] va in pezzi (i cercatori): cinque pezzi di [piece] lanciati intorno (i numeri di ScummVM). */
private fun GameTick.burst(id: Int, piece: Int) {
    val me = world.get(id) ?: return
    val frames = maxOf(world.shapes.frameCount(piece), 1)
    fun r(lo: Int, hi: Int) = lo + world.roll(hi - lo + 1)
    repeat(5) {
        val x = me.x + 32 * r(-4, 4)
        val y = me.y + 32 * r(-4, 4)
        val z = me.z + r(0, 7)
        val frame = world.roll(frames)
        val p = world.add(MapItem(shape = piece, frame = frame, flags = ItemFlag.FAST_ONLY, x = x, y = y, z = z), onMap = true)
        val vx = r(-25, 25)
        val vy = r(-25, 25)
        val vz = r(10, 20)
        hurl(p, vx, vy, vz, 4, null)
    }
}

/** La Flame Sting va a segno: fuoco 96 davanti a [who], dove guarda. */
private fun GameTick.flameSting(who: Int, dir: Int) {
    val it = world.get(who) ?: return
    val (ux, uy) = Geom.DIRS[dir]
    val at = Triple(it.x + ux * 96, it.y + uy * 96, it.z)
    effect(FLARE, 0, 9, 2, at)
    sfx(listOf(0x21, 0x65)[world.roll(2)], who)
    flares += Flare(at)
}

/** Uno sprite che nessuno script aspetta. */
internal fun GameTick.effect(shape: Int, first: Int, last: Int, delay: Int, at: Triple<Int, Int, Int>) {
    world.startSprite(vm.spawnExternal(0, 0), shape, first, last, 1, delay, at)
}

/** I fuochi della Flame Sting: dopo 3 tick un fuoco a terra per 90 tick, poi si spegne. */
internal fun GameTick.tickFlares() {
    flares.removeAll { f ->
        f.ticks++
        val (x, y, z) = f.at
        if (f.ticks == FIELD_AFTER) {
            val id = world.add(MapItem(shape = FIELD, x = x, y = y, z = z, flags = ItemFlag.DISPOSABLE), onMap = true)
            world.setFast(id, world.inFastArea(x, y)) // (messo nell'area veloce, c'è subito: pop di ITEMCACH.C)
            f.field = id
        }
        if (f.ticks < FIELD_AFTER + FIELD_FOR) return@removeAll false
        f.field?.let { id ->
            endProcs(id) // (i suoi script se ne vanno con lui: destroy di ITEMCACH.C)
            world.remove(id)
        }
        effect(FIELD_OUT, 0, 9, 2, f.at)
        true
    }
}

/**
 * L'uso fa crescere forza (0), destrezza (1) e intelligenza (2) dell'Avatar: [n] punti verso il prossimo, che arriva a
 * 650 o, a caso (1 su 650 meno quelli), prima (accumulateDexterity di NPC.C).
 */
internal fun GameTick.grow(stat: Int, n: Int) {
    val s = stats[AVATAR] ?: return
    val value = listOf(s.str, s.dex, s.int)[stat]
    if (value >= STAT_MAX) return
    growth[stat] += n
    val acc = growth[stat]
    if (acc >= STAT_GROWTH || world.roll(STAT_GROWTH - acc) == 0) {
        growth[stat] = 0
        stats[AVATAR] = when (stat) {
            0 -> s.copy(str = s.str + 1)
            1 -> s.copy(dex = s.dex + 1)
            else -> s.copy(int = s.int + 1)
        }
    }
}

/** Il suono [sfx] da [item] (0 per nessuno). */
internal fun GameTick.sfx(sfx: Int, item: Int) {
    vm.events.addLast(UiEvent.Sfx(sfx, item, false))
}
