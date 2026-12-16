package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFamily
import io.github.michelelopsdev.paganrebirth.engine.game.DropKind
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.Place
import io.github.michelelopsdev.paganrebirth.engine.game.backpack
import io.github.michelelopsdev.paganrebirth.engine.game.canPickUp
import io.github.michelelopsdev.paganrebirth.engine.game.dropKind
import io.github.michelelopsdev.paganrebirth.engine.game.equip
import io.github.michelelopsdev.paganrebirth.engine.game.isPile
import io.github.michelelopsdev.paganrebirth.engine.game.load
import io.github.michelelopsdev.paganrebirth.engine.game.merge
import io.github.michelelopsdev.paganrebirth.engine.game.moveItem
import io.github.michelelopsdev.paganrebirth.engine.game.splitTo
import io.github.michelelopsdev.paganrebirth.engine.game.stow
import io.github.michelelopsdev.paganrebirth.engine.world.Slot
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.addInside
import io.github.michelelopsdev.paganrebirth.engine.world.container
import io.github.michelelopsdev.paganrebirth.engine.world.contents
import io.github.michelelopsdev.paganrebirth.engine.world.holds
import io.github.michelelopsdev.paganrebirth.engine.world.slotOf
import io.github.michelelopsdev.paganrebirth.engine.world.worn
import io.github.michelelopsdev.paganrebirth.engine.world.wornZ
import io.github.michelelopsdev.paganrebirth.engine.world.weight
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Le cose maneggiate dal giocatore sul gioco vero, nella casa di Devon (docs/23, blocco 2g-1): prendere, mettere nello
 * zaino e posare, mettere in un baule, indossare, dividere e unire un mucchio, lanciare. Senza u8.game.dir i test non
 * fanno nulla.
 */
class RealItemsTest {
    private fun start(): GameTick? {
        val game = ExtractedForTests.game ?: return null
        return GameTick(game.world(OPENING_MAP), game.stats(), game.usecode!!, newGame = false, source = game.worldSource)
            .also { g -> repeat(5) { g.step() } }
    }

    private fun GameTick.near(range: Int = 400): List<Int> =
        world.get(AVATAR)!!.let { a -> world.area(a.x, a.y, range).filter { it >= 256 } }

    /** Una cosa nuova sulla mappa accanto all'Avatar. */
    private fun GameTick.beside(shape: Int, quality: Int = 0): Int {
        val a = world.get(AVATAR)!!
        return world.add(MapItem(a.x + 48, a.y, a.z, shape, quality = quality), true)
    }

    @Test
    fun `le cose fisse e lontane non si prendono`() {
        val g = start() ?: return
        val why = g.near().map { g.canPickUp(it) }
        assertTrue("You can't move that." in why)
        assertTrue("You can't reach that." in why)
        assertTrue(why.any { it == null })
    }

    @Test
    fun `nello zaino e di nuovo sul pavimento`() {
        val g = start() ?: return
        val pack = assertNotNull(g.backpack())
        val id = g.near().first { g.canPickUp(it) == null && !g.world.holds(it) }
        val was = g.world.get(id)!!
        val (before, most) = g.load()
        assertNull(g.stow(id))
        assertEquals(pack, g.world.container(id))
        assertTrue(g.world.get(id)!!.flags and ItemFlag.OWNED != 0)
        assertTrue(g.load().first >= before)
        assertEquals(most, g.load().second)
        val back = Place.Map(was.x, was.y, was.z)
        assertEquals(DropKind.PUT, g.dropKind(id, back))
        assertNull(g.moveItem(id, back))
        assertNull(g.world.container(id))
        assertEquals(was.x, g.world.get(id)!!.x)
        repeat(10) { g.step() }
        assertEquals(0, g.vm.errors, g.vm.lastError)
    }

