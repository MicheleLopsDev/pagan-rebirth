package io.github.michelelopsdev.paganrebirth.engine.world

import kotlin.test.Test
import kotlin.test.assertEquals

/** Quanto difendono le armature (armour_value del fork, docs/23 blocco 2g-3b). */
class ArmourTest {
    @Test
    fun `il tipo e il fotogramma diviso due e oltre la tabella vale l ultimo`() {
        assertEquals(4, armourValue(531, 0)) // elmo grande
        assertEquals(2, armourValue(531, 3)) // cuffia di maglia
        assertEquals(3, armourValue(531, 9)) // crestato, l'ultimo
        assertEquals(3, armourValue(531, 15)) // oltre la tabella: come l'ultimo
        assertEquals(1, armourValue(823, 7)) // vestiti di qualunque tipo
        assertEquals(8, armourValue(841, 0)) // armatura magica 2.13
        assertEquals(0, armourValue(529, 0)) // uno zaino non difende
    }
}
