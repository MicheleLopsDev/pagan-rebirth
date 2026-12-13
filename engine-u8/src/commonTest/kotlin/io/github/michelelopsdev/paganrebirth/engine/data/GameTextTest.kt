package io.github.michelelopsdev.paganrebirth.engine.data

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GameTextTest {
    @Test
    fun `le lettere italiane e tedesche vanno e tornano`() {
        val game = bytesOf(0x85, 0x8A, 0x82, 0x8D, 0x95, 0x97) + "Gr".encodeToByteArray() + bytesOf(0x81, 0xE1, 0x65)
        assertEquals("àèéìòùGrüße", GameText.decode(game))
        assertContentEquals(game, GameText.encode(GameText.decode(game)))
        assertEquals("Plain English.", GameText.decode("Plain English.".encodeToByteArray()))
    }

    @Test
    fun `tutti i 256 byte vanno e tornano`() {
        val all = ByteArray(256) { it.toByte() }
        assertContentEquals(all, GameText.encode(GameText.decode(all)))
    }

    @Test
    fun `una lettera che il gioco non ha diventa punto interrogativo`() {
        assertFalse(GameText.canEncode('€'))
        assertFalse(GameText.canEncode('“'))
        assertTrue(GameText.canEncode('è'))
        assertContentEquals("a?b".encodeToByteArray(), GameText.encode("a€b"))
    }
}
