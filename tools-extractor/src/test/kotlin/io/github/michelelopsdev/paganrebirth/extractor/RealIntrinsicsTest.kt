package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFlag
import io.github.michelelopsdev.paganrebirth.engine.usecode.IntrinsicTable
import io.github.michelelopsdev.paganrebirth.engine.usecode.Request
import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent
import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeEvent
import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeVm
import io.github.michelelopsdev.paganrebirth.engine.usecode.WorldHost
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.addInside
import io.github.michelelopsdev.paganrebirth.engine.world.container
import io.github.michelelopsdev.paganrebirth.engine.world.contents
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import io.github.michelelopsdev.paganrebirth.engine.world.pushEthereal
import io.github.michelelopsdev.paganrebirth.engine.world.weight
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Le funzioni native degli oggetti sul mondo vero della mappa 3, come i test del fork (tests/intrinsics.rs) che
 * le confrontano con ScummVM. Senza u8.game.dir i test non fanno nulla.
 */
class RealIntrinsicsTest {
    private class Fixture {
        val game = ExtractedForTests.game!!
        val world: World = game.world(3)
        val stats = game.stats()
        val vm = UsecodeVm(game.usecode!!, WorldHost(world, stats), IntrinsicTable)
        val av: MapItem = world.get(AVATAR)!!
        val pack = world.contents(AVATAR).first { world.get(it)!!.shape == BACKPACK }

        fun call(number: Int, name: String, args: ByteArray): Int {
            assertEquals(name, IntrinsicTable.name(number), "funzione nativa 0x${number.toString(16)}")
            return vm.callIntrinsic(number, args)
        }

        fun put(shape: Int, x: Int, y: Int, z: Int, quality: Int = 0) =
            world.add(MapItem(x = x, y = y, z = z, shape = shape, quality = quality), true)

        /** Il puntatore di uno script a un WorldPoint (x, y, z a un byte): nelle globali, perché non c'è una pila. */
        fun point(x: Int, y: Int, z: Int): ByteArray {
            val at = 0x100
            vm.globals.write(at, u16(x) + u16(y) + byteArrayOf(z.toByte()))
            return u32(0x8001_0000.toInt() or at)
        }

        fun top(id: Int) = world.entry(world.index(id)!!).z1
    }

    private fun fixture(): Fixture? = ExtractedForTests.game?.let { Fixture() }

    @Test
    fun `destroy rovescia il contenuto e risparmia l'Avatar`() {
        val g = fixture() ?: return
        val inside = listOf(g.world.addInside(MapItem(shape = GOLD, quality = 5), g.pack), g.world.addInside(MapItem(shape = GOLD, quality = 2), g.pack))
        // Una borsa portata: le sue cose vanno a chi la portava.
        g.call(0x3A, "Item::destroy", self(g.pack))
        assertNull(g.world.get(g.pack))
        assertTrue(inside.all { g.world.container(it) == AVATAR }, "finite all'Avatar")
        // Una borsa per terra: le sue cose restano dove stava.
        val bag = g.put(BACKPACK, g.av.x + 64, g.av.y, g.av.z)
        val coin = g.world.addInside(MapItem(shape = GOLD, quality = 5), bag)
        g.call(0x3A, "Item::destroy", self(bag))
        val c = assertNotNull(g.world.get(coin), "le monete ci sono ancora")
        assertEquals(listOf(null, g.av.x + 64, g.av.y, g.av.z), listOf(g.world.container(coin), c.x, c.y, c.z))
        assertEquals(0, c.flags and ItemFlag.CONTAINED)
        // Mai l'Avatar.
        g.call(0x3A, "Item::destroy", self(AVATAR))
        assertNotNull(g.world.get(AVATAR))
    }

    @Test
    fun `destroyContents svuota fino in fondo`() {
        val g = fixture() ?: return
        val inner = g.world.addInside(MapItem(shape = BACKPACK), g.pack)
        val deep = g.world.addInside(MapItem(shape = GOLD, quality = 1), inner)
        g.call(0x3C, "Container::destroyContents", self(g.pack))
        assertNotNull(g.world.get(g.pack), "la borsa resta")
        assertTrue(g.world.contents(g.pack).isEmpty())
        assertTrue(listOf(inner, deep).all { g.world.get(it) == null }, "niente si rovescia fuori")
    }

