package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.game.AvatarInput
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.fall
import io.github.michelelopsdev.paganrebirth.engine.game.hurl
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Salti, arrampicate e cadute sul mondo vero, come i test del fork (tests/climbing.rs), con i posti misurati nel gioco
 * DOS: l'arrampicata, aggrapparsi a una sporgenza cadendo, tirarsi su, stare sopra o scivolare giù, il salto contro
 * una parete. "Classico" come il DOS (regge solo la terra), "migliorato" come il fork. Il fork parte dal salvataggio 2,
 * qui dal mondo nuovo: i posti sono di cose fisse, uguali nei due. Senza u8.game.dir i test non fanno nulla.
 */
class RealClimbingTest {
    /** L'Avatar messo in [at] sulla mappa [map], girato verso [dir], arrampicata classica o migliorata. */
    private fun put(classic: Boolean, map: Int, at: Triple<Int, Int, Int>, dir: Int): GameTick? {
        val game = ExtractedForTests.game ?: return null
        val world = game.world(map)
        val me = game.avatar()?.second ?: return null
        world.putActor(me.copy(x = at.first, y = at.second, z = at.third, mapnum = map))
        val g = GameTick(world, game.stats(), game.usecode!!, newGame = false)
        g.avatar!!.dir = dir
        world.classic = classic
        return g
    }

    private fun GameTick.tick(input: AvatarInput = AvatarInput.NONE) {
        step(input)
        vm.events.clear()
    }

    private fun GameTick.here() = world.get(AVATAR)!!.let { Triple(it.x, it.y, it.z) }

    private fun GameTick.hanging() = avatar!!.hanging()

    /** Tutti e due i tasti, da fermo, poi [n] tick senza niente: dove finisce. */
    private fun GameTick.climb(dir: Int, n: Int): Triple<Int, Int, Int> {
        tick(AvatarInput(dir = dir, jump = true))
        repeat(n) { tick() }
        return here()
    }

    /** Lasciato cadere da dov'è con il tasto di movimento tenuto verso [dir]: dove resta appeso (o null), e dove finisce. */
    private fun GameTick.fallHolding(dir: Int): Pair<Triple<Int, Int, Int>?, Triple<Int, Int, Int>> {
        fall(AVATAR)
        repeat(90) {
            tick(AvatarInput(dir = dir))
            if (hanging()) return here() to here()
        }
        repeat(30) { tick() }
        return null to here()
    }

    @Test
    fun `l'arrampicata classica regge solo sulla terra, quella migliorata su tutto`() {
        // (da dove, direzione, dove finisce classico o null se resta dov'era, (x, y) migliorato o null, z migliorato)
        val cases = listOf(
            Case(Triple(16383, 7967, 48), N, Triple(16383, 7903, 64), 16383 to 7903, 64), // tronco, terra
            Case(Triple(11247, 4223, 48), N, null, null, 88), // cancellata di ferro
            Case(Triple(14447, 8191, 48), N, null, null, 64), // fungo
            Case(Triple(10831, 13855, 48), N, null, null, 88), // ringhiera
            Case(Triple(12879, 7807, 96), N, null, 12879 to 7751, 136), // merli, terra su un bordo
            Case(Triple(11903, 9711, 96), W, null, 11847 to 9711, 136), // lo stesso
        )
        for (c in cases) {
            val g = put(true, CASTLE, c.at, c.dir) ?: return
            assertEquals(c.classic ?: c.at, g.climb(c.dir, 90), "classico da ${c.at}")
            val e = put(false, CASTLE, c.at, c.dir)!!.climb(c.dir, 90)
            assertEquals(c.z, e.third, "migliorato da ${c.at}: $e")
            c.xy?.let { assertEquals(it, e.first to e.second, "migliorato da ${c.at}") }
        }
    }

    @Test
    fun `cadendo con il tasto tenuto si aggrappa a una sporgenza`() {
        // (da dove, direzione, appeso classico o z dove finisce, appeso migliorato o z dove finisce)
        val cases = listOf(
            Ledge(Triple(10767, 2447, 72), S, Triple(10767, 2447, 56), null, Triple(10767, 2463, 56), null),
            Ledge(Triple(14111, 1839, 104), N, Triple(14111, 1775, 88), null, Triple(14111, 1823, 88), null),
            Ledge(Triple(13919, 1455, 96), S, null, 48, Triple(13919, 1471, 80), null), // la cima non è terra
            Ledge(Triple(10591, 3439, 72), S, Triple(10591, 3471, 56), null, null, 48),
        )
        for (c in cases) {
            for (classic in listOf(true, false)) {
                val g = put(classic, CASTLE, c.at, c.dir) ?: return
                val (hung, end) = g.fallHolding(c.dir)
                val want = if (classic) c.classic else c.enhanced
                val z = if (classic) c.classicZ else c.enhancedZ
                if (want != null) {
                    assertEquals(want, hung, "classico $classic, da ${c.at}: finito in $end")
                } else {
                    assertEquals(null, hung, "classico $classic, da ${c.at}: appeso in $hung")
                    assertEquals(z, end.third, "classico $classic, da ${c.at}")
                }
            }
        }
    }

    @Test
    fun `da appeso si tira su`() {
        for (classic in listOf(true, false)) {
            val g = put(classic, CASTLE, Triple(10767, 2447, 72), S) ?: return
            assertNotNull(g.fallHolding(S).first, "classico $classic: appeso")
            g.tick(AvatarInput(dir = S, jump = true))
            val seen = (0 until 150).map { g.tick(); g.here() }
            val end = g.here()
            if (classic) {
                // Classico: sale senza prove e lasciato il tasto sta mezzo fuori dal bordo, scivola e cade.
                assertTrue(Triple(10767, 2495, 96) in seen, "su e sopra: $seen")
                assertTrue(end.third < 96, "poi giù: $end")
            } else {
                assertEquals(Triple(10767, 2511, 96), end, "in piedi sopra")
            }
        }
    }

