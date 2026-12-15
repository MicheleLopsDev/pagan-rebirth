package io.github.michelelopsdev.paganrebirth.engine.film

import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.data.Palette
import io.github.michelelopsdev.paganrebirth.engine.data.WeaponTable
import io.github.michelelopsdev.paganrebirth.engine.data.bytesOf
import io.github.michelelopsdev.paganrebirth.engine.data.flexOf
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class SkfTest {
    private fun le16(v: Int) = bytesOf(v, v shr 8)

    /** Un'immagine del filmato: tipo 2, poi un fotogramma senza compressione; [rows] sono le righe già codificate. */
    private fun picture(width: Int, xoff: Int, yoff: Int, rows: List<ByteArray>): ByteArray {
        val height = rows.size
        var offset = 0
        val lines = rows.foldIndexed(ByteArray(0)) { y, all, row -> (all + le16(offset + (height - y) * 2)).also { offset += row.size } }
        return le16(2) + le16(0) + le16(width) + le16(height) + le16(xoff) + le16(yoff) + lines + rows.fold(ByteArray(0)) { a, r -> a + r }
    }

    private fun palette(index: Int, red: Int): ByteArray = le16(1) + ByteArray(768).also { it[index * 3] = red.toByte() }

    // Voci: 1 palette (indice 5 rosso), 2 immagine 2x1 di indice 5 a (0,0), 3 immagine 2x1 con un buco a sinistra
    // e indice 6 a destra, 4 sottotitolo, 5 battuta mono, 6 battuta stereo, 7 tipo sconosciuto.
    private val skf = Skf(
        FlexArchive(
            flexOf(
                le16(0) + le16(9) + le16(0) + le16(3) + le16(14) + le16(5) + le16(0xFFFF) + le16(0) + le16(0),
                palette(5, 63),
                picture(2, 0, 0, listOf(bytesOf(0, 2, 5, 5))),
                picture(2, 0, 0, listOf(bytesOf(1, 1, 6))),
                le16(17) + le16(0) + le16(150) + "Avatar...".encodeToByteArray() + bytesOf(0),
                le16(13) + ByteArray(4) + le16(11111) + bytesOf(1) + ByteArray(25) + bytesOf(0, 0x7F, 0x80),
                le16(13) + ByteArray(4) + le16(22050) + bytesOf(2) + ByteArray(25) + bytesOf(10, 20, -10, -30),
                le16(99) + ByteArray(4),
            ),
        ),
    )

    @Test
    fun `eventi fino a 0xFFFF con il loro nome`() {
        assertEquals(listOf(SkfEvent(0, 9, 0), SkfEvent(3, 14, 5)), skf.events)
        assertEquals(listOf("fadeIn", "playSound"), skf.events.map { it.name })
    }

    @Test
    fun `voci per tipo`() {
        assertIs<SkfObject.PaletteChange>(skf.objectAt(1))
        assertEquals(2, assertIs<SkfObject.Picture>(skf.objectAt(2)).frame.width)
        assertEquals(SkfObject.Subtitle(150, "Avatar..."), skf.objectAt(4))
        val mono = assertIs<SkfObject.Line>(skf.objectAt(5)).sample
        assertEquals(11111, mono.rate)
        assertContentEquals(bytesOf(0x80, 0xFF, 0x00), mono.pcm)
        val stereo = assertIs<SkfObject.Line>(skf.objectAt(6)).sample
        assertContentEquals(bytesOf(128 + 15, 128 - 20), stereo.pcm)
        assertEquals(SkfObject.Other, skf.objectAt(7))
        assertEquals(SkfObject.Other, skf.objectAt(0))
    }

    @Test
    fun `un'immagine con un buco lascia sotto la precedente`() {
        val screen = FilmScreen()
        screen.draw(assertIs<SkfObject.Picture>(skf.objectAt(2)).frame)
        screen.draw(assertIs<SkfObject.Picture>(skf.objectAt(3)).frame)
        assertEquals(listOf(5, 6, 0), listOf(screen.index(0, 0), screen.index(1, 0), screen.index(2, 0)))
        assertEquals(0xFF000000.toInt(), screen.argb()[0])
        screen.palette = assertIs<SkfObject.PaletteChange>(skf.objectAt(1)).palette
        assertEquals(Palette.argb(255, 0, 0), screen.argb()[0])
    }

    @Test
    fun `la tabella delle armi come nel test del fork`() {
        val exe = ByteArray(5) { 0xAA.toByte() } + bytesOf(0xF1, 0, 0xF3, 0, 0xF4, 0, 0xF5, 0) + bytesOf(0x8E, 1, 0, 0, 0, 0) +
            bytesOf(0xA2, 1, 3, 7, 3, 0, 0, 0, 2, 0) + "wpnovlay.dat".encodeToByteArray() + bytesOf(0)
        val table = WeaponTable.parse(exe)!!
        assertEquals(listOf(241, 243, 244, 245, 398), table.holdShapes)
        assertEquals(1, table.weapons.size)
        val dagger = table[418]!!
        assertEquals(listOf(3, 7, 3, 2), listOf(dagger.hold, dagger.modifier, dagger.base, dagger.damageType))
        assertNull(WeaponTable.parse(ByteArray(100)))
    }

    @Test
    fun `byte a caso non fanno cadere niente`() {
        val random = Random(7)
        repeat(300) {
            val film = Skf(FlexArchive(flexOf(random.nextBytes(random.nextInt(0, 60)), *Array(5) { random.nextBytes(random.nextInt(0, 900)) })))
            val screen = FilmScreen()
            for (i in 0 until film.objectCount) (film.objectAt(i) as? SkfObject.Picture)?.let { screen.draw(it.frame) }
            WeaponTable.parse(random.nextBytes(200) + bytesOf(0xF1, 0, 0xF3, 0, 0xF4, 0, 0xF5, 0) + random.nextBytes(100))
        }
    }
}