    @Test
    fun `move toglie dalle borse e le posizioni sono quelle del contenitore esterno`() {
        val g = fixture() ?: return
        val thing = g.world.addInside(MapItem(shape = GOLD, quality = 3), g.pack)
        assertEquals(g.av.x, g.call(0x03, "Item::getX", self(thing)), "dove sta chi la porta (getLocationAbsolute)")
        g.call(0x3E, "Item::move", args(thing, g.av.x + 96, g.av.y, g.av.z))
        val it = g.world.get(thing)!!
        assertEquals(listOf(null, g.av.x + 96, g.av.y, g.av.z), listOf(g.world.container(thing), it.x, it.y, it.z))
        assertEquals(0, it.flags and ItemFlag.CONTAINED)
        assertTrue(g.world.entry(g.world.index(thing)!!).present(), "sulla mappa")
    }

    @Test
    fun `la qualita risponde secondo la famiglia`() {
        val g = fixture() ?: return
        val gold = g.put(GOLD, 0, 0, 0, quality = 37)
        assertEquals(37, g.call(0x13, "Item::getQuantity", self(gold)))
        assertEquals(0, g.call(0x11, "Item::getQuality", self(gold)), "le monete hanno una quantità, non una qualità")
        assertEquals(37, g.call(0x19, "Item::getQ", self(gold)), "getQ è grezzo")
        val w = g.game.typeFlags[GOLD].weight
        assertEquals((w * 37 + 9) / 10, g.call(0x2C, "Item::getWeight", self(gold)), "un decimo ciascuna, in su")
    }

    @Test
    fun `create risponde uno e mette la cosa nel vuoto`() {
        val g = fixture() ?: return
        assertEquals(1, g.call(0x32, "Item::create", u32(0) + u16(GOLD) + u16(0)))
        val made = assertNotNull(g.call(0xD1, "Item::getEtherealTop", ByteArray(0)).takeIf { it != 0 })
        assertTrue(g.world.isVoid(made))
    }

    @Test
    fun `legalMoveToPoint si ferma ai muri`() {
        val g = fixture() ?: return
        val up = g.av.z + 120 // (aria libera: intorno solo quello che mettiamo noi)
        assertTrue(g.game.typeFlags[BARREL].has(ShapeFlag.SOLID))
        g.put(BARREL, g.av.x + 320, g.av.y, up)
        val gold = g.put(GOLD, g.av.x + 64, g.av.y, up)
        fun move(x: Int, abort: Int) = g.call(0x40, "Item::legalMoveToPoint", self(gold) + g.point(x, g.av.y, up) + u16(abort) + u16(0))
        fun at() = g.world.get(gold)!!.let { Triple(it.x, it.y, it.z) }
        assertEquals(1, move(g.av.x + 128, 0), "libero")
        assertEquals(Triple(g.av.x + 128, g.av.y, up), at())
        assertEquals(0, move(g.av.x + 512, 1), "bloccato, e gli si dice di rinunciare")
        assertEquals(Triple(g.av.x + 128, g.av.y, up), at(), "resta dov'è")
        assertEquals(0, move(g.av.x + 512, 0), "bloccato")
        val x = at().first
        assertTrue(x > g.av.x + 128 && x <= g.av.x + 320 - 64, "si ferma prima del barile: ${x - g.av.x}")
        assertTrue(Request.Moved(gold) in g.vm.requests)
    }

    @Test
    fun `le cose entrano nei contenitori secondo posto e peso`() {
        val g = fixture() ?: return
        fun newIn(shape: Int, into: Int) = g.call(0x34, "Item::legalCreateInCont", u32(0) + u16(shape) + u16(0) + u16(into) + u16(0))
        assertEquals(1, newIn(GOLD, g.pack))
        val coin = g.world.contents(g.pack).first { g.world.get(it)!!.shape == GOLD }
        assertNotEquals(0, g.world.get(coin)!!.flags and ItemFlag.OWNED, "dell'Avatar")
        assertEquals(0, newIn(GOLD, coin), "le monete non tengono niente")
        // legalMoveToContainer: un barile (posto 201) non entra in un baule (200); una moneta sì.
        val chest = g.put(CHEST, g.av.x + 256, g.av.y, g.av.z)
        val barrel = g.put(BARREL, g.av.x + 512, g.av.y, g.av.z)
        fun into(id: Int, c: Int) = g.call(0x41, "Item::legalMoveToContainer", self(id) + self(c) + u16(0))
        assertEquals(0, into(barrel, chest), "non c'è posto")
        assertEquals(1, into(coin, chest))
        assertEquals(chest, g.world.container(coin))
        // E l'Avatar porta solo tanto: un barile pesa 2550 decimi, più di quanto porti anche il più forte.
        g.stats[AVATAR] = g.stats[AVATAR]!!.copy(str = 25)
        assertEquals(0, into(barrel, g.pack), "troppo pesante")
        // Le cose sciolte non vanno sull'Avatar stesso (una di ogni cosa indossata e uno zaino): resta nel vuoto.
        val loose = g.world.add(MapItem(shape = GOLD, quality = 1), false)
        g.world.pushEthereal(loose)
        g.call(0x37, "Item::popToContainer", self(0) + u16(AVATAR))
        assertNull(g.world.container(loose))
        assertTrue(g.world.isVoid(loose))
    }

