package io.github.michelelopsdev.paganrebirth.ui

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Il SoundFont della musica (docs/41): il primo `.sf2` della cartella, niente se non c'è. */
class SoundFontsTest {
    @Test
    fun `il primo sf2 in ordine di nome, niente senza`() {
        val dir = Files.createTempDirectory("soundfonts").toFile()
        try {
            assertNull(SoundFonts.find(dir))
            assertNull(SoundFonts.find(dir.resolve("non-c-e")))
            dir.resolve("leggimi.txt").writeText("")
            dir.resolve("Zeta.sf2").writeBytes(ByteArray(1))
            dir.resolve("alfa.SF2").writeBytes(ByteArray(1))
            assertEquals("alfa.SF2", SoundFonts.find(dir)?.name)
        } finally {
            dir.deleteRecursively()
        }
    }
}
