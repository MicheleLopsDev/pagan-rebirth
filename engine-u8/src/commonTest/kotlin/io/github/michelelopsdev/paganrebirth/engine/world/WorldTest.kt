package io.github.michelelopsdev.paganrebirth.engine.world

import io.github.michelelopsdev.paganrebirth.engine.data.Contained
import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.ItemWithContents
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.TypeFlags
import io.github.michelelopsdev.paganrebirth.engine.data.WorldLayers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Un mondo piccolo scritto a mano: pavimento, cassa con una moneta, l'Avatar con una moneta in tasca. */
class WorldTest {
    private object Shapes : WorldShapes {
        // Byte di TYPEFLAG: flag basse, (famiglia shl 4) or flag alte, x shl 4, (z shl 4) or y, anim, velocità, peso, volume.
        override val typeFlags = TypeFlags(
            ByteArray(8) + // 0: niente
                byteArrayOf(0x0A, 0x00, 0xF0.toByte(), 0x1F, 0, 0, 0, 0) + // 1: pavimento, solido e terra, 15 x 15 x 1
                byteArrayOf(0x0A, 0x60, 0x20, 0x22, 0, 0, 0, 0) + // 2: cassa, contenitore, solida e terra, 2 x 2 x 2
                byteArrayOf(0x00, 0x00, 0x10, 0x01, 0, 0, 0, 0) + // 3: moneta, 1 x 1 x 0
                byteArrayOf(0x00, 0x40, 0x10, 0x01, 0, 0, 0, 0) + // 4: uovo di script
                byteArrayOf(0x00, 0x04, 0x40, 0x14, 0, 0, 0, 0) + // 5: tetto, 4 x 4 x 1
                byteArrayOf(0x00, 0x00, 0x10, 0x11, 0x01, 0x01, 0, 0), // 6: fuoco animato (tipo 1, ogni fotogramma)
        )

        override fun frameCount(shape: Int) = if (shape == 6) 3 else 1
        override fun hasPixels(shape: Int, frame: Int) = frame < frameCount(shape)
    }

    private val coinInside = MapItem(x = 1, y = (20 shl 8) or 10, shape = 3) // profondità 1, finestra (10, 20)

    private fun world(): World = World.build(
        WorldLayers(
            map = 3,
            fixed = listOf(ItemWithContents(MapItem(x = 512, y = 512, z = 0, shape = 1))),
            movable = listOf(ItemWithContents(MapItem(x = 300, y = 300, z = 8, shape = 2), coinInside.toRecord())),
            actors = listOf(MapItem(x = 400, y = 400, z = 8, shape = 3, npc = 1)),
            carried = listOf(Contained(id = 300, parent = 1, item = MapItem(x = 5, y = 6, shape = 3))),
            plainFixed = listOf(MapItem(x = 512, y = 512, z = 0, shape = 1)),
        ),
        Shapes,
    )

    @Test
    fun buildLoadsContainersAndCarriedThings() {
        val w = world()
        assertEquals(listOf(256, 257, 1), w.objects())
        assertEquals(listOf(258), w.contents(257))
        assertEquals(257, w.container(258))
        assertEquals(MapItem(x = 10, y = 20, shape = 3, flags = ItemFlag.CONTAINED), w.get(258))
        assertEquals(listOf(259), w.contents(1))
        assertEquals(1, w.root(259))
        assertTrue(w.isInside(258, 257))
        assertEquals(Origin.FIXED, w.entry(0).origin)
        assertFalse(w.entry(0).glob)
        assertEquals(1, w.avatar())
    }

    @Test
    fun theRecordsOfAContainerComeBackTheSame() {
        assertEquals(coinInside.copy(flags = ItemFlag.CONTAINED).toRecord().toList(), world().contentsRecords(257).toList())
    }

    @Test
    fun newThingsGoFirstInTheirChunk() {
        val w = world()
        assertEquals(listOf(257, 1), w.searchArea(350, 350, 100))
        val coin = w.add(MapItem(x = 320, y = 320, z = 24, shape = 3), onMap = true)
        assertEquals(listOf(coin, 257, 1), w.searchArea(350, 350, 100))
        assertEquals(listOf(coin, 257, 258, 1, 259), w.searchArea(350, 350, 100, recurse = true))
    }

    @Test
    fun movingInAndOutAndDestroying() {
        val w = world()
        w.moveToMap(258, 290, 290, 24)
        assertEquals(emptyList(), w.contents(257))
        assertEquals(listOf(258), w.searchSurface(257, above = true, below = false))
        w.moveInside(258, 257, 1 to 2)
        assertEquals(listOf(258), w.contents(257))
        w.destroy(257)
        assertNull(w.get(257))
        assertEquals(MapItem(x = 300, y = 300, z = 8, shape = 3), w.get(258), "il contenuto cade dove stava la cassa")
        assertTrue(w.takeDirty().isNotEmpty())
        assertTrue(w.takeDirty().isEmpty())
    }

    @Test
    fun theEtherealStackKeepsTheLastOnTop() {
        val w = world()
        w.pushEthereal(257)
        w.pushEthereal(1)
        assertTrue(w.isVoid(257))
        assertEquals(1, w.etherealTop())
        w.remove(1)
        assertEquals(257, w.etherealTop())
        w.setVoid(257, false)
        assertNull(w.etherealTop())
        assertEquals(listOf(256, 257), w.area(300, 300, 10), "il pavimento e la cassa")
    }

