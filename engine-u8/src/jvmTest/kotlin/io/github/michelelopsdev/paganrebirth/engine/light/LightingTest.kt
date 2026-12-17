package io.github.michelelopsdev.paganrebirth.engine.light

import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeInfo
import io.github.michelelopsdev.paganrebirth.engine.data.TypeFlags
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.PaintMarks
import io.github.michelelopsdev.paganrebirth.engine.render.SceneItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Lampade, fuochi e lava (docs/31-sessione-19-illuminazione.md, blocco 19-2). */
class LightingTest {
    private val night = Look(Sky.ambient(0f, true))
    private val unlit = Sky.unlitTable(night.ambient)
    private val none = TypeFlags(ByteArray(0))

    @Test
    fun `che luce danno le cose`() {
        assertEquals(90f, assertNotNull(LightFinder.lightOf(690, 0)).radius, "lampione")
        assertTrue(assertNotNull(LightFinder.lightOf(267, 0)).flickers, "il fuoco tremola")
        assertNull(LightFinder.lightOf(454, 0), "candela spenta")
        assertNotNull(LightFinder.lightOf(454, 1), "candela accesa")
        assertNull(LightFinder.lightOf(578, 70), "esplosione finita")
        assertTrue(LightFinder.lightOf(578, 2)!!.radius > LightFinder.lightOf(578, 15)!!.radius, "l'esplosione cala")
        assertTrue(LightFinder.isLava(111) && !LightFinder.isLava(690))
        assertTrue(LightFinder.glows(0xFFFF8000.toInt()) && !LightFinder.glows(0xFF808080.toInt()))
    }

    @Test
    fun `una luce schiarisce intorno a se`() {
        val target = grey(100, 60)
        val lamp = Light(50f, 30f, 60f, floatArrayOf(1.5f, 1.25f, 0.8f), 0, 80, 0, 0, null, false, Int.MIN_VALUE)
        Lighting(none).apply(target, listOf(lamp), night, unlit, null)
        val near = red(target.argb[30 * 100 + 50])
        val far = red(target.argb[2 * 100 + 2])
        assertTrue(near > far + 40, "vicino $near, lontano $far")
        assertTrue(near > 0x80 * 0.9, "vicino quasi come di giorno o di piu: $near")
    }

    @Test
    fun `la luce non va sopra la sua altezza e chi fa luce resta com'era`() {
        val target = grey(40, 20)
        val marks = PaintMarks()
        val ids = marks.start(40 * 20)
        // A sinistra un tetto alto 200, a destra un fuoco: nessuno dei due prende la luce del fuoco a terra.
        val roof = marks.add(SceneItem(0, MapItem(z = 200, shape = 1), ShapeInfo(), false, null), 0, 19)
        val fire = marks.add(SceneItem(1, MapItem(shape = 267), ShapeInfo(), false, null), 30, 19)
        for (y in 0 until 20) for (x in 0 until 40) ids[y * 40 + x] = if (x < 20) roof else fire
        val light = Light(20f, 10f, 40f, floatArrayOf(1.1f, 0.6f, 0.25f), 8, 48, 0, 0, null, false, Int.MIN_VALUE)
        Lighting(none).apply(target, listOf(light), night, unlit, marks)
        val dark = grey(1, 1).also { Lighting(none).apply(it, emptyList(), night, unlit, null) }.argb[0]
        assertEquals(dark, target.argb[10 * 40 + 18], "il tetto in alto resta al buio")
        assertEquals(GREY, target.argb[10 * 40 + 22], "il fuoco tiene i suoi colori")
    }

    @Test
    fun `un muro tra la lampada e il pavimento fa ombra`() {
        // Quadretti di 8 unita da (0, 0), 40 per lato; un muro alto 80 lungo x = 160 (la colonna 20).
        val n = 40
        val tops = IntArray(n * n) { Int.MIN_VALUE }
        for (cy in 0 until n) tops[cy * n + 20] = 80
        val sight = Sight(0, 0, n, tops, 100, 160, 160, 0, 168, 320)
        assertTrue(sight.sees(Target.Point(140, 200, 0)), "dallo stesso lato si vede")
        assertTrue(!sight.sees(Target.Point(220, 160, 0)), "dietro al muro no")
        assertTrue(sight.sees(Target.Point(220, 160, 90)), "sopra la cima del muro arriva")
        // Il lato visto di un muro rivolto verso +x si illumina solo da luci con x maggiore.
        assertTrue(!sight.sees(Target.Face(300, 160, 0, true, 300)))
    }

    private fun grey(w: Int, h: Int) = FrameBuffer(w, h).apply { fill(GREY) }
    private fun red(c: Int) = (c shr 16) and 0xFF

    private companion object {
        const val GREY = 0xFF808080.toInt()
    }
}
