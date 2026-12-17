// Porting di crates/u8engine/src/peace.rs del fork (castGrantPeace di ERTHSPEL, GrantPeaceProcess di ScummVM).
package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.data.ActorAction
import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent
import io.github.michelelopsdev.paganrebirth.engine.world.Dmg
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.facingBy
import io.github.michelelopsdev.paganrebirth.engine.world.play
import io.github.michelelopsdev.paganrebirth.engine.world.searchArea
import io.github.michelelopsdev.paganrebirth.engine.world.startSprite

/** Il tipo del suo processo (quello di ScummVM), che gli script possono contare. */
private const val PROCESS = 0x21D
private const val UNDEAD_RANGE = 768

/** Il trono di Khumash-Gor (e quanto vicino conta), i suoi fantasmi, il loro bagliore; i tuoni. */
private const val THRONE = 289
private const val THRONE_RANGE = 2048
private const val GHOST = 411
private const val FLARE = 480
private const val FLARE_LAST = 9
private val THUNDER = intArrayOf(91, 94, 96)

/** Grant Peace mentre si lancia: [stage] 0 alza le mani, 1 lancia, 2 aspetta la scelta del giocatore. */
class GrantPeace(val pid: Int) {
    internal var stage = 0
    internal var wait = 0
}

/** Grant Peace: l'Avatar alza le mani e lancia (le mosse e la scelta vengono nei tick dopo). */
internal fun GameTick.castGrantPeace() {
    val pid = vm.spawnExternal(AVATAR, PROCESS)
    peace = GrantPeace(pid).also { it.wait = castAnim(ActorAction.CAST1) }
}

/** Una mossa dell'incantesimo verso dove guarda l'Avatar; quanti tick dura. */
private fun GameTick.castAnim(action: Int): Int {
    val dir = world.get(AVATAR)?.let { world.facingBy(it, true) ?: world.facingBy(it, false) } ?: 0
    return world.play(AVATAR, action, dir) ?: 1
}

/** Un tick di Grant Peace. */
internal fun GameTick.grantPeace() {
    val p = peace ?: return
    peace = null
    if (!vm.alive(p.pid)) return // (una mappa nuova finisce tutti i processi)
    if (p.wait > 0) {
        p.wait--
    } else if (p.stage == 0) {
        p.stage = 1
        p.wait = castAnim(ActorAction.CAST3)
    } else if (p.stage == 1) {
        castAnim(ActorAction.CAST2)
        val target = vm.callIntrinsic(0x00, ByteArray(0)) // TargetGump::target
        vm.waitOn(p.pid, target)
        p.stage = 2
    } else {
        val picked = vm.woken(p.pid)
        if (picked != null) {
            grantPeaceOn(picked)
            vm.finish(p.pid, 0)
            return
        }
    }
    peace = p
}

/**
 * Su [target]: un non morto fa riposare tutti i non morti entro 768, colpiti con la vita del bersaglio (vicino al trono
 * di Khumash-Gor i suoi fantasmi si accendono e il trono cambia); gli altri muoiono una volta su dieci. Un colpo porta
 * fulmine e tuono.
 */
private fun GameTick.grantPeaceOn(target: Int) {
    val t = stats[target]?.takeIf { target != AVATAR && isPerson(target) } ?: return
    val av = world.get(AVATAR) ?: return
    val kind = Dmg.MAGIC or Dmg.PIERCE or Dmg.FIRE
    var hit = false
    if (defenceType(target) and Dmg.UNDEAD != 0) {
        // (Intorno all'impronta dell'Avatar, come areaSearch di ScummVM con una cosa.)
        val b = world.index(AVATAR)?.let { world.entry(it).bounds() }
        val back = b?.let { (it.x1 - it.x0) to (it.y1 - it.y0) } ?: (0 to 0)
        fun near(r: Int) = world.searchArea(av.x, av.y, r, back, false)
        val throne = near(THRONE_RANGE).firstOrNull { world.get(it)?.shape == THRONE }
        for (id in near(UNDEAD_RANGE)) {
            val undead = isPerson(id) && defenceType(id) and Dmg.UNDEAD != 0
            if (id == AVATAR || !undead || stats[id]?.dead != false) continue
            receiveHit(id, AVATAR, dirTo(AVATAR, id), t.hp, kind)
            hit = true
            val g = world.get(id)?.takeIf { it.shape == GHOST }
            if (throne != null && g != null) {
                world.startSprite(0, FLARE, 0, FLARE_LAST, 1, 1, Triple(g.x, g.y, g.z))
                world.get(throne)?.let { world.set(throne, it.copy(frame = 1)) }
            }
        }
    } else if (!(t.dead || t.immortal || t.invincible) && world.roll(10) == 0) {
        receiveHit(target, AVATAR, dirTo(AVATAR, target), t.hp, kind)
        hit = true
    }
    if (hit) {
        vm.callIntrinsic(0xE1, ByteArray(0)) // lightningBolt
        vm.events.addLast(UiEvent.Sfx(THUNDER[world.roll(3)], AVATAR, false))
    }
}
