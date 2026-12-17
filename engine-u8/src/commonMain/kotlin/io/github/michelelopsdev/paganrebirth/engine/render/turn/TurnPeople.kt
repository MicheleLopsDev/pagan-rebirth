// Come person_frame di src/turnview.rs di PaganRebuild (scareglow23, GPL-3.0-or-later, attraverso il fork
// PaganRebuildIItalian), ma dal fotogramma che si vede: docs/32.
package io.github.michelelopsdev.paganrebirth.engine.render.turn

import io.github.michelelopsdev.paganrebirth.engine.data.AnimAction
import io.github.michelelopsdev.paganrebirth.engine.data.AnimDat
import io.github.michelelopsdev.paganrebirth.engine.data.AnimFrame

/**
 * Il fotogramma di una persona vista con la vista girata. Il riferimento lo prende dall'azione e dal passo che la
 * persona sta facendo; qui si cerca il fotogramma che si vede nelle animazioni della shape ([anim]), nella
 * direzione della persona, e si prende lo stesso passo della stessa azione nella direzione girata.
 */
class TurnPeople(private val anim: (Int, Int) -> AnimAction?) {
    private val found = HashMap<List<Int>, Pair<Int, Boolean>?>()

    /** Il fotogramma (e se specchiato) di [shape] che mostra [frame] guardando verso [dir], girato di [quarter]. */
    fun frame(shape: Int, frame: Int, flipped: Boolean, dir: Int, quarter: Int): Pair<Int, Boolean>? {
        if (quarter == 0) return null
        return found.getOrPut(listOf(shape, frame, if (flipped) 1 else 0, dir, quarter)) { search(shape, frame, flipped, dir, quarter) }
    }

    private fun search(shape: Int, frame: Int, flipped: Boolean, dir: Int, quarter: Int): Pair<Int, Boolean>? {
        val turned = Xform.turnDir(dir, quarter)
        for (action in 0 until AnimDat.ACTIONS) {
            val a = anim(shape, action) ?: continue
            val steps = a.frames.getOrNull(dir) ?: continue
            for ((step, f) in steps.withIndex()) {
                if (f.frame != frame || f.has(AnimFrame.FLIPPED) != flipped) continue
                val t = a.frames.getOrNull(turned)?.getOrNull(step) ?: continue
                return t.frame to t.has(AnimFrame.FLIPPED)
            }
        }
        return null
    }
}
