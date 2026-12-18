package io.github.michelelopsdev.paganrebirth.content

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** L'indice dei pacchetti delle lingue (docs/61), come in zmachine-rebirth. */
class TranslationIndexTest {
    private val bytes = "id,indirizzo,italiano\r\n".encodeToByteArray()
    private fun pack(version: Int, usecode: String = "AB", language: String = "it") =
        AvailablePack(PACK_GAME, usecode, language, "Italiano", version, "https://x/pagan-it-$version.csv", sha256Hex(bytes))

    @Test
    fun `il pacchetto piu nuovo per la stessa copia`() {
        val index = parseTranslationIndex(translationIndexToJson(TranslationIndex(listOf(pack(1), pack(2), pack(3, usecode = "CD"), pack(4, language = "de")))))
        assertEquals(2, index.packFor("ab", "it")?.version)
        assertNull(index.packFor("EF", "it"))
    }

    @Test
    fun `l'impronta del file scaricato`() {
        assertTrue(pack(1).matches(bytes))
        assertFalse(pack(1).matches(bytes + 1))
    }

    @Test
    fun `un indice rovinato non ha pacchetti`() {
        assertEquals(0, parseTranslationIndex("{rotto").packs.size)
        assertTrue(loadTranslationSource().indexUrl.startsWith("https://raw.githubusercontent.com/MicheleLopsDev/pagan-rebirth/"))
    }
}