    @Test
    fun collisionQuestions() {
        val w = world()
        assertTrue(w.canExistAt(3, 450, 450, 8, Exist.LAND, null), "sul pavimento")
        assertFalse(w.canExistAt(3, 450, 450, 20, Exist.LAND, null), "in aria")
        assertTrue(w.canExistAt(3, 450, 450, 20, Exist.FLOATS, null))
        assertFalse(w.canExistAt(2, 300, 300, 8, Exist.LAND, null), "dove sta già la cassa")
        assertTrue(w.canExistAt(2, 300, 300, 8, Exist.LAND, 257), "la cassa stessa non conta")
        assertTrue(w.fits(257, 300, 300, 8))
        assertEquals(8, w.floorUnder(1))
        assertTrue(w.onATop(1))
        assertEquals(Corner.NE or Corner.SE or Corner.SW or Corner.NW, w.landSupport(1, 400, 400, 8, near = false))
        assertTrue(w.canReach(1, 257, 128))
    }

    @Test
    fun aRoofIsAbove() {
        val w = world()
        w.add(MapItem(x = 512, y = 512, z = 80, shape = 5), onMap = true)
        assertEquals(80, w.ceiling(1))
        assertFalse(w.sameFloor(1, w.objects().last()))
    }

    @Test
    fun sceneryAnimates() {
        val w = world()
        val fire = w.add(MapItem(x = 200, y = 200, z = 8, shape = 6), onMap = true)
        assertEquals(1, w.animated())
        w.takeDirty()
        w.animate(1)
        assertEquals(1, w.get(fire)?.frame)
        w.animate(2)
        w.animate(3)
        assertEquals(0, w.get(fire)?.frame)
    }

    @Test
    fun anEggHatchesOncePerVisit() {
        val w = world()
        val egg = w.add(MapItem(x = 400, y = 400, z = 8, shape = 4, npcnum = 0x22), onMap = true)
        val eggs = Eggs()
        assertEquals(listOf<Hatch>(Hatch.Usecode(egg)), eggs.check(w))
        assertEquals(emptyList(), eggs.check(w))
        w.set(1, w.get(1)!!.copy(x = 1000, y = 1000))
        eggs.check(w)
        w.set(1, w.get(1)!!.copy(x = 400, y = 400))
        assertEquals(listOf<Hatch>(Hatch.Usecode(egg)), eggs.check(w))
    }

    @Test
    fun eggRangeBox() {
        val egg = MapItem(x = 1000, y = 2000, z = 48, npcnum = 0x21)
        // (Un'impronta di 64 per lato, con l'angolo lontano.)
        fun at(x: Int, y: Int, z: Int) = Eggs.inRange(egg, x - 64, y - 64, x, y, z)
        assertTrue(at(1000, 2000, 48))
        assertTrue(at(936, 1968, 48), "arriva appena ai bordi vicini")
        assertTrue(!at(935, 2000, 48) && !at(1000, 1967, 48))
        assertTrue(at(1127, 2000, 48) && !at(1128, 2000, 48), "il bordo lontano, da oltre")
        assertTrue(at(1000, 2000, 96) && !at(1000, 2000, 97) && !at(1000, 2000, -1), "48 sopra o sotto")
        val line = egg.copy(npcnum = 0)
        assertTrue(Eggs.inRange(line, 960, 1960, 1024, 2024, 48), "raggio zero: il suo punto")
        assertFalse(Eggs.inRange(line, 1000, 1960, 1064, 2024, 48))
    }

    @Test
    fun theFastAreaCoversWhatShows() {
        for ((view, reach) in listOf((320f to 200f) to (7 to 3), (640f to 400f) to (9 to 5), (1920f to 1200f) to (15 to 10))) {
            val f = FastArea(view)
            assertEquals(reach, f.reach(), "$view")
            val hw = view.first.toInt() / 2
            val hh = view.second.toInt() / 2
            for (at in listOf(20_000 to 20_000, 20_511 to 20_000, 20_000 to 20_511, 20_511 to 20_511)) {
                for ((sx, sy) in listOf(-hw to -hh, hw to -hh, -hw to hh, hw to hh, 0 to 0)) {
                    // (Sul pavimento: lo schermo (sx, sy) dall'Avatar è il mondo (4sy + 2sx, 4sy - 2sx).)
                    assertTrue(f.holds(at, at.first + 4 * sy + 2 * sx, at.second + 4 * sy - 2 * sx), "$view da $at: ($sx, $sy)")
                }
            }
        }
        assertFalse(FastArea().holds(20_000 to 20_000, 20_000 + 8 * 512, 20_000), "8 regioni lontano")
    }

    @Test
    fun theFastAreaFollowsTheAvatar() {
        val w = world()
        val change = FastArea().update(w, 400 to 400)
        assertEquals(listOf(256, 257, 1), change.entered)
        assertTrue(w.isFast(257))
        val away = FastArea().update(w, 100_000 to 100_000)
        assertEquals(listOf(256, 257, 1), away.left)
    }
}
