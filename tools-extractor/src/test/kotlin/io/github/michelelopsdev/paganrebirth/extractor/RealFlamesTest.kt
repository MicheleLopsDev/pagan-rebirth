package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.data.ActorAction
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.world.Pathfinder
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import io.github.michelelopsdev.paganrebirth.engine.world.walkFits
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Fuggire dalle fiamme sul mondo vero (docs/39, blocco 27-2): un campo di fuoco acceso dove un personaggio arriverebbe
 * con un passo. Con l'opzione il passo non si fa (l'Avatar sì), senza si fa; il pathfinder trova la strada intorno.
 * Senza u8.game.dir non fa nulla.
 */
class RealFlamesTest {
    /** Un personaggio della mappa 3, una direzione in cui può fare un passo e il fuoco messo dove arriva. */
    private class Setup(val world: World, val id: Int, val dir: Int, val fire: Int)

    private fun setup(who: (World) -> Int?): Setup? {
        val game = ExtractedForTests.game ?: return null
        val w = game.world(3)
        val id = who(w) ?: return null
        for (dir in 0 until 8) {
            val to = w.walkFits(id, ActorAction.WALK, dir, 0) ?: continue
            val fire = w.add(MapItem(x = to.x, y = to.y, z = to.z, shape = 400, frame = 0), true)
            if (w.walkFits(id, ActorAction.WALK, dir, 0) == null) { // (il fuoco blocca anche senza l'opzione: un altro posto)
                w.remove(fire)
                continue
            }
            return Setup(w, id, dir, fire)
        }
        return null
    }

    private fun person(w: World) = (2 until 256).firstOrNull { w.get(it) != null && !w.isVoid(it) && w.get(it)!!.npc != 0 }

    @Test
    fun `con l opzione il passo nel fuoco non si fa, senza si`() {
        val s = assertNotNull(setup(::person) ?: return)
        s.world.avoidFlames = true
        assertNull(s.world.walkFits(s.id, ActorAction.WALK, s.dir, 0))
        s.world.avoidFlames = false
        assertNotNull(s.world.walkFits(s.id, ActorAction.WALK, s.dir, 0))
    }

    @Test
    fun `l Avatar va dove lo si manda`() {
        val s = assertNotNull(setup { World.AVATAR.takeIf { a -> it.get(a) != null } } ?: return)
        s.world.avoidFlames = true
        assertNotNull(s.world.walkFits(s.id, ActorAction.WALK, s.dir, 0))
    }

    @Test
    fun `la strada gira intorno al fuoco`() {
        val s = assertNotNull(setup(::person) ?: return)
        s.world.avoidFlames = true
        val it = s.world.get(s.id)!!
        val f = s.world.get(s.fire)!!
        val goal = (4 * f.x - 3 * it.x) to (4 * f.y - 3 * it.y) // (di là dal fuoco, fuori dalla sua scatola)
        val r = Pathfinder.find(s.world, s.id, ActorAction.WALK, goal, 16, false)
        assertTrue(r != null, "nessuna strada intorno al fuoco")
        s.world.avoidFlames = false
        val straight = assertNotNull(Pathfinder.find(s.world, s.id, ActorAction.WALK, goal, 16, false))
        assertTrue(r.steps.size > straight.steps.size, "la strada col fuoco dovrebbe essere più lunga")
    }
}
