package io.github.michelelopsdev.paganrebirth.engine.render

import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.data.Globs
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.MapReader
import io.github.michelelopsdev.paganrebirth.engine.data.SaveGame
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFlag
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFormatException
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFrame
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeReader
import io.github.michelelopsdev.paganrebirth.engine.data.TypeFlags
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * L'ordine di disegno sulle mappe vere, con i casi di u8render/tests/order.rs del fork, controllati sul gioco DOS.
 * Gli oggetti: fissi, glob e mobili della partita nuova (U8SAVE.000). Senza u8.game.dir il test non fa nulla.
 */
class RealDrawOrderTest {
    private val gameFolder: File? = System.getProperty("u8.game.dir")?.let(::File)?.takeIf { it.isDirectory }

    private fun read(path: String): ByteArray = path.split('/').fold(gameFolder!!) { parent, name ->
        parent.listFiles()?.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: File(parent, name)
    }.readBytes()

    private val typeFlags by lazy { TypeFlags(read("STATIC/TYPEFLAG.DAT")) }
    private val shapes by lazy { FlexArchive(read("STATIC/U8SHAPES.FLX")) }
    private val frameCache = HashMap<Int, List<ShapeFrame>>()
    private fun frames(shape: Int): List<ShapeFrame> = frameCache.getOrPut(shape) {
        try {
            shapes.entry(shape)?.let(ShapeReader::read).orEmpty()
        } catch (_: ShapeFormatException) {
            emptyList()
        }
    }

    private fun items(map: Int): List<MapItem> {
        val fixed = FlexArchive(read("STATIC/FIXED.DAT")).entry(map)!!
        val globs = Globs(FlexArchive(read("STATIC/GLOB.FLX")))
        val nonFixed = FlexArchive(SaveGame.parse(read("SAVEGAME/U8SAVE.000"))["NONFIXED.DAT"]!!).entry(map)
        return MapReader.fixed(fixed, globs, typeFlags) + (nonFixed?.let { MapReader.nonFixed(it, typeFlags) } ?: emptyList())
    }

    private fun scene(map: Int, extra: List<MapItem> = emptyList()) = MapScene(items(map) + extra, typeFlags, ::frames)

    /** Ciò che si disegna attorno al punto (x, y, z), in ordine. */
    private fun around(scene: MapScene, x: Int, y: Int, z: Int, maxZ: Int? = null, w: Int = 240, h: Int = 240): List<MapItem> {
        val sx = Projection.screenX(x, y)
        val sy = Projection.screenY(x, y, z)
        return scene.drawOrder(ScreenRect(sx - w / 2, sy - h / 2, w, h), maxZ).map { it.item }
    }

    private fun List<MapItem>.at(shape: Int, frame: Int, x: Int, y: Int, z: Int): Int =
        indexOfFirst { it.shape == shape && it.frame == frame && it.x == x && it.y == y && it.z == z }

    @Test
    fun `il pentacolo di Gorgrond sta sopra il suo pavimento`() {
        gameFolder ?: return
        val scene = scene(12)
        val sx = Projection.screenX(18783, 20543)
        val sy = Projection.screenY(18783, 20543, 56)
        val order = scene.drawOrder(ScreenRect(sx - 120, sy - 70, 120, 70)).map { it.item }
        val pentagram = order.indexOfFirst { it.shape == 124 && it.x == 18783 && it.y == 20543 }
        assertTrue(pentagram >= 0, "il pentacolo c'è")
        val floors = order.withIndex().filter { (_, it) ->
            it.shape == 349 && it.x > 18783 - 288 && it.x - 128 < 18783 && it.y > 20543 - 288 && it.y - 128 < 20543
        }
        assertTrue(floors.isNotEmpty())
        assertTrue(floors.all { it.index < pentagram }, "il pentacolo sopra ogni mattonella sotto di lui")
    }

