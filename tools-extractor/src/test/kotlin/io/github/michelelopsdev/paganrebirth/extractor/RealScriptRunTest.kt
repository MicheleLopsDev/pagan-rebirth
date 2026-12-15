package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.OriginalFiles
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Tutti gli eventi di tutte le classi della copia del maintainer fanno le stesse chiamate alle funzioni native del fork,
 * nello stesso ordine e con gli stessi argomenti (docs/18). Senza u8.game.dir non fa nulla.
 */
class RealScriptRunTest {
    private val gameFolder: File? = System.getProperty("u8.game.dir")?.let(::File)?.takeIf { it.isDirectory }

    @Test
    fun `gli script veri girano come nel fork`() {
        val game = gameFolder ?: return
        val folder = createTempDirectory("u8-script").toFile()
        try {
            val usecode = assertNotNull(GameFolderReader.find(game, "USECODE/EUSECODE.FLX"))
            usecode.copyTo(folder.resolve(OriginalFiles.USECODE))
            val run = assertNotNull(runEventsCommand(folder, null))
            assertEquals(923, run.report.events)
            assertEquals(0, run.report.failed)
            assertEquals(FORK_TRACES_SHA256, run.fingerprints)
            assertTrue(run.sameAsFork)
        } finally {
            folder.deleteRecursively()
        }
    }
}
