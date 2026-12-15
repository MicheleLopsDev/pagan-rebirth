package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.CatalogOutput
import io.github.michelelopsdev.paganrebirth.content.film.FilmExtractor
import java.io.File
import java.security.MessageDigest
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Il catalogo della copia del maintainer elenca ogni file scritto, con byte e impronta del file su disco
 * (docs/16-sessione-6-filmati-armi-catalogo.md). Per tenere veloci i test si estraggono filmati e armi;
 * l'estrazione intera la fa la configurazione "estrai tutto". Senza u8.game.dir il test non fa nulla.
 */
class RealCatalogTest {
    private val gameFolder: File? = System.getProperty("u8.game.dir")?.let(::File)?.takeIf { it.isDirectory }

    @Test
    fun `il catalogo dei filmati e delle armi corrisponde ai file su disco`() {
        val game = gameFolder ?: return
        val out = createTempDirectory("u8-catalogo").toFile()
        try {
            val output = CatalogOutput(FolderOutput(out))
            val report = FilmExtractor(GameFolderReader.read(game), output).extract()
            val catalog = output.catalog("prova") { out.resolve(it).readBytes() }

            val onDisk = out.walkTopDown().filter { it.isFile }.map { it.relativeTo(out).invariantSeparatorsPath }.sorted().toList()
            assertEquals(onDisk, catalog.files.map { it.path })
            assertEquals(report.filesWritten, catalog.fileCount)
            assertEquals(704 + 10 + 2 + 1, catalog.fileCount)
            assertEquals(onDisk.sumOf { out.resolve(it).length() }, catalog.totalBytes)
            catalog.files.forEach { file ->
                val bytes = out.resolve(file.path).readBytes()
                assertEquals(bytes.size, file.bytes, file.path)
                assertEquals(MessageDigest.getInstance("SHA-256").digest(bytes).toHexString(), file.sha256, file.path)
            }
        } finally {
            out.deleteRecursively()
        }
    }
}
