package io.github.michelelopsdev.paganrebirth.engine.render

import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.TypeFlags
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** La scena aggiornata una cosa alla volta disegna come una scena rifatta da capo. */
class MapSceneUpdateTest {
    private val frames = listOf(SpriteFrame(0, 0, 4, 4, 3, 3))
    private val flags = TypeFlags(ByteArray(3 * TypeFlags.RECORD_SIZE))
    private val view = ScreenRect(-200, -200, 400, 400)

    private fun scene(items: List<MapItem>, gone: (Int) -> Boolean = { false }) = MapScene(items, flags, { frames }, gone)

    private fun order(scene: MapScene) = scene.drawOrder(view).map { it.index to it.item }

    private val items = listOf(MapItem(x = 32, y = 32, shape = 1), MapItem(x = 40, y = 40, shape = 2))

    @Test
    fun `spostare una cosa la ridisegna nel posto nuovo`() {
        val s = scene(items)
        val moved = items[0].copy(x = 96, y = 96)
        s.update(0, moved)
        assertEquals(order(scene(listOf(moved, items[1]))), order(s))
        assertTrue(s.drawOrder(ScreenRect(0, 0, 1, 1)).isEmpty() || s.drawOrder(ScreenRect(0, 0, 1, 1)).none { it.index == 0 })
    }

    @Test
    fun `una cosa tolta resta al suo posto ma non si vede`() {
        val s = scene(items)
        s.update(1, items[1], gone = true)
        assertEquals(listOf(0), s.drawOrder(view).map { it.index })
        assertEquals(order(scene(items) { it == 1 }), order(s))
        s.update(1, items[1])
        assertEquals(order(scene(items)), order(s))
    }

    @Test
    fun `una cosa nuova va in fondo`() {
        val s = scene(items)
        val added = MapItem(x = 48, y = 48, shape = 1)
        s.update(2, added)
        assertEquals(3, s.entries.size)
        assertEquals(order(scene(items + added)), order(s))
        assertFailsWith<IllegalArgumentException> { s.update(5, added) }
    }
}
