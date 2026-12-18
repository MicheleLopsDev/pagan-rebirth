package io.github.michelelopsdev.paganrebirth.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** I pad a eventi di Android (docs/60): dagli eventi alle stesse differenze dei pad del PC. */
class PadStateTest {
    @Test
    fun `tasti, grilletti, croce, stick e pad staccato`() {
        val s = PadState()
        s.button(7, Btn.A, true)
        assertEquals(listOf(7 to Raw.Press(Btn.A)), s.poll(null).first)
        assertEquals(emptyList(), s.poll(null).first, "niente di nuovo")
        s.button(7, Btn.A, false)
        s.axes(7, Stick(0.9f, 0f), Stick.STILL, lt = 1f, rt = 0.2f, hatX = 0f, hatY = -1f)
        val (raw, sticks) = s.poll(7)
        assertEquals(listOf(7 to Raw.Release(Btn.A), 7 to Raw.Press(Btn.LT), 7 to Raw.Press(Btn.D_UP), 7 to Raw.Axis(far = true)), raw)
        assertEquals(listOf(Stick(0.9f, 0f), Stick.STILL), sticks)
        assertNull(s.poll(8).second, "gli stick solo del pad seguito")
        s.removed(7)
        assertEquals(listOf(7 to Raw.Gone), s.poll(null).first)
    }
}
