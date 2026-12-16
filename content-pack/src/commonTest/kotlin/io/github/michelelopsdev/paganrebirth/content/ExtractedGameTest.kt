package io.github.michelelopsdev.paganrebirth.content

import io.github.michelelopsdev.paganrebirth.content.graphics.FakeGame.flexOf
import io.github.michelelopsdev.paganrebirth.content.graphics.FakeGame.le16
import io.github.michelelopsdev.paganrebirth.content.graphics.FakeGame.le32
import io.github.michelelopsdev.paganrebirth.content.graphics.FrameJson
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsJson
import io.github.michelelopsdev.paganrebirth.content.graphics.MemoryOutput
import io.github.michelelopsdev.paganrebirth.content.graphics.ShapeInfoJson
import io.github.michelelopsdev.paganrebirth.content.graphics.ShapeSheetJson
import io.github.michelelopsdev.paganrebirth.content.graphics.TypeFlagJson
import io.github.michelelopsdev.paganrebirth.content.world.GlobItemJson
import io.github.michelelopsdev.paganrebirth.content.world.GlobJson
import io.github.michelelopsdev.paganrebirth.content.world.GlobsJson
import io.github.michelelopsdev.paganrebirth.content.world.MapItemJson
import io.github.michelelopsdev.paganrebirth.content.world.MapJson
import io.github.michelelopsdev.paganrebirth.engine.data.GameFiles
import io.github.michelelopsdev.paganrebirth.engine.data.ItemCache
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.MapReader
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFamily
import kotlinx.serialization.encodeToString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExtractedGameTest {
    // Shape 1 uovo di glob, 2 contenitore, 3 un oggetto qualsiasi.
    private val typeFlags = TypeFlagJson(
        listOf("0000000000000000", "0030000000000000", "0060000000000000", "0000000000000000")
            .mapIndexed { shape, raw -> ShapeInfoJson(shape = shape, raw = raw) },
    )

    private val records = listOf(
        MapItemJson(x = 1024, y = 1024, shape = 1, quality = 2),
        MapItemJson(x = 100, y = 100, shape = 2),
        MapItemJson(x = 1, y = 5, shape = 3),
        MapItemJson(x = 200, y = 200, shape = 3, frame = 1),
    )

    private val itemCache = ByteArray(ItemCache.OFFSETS[9] + 512).also { d ->
        fun word(column: Int, v: Int) {
            d[ItemCache.OFFSETS[column] + 2] = v.toByte()
            d[ItemCache.OFFSETS[column] + 3] = (v shr 8).toByte()
        }
        word(0, 9000)
        word(1, 12000)
        word(3, 1)
        d[ItemCache.OFFSETS[8] + 1] = 3
    }

    private fun save(vararg files: Pair<String, ByteArray>): ByteArray =
        files.fold("Ultima 8 SaveGame File.".encodeToByteArray() + 0 + le16(files.size)) { all, (name, bytes) ->
            all + le32(name.length) + name.encodeToByteArray() + le32(bytes.size) + bytes
        }

    private val nonFixed = flexOf(null, null, null, MapItem(x = 300, y = 300, shape = 3).toRecord())

    private fun folder(version: Int = CatalogOutput.EXTRACTOR_VERSION): Map<String, ByteArray> {
        fun text(value: String) = value.encodeToByteArray()
        val catalog = CatalogJson("u8-212-en-cd", version, 1, 1, listOf(CatalogFileJson("maps/003.json", 1, "")))
        return mapOf(
            CatalogOutput.FILE to text(GraphicsJson.json.encodeToString(catalog)),
            "typeflag.json" to text(GraphicsJson.json.encodeToString(typeFlags)),
            "globs.json" to text(GraphicsJson.json.encodeToString(GlobsJson(listOf(GlobJson(2, listOf(GlobItemJson(1, 2, 0, 3, 0))))))),
            "maps/003.json" to text(GraphicsJson.json.encodeToString(MapJson(3, records))),
            "shapes/0003.json" to text(GraphicsJson.json.encodeToString(ShapeSheetJson(3, 4, 2, frames = listOf(FrameJson(width = 2, height = 2))))),
            OriginalFiles.NEW_GAME to save("NONFIXED.DAT" to nonFixed, "ITEMCACH.DAT" to flexOf(itemCache)),
        )
    }

    private fun open(files: Map<String, ByteArray>): ExtractedGame =
        assertIs<Opening.Ready>(ExtractedGame.open { files[it] }).game

    @Test
    fun `oggetti di una mappa come nel gioco`() {
        val game = open(folder())
        assertEquals(listOf(3), game.maps)
        assertEquals(ShapeFamily.CONTAINER, game.typeFlags[2].family)
        val layers = game.map(3)
        val glob = MapItem(x = 1024 + 3, y = 1024 + 5, shape = 3, flags = MapReader.GLOB_FLAGS)
        assertEquals(listOf(glob, MapItem(x = 1024, y = 1024, shape = 1, quality = 2), MapItem(x = 100, y = 100, shape = 2),
            MapItem(x = 200, y = 200, shape = 3, frame = 1)), layers.fixed)
        assertEquals(listOf(MapItem(x = 300, y = 300, shape = 3)), layers.movable)
        assertEquals(listOf(1), layers.actors.map { it.shape })
        assertEquals(6, layers.all.size)
        assertEquals(3 to 9000, game.avatar()?.let { (map, avatar) -> map to avatar.x })
        assertEquals(2, game.shapeSheet(3)?.frames?.single()?.width)
        assertNull(game.shapeSheet(4))
    }

    @Test
    fun `cartella mancante o di un altro estrattore`() {
        assertEquals(Opening.Missing, ExtractedGame.open { null })
        assertEquals(Opening.Outdated(1), ExtractedGame.open { folder(version = 1)[it] })
    }

    @Test
    fun `senza partita nuova le mappe hanno solo gli oggetti fissi`() {
        val game = open(folder() - OriginalFiles.NEW_GAME)
        assertEquals(4, game.map(3).fixed.size)
        assertTrue(game.map(3).movable.isEmpty() && game.map(3).actors.isEmpty())
        assertNull(game.avatar())
        assertEquals(MapLayers(emptyList(), emptyList(), emptyList()), game.map(99))
    }

    @Test
    fun `i file originali si copiano identici`() {
        val output = MemoryOutput()
        val bytes = byteArrayOf(1, 2, 3)
        val warnings = OriginalFiles(GameFiles(mapOf("savegame/u8save.000" to bytes)), output).copy()
        assertEquals(listOf("manca USECODE/EUSECODE.FLX", "manca STATIC/GUMPAGE.DAT"), warnings)
        assertEquals(bytes.toList(), output.binaries.getValue(OriginalFiles.NEW_GAME).toList())
    }
}
