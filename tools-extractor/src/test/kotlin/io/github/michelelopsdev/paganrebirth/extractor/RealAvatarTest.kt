package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.data.ActorAction
import io.github.michelelopsdev.paganrebirth.engine.game.AvatarInput
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.takeSounds
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * L'Avatar guidato sul mondo vero, come i test del fork (tests/moving.rs) senza le parti di salti e combattimento:
 * camminare e correre al ritmo dell'originale, girarsi guardando oltre la spalla, fermarsi contro un muro. Senza
 * u8.game.dir i test non fanno nulla.
 */
class RealAvatarTest {
    /**
     * L'Avatar messo in (x, y, z) sulla mappa [map], girato verso [facing], senza la scena iniziale. Arrampicarsi
     * "migliorato", come nei test del fork (sull'altopiano il pavimento non è terra: classico non ci si cammina).
     */
    private fun placed(map: Int, x: Int, y: Int, z: Int, facing: Int): GameTick? {
        val game = ExtractedForTests.game ?: return null
        val world = game.world(map)
        val me = game.avatar()?.second ?: return null
        world.putActor(me.copy(x = x, y = y, z = z, mapnum = map))
        val tick = GameTick(world, game.stats(), game.usecode!!, newGame = false)
        tick.avatar!!.dir = facing
        world.classic = false
        return tick
    }

    /** L'altopiano (mappa 8), con 1.900 unità libere a est. */
    private fun plateau(facing: Int) = placed(8, 109, 895, 0, facing)

    private fun GameTick.at() = world.get(AVATAR)!!.let { Triple(it.x, it.y, it.z) }

    /** Fa [ticks] tick con [input]: (azione mostrata, direzione) a ogni tick. */
    private fun GameTick.play(input: AvatarInput, ticks: Int): List<Pair<Int, Int>> = (0 until ticks).map {
        step(input)
        vm.events.clear()
        avatar!!.action() to avatar!!.dir
    }

    /** I passi dell'Avatar sentiti dall'ultima volta. */
    private fun GameTick.steps(): List<Int> = world.takeSounds().filter { it.second == AVATAR && it.third != null }.map { (s, _, run) ->
        assertEquals(run, s == 0x90, "correndo o camminando")
        s
    }

    @Test
    fun `camminare e correre vanno al ritmo dell'originale`() {
        val g = plateau(EAST) ?: return
        val x = g.at().first
        g.play(AvatarInput(dir = EAST), 60)
        val walked = g.at().first - x
        assertTrue(walked in 740..820, "una camminata: 208 ogni 16 tick ($walked in 2 secondi)")
        val walk = g.steps()
        assertTrue(walk.size in 7..8 && walk.all { it == 0x97 }, "due passi a ciclo: $walk")
        // Una corsa (dopo il primo passo di camminata): 408 ogni 18 tick.
        val r = plateau(EAST) ?: return
        val run = AvatarInput(dir = EAST, run = true)
        val acts = r.play(run, 16)
        assertEquals(ActorAction.WALK to ActorAction.RUN, acts[0].first to acts[15].first, "parte camminando, poi corre")
        val x2 = r.at().first
        r.play(run, 36)
        val ran = r.at().first - x2
        assertTrue(ran in 760..870, "due cicli di corsa, 9 fotogrammi ognuno: $ran in 36 tick")
        assertEquals(List(4) { 0x90 }, r.steps().takeLast(4))
        // Lasciato il tasto: un passo di camminata, poi si ferma.
        val stop = r.play(AvatarInput.NONE, 30)
        assertEquals(ActorAction.WALK to ActorAction.STAND, stop.first { it.first != ActorAction.RUN }.first to stop[29].first)
    }

    @Test
    fun `girandosi guarda oltre la spalla`() {
        val g = plateau(6) ?: return
        val here = g.at()
        val acts = g.play(AvatarInput(dir = EAST), 40)
        // Da ovest a est, in senso orario: uno sguardo a destra verso 6, 7, 0 e 1 (3 tick ognuno), poi fermo a est.
        val shown = acts.fold(listOf<Pair<Int, Int>>()) { v, a -> if (v.lastOrNull() == a) v else v + a }
        assertEquals(listOf(33 to 6, 33 to 7, 33 to 0, 33 to 1, ActorAction.STAND to EAST), shown.take(5), "si guarda intorno: $shown")
        val moved = acts.indexOfFirst { it.first == ActorAction.WALK }
        assertTrue(moved >= 12, "nessun passo prima di essersi girato, quattro sguardi di tre tick ($moved)")
        assertNotEquals(here, g.at())
        // In movimento, una direzione di lato non è una girata: il passo va subito da quella parte.
        val side = g.play(AvatarInput(dir = 3), 10)
        assertTrue(side.all { it.first == ActorAction.WALK }, "$side")
    }

    @Test
    fun `correndo contro un muro si ferma senza farsi male`() {
        // La casa di Mythran, a nord dell'altopiano: il suo muro è a y 2132.
        val g = placed(8, 2805, 2420, 0, 0) ?: return
        val hp = g.stats[AVATAR]!!.hp
        val acts = g.play(AvatarInput(dir = 0, run = true), 60)
        assertTrue(g.at().second in 2100..2150, "vicino al muro: ${g.at().second}")
        assertEquals(ActorAction.STAND, acts[59].first, "con il tasto tenuto sta fermo")
        assertEquals(hp, g.stats[AVATAR]!!.hp, "correre contro il muro non fa male")
        // Un passo cauto dove la corsa si è fermata: non va da nessuna parte, e con il tasto tenuto sta fermo.
        g.play(AvatarInput.NONE, 30)
        val here = g.at()
        val careful = g.play(AvatarInput(dir = 0, careful = true), 60)
        assertEquals(here, g.at())
        assertTrue(careful.drop(30).all { it.first == ActorAction.STAND }, "$careful")
    }

    @Test
    fun `durante la scena iniziale i comandi non contano`() {
        val game = ExtractedForTests.game ?: return
        val g = GameTick(game.world(OPENING_MAP), game.stats(), game.usecode!!)
        g.step() // (il primo tick fa partire la scena)
        val here = g.at()
        repeat(60) {
            g.step(AvatarInput(dir = 4, run = true))
            assertTrue(g.inStasis(), "fermo durante la scena (tick ${g.tick})")
            g.vm.events.clear()
        }
        assertEquals(here.first to here.second, g.at().first to g.at().second, "l'Avatar non è scappato da Devon")
    }

    private companion object {
        const val EAST = 2
    }
}
