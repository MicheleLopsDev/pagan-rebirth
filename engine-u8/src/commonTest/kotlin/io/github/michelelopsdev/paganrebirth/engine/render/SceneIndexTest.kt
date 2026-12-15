package io.github.michelelopsdev.paganrebirth.engine.render

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SceneIndexTest {
    @Test
    fun `dà almeno gli oggetti che toccano la vista, in ordine`() {
        val random = Random(3)
        repeat(50) {
            val rects = List(300) {
                if (random.nextInt(10) == 0) null
                else ScreenRect(random.nextInt(-2000, 2000), random.nextInt(-2000, 2000), random.nextInt(1, 300), random.nextInt(1, 300))
            }
            val index = SceneIndex(rects)
            val view = ScreenRect(random.nextInt(-2000, 2000), random.nextInt(-2000, 2000), random.nextInt(1, 900), random.nextInt(1, 900))
            val found = index.within(view)
            val touching = rects.indices.filter { rects[it]?.overlaps(view) == true }
            assertTrue(found.containsAll(touching))
            assertEquals(found.sorted(), found)
            assertEquals(found.distinct(), found)
        }
    }
}
