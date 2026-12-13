package io.github.michelelopsdev.paganrebirth.engine.data

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class SaveGameTest {
    private fun le32(v: Int) = bytesOf(v and 0xFF, (v shr 8) and 0xFF, (v shr 16) and 0xFF, (v shr 24) and 0xFF)

    private fun saveOf(vararg files: Pair<String, ByteArray>): ByteArray =
        "Ultima 8 SaveGame File.".encodeToByteArray() + bytesOf(0, files.size, 0) +
            files.fold(ByteArray(0)) { all, (name, data) ->
                val n = name.encodeToByteArray() + bytesOf(0)
                all + le32(n.size) + n + le32(data.size) + data
            }

    @Test
    fun `i file del salvataggio si leggono per nome`() {
        val save = SaveGame.parse(saveOf("NONFIXED.DAT" to bytesOf(1, 2, 3), "avatar.dat" to bytesOf(9)))
        assertEquals(setOf("NONFIXED.DAT", "AVATAR.DAT"), save.names)
        assertContentEquals(bytesOf(1, 2, 3), save["nonfixed.dat"])
        assertContentEquals(bytesOf(9), save["AVATAR.DAT"])
        assertNull(save["ITEMCACH.DAT"])
    }

    @Test
    fun `un salvataggio troncato o estraneo è un errore`() {
        val good = saveOf("NONFIXED.DAT" to ByteArray(10))
        assertFailsWith<SaveFormatException> { SaveGame.parse(good.copyOf(good.size - 1)) }
        assertFailsWith<SaveFormatException> { SaveGame.parse("Non è un salvataggio".encodeToByteArray()) }
    }

    @Test
    fun `byte a caso dopo l'intestazione danno solo SaveFormatException`() {
        val random = Random(4)
        repeat(300) {
            val bytes = saveOf().copyOf(24) + random.nextBytes(random.nextInt(0, 200))
            try {
                SaveGame.parse(bytes)
            } catch (_: SaveFormatException) {
                // l'unico errore ammesso
            }
        }
    }
}
