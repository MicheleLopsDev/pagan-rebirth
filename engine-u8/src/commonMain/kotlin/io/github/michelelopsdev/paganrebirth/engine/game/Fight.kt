// Porting di crates/u8engine/src/fight.rs del fork: per ora entrare in combattimento (join_fight, resume_fight) e chi
// è un bersaglio valido (fair_game); chi combatte da solo arriva nel blocco 2h-2.
package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeEvent
import io.github.michelelopsdev.paganrebirth.engine.world.Dmg
import io.github.michelelopsdev.paganrebirth.engine.world.facingBy

/** Il mutaforma (la sua shape). */
internal const val CHANGELING = 357

/** I demoni (ScummVM): come i non morti, non si fanno ingannare da chi si finge morto. */
private const val DEMON = 96

/** Cosa sta facendo chi combatte, tra un tick e l'altro. */
internal class Fighter(
    var dir: Int? = null,
    /** Lo script `cast` partito entrando in combattimento: non si combatte finché non ha finito. */
    var cast: Int? = null,
    /** È un mutaforma (la sua shape quando è entrato in combattimento). */
    val changeling: Boolean = false,
)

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

private fun GameTick.facingOf(id: Int): Int? = world.get(id)?.let { world.facingBy(it, true) ?: world.facingBy(it, false) }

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
