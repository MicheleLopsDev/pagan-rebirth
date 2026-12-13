package io.github.michelelopsdev.paganrebirth.engine.data

import kotlin.test.Test
import kotlin.test.assertEquals

class CreditsTest {
    private fun scramble(plain: ByteArray) = ByteArray(plain.size) { i -> (plain[i].toInt() xor Credits.key(i)).toByte() }

    @Test
    fun `le righe cifrate si leggono in chiaro`() {
        val plain = "+AB".encodeToByteArray() + bytesOf(0) + "100%% x".encodeToByteArray() + bytesOf(0) + bytesOf(0x8A)
        assertEquals(listOf("+AB", "100% x", "è"), Credits.decode(scramble(plain)))
    }

    @Test
    fun `i primi byte non sono cifrati, il terzo sì`() {
        assertEquals(listOf(0, 0, 0xE1), (0..2).map(Credits::key))
    }
}
