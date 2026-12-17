// Porting di Avatar::hold di crates/u8engine/src/avatar.rs e di weapon_overlay di crates/u8engine/src/equip.rs.
package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.data.ActorAction
import io.github.michelelopsdev.paganrebirth.engine.world.Overlay
import io.github.michelelopsdev.paganrebirth.engine.world.Slot
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.animFrame
import io.github.michelelopsdev.paganrebirth.engine.world.inCombat
import io.github.michelelopsdev.paganrebirth.engine.world.setOverlay
import io.github.michelelopsdev.paganrebirth.engine.world.worn

/** Le shape disegnate per impugnatura se weapons.json manca: MAZZA 241, SPADA 243, ASCIA 244, PUGNALE 245. */
private val HOLD_SHAPES = listOf(241, 243, 244, 245)

/**
 * L'arma impugnata disegnata sopra l'Avatar dove WPNOVLAY.DAT la mette per la posa (una volta per tick, dopo che si è
 * mosso). Solo in guardia, o mentre la ripone (DLITEM.C); non se il fotogramma l'ha messo uno script, né nelle azioni
 * senza arma in mano. Non tocca niente di quello che si confronta col fork: serve solo al disegno.
 */
internal fun GameTick.holdWeapon() {
    val a = avatar ?: return
    val table = overlays
    val (action, step) = a.pose
    val it = world.get(AVATAR)
    val posed = it?.let { av -> world.animFrame(av.shape, action, a.dir, step)?.takeIf { f -> f.first == av.frame } }
    val drawn = world.inCombat(AVATAR) || action == ActorAction.UNREADY_WEAPON
    if (table == null || posed == null || !drawn || !table.has(action)) {
        world.setOverlay(AVATAR, null)
        return
    }
    val flip = posed.second
    val o = world.worn(AVATAR, Slot.WEAPON)?.let { w -> world.get(w) }?.let { w -> weapon(w.shape) }?.let { w ->
        val shape = holdShapes.getOrNull(w.hold) ?: HOLD_SHAPES.getOrNull(w.hold) ?: return@let null
        val f = table.get(action, w.hold, a.dir, step) ?: return@let null
        Overlay(shape, f.frame, if (flip) -f.dx else f.dx, f.dy, flip)
    }
    world.setOverlay(AVATAR, o)
}
