package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.GameVerifier
import io.github.michelelopsdev.paganrebirth.content.SupportedGame
import io.github.michelelopsdev.paganrebirth.content.Verification
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * La copia del maintainer (docs/08-la-copia-del-maintainer.md) è riconosciuta.
 * La cartella si legge da local.properties (u8.game.dir): se manca, il test non fa nulla.
 */
class RealGameFolderTest {
    private val gameFolder: File? = System.getProperty("u8.game.dir")?.let(::File)?.takeIf { it.isDirectory }

    @Test
    fun maintainerCopyIsRecognized() {
        val folder = gameFolder ?: return
        val result = GameVerifier(SupportedGame.bundled()).verify(GameFolderReader.read(folder))
        assertIs<Verification.Recognized>(result, "esito: $result")
        assertEquals("u8-212-en-cd", result.game.id)
    }
}
