package io.github.michelelopsdev.paganrebirth.content.text

import io.github.michelelopsdev.paganrebirth.content.graphics.FakeGame.flexOf
import io.github.michelelopsdev.paganrebirth.content.graphics.FakeGame.le16
import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.usecode.Usecode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TranslationSheetTest {
    private fun pushString(text: String) = byteArrayOf(0x0D) + le16(text.length) + text.encodeToByteArray() + byteArrayOf(0)

    private val names = ByteArray(4 + 13 * 1025).also { "ORLOK".encodeToByteArray().copyInto(it, 4 + 13 * 1024) }
    private val classes = arrayOfNulls<ByteArray>(1025).also {
        it[1024] = ByteArray(Usecode.CODE_START) + pushString("Farewell. ") + pushString("Read*this.") + pushString("Farewell. ")
    }
    private val catalog = TextCatalog(Usecode(FlexArchive(flexOf(ByteArray(0), names, *classes))))
    private val second = "1024:${Usecode.CODE_START + 14 + 14}"

    private fun rows(text: String) = TranslationSheet.parse(text)!!

    private fun translated(vararg italian: String): List<SheetRow> =
        rows(TranslationSheet.export(catalog)).mapIndexed { i, r -> r.copy(italian = italian.getOrElse(i) { "" }) }

    @Test
    fun `una riga per testo diverso, con le volte`() {
        val sheet = rows(TranslationSheet.export(catalog))
        assertEquals(listOf("Farewell. ", "Read*this."), sheet.map { it.english })
        assertEquals(listOf("2", "1"), sheet.map { it.times })
        assertEquals("dialogo", sheet[0].kind)
        val check = TranslationSheet.check(catalog, sheet)
        assertEquals(emptyList(), check.errors)
        assertEquals(0, check.translated)
    }

    @Test
    fun `riesportare tiene traduzioni ed eccezioni`() {
        val exception = translated()[0].copy(address = second, italian = "Ciao. ")
        val previous = translated("Addio. ", "Leggi*questo.") + exception
        val again = rows(TranslationSheet.export(catalog, previous))
        assertEquals(listOf("Addio. ", "Ciao. ", "Leggi*questo."), again.map { it.italian })
        val check = TranslationSheet.check(catalog, again)
        assertEquals(emptyList(), check.errors)
        assertEquals(emptyList(), check.warnings)
        assertEquals(2, check.translated)
        assertEquals(check.totalWords, check.translatedWords)
    }

    @Test
    fun `errori e avvisi`() {
        val sheet = translated("Addio.", "Leggi questo €") + translated()[0] +
            translated()[0].copy(english = "Not in the game") + translated()[0].copy(address = "1024:1")
        val check = TranslationSheet.check(catalog, sheet)
        assertTrue(check.errors.any { "doppia" in it })
        assertTrue(check.errors.any { "non è nel gioco" in it })
        assertTrue(check.errors.any { "1024:1" in it })
        assertTrue(check.errors.any { "€" in it })
        assertTrue(check.warnings.any { "'*'" in it })
        assertTrue(check.warnings.any { "spazi" in it })
        val lost = TranslationSheet.check(catalog, translated().take(1))
        assertTrue(lost.errors.any { "mancano 1 testi" in it })
    }

    @Test
    fun `i testi fuori dagli script vanno in fondo e si tengono`() {
        val extras = listOf(ExtraText(TranslationSheet.FILM, "Hello, Avatar."), ExtraText(TranslationSheet.ENGINE, "It's gone."))
        val sheet = rows(TranslationSheet.export(catalog, extras = extras))
        assertEquals(listOf("Hello, Avatar.", "It's gone."), sheet.drop(2).map { it.english })
        assertEquals(listOf("filmato", "motore"), sheet.drop(2).map { it.kind })
        val done = sheet.map { if (it.english == "It's gone.") it.copy(italian = "Non c'è più.") else it }
        val again = rows(TranslationSheet.export(catalog, done, extras))
        assertEquals("Non c'è più.", again.last().italian)
        assertEquals(emptyList(), TranslationSheet.check(catalog, again, extras).errors)
    }

    @Test
    fun `la traduzione cerca per indirizzo, poi per testo, se no resta l inglese`() {
        val exception = translated()[0].copy(address = second, italian = "Ciao. ")
        val t = Translation.of(translated("Addio. ", "") + exception)
        assertEquals("Addio. ", t.show(1024, Usecode.CODE_START, "Farewell. "))
        assertEquals("Ciao. ", t.show(1024, Usecode.CODE_START + 28, "Farewell. "))
        assertEquals(null, t.show(1024, 0, "Read*this."), "cella vuota: inglese")
        assertEquals("Unknown", t.text("Unknown"), "testo che il foglio non ha: inglese")
        assertEquals(null, Translation.parse("a,b\n1,2"))
        assertEquals("Addio. ", Translation.parse(TranslationSheet.export(catalog, translated("Addio. ")))!!.show("Farewell. "))
    }

    @Test
    fun `un file che non è il foglio non si legge`() {
        assertEquals(null, TranslationSheet.parse("a,b,c\n1,2,3"))
    }
}
