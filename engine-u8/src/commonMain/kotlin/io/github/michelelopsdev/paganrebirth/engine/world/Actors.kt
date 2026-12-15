// Porting di facing di crates/u8engine/src/world/actors.rs e facing_by di avatar.rs. Le azioni dei personaggi sono
// in Acting.kt.
package io.github.michelelopsdev.paganrebirth.engine.world

import io.github.michelelopsdev.paganrebirth.engine.data.ActorAction
import io.github.michelelopsdev.paganrebirth.engine.data.AnimFrame
import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem

/** Le azioni in cui si cerca la direzione di un fotogramma, nell'ordine del fork. */
private val FACING_ACTIONS = listOf(ActorAction.STAND, ActorAction.WALK, ActorAction.RUN, ActorAction.COMBAT_STAND, ActorAction.TALK)

/** La direzione (0-7) in cui il fotogramma di [item] lo mostra; con [exact] anche lo specchiato deve essere uguale. */
fun World.facingBy(item: MapItem, exact: Boolean): Int? {
    val flip = item.flags and ItemFlag.FLIPPED != 0
    return FACING_ACTIONS.firstNotNullOfOrNull { act ->
        shapes.anim(item.shape, act)?.frames?.indexOfFirst { d ->
            d.any { f -> f.frame == item.frame && (!exact || f.has(AnimFrame.FLIPPED) == flip) }
        }?.takeIf { it >= 0 }
    }
}

/**
 * Dove guarda [id]: come lo mostra il suo fotogramma o (un fotogramma che non è di camminata o di riposo, come quello
 * di un incantesimo) la direzione dell'ultima azione, come la tiene l'originale.
 */
fun World.facing(id: Int): Int? {
    val it = get(id) ?: return null
    return facingBy(it, true) ?: lastDir(id) ?: facingBy(it, false)
}