    @Test
    fun `portata, distanza, peso sopra e area veloce`() {
        val g = fixture() ?: return
        val up = g.av.z + 160 // (aria libera)
        val a = g.put(CHEST, g.av.x, g.av.y, up)
        val b = g.put(GOLD, g.av.x + 300, g.av.y, up, quality = 1)
        val bdx = g.game.typeFlags[GOLD].dims().x
        assertEquals(300 - bdx, g.call(0x56, "Item::getRange", self(a) + u16(b)), "lo spazio tra le scatole")
        fun reach(r: Int) = g.call(0x55, "Item::canReach", self(a) + u16(b) + u16(r))
        assertEquals(1, reach(400))
        assertEquals(0, reach(100), "troppo lontano")
        g.put(BARREL, g.av.x + 150, g.av.y + 32, up)
        assertEquals(0, reach(400), "un barile in mezzo")
        // getSurfaceWeight: quello che le sta sopra, pile su pile.
        val c2 = g.put(CHEST, g.av.x - 8, g.av.y - 8, g.top(a))
        g.put(GOLD, g.av.x - 16, g.av.y - 16, g.top(c2), quality = 100)
        assertEquals(g.world.weight(c2) + 10, g.call(0x2E, "Item::getSurfaceWeight", self(a)))
        // grab: quello che stava sopra deve cadere.
        g.call(0x47, "Item::grab", self(a))
        assertTrue(Request.Fall(c2) in g.vm.requests, "il baule sopra cade")
        // enterFastArea: dentro, e il suo evento gira, anche una seconda volta (ITEM.C).
        val shape = (1 until 1024).first { g.game.usecode!!.event(it, UsecodeEvent.ENTER_FAST_AREA) != null }
        val far = g.put(shape, g.av.x + 4000, g.av.y + 4000, g.av.z)
        assertTrue(!g.world.isFast(far))
        assertNotEquals(0, g.call(0x67, "Item::enterFastArea", self(far)), "il suo evento gira")
        assertTrue(g.world.isFast(far))
        assertNotEquals(0, g.call(0x67, "Item::enterFastArea", self(far)), "e di nuovo")
    }

    @Test
    fun `ascend porta su quello che ci sta sopra`() {
        val g = fixture() ?: return
        // Un montacarichi (PLATFORM) in aria libera, con una moneta sopra.
        val (px, py, pz) = Triple(g.av.x + 2000, g.av.y + 2000, g.av.z + 160)
        val p = g.put(PLATFORM, px, py, pz)
        val coin = g.put(GOLD, px - 32, py - 32, g.top(p), quality = 1)
        fun up(dz: Int) = g.call(0x2B, "Item::ascend", self(p) + u16(dz))
        assertEquals(1, up(8))
        assertEquals(listOf(pz + 8, g.top(p)), listOf(g.world.get(p)!!.z, g.world.get(coin)!!.z), "tutti e due su di 8")
        // Qualcosa di solido sopra lo ferma prima (ma non quello che ci sta sopra).
        g.put(BARREL, px - 160, py - 160, g.top(p) + 16)
        assertEquals(0, up(40), "bloccato")
        assertEquals(pz + 8 + 16, g.world.get(p)!!.z, "fin dove è arrivato")
        assertEquals(g.top(p), g.world.get(coin)!!.z, "la moneta ci sta ancora sopra")
        assertEquals(1, up(-16))
        assertEquals(g.top(p), g.world.get(coin)!!.z, "e giù di nuovo")
    }

    @Test
    fun `openGump e closeGump avvisano l'interfaccia`() {
        val g = fixture() ?: return
        g.call(0x4C, "Item::openGump", self(g.pack) + u16(10))
        assertNotEquals(0, g.world.get(g.pack)!!.flags and ItemFlag.GUMP_OPEN)
        g.call(0x4D, "Item::closeGump", self(g.pack))
        assertEquals(0, g.world.get(g.pack)!!.flags and ItemFlag.GUMP_OPEN)
        assertEquals(listOf(UiEvent.OpenGump(g.pack, 10), UiEvent.CloseGump(g.pack)), g.vm.events.toList())
    }

