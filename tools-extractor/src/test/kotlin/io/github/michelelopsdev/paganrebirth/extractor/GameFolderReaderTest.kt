package io.github.michelelopsdev.paganrebirth.extractor

import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Una cartella finta, senza file del gioco. */
class GameFolderReaderTest {
    private val folder = createTempDirectory("u8-finto").toFile()

    @AfterTest
    fun cleanUp() {
        folder.deleteRecursively()
    }

    private fun write(path: String, text: String) {
        folder.resolve(path).apply { parentFile.mkdirs() }.writeText(text)
    }

    @Test
    fun readsRootAndGameSubfoldersIgnoringCase() {
        write("u8.exe", "exe")
        write("static/u8pal.pal", "palette")
        write("Sound/E44.FLX", "parlato")
        val files = GameFolderReader.read(folder)
        assertContentEquals("palette".encodeToByteArray(), files.read("STATIC/U8PAL.PAL"))
        assertTrue(files.has("U8.EXE"))
        assertTrue(files.has("SOUND/E44.FLX"))
    }

    @Test
    fun skipsOtherSubfolders() {
        write("STATIC/U8PAL.PAL", "palette")
        write("ENGSPCH/SOUND/E44.FLX", "parlato")
        write("DOCS/README.TXT", "testo")
        assertEquals(listOf("STATIC/U8PAL.PAL"), GameFolderReader.read(folder).paths())
    }

    @Test
    fun findsAFileIgnoringCase() {
        write("static/u8shapes.flx", "forme")
        assertEquals("u8shapes.flx", GameFolderReader.find(folder, "STATIC/U8SHAPES.FLX")?.name)
        assertEquals(null, GameFolderReader.find(folder, "STATIC/MANCA.FLX"))
        assertFalse(GameFolderReader.find(folder, "STATIC") != null, "una cartella non è un file")
    }
}
