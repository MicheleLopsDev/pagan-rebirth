// I comandi moderni della finestra del gioco (docs/48, docs/49, docs/50, docs/51): il clic che usa o cammina, il
// sinistro tenuto, scorrere, usare e prendere le cose, i tasti delle pozioni. Usciti da WorldView.kt (docs/52) come
// funzioni di estensione: chi le chiama scrive come prima, lo stato resta in WorldView.
package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.text.Translation
import io.github.michelelopsdev.paganrebirth.engine.game.Aim
import io.github.michelelopsdev.paganrebirth.engine.game.Extra
import io.github.michelelopsdev.paganrebirth.engine.game.mayOrder
import io.github.michelelopsdev.paganrebirth.engine.game.takeThing
import io.github.michelelopsdev.paganrebirth.engine.game.useThing
import io.github.michelelopsdev.paganrebirth.engine.game.inReach
import io.github.michelelopsdev.paganrebirth.engine.game.cancelOrder
import io.github.michelelopsdev.paganrebirth.engine.game.usable
import io.github.michelelopsdev.paganrebirth.engine.game.orderWalk
import io.github.michelelopsdev.paganrebirth.engine.game.orderUse
import io.github.michelelopsdev.paganrebirth.engine.game.orderFight
import io.github.michelelopsdev.paganrebirth.engine.game.fightRelease
import io.github.michelelopsdev.paganrebirth.engine.game.attackable
import io.github.michelelopsdev.paganrebirth.engine.game.nearestFoe
import io.github.michelelopsdev.paganrebirth.engine.world.Point
import io.github.michelelopsdev.paganrebirth.engine.game.WorldAt
import io.github.michelelopsdev.paganrebirth.engine.game.applyExtra
import io.github.michelelopsdev.paganrebirth.engine.game.backpack
import io.github.michelelopsdev.paganrebirth.engine.game.extra
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.fadeIn
import io.github.michelelopsdev.paganrebirth.engine.game.foesOfAvatar
import io.github.michelelopsdev.paganrebirth.engine.game.glowingSpots
import io.github.michelelopsdev.paganrebirth.engine.game.noteworthy
import io.github.michelelopsdev.paganrebirth.engine.game.puzzleSpot
import io.github.michelelopsdev.paganrebirth.engine.usecode.lookName
import io.github.michelelopsdev.paganrebirth.engine.game.canPickUp
import io.github.michelelopsdev.paganrebirth.engine.world.Monsters
import io.github.michelelopsdev.paganrebirth.engine.light.Sun
import io.github.michelelopsdev.paganrebirth.engine.light.FigureShadows
import io.github.michelelopsdev.paganrebirth.engine.light.LightFinder
import io.github.michelelopsdev.paganrebirth.engine.light.Lighting
import io.github.michelelopsdev.paganrebirth.engine.light.Look
import io.github.michelelopsdev.paganrebirth.engine.render.PaintMarks
import io.github.michelelopsdev.paganrebirth.engine.light.Sky
import io.github.michelelopsdev.paganrebirth.engine.light.SkyWatch
import io.github.michelelopsdev.paganrebirth.engine.light.Walls
import io.github.michelelopsdev.paganrebirth.engine.render.Camera
import io.github.michelelopsdev.paganrebirth.engine.render.FadePainter
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.GameFont
import io.github.michelelopsdev.paganrebirth.engine.render.MapScene
import io.github.michelelopsdev.paganrebirth.engine.render.Outfit
import io.github.michelelopsdev.paganrebirth.engine.render.Picker
import io.github.michelelopsdev.paganrebirth.engine.render.Projection
import io.github.michelelopsdev.paganrebirth.engine.render.ScreenRect
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteSheet
import io.github.michelelopsdev.paganrebirth.engine.render.WorldPainter
import io.github.michelelopsdev.paganrebirth.engine.render.turn.TurnPeople
import io.github.michelelopsdev.paganrebirth.engine.render.turn.TurnRenderer
import io.github.michelelopsdev.paganrebirth.engine.render.turn.TurnView
import io.github.michelelopsdev.paganrebirth.engine.render.turn.Xform
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.inCombat
import io.github.michelelopsdev.paganrebirth.engine.world.overlay
import io.github.michelelopsdev.paganrebirth.engine.world.container
import io.github.michelelopsdev.paganrebirth.engine.world.contents
import io.github.michelelopsdev.paganrebirth.engine.world.holds
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import io.github.michelelopsdev.paganrebirth.engine.world.root
import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.render.SceneItem
import io.github.michelelopsdev.paganrebirth.engine.world.facing
import kotlin.math.abs
import kotlin.math.floor
import kotlin.time.TimeSource

