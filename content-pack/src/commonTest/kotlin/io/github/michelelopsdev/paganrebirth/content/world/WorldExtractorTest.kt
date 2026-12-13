package io.github.michelelopsdev.paganrebirth.content.world

import io.github.michelelopsdev.paganrebirth.content.graphics.FakeGame.flexOf
import io.github.michelelopsdev.paganrebirth.content.graphics.FakeGame.le16
import io.github.michelelopsdev.paganrebirth.content.graphics.FakeGame.le32
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsJson
import io.github.michelelopsdev.paganrebirth.content.graphics.MemoryOutput
import io.github.michelelopsdev.paganrebirth.engine.data.GameFiles
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WorldExtractorTest {
    // Mappa 1 con due record; glob 2 con un oggetto.
    private val record = MapItem(x = 1023, y = 511, z = 48, shape = 2, quality = 750)
    private val fixed = flexOf(null, record.toRecord() + MapItem(shape = 7, frame = 1).toRecord())
    private val globs = flexOf(null, null, le16(1) + byteArrayOf(3, 4, 8) + le16(30) + byteArrayOf(1))

    // ANIM.DAT: la tabella delle 2.048 shape, poi solo la shape 1 (l'Avatar), azione 0 con 1 fotogramma per direzione.
    private val anim = run {
        val table = 2048 * 4
        val bytes = ByteArray(table + 64 * 4 + 4 + 8 * 6)
        le32(table).copyInto(bytes, 4)
        le32(table + 256).copyInto(bytes, table)
        byteArrayOf(1, 0, 0, 0).copyInto(bytes, table + 256)
        for (dir in 0 until 8) byteArrayOf(dir.toByte(), 0, 0, 0, 0, 0).copyInto(bytes, table + 260 + dir * 6)
        bytes
    }

    // WPNOVLAY.DAT: azione 0, un modo di impugnare; direzione 2 con l'arma, le altre senza.
    private val overlay = flexOf(ByteArray(8 * 4).also { byteArrayOf(1, -2, 5, 0).copyInto(it, 2 * 4) })

    private val game = GameFiles(
        mapOf(
            "STATIC/FIXED.DAT" to fixed,
            "STATIC/GLOB.FLX" to globs,
            "STATIC/ANIM.DAT" to anim,
            "STATIC/WPNOVLAY.DAT" to overlay,
        ),
    )

    @Test
    fun `scrive mappe, glob, animazioni e armi`() {
        val output = MemoryOutput()
        val report = WorldExtractor(game, output).extract()
        assertEquals(setOf("maps/001.json", "globs.json", "anim.json", "weapon-overlay.json"), output.texts.keys)
        assertEquals(WorldReport(filesWritten = 4, maps = 1, records = 2, globs = 1, animatedShapes = 1, overlayActions = 1), report)
    }

    @Test
    fun `i JSON si rileggono con i valori del file`() {
        val output = MemoryOutput()
        WorldExtractor(game, output).extract()
        val map = GraphicsJson.json.decodeFromString<MapJson>(output.texts.getValue("maps/001.json"))
        assertEquals(MapItemJson(x = 1023, y = 511, z = 48, shape = 2, quality = 750), map.items[0])
        assertEquals(MapItemJson(shape = 7, frame = 1), map.items[1])
        val glob = GraphicsJson.json.decodeFromString<GlobsJson>(output.texts.getValue("globs.json")).globs.single()
        assertEquals(GlobJson(2, listOf(GlobItemJson(3, 4, 8, 30, 1))), glob)
        val action = GraphicsJson.json.decodeFromString<AnimJson>(output.texts.getValue("anim.json")).shapes.single().actions.single()
        assertEquals(5, action.directions[5].single().frame)
        val weapon = GraphicsJson.json.decodeFromString<WeaponOverlayJson>(output.texts.getValue("weapon-overlay.json")).actions.single()
        assertEquals(OverlayFrameJson(1, -2, 5), weapon.kinds[0][2][0])
        assertNull(weapon.kinds[0][0][0])
    }

    @Test
    fun `si può estrarre una parte sola`() {
        val output = MemoryOutput()
        WorldExtractor(game, output).extract(setOf(WorldKind.ANIM))
        assertEquals(setOf("anim.json"), output.texts.keys)
    }
}
