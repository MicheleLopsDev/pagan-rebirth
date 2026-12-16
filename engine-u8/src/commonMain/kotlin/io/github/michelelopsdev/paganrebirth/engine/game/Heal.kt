// Porting di crates/u8engine/src/heal.rs del fork (HealProcess di ScummVM).
package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR

/** Tick tra un punto di vita e l'altro (un minuto vero); il mana a metà. */
internal const val HEAL_TICKS = 1800
internal const val MANA_AT = 900
internal const val HUNGER_MAX = 200

/** La cura lenta dell'Avatar: i tick verso il prossimo punto di vita e la fame (0-200). */
class Recovery(ticks: Int = 0, hunger: Int = 0) {
    var ticks = ticks.coerceIn(0, HEAL_TICKS)
        internal set
    var hunger = hunger.coerceIn(0, HUNGER_MAX)
        internal set
}

/**
 * Un tick della cura dell'Avatar: un punto di vita al minuto e uno di mana a metà minuto, fino al massimo; ogni minuto
 * la fame sale di uno (fino a 200).
 */
internal fun GameTick.heal() {
    if (avatarDead) return
    val r = recovery
    r.ticks++
    var s = stats[AVATAR] ?: return
    if (r.ticks == MANA_AT && s.mana < s.maxMana()) s = s.copy(mana = s.mana + 1)
    if (r.ticks >= HEAL_TICKS) {
        r.ticks = 0
        if (s.hp < s.maxHp()) s = s.copy(hp = s.hp + 1)
        r.hunger = minOf(r.hunger + 1, HUNGER_MAX)
    }
    stats[AVATAR] = s
}

/** L'Avatar mangia [food]: la fame scende di tanto (finché ce n'è) e la vita sale di un quarto di quello, fino al massimo. */
internal fun GameTick.feed(food: Int) {
    val r = recovery
    val eaten = minOf(food, r.hunger)
    val old = r.hunger
    r.hunger -= eaten
    val gain = old / 4 - r.hunger / 4
    val s = stats[AVATAR]?.takeIf { !it.dead } ?: return
    stats[AVATAR] = s.copy(hp = minOf(s.hp + gain, maxOf(s.maxHp(), s.hp)))
}