/** I comandi moderni sono accesi e si guida l'Avatar (docs/48). */
internal val WorldView.modern: Boolean get() = options.modernControls && guiding

/** Con i comandi moderni si combatte a clic (docs/50). */
internal val WorldView.clickFights: Boolean get() = modern && options.clickFight

/**
 * Un clic sul mondo con i comandi moderni: una cosa che si usa si usa (l'Avatar ci va prima se è lontana); con
 * "clic per camminare" su una cosa che non si usa, o a terra, l'Avatar cammina lì; se no si usa comunque.
 */
internal fun WorldView.modernClick(live: GameSession, bx: Int, by: Int, id: Int?) {
    val game = live.game ?: return
    if (live.overlay.blocking) return
    if (id != null && clickFights && game.attackable(id)) {
        // (docs/50: un nemico si attacca. Il clic arriva a tasto già lasciato: ci va e dà un colpo; poi, in guardia,
        // tenere premuto continua a colpire.)
        if (game.orderFight(id)) game.fightRelease()
        return
    }
    if (id != null && game.usable(id)) {
        game.orderUse(id)
        return
    }
    if (options.clickWalk && worldFree && !fighting) {
        val at = aimPoint(bx, by)
        if (at != null && game.orderWalk(at.at)) return
    }
    if (id != null) game.orderUse(id)
}

/** Le cose dei contenitori aperti (non la finestra dell'Avatar), in ordine di finestra. */
internal fun WorldView.windowThings(live: GameSession): List<Int> =
    live.windows?.items().orEmpty().filter { it != AVATAR }.flatMap { live.world.contents(it) }

/** Y / X, o le azioni del pad: la cosa prima o dopo, nelle finestre aperte se ce ne sono, se no nel mondo. True se valeva. */
fun WorldView.pickThing(step: Int): Boolean {
    if (!options.modernControls || !options.pickThings) return false
    val live = liveSession()?.takeIf { guiding && (worldFree || it.targeting != null) } ?: return false
    val game = live.game ?: return false
    val inWindows = windowThings(live)
    if (inWindows.isNotEmpty() && live.targeting == null) return thingPicker.pickInWindows(step, inWindows) != null || true
    val me = live.world.get(AVATAR) ?: return false
    val ax = Projection.screenX(me.x, me.y)
    val ay = Projection.screenY(me.x, me.y, me.z)
    fun angle(id: Int): Float {
        val it = live.world.get(id) ?: return 0f
        val a = kotlin.math.atan2((Projection.screenX(it.x, it.y) - ax).toFloat(), -2f * (Projection.screenY(it.x, it.y, it.z) - ay))
        return if (a < 0) a + 2 * kotlin.math.PI.toFloat() else a
    }
    thingPicker.pick(step, game.inReach(true), ::angle, me.x to me.y)
    pickStands = me.x to me.y
    return true
}

/** E, o l'azione del pad: usa la cosa scelta, o la più vicina; chiedendo un bersaglio risponde con quella scelta. */
fun WorldView.useThing(): Boolean {
    if (!options.modernControls) return false
    val live = liveSession()?.takeIf { guiding } ?: return false
    val game = live.game ?: return false
    if (live.targeting != null) {
        val id = thingPicker.picked ?: return false
        thingPicker.clear()
        live.endTargeting(id)
        return true
    }
    if (!worldFree || live.overlay.blocking || !game.mayOrder()) return false
    val picked = thingPicker.picked
    val id = when {
        picked != null && thingPicker.inWindow -> picked
        picked != null && picked in game.inReach(true) -> picked.also { thingPicker.clear() }
        else -> game.inReach(false).firstOrNull()
    } ?: return false
    game.useThing(id)?.let { notice = it }
    return true
}

/** P, o l'azione del pad: la cosa scelta nello zaino, o dallo zaino all'altro contenitore aperto. */
fun WorldView.takeThing(): Boolean {
    if (!options.modernControls) return false
    val live = liveSession()?.takeIf { guiding && worldFree } ?: return false
    val game = live.game ?: return false
    if (thingPicker.picked == null) {
        val (bx, by) = controls.pointerAt ?: return false
        val hit = live.windowHit(bx, by)
        when (hit) {
            is GumpWindows.Hit.Item -> {
                if (hit.id in windowThings(live)) {
                    thingPicker.selectPointer(hit.id, inWindow = true)
                }
            }
            null -> {
                if (!minimap.contains(bx, by)) {
                    val mapId = mapThingAt(bx, by)?.let { hiddenUnder(bx, by, it) }
                    if (mapId != null && mapId in game.inReach(true)) {
                        thingPicker.selectPointer(mapId, inWindow = false)
                    }
                }
            }
            else -> Unit
        }
    }
    val id = thingPicker.picked ?: return false
    val other = live.windows?.items().orEmpty().lastOrNull { it != AVATAR && live.world.root(it) != AVATAR }
    game.takeThing(id, other)?.let { notice = it }
    if (!thingPicker.inWindow) thingPicker.clear()
    return true
}

