package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.sha256Hex
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFamily
import io.github.michelelopsdev.paganrebirth.engine.game.OpeningRunner
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.fetch
import io.github.michelelopsdev.paganrebirth.engine.game.moveAvatar
import io.github.michelelopsdev.paganrebirth.engine.game.teleport
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.contents
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * I cambi di mappa sul gioco vero (docs/22, blocco 2f-1): l'Avatar passa su un'altra mappa con le sue cose e la mappa
 * lasciata resta com'era; gli script vedono le persone delle altre mappe; fetch porta qui qualcuno da un'altra mappa.
 * Senza u8.game.dir i test non fanno nulla.
 */
class RealTravelTest {
    private fun start(): GameTick? {
        val game = ExtractedForTests.game ?: return null
        return GameTick(game.world(OPENING_MAP), game.stats(), game.usecode!!, newGame = false, source = game.worldSource)
    }

    /** Il primo teletrasporto della mappa che porta su un'altra mappa: (mappa, numero dell'arrivo). */
    private fun GameTick.firstGateAway(): Pair<Int, Int>? = world.eggs().map { world.entry(it).item }.firstOrNull {
        ExtractedForTests.game!!.typeFlags[it.shape].family == ShapeFamily.TELEPORTEGG && it.frame != 1 && it.mapnum != world.map
    }?.let { it.mapnum to (it.quality and 0xFF) }

    @Test
    fun `l Avatar cambia mappa con le sue cose e la mappa lasciata resta`() {
        val g = start() ?: return
        repeat(5) { g.step() }
        val home = g.world
        val start = g.world.get(World.AVATAR)!!
        val (map, gate) = assertNotNull(g.firstGateAway())
        val carried = g.world.contents(World.AVATAR).size
        assertTrue(g.teleport(map, gate))
        assertEquals(map, g.world.map)
        assertNotNull(g.world.get(World.AVATAR))
        assertNotNull(g.avatar)
        assertEquals(carried, g.world.contents(World.AVATAR).size)
        assertSame(home, g.elsewhere!!.visited[OPENING_MAP])
        assertNull(home.get(World.AVATAR))
        repeat(60) { g.step() }
        assertEquals(0, g.vm.errors, g.vm.lastError)
        // Di nuovo a casa, dove era partito: è la stessa mappa di prima, non una nuova.
        assertTrue(g.moveAvatar(OPENING_MAP, Triple(start.x, start.y, start.z), null))
        assertSame(home, g.world)
        assertEquals(carried, g.world.contents(World.AVATAR).size)
    }

    @Test
    fun `gli script vedono le persone delle altre mappe e fetch le porta qui`() {
        val g = start() ?: return
        val game = ExtractedForTests.game!!
        val id = (2 until 256).first { game.worldSource.actor(it)?.first?.let { m -> m != OPENING_MAP } == true }
        assertNull(g.world.get(id))
        val seen = assertNotNull(g.vm.host.item(id))
        assertEquals(game.worldSource.actor(id)!!.first, seen.mapnum)
        val av = g.world.get(World.AVATAR)!!
        g.fetch(id, Triple(av.x + 64, av.y, av.z))
        val now = assertNotNull(g.world.get(id))
        assertEquals(av.x + 64, now.x)
        assertEquals(OPENING_MAP, now.mapnum)
        assertTrue(!g.world.isVoid(id))
        assertEquals(OPENING_MAP, g.vm.host.home(id))
    }

    @Test
    fun `un uovo di teletrasporto porta l Avatar sull altra mappa`() {
        val g = start() ?: return
        val gate = g.world.eggs().map { g.world.entry(it).item }.first {
            ExtractedForTests.game!!.typeFlags[it.shape].family == ShapeFamily.TELEPORTEGG && it.frame != 1 && it.mapnum != g.world.map
        }
        // Arrivati con un teletrasporto sopra l'uovo non si riparte subito; ci si entra camminando sì.
        assertTrue(g.moveAvatar(OPENING_MAP, Triple(gate.x, gate.y, gate.z), null))
        repeat(3) { g.step() }
        assertEquals(OPENING_MAP, g.world.map)
        val av = g.world.get(World.AVATAR)!!
        g.world.set(World.AVATAR, av.copy(x = gate.x - 1024, y = gate.y - 1024))
        g.step()
        g.world.set(World.AVATAR, av)
        g.step()
        assertEquals(gate.mapnum, g.world.map)
        assertNotNull(g.world.get(World.AVATAR))
    }

    @Test
    fun `il salvataggio tiene tutte e due le mappe`() {
        val g = start() ?: return
        val game = ExtractedForTests.game!!
        val home = g.world
        val (map, gate) = assertNotNull(g.firstGateAway())
        assertTrue(g.teleport(map, gate))
        repeat(30) { g.step() }
        val bytes = game.saveWriter.save(game.save!!, g).toBytes()
        val reloaded = game.withSave(bytes)
        assertEquals(map, reloaded.avatar()?.first)
        assertEquals(emptyList(), differences(g.world, reloaded.world(map), game::animates))
        assertEquals(emptyList(), differences(home, reloaded.world(OPENING_MAP), game::animates))
    }

    @Test
    fun `il viaggio fa le stesse cose del fork`() {
        val game = ExtractedForTests.game ?: return
        val trace = StringBuilder()
        var save = ByteArray(0)
        val report = OpeningRunner.run(
            game.world(OPENING_MAP), game.stats(), game.usecode!!, TravelScript.TICKS, newGame = false, input = TravelScript::inputAt,
            source = game.worldSource, startClock = TravelScript.START_CLOCK, before = TravelScript.before(game.typeFlags),
            finished = { g ->
                TravelScript.worldLines(g).forEach { trace.append(it).append('\n') }
                save = game.saveWriter.save(game.save!!, g).toBytes()
            },
        ) { trace.append(it).append('\n') }
        assertEquals(0, report.errors)
        assertEquals(FORK_TRAVEL_TRACE_SHA256, sha256Hex(trace.toString().encodeToByteArray()))
        assertEquals(FORK_TRAVEL_SAVE_SHA256, sha256Hex(save))
    }
}
