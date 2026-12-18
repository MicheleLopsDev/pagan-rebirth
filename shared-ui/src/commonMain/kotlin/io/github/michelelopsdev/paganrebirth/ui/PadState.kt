package io.github.michelelopsdev.paganrebirth.ui

import kotlin.math.abs

/**
 * I pad che arrivano a eventi (Android, docs/60): per ogni pad i tasti giù e gli assi, scritti da chi riceve gli eventi;
 * [poll] dà le differenze dall'ultima volta come [GlfwPads] sul PC. Eventi e [poll] arrivano dallo stesso filo.
 */
class PadState : PadReader {
    private val held = HashMap<Int, MutableSet<Btn>>()
    private val sticks = HashMap<Int, Pair<Stick, Stick>>()
    private val told = HashMap<Int, Set<Btn>>()

    /** Il tasto [btn] del pad [pad] premuto o lasciato. */
    fun button(pad: Int, btn: Btn, pressed: Boolean) {
        val set = held.getOrPut(pad) { mutableSetOf() }
        if (pressed) set += btn else set -= btn
    }

    /**
     * Gli assi del pad [pad]: stick sinistro e destro (-1..1, in su negativo), grilletti (0..1, contano da metà corsa)
     * e croce analogica (-1, 0 o 1 per lato).
     */
    fun axes(pad: Int, left: Stick, right: Stick, lt: Float, rt: Float, hatX: Float, hatY: Float) {
        sticks[pad] = left to right
        button(pad, Btn.LT, lt > 0.5f)
        button(pad, Btn.RT, rt > 0.5f)
        button(pad, Btn.D_LEFT, hatX < -0.5f)
        button(pad, Btn.D_RIGHT, hatX > 0.5f)
        button(pad, Btn.D_UP, hatY < -0.5f)
        button(pad, Btn.D_DOWN, hatY > 0.5f)
    }

    /** Il pad [pad] è stato staccato. */
    fun removed(pad: Int) {
        held.remove(pad)
        sticks.remove(pad)
    }

    override fun poll(followed: Int?): Pair<List<Pair<Int, Raw>>, List<Stick>?> {
        val raw = mutableListOf<Pair<Int, Raw>>()
        for (pad in told.keys - held.keys) {
            told.remove(pad)
            raw += pad to Raw.Gone
        }
        var followedSticks: List<Stick>? = null
        for ((pad, set) in held) {
            val before = told.put(pad, set.toSet()) ?: emptySet()
            for (b in Btn.entries) {
                if (b in set && b !in before) raw += pad to Raw.Press(b)
                if (b !in set && b in before) raw += pad to Raw.Release(b)
            }
            val (left, right) = sticks[pad] ?: (Stick.STILL to Stick.STILL)
            if (listOf(left.x, left.y, right.x, right.y).any { abs(it) > 0.5f }) raw += pad to Raw.Axis(far = true)
            if (pad == followed) followedSticks = listOf(left, right)
        }
        return raw to followedSticks
    }
}
