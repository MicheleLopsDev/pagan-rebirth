package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.text.EngineTexts
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Il foglio di traduzione della copia del maintainer si scrive e si rilegge uguale. Senza u8.game.dir non fa nulla. */
class RealSheetTest {
    private val gameFolder: File? = System.getProperty("u8.game.dir")?.let(::File)?.takeIf { it.isDirectory }

    @Test
    fun `il foglio vero si scrive, si rilegge e si riscrive uguale`() {
        val game = gameFolder ?: return
        val folder = createTempDirectory("u8-foglio").toFile()
        try {
            val sheet = folder.resolve("traduzione.csv")
            assertTrue(exportCsvCommand(game, sheet))
            val first = sheet.readText()
            val check = assertNotNull(importCsvCommand(game, sheet))
            assertEquals(emptyList(), check.errors)
            assertEquals(6_046 + 5 + EngineTexts.ALL.size, check.rows, "i testi degli script, i 5 sottotitoli dell'introduzione e quelli del motore")
            assertEquals(95_042, check.totalWords)
            assertTrue(exportCsvCommand(game, sheet))
            assertEquals(first, sheet.readText())
        } finally {
            folder.deleteRecursively()
        }
    }
}
