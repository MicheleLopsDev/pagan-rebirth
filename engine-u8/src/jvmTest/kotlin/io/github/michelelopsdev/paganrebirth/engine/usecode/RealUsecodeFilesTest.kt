package io.github.michelelopsdev.paganrebirth.engine.usecode

import io.github.michelelopsdev.paganrebirth.engine.data.Credits
import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Lo script e i testi della copia del maintainer (docs/14-sessione-4-usecode-e-testi.md, punto 2).
 * La cartella del gioco si legge da local.properties (u8.game.dir): se manca, il test non fa nulla.
 */
class RealUsecodeFilesTest {
    private val gameFolder: File? = System.getProperty("u8.game.dir")?.let(::File)?.takeIf { it.isDirectory }

    private fun read(path: String): ByteArray = path.split('/').fold(gameFolder!!) { parent, name ->
        parent.listFiles()?.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: File(parent, name)
    }.readBytes()

    @Test
    fun `516 classi lette fino in fondo, 11312 testi, 6048 diversi`() {
        gameFolder ?: return
        val usecode = Usecode(FlexArchive(read("USECODE/EUSECODE.FLX")))
        val scan = UsecodeStrings.scan(usecode)
        assertEquals(516, scan.classes)
        assertEquals(emptyList(), scan.problems)
        assertEquals(11_312, scan.strings.size)
        assertEquals(6_048, scan.strings.map { it.text }.toSet().size)
        assertEquals(402, scan.strings.map { it.classId }.toSet().size)
        assertEquals("GUARD_EW", usecode.className(1083))
        assertTrue(UsecodeString(1083, 959, 15, "Aye, stranger? ") in scan.strings)
        assertTrue(usecode.globals.isNotEmpty())
        // Ogni classe si disassembla fino in fondo.
        val texts = (0 until usecode.classCount).mapNotNull { Disassembler.classText(usecode, it) }
        assertEquals(516, texts.size)
        assertTrue(texts.none { "??" in it })
    }

    @Test
    fun `crediti e citazioni in chiaro`() {
        gameFolder ?: return
        val credits = Credits.decode(read("STATIC/ECREDITS.DAT"))
        assertEquals(161, credits.size)
        assertEquals("+ULTIMA 8 CREDITS*", credits[0])
        val quotes = Credits.decode(read("STATIC/QUOTES.DAT"))
        assertEquals(105, quotes.size)
        assertEquals("+ULTIMA 8 QUOTES", quotes[0])
    }
}
