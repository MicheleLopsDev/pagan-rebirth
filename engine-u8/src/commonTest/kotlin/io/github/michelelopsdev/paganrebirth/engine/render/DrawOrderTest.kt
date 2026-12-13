package io.github.michelelopsdev.paganrebirth.engine.render

import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFlag
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeInfo
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DrawOrderTest {
    private val floor = ShapeInfo(flags = ShapeFlag.FIXED or ShapeFlag.LAND, x = 4, y = 4, z = 0)
    private val person = ShapeInfo(flags = ShapeFlag.SOLID, x = 2, y = 2, z = 5)
    private val rug = ShapeInfo(flags = ShapeFlag.OVER, x = 2, y = 2, z = 0)
    private val roof = ShapeInfo(flags = ShapeFlag.FIXED or ShapeFlag.OCCL or ShapeFlag.ROOF, x = 15, y = 15, z = 0)

    private fun box(item: MapItem, info: ShapeInfo) = SortBox.of(item, info, animated = false)

    @Test
    fun `il pavimento si disegna prima di chi ci sta sopra`() {
        val f = box(MapItem(x = 128, y = 128), floor)
        val p = box(MapItem(x = 100, y = 100), person)
        assertEquals(false, DrawOrder.original(f, p))
        assertEquals(true, DrawOrder.original(p, f))
        assertTrue(DrawOrder.before(f, p))
        assertFalse(DrawOrder.before(p, f))
    }

    @Test
    fun `il tappeto va sopra il pavimento alla stessa altezza`() {
        val f = box(MapItem(x = 128, y = 128), floor)
        val r = box(MapItem(x = 100, y = 100), rug)
        assertTrue(DrawOrder.before(f, r))
        assertFalse(DrawOrder.before(r, f))
    }

    @Test
    fun `l'ordine mette il pavimento per primo anche se arriva per ultimo`() {
        // (Un tappeto accanto al personaggio, invece, gli andrebbe sopra: OVER vale anche contro di lui, come nel fork.)
        val items = listOf(MapItem(x = 100, y = 100) to person, MapItem(x = 300, y = 40) to person, MapItem(x = 128, y = 128) to floor)
        val boxes = items.map { (item, info) -> box(item, info) }
        val rects = items.map { (item, _) -> ScreenRect(Projection.screenX(item.x, item.y) - 40, Projection.screenY(item.x, item.y, item.z) - 60, 80, 80) }
        val order = DrawOrder.order(boxes, rects)
        assertEquals(2, order.first(), "il pavimento per primo")
        assertEquals(listOf(0, 1, 2), order.sorted())
    }

    @Test
    fun `con oggetti a caso l'ordine li contiene tutti una volta sola`() {
        val random = Random(41)
        val infos = listOf(floor, person, rug, roof, ShapeInfo(x = 1, y = 3, z = 2), ShapeInfo(flags = ShapeFlag.TRANSL, x = 1, y = 1, z = 0))
        val items = List(400) { MapItem(x = random.nextInt(0, 2000), y = random.nextInt(0, 2000), z = random.nextInt(0, 120)) to infos.random(random) }
        val boxes = items.map { (item, info) -> box(item, info) }
        val rects = items.map { (item, _) -> ScreenRect(Projection.screenX(item.x, item.y) - 30, Projection.screenY(item.x, item.y, item.z) - 50, 60, 60) }
        assertEquals(items.indices.toList(), DrawOrder.order(boxes, rects).sorted())
    }

    @Test
    fun `il tetto nasconde ciò che sta sotto, non ciò che sta accanto né se stesso`() {
        val roofItem = MapItem(x = 600, y = 600, z = 96)
        val under = MapItem(x = 250, y = 250, z = 40)
        val far = MapItem(x = 2000, y = 2000, z = 40)
        val cover = RoofCover(listOf(roofItem to roof, under to person, far to person))
        assertTrue(cover.hides(under, person))
        assertFalse(cover.hides(far, person))
        assertFalse(cover.hides(roofItem, roof))
    }

    @Test
    fun `lo spaccato toglie ciò che sta sopra, e allora il tetto non nasconde più`() {
        val roofItem = MapItem(x = 600, y = 600, z = 96)
        val under = MapItem(x = 250, y = 250, z = 40)
        val cut = RoofCover(listOf(roofItem to roof, under to person), maxZ = 80)
        assertFalse(cut.underCut(roofItem, roof))
        assertTrue(cut.underCut(under, person))
        assertFalse(cut.hides(under, person))
    }
}
