// Porting di draw_revealed_path di src/pathreveal.rs di PaganRebuild (scareglow23, GPL-3.0-or-later).
package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.PathReveal
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.PaintMarks
import io.github.michelelopsdev.paganrebirth.engine.render.Projection
import io.github.michelelopsdev.paganrebirth.engine.render.ScreenRect
import kotlin.math.abs

/**
 * Il disegno del sentiero invisibile mostrato (docs/39): il rombo di ogni mattonella mostrata, solo sui pixel di quello
 * che sta sotto e dietro di lei (la lava e i suoi bordi, non una cosa posata sopra o davanti), va verso la pietra scura
 * e il bordo verso un chiaro, per la forza della comparsa. Dai segni del disegno ([PaintMarks]); non girata.
 */
object PathShade {
    private val STONE = intArrayOf(70, 58, 50)
    private const val STONE_PART = 0.55f
    private val EDGE = intArrayOf(235, 205, 150)
    private const val EDGE_PART = 0.6f

    /** Colora le mattonelle mostrate della mappa di [game] nella vista [view]. Quanti pixel ha colorato. */
    fun draw(target: FrameBuffer, view: ScreenRect, marks: PaintMarks, game: GameTick): Int {
        val world = game.world
        val shown = game.revealedPath[world.map] ?: return 0
        val (w, h) = target.width to target.height
        if (marks.ids.size != w * h) return 0
        val hw = PathReveal.TILE / 4
        val hh = PathReveal.TILE / 8
        var count = 0
        for ((id, since) in shown) {
            val t = world.get(id) ?: continue
            val age = (game.tick - since).let { if (it < 0) PathReveal.FADE_TICKS else minOf(it, PathReveal.FADE_TICKS) }
            val fade = (age + 1f) / (PathReveal.FADE_TICKS + 1f)
            // Il rombo: il suo angolo (x, y) è davanti, il centro mezza mattonella dietro.
            val cx = Projection.screenX(t.x, t.y) - view.x
            val cy = Projection.screenY(t.x, t.y, t.z) - view.y - hh
            for (dy in -hh..hh) for (dx in -hw..hw) {
                val x = cx + dx
                val y = cy + dy
                if (x !in 0 until w || y !in 0 until h) continue
                val d = abs(dx).toFloat() / hw + abs(dy).toFloat() / hh // (0 in mezzo, 1 sul bordo)
                if (d > 1f) continue
                val at = y * w + x
                val mark = marks.ids[at]
                if (mark == 0) continue
                val b = world.entry(marks.items[mark - 1].index).bounds()
                val inFront = b.x0 >= t.x || b.y0 >= t.y
                if (b.z1 >= t.z || inFront) continue
                val edge = d > 1f - 2.5f / hh
                val col = if (edge) EDGE else STONE
                val a = (if (edge) EDGE_PART else STONE_PART) * fade
                val c = target.argb[at]
                fun mix(v: Int, to: Int) = (v * (1 - a) + to * a + 0.5f).toInt().coerceIn(0, 255)
                target.argb[at] = (c and 0xFF000000.toInt()) or (mix(c shr 16 and 0xFF, col[0]) shl 16) or
                    (mix(c shr 8 and 0xFF, col[1]) shl 8) or mix(c and 0xFF, col[2])
                count++
            }
        }
        return count
    }
}
