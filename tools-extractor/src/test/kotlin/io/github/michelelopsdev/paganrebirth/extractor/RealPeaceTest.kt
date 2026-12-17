package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.data.ActorAction
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.usecode.Request
import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import io.github.michelelopsdev.paganrebirth.engine.world.lastAnim
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Grant Peace sul gioco vero, all'inizio della partita sulla mappa 3 (docs/25, blocco 2i-3): la scelta la fa il test.
 * Senza u8.game.dir i test non fanno nulla.
 */
class RealPeaceTest {
    @Test
    fun `Grant Peace su un non morto fa riposare anche quelli vicini`() {
        val game = ExtractedForTests.game ?: return
        val g = GameTick(game.world(OPENING_MAP), game.stats(), game.usecode!!, newGame = false, source = game.worldSource)
        repeat(5) { g.step() }
        // Due persone vive diventano fantasmi (non morti) vicino all'Avatar.
        val a = g.world.get(AVATAR)!!
        val (one, two) = (2 until 256).filter { id ->
            g.world.get(id) != null && !g.world.isVoid(id) && g.stats[id]?.let { !it.dead && it.hp > 0 && !it.immortal && !it.invincible } == true
        }.take(2)
        g.world.set(one, g.world.get(one)!!.copy(shape = 411, x = a.x + 128, y = a.y, z = a.z))
        g.world.set(two, g.world.get(two)!!.copy(shape = 411, x = a.x, y = a.y + 128, z = a.z))
        val twoHp = g.stats[two]!!.hp
        g.vm.events.clear()
        g.vm.requests += Request.GrantPeace
        var cast = false
        var asked: Int? = null
        repeat(200) {
            if (asked == null) {
                g.step()
                cast = cast || g.world.lastAnim(AVATAR) in listOf(ActorAction.CAST1, ActorAction.CAST2, ActorAction.CAST3)
                asked = g.vm.events.filterIsInstance<UiEvent.Target>().firstOrNull()?.pid
            }
        }
        assertTrue(cast, "l'Avatar fa le mosse dell'incantesimo")
        val pid = assertNotNull(asked, "il giocatore deve scegliere il bersaglio")
        g.vm.finish(pid, one)
        repeat(10) { g.step() }
        assertTrue(g.stats[one]!!.dead, "il fantasma scelto riposa")
        // (Quello vicino prende un colpo grande quanto la vita del fantasma scelto.)
        assertTrue(g.stats[two]!!.dead || g.stats[two]!!.hp < twoHp, "e anche quello vicino è colpito")
    }
}