    @Test
    fun `nel baule e dal baule all Avatar`() {
        val g = start() ?: return
        val chest = g.near().first { g.world.holds(it) && g.canPickUp(it) == null && g.world.contents(it).isNotEmpty() }
        val inside = g.world.contents(chest).first()
        assertNull(g.moveItem(inside, Place.Avatar))
        assertTrue(g.world.container(inside) == AVATAR || g.world.container(inside) == g.backpack())
        assertNull(g.moveItem(inside, Place.Into(chest, 10 to 10)))
        assertEquals(chest, g.world.container(inside))
        assertEquals("It won't go in there.", g.moveItem(inside, Place.Into(inside, 0 to 0)))
    }

    @Test
    fun `indossare mette nel posto e il vecchio va nello zaino`() {
        val g = start() ?: return
        val shapes = (0 until 1024).filter { g.world.slotOf(it) == Slot.HEAD && ExtractedForTests.game!!.typeFlags[it].weight in 1..5 }
        assertTrue(shapes.size >= 1)
        val first = g.beside(shapes.first())
        assertNull(g.equip(first))
        assertEquals(AVATAR, g.world.container(first))
        assertEquals(first, g.world.worn(AVATAR, Slot.HEAD))
        assertEquals(g.world.wornZ(shapes.first()), g.world.get(first)!!.z)
        val second = g.beside(shapes.last())
        assertNull(g.equip(second))
        assertEquals(second, g.world.worn(AVATAR, Slot.HEAD))
        assertEquals(g.backpack(), g.world.container(first))
        assertTrue(g.world.get(first)!!.flags and ItemFlag.EQUIPPED == 0)
    }

    @Test
    fun `un mucchio si divide e si riunisce`() {
        val g = start() ?: return
        val tf = ExtractedForTests.game!!.typeFlags
        val coin = (0 until 1024).first { tf[it].family == ShapeFamily.QUANTITY && tf[it].weight > 0 }
        val pack = g.backpack()!!
        val pile = g.world.addInside(MapItem(shape = coin, quality = 10), pack)
        assertTrue(g.isPile(pile))
        assertNull(g.splitTo(pile, 3, Place.Into(pack, 5 to 5)))
        assertEquals(7, g.world.get(pile)!!.quality)
        val part = g.world.contents(pack).first { it != pile && g.world.get(it)!!.shape == coin }
        assertEquals(3, g.world.get(part)!!.quality)
        assertNull(g.merge(part, pile))
        assertEquals(10, g.world.get(pile)!!.quality)
        assertNull(g.world.get(part))
    }

    @Test
    fun `fuori portata si lancia e atterra`() {
        val g = start() ?: return
        // (Una cosa leggera: chi pesa più di 6 chili si lancia appena, 64 − peso in decimi + forza.)
        val id = g.near().first { g.canPickUp(it) == null && !g.world.holds(it) && g.world.weight(it) <= 20 }
        assertNull(g.stow(id))
        val a = g.world.get(AVATAR)!!
        val spots = (-6..6).flatMap { i -> (-6..6).map { j -> Place.Map(a.x + 64 * i, a.y + 64 * j, a.z) } }
        val spot = spots.firstOrNull { g.dropKind(id, it) == DropKind.THROW }
        val to = assertNotNull(spot, "nessun punto dove lanciare")
        assertNull(g.moveItem(id, to))
        repeat(90) { g.step() }
        val it = g.world.get(id)!!
        assertNull(g.world.container(id))
        assertTrue(kotlin.math.abs(it.x - to.x) + kotlin.math.abs(it.y - to.y) < 400, "atterrato a ${it.x},${it.y} invece di ${to.x},${to.y}")
        assertEquals(0, g.vm.errors, g.vm.lastError)
    }

    @Test
    fun `le mosse fisse fanno le stesse cose del fork`() {
        val game = ExtractedForTests.game ?: return
        val (run, _) = itemsRun(game)
        assertEquals(0, run.report.errors)
        assertEquals(9, run.done)
        assertEquals(FORK_ITEMS_TRACE_SHA256, run.fingerprint)
        assertEquals(FORK_ITEMS_SAVE_SHA256, run.saveFingerprint)
    }
}
