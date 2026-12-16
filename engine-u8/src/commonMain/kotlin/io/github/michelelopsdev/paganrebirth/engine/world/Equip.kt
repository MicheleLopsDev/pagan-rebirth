// Porting della parte di crates/u8engine/src/equip.rs che serve agli script: pesi, posto nei contenitori, cose indossate.
// Anche quanto difendono le armature (per la paperdoll); armi e colpi arrivano con il combattimento.
package io.github.michelelopsdev.paganrebirth.engine.world

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFamily

/** Dove si indossa una cosa (il tipo di TYPEFLAG, byte 2) e dove si vede nella finestra della bambola. */
enum class Slot(val code: Int, val spot: Pair<Int, Int>) {
    SHIELD(1, 24 to 60),
    ARMS(2, 36 to 50),
    HEAD(3, 40 to 26),
    BODY(4, 40 to 63),
    LEGS(5, 40 to 92),
    WEAPON(6, 16 to 18);

    companion object {
        fun of(equip: Int): Slot? = entries.firstOrNull { it.code == equip }
    }
}

object Equip {
    /** Lo zaino (l'unica borsa che si indossa). */
    const val BACKPACK = 529

    /** I portachiavi: quello che c'è sopra non pesa. */
    const val KEYRING = 79

    /** Dove salva l'originale uno zaino indossato. */
    val BACKPACK_SPOT = 40 to 63

    /** Quanto porta chi ha questa forza, in decimi: quattro volte la forza nel gioco aggiornato. */
    fun maxWeight(strength: Int) = 40 * strength
}

/** In quale posto si indossa la shape, se si indossa. */
fun World.slotOf(shape: Int): Slot? = Slot.of(shapes.typeFlags[shape].equip)

/** Cosa indossa [who] in [slot]. */
fun World.worn(who: Int, slot: Slot): Int? = contents(who).firstOrNull { id ->
    get(id)?.let { it.flags and ItemFlag.EQUIPPED != 0 && slotOf(it.shape) == slot } == true
}

/**
 * Il peso di una cosa con tutto quello che ha dentro, in decimi: byte 6 di TYPEFLAG per 10; monete e altre quantità
 * pesano tanto ogni cento (arrotondato in su), i reagenti ogni dieci.
 */
fun World.weight(id: Int): Int {
    val it = get(id) ?: return 0
    val info = shapes.typeFlags[it.shape]
    val own = when (info.family) {
        ShapeFamily.QUANTITY -> ceilDiv(info.weight * it.quality, 10)
        ShapeFamily.REAGENT -> info.weight * it.quality
        else -> info.weight * 10
    }
    if (it.shape == Equip.KEYRING) return own
    return own + contents(id).sumOf { weight(it) }
}

/** Il posto che occupa una cosa in un contenitore (getVolume di ScummVM): byte 7, quantità e reagenti in proporzione. */
fun World.volume(it: MapItem): Int {
    if (it.flags and ItemFlag.INVISIBLE != 0) return 0
    val info = shapes.typeFlags[it.shape]
    return when (info.family) {
        ShapeFamily.QUANTITY -> ceilDiv(it.quality * info.volume, 100)
        ShapeFamily.REAGENT -> ceilDiv(it.quality * info.volume, 10)
        ShapeFamily.CONTAINER -> maxOf(info.volume, 1)
        else -> info.volume
    }
}

/** Il posto dentro un contenitore (byte 7; 0 vuol dire 32). */
fun World.capacity(it: MapItem): Int = shapes.typeFlags[it.shape].volume.takeIf { it != 0 } ?: 32

/**
 * [id] può andare in [into] (CanAddItem di ScummVM)? Null se sì, se no il motivo. Mai un personaggio, né una borsa
 * dentro sé stessa; sull'Avatar solo cose da indossare e uno zaino. Con [check] (legalMoveToContainer degli script)
 * deve anche starci ([hasRoom]) e, se va tra le cose dell'Avatar, non pesare più di quanto porta con [strength].
 */
fun World.canAdd(id: Int, into: Int, check: Boolean, strength: Int): String? {
    if (container(id) == into) return null
    if (id < 256 || id == into || isInside(into, id)) return "It won't go in there."
    if (into == World.AVATAR && !slotFree(World.AVATAR, id)) return "You can't wear that."
    if (!check) return null
    hasRoom(id, into, false)?.let { return it }
    if (root(into) == World.AVATAR && root(id) != World.AVATAR) {
        val carried = contents(World.AVATAR).sumOf { weight(it) }
        if (carried + weight(id) > Equip.maxWeight(strength)) return "That's too heavy."
    }
    return null
}

/**
 * C'è posto in [into] per [id] (can_hold di CONTAIN.C)? Null se sì. Quello che è già dentro, a qualunque profondità,
 * c'è sempre; se no il posto meno quello occupato deve bastare per [roomTaken]. Una borsa morbida (senza posto suo in
 * TYPEFLAG) dentro qualcos'altro ha bisogno di posto anche lì, e così via fino a un personaggio. [drag]: il
 * trascinamento del giocatore, che il DOS chiede per la copia trasparente (conta solo quello che ha dentro).
 */
