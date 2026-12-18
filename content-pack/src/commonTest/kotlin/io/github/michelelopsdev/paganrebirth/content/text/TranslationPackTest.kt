package io.github.michelelopsdev.paganrebirth.content.text

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Il pacchetto della lingua (docs/61): solo id, indirizzo e italiano, e il foglio ricomposto. */
class TranslationPackTest {
    private fun row(id: String, english: String, italian: String = "", address: String = "") =
        SheetRow(id, "dialogo", "C", address, "1", "", english, italian, "")

    private val english = listOf(row("1", "Hello"), row("2", "Avatar"), row("3", "Bye"))

    @Test
    fun `nel pacchetto non c'e testo inglese`() {
        val sheet = listOf(row("1", "Hello", "Ciao"), row("2", "Avatar", "Avatar"), row("3", "Bye"), row("1", "Hello", "Salve", "12:34"))
        val pack = TranslationPack.write(sheet)
        val lines = Csv.read(pack)
        assertEquals(TranslationPack.HEADER, lines.first())
        assertEquals(listOf(listOf("1", "", "Ciao"), listOf("1", "12:34", "Salve")), lines.drop(1))
        assertTrue("Hello" !in pack && "Bye" !in pack)
    }

    @Test
    fun `il foglio ricomposto traduce come quello di partenza`() {
        val sheet = listOf(row("1", "Hello", "Ciao"), row("2", "Avatar"), row("3", "Bye", "Addio"), row("1", "Hello", "Salve", "12:34"))
        val merged = TranslationPack.merge(english, TranslationPack.write(sheet))!!
        val t = Translation.of(merged)
        assertEquals("Ciao", t.show("Hello"))
        assertEquals("Addio", t.show("Bye"))
        assertNull(t.show("Avatar"))
        assertEquals("Salve", t.show(12, 34, "Hello"))
        assertEquals("Ciao", t.show(12, 35, "Hello"))
        assertEquals(TranslationSheet.parse(Csv.write(listOf(TranslationSheet.HEADER) + merged.map { it.cells() })), merged)
    }

    @Test
    fun `un file che non e un pacchetto`() {
        assertNull(TranslationPack.merge(english, Csv.write(listOf(TranslationSheet.HEADER))))
    }
}