    @Test
    fun `sulla cancellata il classico scivola giu, il migliorato resta`() {
        for (classic in listOf(true, false)) {
            val g = put(classic, CASTLE, Triple(11247, 4167, 88), N) ?: return
            g.tick(AvatarInput(dir = S))
            repeat(150) { g.tick() }
            val end = g.here()
            if (classic) {
                assertTrue(end.third == 48 && (end.first to end.second) != (11247 to 4167), "scivolato giù: $end")
            } else {
                assertEquals(Triple(11247, 4167, 88), end, "resta sulla cancellata")
            }
        }
        // Lasciato cadere di 40 sulla cancellata e sul fungo.
        for ((at, top) in listOf(Triple(11247, 4167, 128) to 88, Triple(14447, 8127, 104) to 64)) {
            for (classic in listOf(true, false)) {
                val g = put(classic, CASTLE, at, N) ?: return
                g.fall(AVATAR)
                var lowest = at.third
                repeat(240) {
                    g.tick()
                    lowest = minOf(lowest, g.here().third)
                }
                val end = g.here()
                if (classic) {
                    assertEquals(48, end.third, "da $at: scivolato giù ($end)")
                } else {
                    assertEquals(listOf(at.first, at.second, top, top), listOf(end.first, end.second, end.third, lowest), "da $at: resta sopra")
                }
            }
        }
        // Il tronco (terra): sopra, e lasciato cadere sopra.
        for (z in listOf(64, 104)) {
            for (classic in listOf(true, false)) {
                val g = put(classic, CASTLE, Triple(16383, 7903, z), N) ?: return
                g.fall(AVATAR)
                g.tick(AvatarInput(dir = S))
                repeat(150) { g.tick() }
                assertEquals(Triple(16383, 7903, 64), g.here(), "classico $classic, da z $z: resta sul tronco")
            }
        }
    }

    @Test
    fun `appeso sopra un pavimento si tira su con i due tasti`() {
        val g = put(true, CASTLE, Triple(14111, 1839, 104), N) ?: return
        assertEquals(Triple(14111, 1775, 88), g.fallHolding(N).first)
        val hold = AvatarInput(dir = N)
        repeat(30) { g.tick(hold) }
        assertTrue(g.hanging(), "ancora appeso")
        g.tick(hold.copy(jump = true))
        val top = (0 until 60).maxOf { g.tick(); g.here().third }
        assertEquals(128, top, "su in cima")
    }

    @Test
    fun `incastrato scivolando scende a terra`() {
        // Mappa 7: dalla cima di un orto di cavoli nello spazio largo quanto lui fino al prossimo.
        val g = put(true, 7, Triple(11391, 20872, 18), 0) ?: return
        g.hurl(AVATAR, 0, 0, 0, 2, null)
        repeat(150) { g.tick() }
        // (Dove scende dipende dai numeri a caso, che qui partono da un altro punto che nel fork: a terra comunque.)
        val p = g.here()
        assertEquals(8, p.third, "giù a terra: $p")
        repeat(31) { g.tick(AvatarInput(dir = 4)) }
        assertNotEquals(p, g.here(), "e se ne va")
    }

    @Test
    fun `un salto da fermo contro la scogliera torna giu`() {
        for (classic in listOf(true, false)) {
            val g = put(classic, 7, Triple(13791, 16560, 8), N) ?: return
            g.tick(AvatarInput(dir = N, jump = true))
            val seen = (0 until 60).map { g.tick(); g.here() }
            val top = seen.maxBy { it.third }
            assertEquals(16456 to 24, top.second to top.third, "classico $classic: fino alla parete")
            assertEquals(8, seen.last().third, "classico $classic: di nuovo giù")
            val p = g.here()
            repeat(30) { g.tick(AvatarInput(dir = S)) }
            assertNotEquals(p, g.here(), "classico $classic: e cammina")
        }
    }

    @Test
    fun `una caduta da 100 fa male e butta a terra`() {
        // L'altopiano (mappa 8, pavimento a 0), lasciato da 100: (100 - 72) / 4 = 7 di danno, colpo forte.
        val g = put(false, 8, Triple(109, 895, 100), N) ?: return
        val hp = g.stats[AVATAR]!!.hp
        g.fall(AVATAR)
        val sounds = mutableListOf<Any>()
        repeat(60) {
            g.step()
            sounds.addAll(g.vm.events)
            g.vm.events.clear()
        }
        assertEquals(0, g.here().third, "a terra (buttato all'indietro: ${g.here()})")
        assertEquals(hp - 7, g.stats[AVATAR]!!.hp.toInt(), "7 di danno")
        assertTrue(sounds.any { it.toString().contains("51") }, "il suono della caduta: $sounds")
    }

    private data class Case(val at: Triple<Int, Int, Int>, val dir: Int, val classic: Triple<Int, Int, Int>?, val xy: Pair<Int, Int>?, val z: Int)

    private data class Ledge(
        val at: Triple<Int, Int, Int>,
        val dir: Int,
        val classic: Triple<Int, Int, Int>?,
        val classicZ: Int?,
        val enhanced: Triple<Int, Int, Int>?,
        val enhancedZ: Int?,
    )

    private companion object {
        const val N = 0
        const val S = 4
        const val W = 6

        /** La mappa del castello e dei suoi dintorni, dove sono stati misurati i posti nel gioco DOS. */
        const val CASTLE = 40
    }
}