fun World.hasRoom(id: Int, into: Int, drag: Boolean): String? {
    val inside = if (drag) container(id) == into else isInside(id, into)
    if (into < 256 || inside) return null
    val it = get(id) ?: return "It's gone."
    val c = get(into) ?: return "It's gone."
    val family = shapes.typeFlags[it.shape].family
    val pile = it.quality > 1 && (family == ShapeFamily.QUANTITY || family == ShapeFamily.REAGENT)
    val roomy = roomyBags && holds(id)
    val need = if (drag && !pile && !roomy) usedRoom(id) else roomTaken(id)
    if (usedRoom(into) + need > capacity(c)) return "There's no room for that."
    val up = container(into)
    return if (up != null && shapes.typeFlags[c.shape].volume == 0) hasRoom(id, up, drag) else null
}

/** Quanto posto del contenitore [c] occupa il suo contenuto. */
fun World.usedRoom(c: Int): Int = contents(c).sumOf { roomTaken(it) }

/** Il posto che prende [id] in un contenitore: la sua misura o quello che ha dentro, il più grande (getTotalContentsVolume). */
fun World.roomTaken(id: Int): Int {
    val inside = usedRoom(id)
    return if (roomyBags && holds(id)) maxOf(inside, 1) else maxOf(get(id)?.let { volume(it) } ?: 0, inside)
}

/** [who] potrebbe indossare [id] (setEquip di ScummVM)? Una cosa da indossare o uno zaino, senza un'altra dello stesso tipo addosso. */
fun World.slotFree(who: Int, id: Int): Boolean {
    val it = get(id) ?: return false
    fun kind(shape: Int) = shapes.typeFlags[shape].equip to (shape == Equip.BACKPACK)
    val (equip, pack) = kind(it.shape)
    if (equip == 0 && !pack) return false
    return contents(who).filter { it != id }.mapNotNull { get(it) }.map { kind(it.shape) }
        .all { (e, p) -> e != equip && !(p && pack) }
}

/** [id] tiene cose (una borsa, un baule)? */
fun World.holds(id: Int): Boolean = get(id)?.let { shapes.typeFlags[it.shape].family == ShapeFamily.CONTAINER } == true

/** La z di una cosa indossata come la salvano i DOS: il suo posto (scudo 0 ... arma 5), lo zaino 6. */
fun World.wornZ(shape: Int): Int = slotOf(shape)?.let { it.code - 1 } ?: 6

private fun ceilDiv(a: Int, b: Int) = (a + b - 1) / b

/**
 * Quanto difende un pezzo d'armatura (la tabella di ScummVM, armour_value del fork): per tipo, che è il fotogramma
 * diviso 2; un tipo oltre la tabella vale come l'ultimo, le cose che non sono armature 0.
 */
fun armourValue(shape: Int, frame: Int): Int {
    val byKind = when (shape) {
        523 -> intArrayOf(4, 3, 2) // corazza, cotta di maglia, cuoio bollito
        530 -> intArrayOf(2, 2, 1, 3) // bracciali: due tipi a 2, cuoio 1, guanti di piastre 3
        531 -> intArrayOf(4, 2, 2, 3, 3) // elmi
        532 -> intArrayOf(2, 3) // gambali di cuoio, di piastre
        539 -> intArrayOf(4, 3) // scudo grande, piccolo
        823 -> intArrayOf(1) // vestiti
        841 -> intArrayOf(8) // armatura magica (versione 2.13)
        64 -> intArrayOf(6) // armatura d'argento magica
        842, 843 -> intArrayOf(5) // scudo e elmo magici
        844, 845 -> intArrayOf(4) // bracciali e gambali magici
        else -> return 0
    }
    return byKind.getOrElse(frame / 2) { byKind.last() }
}

/** La difesa di [who]: le armature indossate, più quanto difende l'arma impugnata ([weaponArmour], dalla tabella di U8.EXE). */
fun World.armourClass(who: Int, weaponArmour: (Int) -> Int): Int = contents(who).mapNotNull { get(it) }
    .filter { it.flags and ItemFlag.EQUIPPED != 0 }
    .sumOf {
        when (slotOf(it.shape)) {
            Slot.WEAPON -> weaponArmour(it.shape)
            null -> 0
            else -> armourValue(it.shape, it.frame)
        }
    }

/** Quanto aggiunge a un calcio quello che si porta alle gambe (la tabella di ScummVM: i gambali magici). */
fun kickBonus(shape: Int): Int = if (shape == 845) 3 else 0

/** Contro che tipi di danno protegge un pezzo d'armatura ([Dmg]): lo scudo magico, il fuoco. */
fun armourDefence(shape: Int): Int = if (shape == 842) Dmg.FIRE else 0
