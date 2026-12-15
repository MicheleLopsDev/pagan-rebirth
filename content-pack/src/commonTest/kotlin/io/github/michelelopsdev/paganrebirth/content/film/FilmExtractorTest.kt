package io.github.michelelopsdev.paganrebirth.content.film

import io.github.michelelopsdev.paganrebirth.content.audio.WavFile
import io.github.michelelopsdev.paganrebirth.content.graphics.FakeGame.flexOf
import io.github.michelelopsdev.paganrebirth.content.graphics.FakeGame.le16
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsJson
import io.github.michelelopsdev.paganrebirth.content.graphics.MemoryOutput
import io.github.michelelopsdev.paganrebirth.engine.data.GameFiles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FilmExtractorTest {
    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    /** Un'immagine del filmato 2x1 di un solo indice (come in SkfTest). */
    private fun picture(index: Int) =
        le16(2) + le16(0) + le16(2) + le16(1) + le16(0) + le16(0) + le16(2) + bytes(0, 2, index, index)

    private val film = flexOf(
        le16(0) + le16(9) + le16(0) + le16(3) + le16(14) + le16(5) + le16(0xFFFF) + le16(0) + le16(0),
        le16(1) + ByteArray(768).also { it[5 * 3] = 63 },
        picture(5),
        picture(6),
        le16(17) + le16(0) + le16(150) + "Avatar...".encodeToByteArray() + bytes(0),
        le16(13) + ByteArray(4) + le16(11111) + bytes(1) + ByteArray(25) + bytes(0, 0x7F, 0x80),
    )

    private val exe = ByteArray(5) + bytes(0xF1, 0, 0xF3, 0, 0xF4, 0, 0xF5, 0) + bytes(0x8E, 1, 0, 0, 0, 0) +
        bytes(0xA2, 1, 3, 7, 3, 0, 0, 0, 2, 0) + "wpnovlay.dat".encodeToByteArray() + bytes(0)

    private val files = mapOf("STATIC/EINTRO.SKF" to film, "STATIC/ENDGAME.SKF" to film, "U8.EXE" to exe)

    @Test
    fun `immagini, battute, JSON dei filmati e delle armi`() {
        val output = MemoryOutput()
        val report = FilmExtractor(GameFiles(files), output).extract()
        assertEquals(listOf(2, 4, 2, 2, 1), listOf(report.films, report.pictures, report.lines, report.subtitles, report.weapons))
        assertEquals(emptyList(), report.warnings)
        assertEquals(9, report.filesWritten)
        assertEquals(setOf("films/intro/0001.png", "films/intro/0002.png", "films/endgame/0001.png", "films/endgame/0002.png"), output.pngs.keys)
        val (size, argb) = output.pngs.getValue("films/intro/0002.png")
        assertEquals(320 to 200, size)
        assertEquals(0xFF000000.toInt(), argb[1])
        assertEquals(WavFile.HEADER_SIZE + 3, output.binaries.getValue("films/intro/line-005.wav").size)

        val intro = GraphicsJson.json.decodeFromString<FilmJson>(output.texts.getValue("films/intro.json"))
        assertEquals(listOf(320, 200, 15, 2), listOf(intro.width, intro.height, intro.frameRate, intro.pictures))
        assertEquals(listOf(FilmEventJson(0, 9, "fadeIn", 0), FilmEventJson(3, 14, "playSound", 5)), intro.events)
        assertEquals(listOf("palette", "picture", "picture", "subtitle", "line"), intro.objects.map { it.type })
        assertEquals(FilmObjectJson(4, "subtitle", y = 150, text = "Avatar..."), intro.objects[3])

        val weapons = GraphicsJson.json.decodeFromString<WeaponsJson>(output.texts.getValue("weapons.json"))
        assertEquals(listOf(241, 243, 244, 245, 398), weapons.holdShapes)
        assertEquals(listOf(WeaponJson(418, 3, 3, 7, 0, 0, 0, 2)), weapons.weapons)
    }

    @Test
    fun `la palette arriva sui pixel`() {
        val output = MemoryOutput()
        FilmExtractor(GameFiles(files), output).extract(setOf(FilmKind.FILMS))
        assertEquals(0xFFFF0000.toInt(), output.pngs.getValue("films/intro/0001.png").second[0])
    }

    @Test
    fun `senza file un avviso per ciascuno`() {
        val report = FilmExtractor(GameFiles(emptyMap()), MemoryOutput()).extract()
        assertEquals(3, report.warnings.size)
        assertTrue(report.warnings.last().startsWith("manca U8.EXE"))
        val noTable = FilmExtractor(GameFiles(mapOf("U8.EXE" to ByteArray(100))), MemoryOutput()).extract(setOf(FilmKind.WEAPONS))
        assertEquals(listOf("U8.EXE: tabella delle armi non trovata"), noTable.warnings)
    }

    @Test
    fun `si può estrarre una parte sola`() {
        val output = MemoryOutput()
        FilmExtractor(GameFiles(files), output).extract(setOf(FilmKind.WEAPONS))
        assertEquals(setOf("weapons.json"), output.texts.keys)
        assertTrue(output.pngs.isEmpty())
    }
}
