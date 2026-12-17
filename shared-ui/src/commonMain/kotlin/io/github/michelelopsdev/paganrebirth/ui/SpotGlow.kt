// Porting di draw_puzzle_spots di src/puzzles.rs di PaganRebuild (scareglow23, GPL-3.0-or-later).
package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.glowingSpots
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.PaintMarks
import io.github.michelelopsdev.paganrebirth.engine.render.Projection
import io.github.michelelopsdev.paganrebirth.engine.render.ScreenRect
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Il bagliore dei punti dei rompicapi (docs/40): un cerchio d'oro che respira piano (due secondi), solo sui pixel del
 * punto stesso (dai segni del disegno), così non brilla attraverso i muri. Non girata.
 */
object SpotGlow {
    private const val RADIUS = 9
    private val GOLD = intArrayOf(255, 215, 120)

    /** Fa brillare i punti di [game] che brillano ora. Quanti pixel ha toccato. */
    fun draw(target: FrameBuffer, view: ScreenRect, marks: PaintMarks, game: GameTick, idOf: (Int) -> Int): Int {
        val (w, h) = target.width to target.height
        if (marks.ids.size != w * h) return 0
        var count = 0
        for ((id, s) in game.glowingSpots()) {
            val me = marks.items.indexOfFirst { idOf(it.index) == id } + 1
            if (me == 0) continue
            val gx = s.x + s.glow.first
            val gy = s.y + s.glow.second
            val cx = Projection.screenX(gx, gy) - view.x
            val cy = Projection.screenY(gx, gy, s.z + s.glow.third) - view.y
            val strength = 0.45f + 0.35f * sin((game.tick % 60) / 60f * 2 * PI.toFloat())
            for (dy in -RADIUS..RADIUS) for (dx in -RADIUS..RADIUS) {
                val x = cx + dx
                val y = cy + dy
                if (x !in 0 until w || y !in 0 until h) continue
                val r = sqrt((dx * dx + dy * dy).toFloat()) / RADIUS
                val at = y * w + x
                if (r > 1f || marks.ids[at] != me) continue
                val a = strength * (1 - r * r)
                val c = target.argb[at]
                fun mix(v: Int, to: Int) = (v * (1 - a) + to * a + 0.5f).toInt().coerceIn(0, 255)
                target.argb[at] = (c and 0xFF000000.toInt()) or (mix(c shr 16 and 0xFF, GOLD[0]) shl 16) or
                    (mix(c shr 8 and 0xFF, GOLD[1]) shl 8) or mix(c and 0xFF, GOLD[2])
                count++
            }
        }
        return count
    }
}