    @Test
    fun `prima si chiede la regola del gioco originale`() {
        gameFolder ?: return
        // Mappa, la cosa che va sopra (shape, fotogramma, x, y, z), quella che va sotto.
        val pairs = listOf(
            Triple(6, listOf(347, 13, 17535, 29567, 8), listOf(72, 1, 17535, 29567, 0)),
            Triple(3, listOf(15, 0, 8191, 2047, 96), listOf(57, 3, 8095, 2079, 104)),
            Triple(6, listOf(466, 0, 17791, 25279, 112), listOf(66, 0, 17695, 25151, 112)),
            Triple(57, listOf(465, 8, 17631, 13951, 48), listOf(152, 0, 17631, 13951, 48)),
            Triple(49, listOf(465, 10, 26015, 7263, 48), listOf(66, 1, 26015, 7295, 48)),
            Triple(28, listOf(465, 9, 8575, 17055, 56), listOf(66, 3, 8575, 17087, 56)),
            Triple(4, listOf(575, 0, 12410, 27854, 48), listOf(61, 17, 12420, 27692, 48)),
        )
        for ((map, over, under) in pairs) {
            val order = around(scene(map), over[2], over[3], over[4])
            val a = order.at(over[0], over[1], over[2], over[3], over[4])
            val b = order.at(under[0], under[1], under[2], under[3], under[4])
            if (a < 0 || b < 0) fail("mappa $map: non trovo ${if (a < 0) over else under}")
            assertTrue(a > b, "mappa $map: $over sopra $under")
        }
    }

    @Test
    fun `una cosa posata fuori dalla griglia si ordina come nell'originale`() {
        gameFolder ?: return
        val book = MapItem(shape = 607, x = 3839, y = 4699, z = 16)
        val order = around(scene(40, listOf(book)), 3839, 4699, 16)
        val side = order.at(268, 1, 3775, 4703, 0)
        val board = order.at(414, 1, 3839, 4639, 16)
        val journal = order.indexOf(book)
        assertTrue(side >= 0 && board >= 0 && journal >= 0)
        assertTrue(journal > side && journal > board, "il diario sopra il fianco del tavolo e l'asse")
        val moved = book.copy(y = 4703)
        val order2 = around(scene(40, listOf(moved)), 3839, 4703, 16)
        assertTrue(order2.at(851, 0, 3903, 4735, 0) > order2.indexOf(moved), "la ringhiera sopra il diario")
    }

    @Test
    fun `da fuori il tetto nasconde il fuoco sotto di lui`() {
        gameFolder ?: return
        val order = around(scene(12), 16703, 16063, 96)
        assertTrue(order.at(400, 9, 16703, 16063, 40) < 0, "il fuoco nascosto")
        assertTrue(order.at(412, 23, 16767, 16127, 96) >= 0, "il tetto disegnato")
    }

    @Test
    fun `due arazzi affiancati sullo stesso muro, il più vicino sopra`() {
        gameFolder ?: return
        val scene = scene(41)
        val far = scene.entries.first { it.item.shape == 329 && it.item.x == 18751 && it.item.y == 13855 }.item
        val near = scene.entries.first { it.item.shape == 329 && it.item.x == 18815 && it.item.y == 13855 }.item
        // Lo spaccato del gioco nella stanza: appena sotto il tetto più basso sopra il punto.
        val cut = scene.entries.filter {
            it.info.has(ShapeFlag.ROOF) && it.item.z > far.z && it.box.xLeft <= 18780 && 18780 <= it.item.x && it.box.yFar <= 13840 && 13840 <= it.item.y
        }.minOfOrNull { it.item.z - 1 }
        assertTrue(cut != null, "una stanza con il tetto")
        val sx = Projection.screenX(18800, 13855)
        val sy = Projection.screenY(18800, 13855, 70)
        val order = scene.drawOrder(ScreenRect(sx - 80, sy - 60, 160, 120), cut).map { it.item }
        assertTrue(order.indexOf(far) < order.indexOf(near), "l'unicorno (x 18815) sopra l'altro")
    }
}
