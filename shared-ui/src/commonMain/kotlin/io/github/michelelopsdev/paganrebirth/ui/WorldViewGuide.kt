// La mappa con guida (docs/54): le funzioni di WorldView per la mappa grande e i segni della strada a terra.
package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.game.Guide
import io.github.michelelopsdev.paganrebirth.engine.game.guideSearch
import io.github.michelelopsdev.paganrebirth.engine.game.guideStep
import io.github.michelelopsdev.paganrebirth.engine.game.GUIDE_FIRST_BUDGET
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.Projection
import io.github.michelelopsdev.paganrebirth.engine.render.ScreenRect
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import kotlin.math.PI
import kotlin.math.sin

/** Quanti segni si vedono davanti all'Avatar, e ogni quanti punti della strada uno. */
private const val MARKS_AHEAD = 16
private const val MARK_EVERY = 1

/** O, o l'azione del pad: apre la mappa grande (o la chiude, se è aperta). True se è cambiato qualcosa. */
fun WorldView.toggleWorldMap(): Boolean {
    if (worldMap != null) return closeWorldMap()
    if (!options.mapGuide) return false
    val live = liveSession()?.takeIf { guiding && worldFree } ?: return false
    val av = live.world.get(AVATAR)?.takeIf { !live.world.isVoid(AVATAR) } ?: return false
    controls.release() // (l'Avatar si ferma: il gioco è fermo finché la mappa è aperta)
    worldMap = WorldMap(::font, av.x to av.y, live.world.map)
    return true
}

fun WorldView.closeWorldMap(): Boolean {
    worldMap ?: return false
    worldMap = null
    return true
}

/** Un clic sulla mappa grande in ([bx], [by]) del buffer: sceglie dove andare (o smette di guidare). */
fun WorldView.worldMapClick(bx: Int, by: Int) {
    val m = worldMap ?: return
    val live = liveSession() ?: return
    when (val c = m.click(bx, by, live.italian)) {
        WorldMap.Choice.Stop -> guide = null
        is WorldMap.Choice.Go -> {
            val g = Guide(live.world.map, c.x, c.y, c.name)
            live.game?.guideSearch(g, GUIDE_FIRST_BUDGET)
            guide = g
        }
        null -> Unit
    }
}

/** Disegna la mappa grande sopra il mondo. */
internal fun WorldView.drawWorldMap(target: FrameBuffer, m: WorldMap, angle: Float) {
    val live = liveSession() ?: return
    val g = guide?.takeIf { it.map == live.world.map }
    m.draw(target, live.world, ::sheet, angle, cutaway, g?.way.orEmpty(), g?.let { it.x to it.y }, live.italian)
}

/** A ogni aggiornamento del gioco: la guida segue l'Avatar; arrivato lo dice e finisce. */
internal fun WorldView.stepGuide(live: GameSession) {
    val g = guide ?: return
    if (!options.mapGuide) {
        guide = null
        return
    }
    val game = live.game ?: return
    if (game.guideStep(g)) {
        notice = (if (live.italian) "Sei arrivato: " else "You have arrived: ") + g.name
        guide = null
    }
}

/**
 * I segni della strada a terra, davanti all'Avatar: rombi gialli che pulsano piano, sopra tutto (anche dietro un muro).
 * [toScreen] porta un punto del mondo nel buffer (con la vista girata, la sua).
 */
internal fun WorldView.drawGuideMarks(target: FrameBuffer, live: GameSession, toScreen: (Int, Int, Int) -> Pair<Int, Int>?) {
    val g = guide?.takeIf { it.map == live.world.map && options.mapGuide } ?: return
    val tick = live.game?.tick ?: 0
    val strength = 0.75f + 0.25f * sin((tick % 45) / 45f * 2 * PI.toFloat())
    // (Non il primo punto, sotto i piedi dell'Avatar.)
    for ((i, p) in g.way.drop(1).take(MARKS_AHEAD * MARK_EVERY).withIndex()) {
        if (i % MARK_EVERY != 0) continue
        val (x, y) = toScreen(p.x, p.y, p.z) ?: continue
        diamond(target, x, y, strength)
    }
    // (Il posto, se si vede: un rombo rosso più grande.)
    if (g.complete) toScreen(g.x, g.y, g.way.lastOrNull()?.z ?: 0)?.let { (x, y) -> diamond(target, x, y, 1f, WorldMap.TARGET, 4) }
}

/** Il punto del buffer di un punto del mondo, con la vista di sempre ([view]). */
internal fun screenOf(view: ScreenRect, x: Int, y: Int, z: Int): Pair<Int, Int> =
    Projection.screenX(x, y) - view.x to Projection.screenY(x, y, z) - view.y

private fun diamond(target: FrameBuffer, cx: Int, cy: Int, strength: Float, colour: Int = WorldMap.WAY, r: Int = 3) {
    for (dy in -r..r) for (dx in -2 * r..2 * r) {
        if (abs2(dx) / 2 + abs2(dy) > r) continue
        val x = cx + dx
        val y = cy + dy
        if (x !in 0 until target.width || y !in 0 until target.height) continue
        val edge = abs2(dx) / 2 + abs2(dy) == r
        val a = if (edge) strength else strength * 0.7f
        val at = y * target.width + x
        val c = target.argb[at]
        fun mix(v: Int, to: Int) = (v * (1 - a) + to * a + 0.5f).toInt().coerceIn(0, 255)
        target.argb[at] = (0xFF shl 24) or (mix(c shr 16 and 0xFF, colour shr 16 and 0xFF) shl 16) or
            (mix(c shr 8 and 0xFF, colour shr 8 and 0xFF) shl 8) or mix(c and 0xFF, colour and 0xFF)
    }
}

private fun abs2(v: Int) = if (v < 0) -v else v