/**
 * I tasti 1-5 con l'inventario migliore (docs/51): beve una pozione del colore [n] (gialla, rossa, arancione, viola,
 * nera) fra quelle che porta l'Avatar. True se ce n'era una.
 */
fun WorldView.quickPotion(n: Int): Boolean {
    if (!options.betterInventory) return false
    val live = liveSession()?.takeIf { guiding && worldFree && !it.overlay.blocking } ?: return false
    val frame = BackpackGrid.QUICK_FRAMES.getOrNull(n) ?: return false
    val w = live.world
    fun find(c: Int): Int? {
        for (id in w.contents(c)) {
            val it = w.get(id) ?: continue
            if (it.shape == BackpackGrid.POTION && it.frame == frame) return id
            if (w.holds(id)) find(id)?.let { found -> return found }
        }
        return null
    }
    val id = find(AVATAR) ?: return false
    live.use(id)
    return true
}

/** La scelta nel mondo si perde quando l'Avatar si sposta e la cosa non è più a portata; nelle finestre, se non c'è più. */
internal fun WorldView.keepPicked(live: GameSession) {
    val picked = thingPicker.picked ?: return
    if (!options.modernControls || !options.pickThings) return thingPicker.clear()
    if (thingPicker.inWindow) return thingPicker.keep(windowThings(live))
    val me = live.world.get(AVATAR) ?: return
    if (pickStands == me.x to me.y && live.world.get(picked) != null) return
    pickStands = me.x to me.y
    live.game?.let { thingPicker.keep(it.inReach(true)) }
}

/** Il sinistro è stato premuto sul mondo (non sulle finestre, non in guardia). */
fun WorldView.leftPress() {
    leftSince = if (modern && (touch || options.clickWalk && options.holdWalk) && worldFree && !fighting) nowMs() else null
}

/**
 * Guarda la cosa sotto il punto ([bx], [by]) del buffer, in una finestra o sulla mappa; con [onlyUsable] sulla mappa
 * solo una cosa che si usa (una persona, una porta, una cosa da prendere: il dito tenuto altrove fa seguire). True se ha guardato.
 */
internal fun WorldView.lookAt(live: GameSession, bx: Int, by: Int, onlyUsable: Boolean): Boolean {
    when (val w = live.windowHit(bx, by)) {
        is GumpWindows.Hit.Item -> live.look(w.id)
        null -> {
            if (minimap.contains(bx, by)) return false
            val id = mapThingAt(bx, by) ?: return false
            if (onlyUsable && live.game?.usable(id) != true) return false
            live.look(hiddenUnder(bx, by, id))
        }
        else -> return false
    }
    return true
}

/** Lo stick virtuale (docs/58), [s] come uno stick del pad: l'Avatar cammina, o corre verso il bordo; fermo, si ferma. */
fun WorldView.touchStick(s: Stick) {
    controls.touchWalk = stickWalk(s.takeIf { it.tilt >= TOUCH_DEAD } ?: Stick.STILL)?.takeIf { guiding && worldFree }
}

/** Sotto questa inclinazione lo stick virtuale è fermo (il pollice trema). */
private const val TOUCH_DEAD = 0.15f

/** Tenuto abbastanza su un posto senza cose da usare: l'Avatar segue il puntatore finché si lascia. */
internal fun WorldView.checkHold() {
    val since = leftSince ?: return
    if (following || nowMs() - since < WorldView.HOLD_MS || carried != null || grabbed != null) return
    val live = liveSession() ?: return
    val (bx, by) = controls.pointerAt ?: return
    if (touch && lookAt(live, bx, by, onlyUsable = true)) {
        // (Sul telefono il dito tenuto su una cosa la guarda, docs/58; lasciarlo non è un tocco.)
        leftSince = null
        swallowClick = true
        return
    }
    if (!options.clickWalk || !options.holdWalk) return
    if (live.windowHit(bx, by) != null || minimap.contains(bx, by)) return
    val id = mapThingAt(bx, by)
    if (id != null && live.game?.usable(id) == true) return
    live.game?.cancelOrder()
    following = true
    controls.moveButton = true
}
