package io.github.michelelopsdev.paganrebirth.engine.world

import io.github.michelelopsdev.paganrebirth.engine.data.AnimFrame
import kotlin.test.Test
import kotlin.test.assertEquals

/** I fotogrammi che fa un'azione (ANIMPRIM.C figureStartingPhase) e lo spostamento di un fotogramma. */
class ActingRangeTest {
    @Test
    fun `un'azione semplice fa tutti i fotogrammi dal primo`() {
        assertEquals(listOf(0, 1, 2, 3), ActorState.animRange(0, 4, firstStep = true, again = false))
    }

    @Test
    fun `un'azione che gira in tondo rifatta salta il fotogramma 0`() {
        assertEquals(listOf(1, 2, 3), ActorState.animRange(ActorState.LOOPING, 4, firstStep = true, again = true))
        assertEquals(listOf(0, 1, 2, 3), ActorState.animRange(ActorState.LOOPING, 4, firstStep = true, again = false))
    }

    @Test
    fun `un'azione a due passi ne fa uno alla volta`() {
        assertEquals(listOf(0, 1, 2, 3), ActorState.animRange(ActorState.TWO_STEP, 8, firstStep = true, again = false))
        assertEquals(listOf(4, 5, 6, 7), ActorState.animRange(ActorState.TWO_STEP, 8, firstStep = false, again = false))
        val both = ActorState.TWO_STEP or ActorState.LOOPING
        assertEquals(listOf(7, 1, 2, 3), ActorState.animRange(both, 8, firstStep = true, again = false))
    }

    @Test
    fun `un'azione senza fotogrammi ne mostra uno`() {
        assertEquals(listOf(0), ActorState.animRange(0, 0, firstStep = true, again = false))
    }

    @Test
    fun `un fotogramma va avanti quattro volte il suo passo verso la direzione`() {
        val f = AnimFrame(frame = 0, dz = 2, sfx = 0, ddir = 3, flags = 0)
        assertEquals(Point(0, -12, 2), ActorState.frameMove(f, 0))
        assertEquals(Point(12, 0, 2), ActorState.frameMove(f, 2))
    }
}
