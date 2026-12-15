package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.data.ActorAction
import io.github.michelelopsdev.paganrebirth.engine.world.Geom
import io.github.michelelopsdev.paganrebirth.engine.world.Point
import io.github.michelelopsdev.paganrebirth.engine.world.WALK_STEP
import io.github.michelelopsdev.paganrebirth.engine.world.facing
import io.github.michelelopsdev.paganrebirth.engine.world.isActing
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import io.github.michelelopsdev.paganrebirth.engine.world.play
import io.github.michelelopsdev.paganrebirth.engine.world.queue
import io.github.michelelopsdev.paganrebirth.engine.world.queued
import io.github.michelelopsdev.paganrebirth.engine.world.startSprite
import io.github.michelelopsdev.paganrebirth.engine.world.stepFrom
import io.github.michelelopsdev.paganrebirth.engine.world.tickActing
import io.github.michelelopsdev.paganrebirth.engine.world.tickSprites
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Le azioni dei personaggi e gli effetti a tempo sul mondo vero, come i test del fork (tests/people.rs) sulla mappa 40,
 * Tenebrae. Senza u8.game.dir i test non fanno nulla.
 */
class RealActingTest {
    @Test
    fun `una camminata porta avanti il personaggio`() {
        val game = ExtractedForTests.game ?: return
        val world = game.world(40)
        val guard = 50
        val before = world.get(guard)!!
        // Una direzione libera per un po'.
        val dir = (0 until 8).first { d ->
            val (dx, dy) = Geom.DIRS[d]
            (1 until 6).all { k ->
                val from = Point(before.x + dx * 32 * (k - 1), before.y + dy * 32 * (k - 1), before.z)
                world.stepFrom(guard, from, dx * 32, dy * 32, true, WALK_STEP, WALK_STEP) != null
            }
        }
        assertNotNull(world.play(guard, ActorAction.WALK, dir))
        repeat(20) { world.tickActing() }
        val after = world.get(guard)!!
        val moved = maxOf(kotlin.math.abs(after.x - before.x), kotlin.math.abs(after.y - before.y))
        assertTrue(moved in 1..256, "un giro di camminata verso $dir: $moved")
        assertEquals(dir, world.facing(guard))
    }

    @Test
    fun `una posa da incantesimo tiene la sua direzione`() {
        val game = ExtractedForTests.game ?: return
        val world = game.world(40)
        // Il primo personaggio della mappa che ha la posa (nel fork Mordea, che qui all'inizio non c'è).
        val mage = (2 until 256).firstOrNull { world.get(it) != null && !world.isVoid(it) && world.play(it, ActorAction.CAST2, 2) != null }
        assertNotNull(mage, "qualcuno ha la posa")
        assertEquals(2, world.facing(mage))
    }

    @Test
    fun `un'azione in coda parte dopo l'altra e sveglia chi la aspetta`() {
        val game = ExtractedForTests.game ?: return
        val world = game.world(40)
        val guard = (2 until 256).first { world.get(it) != null && !world.isVoid(it) }
        world.queue(guard, ActorAction.STAND, 8, 0)
        world.queue(guard, ActorAction.STAND, 8, 42)
        assertEquals(2, world.queued(guard))
        var ticks = 0
        while (42 !in world.people.ended && ticks < 300) {
            world.tickActing()
            ticks++
        }
        assertTrue(42 in world.people.ended, "il processo 42 finisce con la sua azione (tick $ticks)")
        repeat(5) { world.tickActing() }
        assertFalse(world.isActing(guard))
        assertEquals(0, world.queued(guard))
    }

    @Test
    fun `un effetto mostra i suoi fotogrammi e poi sparisce`() {
        val game = ExtractedForTests.game ?: return
        val world = game.world(3)
        val av = world.get(1)!!
        val before = world.size
        // Fotogrammi 0..2, due volte, uno ogni 2 tick: 6 tick a giro, tolto al tredicesimo.
        world.startSprite(77, 480, 0, 2, 2, 2, Triple(av.x, av.y, av.z))
        val id = world.id(before)
        val seen = mutableListOf<Int>()
        repeat(12) {
            world.tickSprites()
            seen += world.get(id)!!.frame
        }
        assertEquals(listOf(0, 0, 1, 1, 2, 2, 0, 0, 1, 1, 2, 2), seen)
        assertFalse(77 in world.people.ended)
        world.tickSprites()
        assertNull(world.get(id))
        assertEquals(listOf(77), world.people.ended)
        assertEquals(0, world.sprites.size)
    }
}