    @Test
    fun `isDead conta come morto chi non c'e`() {
        val g = fixture() ?: return
        assertEquals(0, g.call(0x8C, "Actor::isDead", self(AVATAR)))
        val rock = g.put(GOLD, 0, 0, 0)
        assertEquals(1, g.call(0x8C, "Actor::isDead", self(rock)), "non è proprio un personaggio")
    }

    @Test
    fun `suoni e musica`() {
        val g = fixture() ?: return
        g.call(0xEC, "AudioProcess::playSFX", u16(5))
        g.call(0xF4, "AudioProcess::stopSFX", u16(5))
        g.call(0xBB, "MusicProcess::playMusic", byteArrayOf(0x85.toByte(), 0))
        g.call(0xF8, "MusicProcess::stopMusic", ByteArray(0))
        g.call(0xB4, "Ultima8Engine::closeItemGumps", ByteArray(0))
        assertEquals(
            listOf(UiEvent.Sfx(5, 0, false), UiEvent.StopSfx(5, 0), UiEvent.Music(5), UiEvent.Music(0), UiEvent.CloseItemGumps),
            g.vm.events.toList(),
            "stopSFX solo quello senza cosa; il bit alto non fa parte del brano",
        )
    }

    @Test
    fun `setDead aspetta dietro un colpo dello stesso turno`() {
        val g = fixture() ?: return
        g.call(0x8D, "Actor::setDead", self(DEVON))
        assertTrue(g.stats[DEVON]!!.dead, "subito se non c'è niente in coda")
        g.call(0x8E, "Actor::clrDead", self(DEVON))
        g.call(0x53, "Item::receiveHit", args(DEVON, AVATAR, 0, 1, 0x80))
        g.call(0x8D, "Actor::setDead", self(DEVON))
        assertTrue(!g.stats[DEVON]!!.dead, "non prima del colpo")
        assertEquals(listOf(Request.Hit(DEVON, AVATAR, 0, 1, 0x80), Request.SetDead(DEVON, true)), g.vm.requests.toList())
    }

    @Test
    fun `numeri dei personaggi e cose indossate`() {
        val g = fixture() ?: return
        assertEquals(15, g.call(0xA3, "Actor::getStr", self(AVATAR)))
        g.call(0xA8, "Actor::setStr", args(AVATAR, 300))
        assertEquals(255, g.stats[AVATAR]!!.str, "al massimo 255")
        assertEquals(0, g.call(0xA3, "Actor::getStr", self(g.pack)), "una cosa non ha numeri")
        val weapon = (1 until 1024).first { g.game.typeFlags[it].equip == 6 }
        val sword = g.put(weapon, g.av.x + 64, g.av.y, g.av.z)
        assertEquals(1, g.call(0xB3, "Actor::setEquip", args(AVATAR, 5, sword)))
        assertEquals(sword, g.call(0xB2, "Actor::getEquip", args(AVATAR, 5)))
        val other = g.put(weapon, g.av.x + 96, g.av.y, g.av.z)
        assertEquals(0, g.call(0xB3, "Actor::setEquip", args(AVATAR, 5, other)), "ne ha già una")
    }

    @Test
    fun `numeri a caso, testi e domande`() {
        val g = fixture() ?: return
        val rolls = List(50) { g.call(0xB6, "random", u16(6)) }
        assertTrue(rolls.all { it in 0..5 } && rolls.toSet().size > 1)
        assertEquals(7, g.call(0xB7, "rndRange", u16(7) + u16(3)), "hi <= lo: lo")
        val text = g.call(0xB9, "numToStr", u16(-12 and 0xFFFF))
        assertEquals("-12", g.vm.heap.string(text))
        val pid = g.call(0x49, "Item::bark", self(AVATAR) + u16(text))
        assertEquals(listOf(UiEvent.Bark(pid, AVATAR, "-12")), g.vm.events.toList())
    }

    companion object {
        const val GOLD = 143
        const val CHEST = 78
        const val BARREL = 115
        const val BACKPACK = 529
        const val PLATFORM = 549
        const val DEVON = 2

        fun u16(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte())
        fun u32(v: Int) = u16(v) + u16(v shr 16)

        /** Il puntatore di uno script a un oggetto (il primo argomento delle funzioni "membro"). */
        fun self(id: Int) = u32(0x8000_0000.toInt() or id)

        fun args(id: Int, vararg rest: Int) = rest.fold(self(id)) { a, v -> a + u16(v) }
    }
}
