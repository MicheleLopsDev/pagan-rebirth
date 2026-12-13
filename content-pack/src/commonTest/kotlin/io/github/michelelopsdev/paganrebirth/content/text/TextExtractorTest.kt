package io.github.michelelopsdev.paganrebirth.content.text

import io.github.michelelopsdev.paganrebirth.content.graphics.FakeGame.flexOf
import io.github.michelelopsdev.paganrebirth.content.graphics.FakeGame.le16
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsJson
import io.github.michelelopsdev.paganrebirth.content.graphics.MemoryOutput
import io.github.michelelopsdev.paganrebirth.engine.data.Credits
import io.github.michelelopsdev.paganrebirth.engine.data.GameFiles
import io.github.michelelopsdev.paganrebirth.engine.usecode.Usecode
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TextExtractorTest {
    private fun pushString(text: String): ByteArray = byteArrayOf(0x0D) + le16(text.length) + text.encodeToByteArray() + byteArrayOf(0)

    private fun classOf(vararg texts: String): ByteArray =
        ByteArray(Usecode.CODE_START) + texts.fold(ByteArray(0)) { all, t -> all + pushString(t) } + byteArrayOf(0x79)

    // Classi: 0 vuota; 1 "DOOR" (oggetto); 1024 "ORLOK" (dialogo); 1025 "BOOK1" (libro).
    private val names = ByteArray(4 + 13 * 1026).also { n ->
        listOf(1 to "DOOR", 1024 to "ORLOK", 1025 to "BOOK1").forEach { (c, name) -> name.encodeToByteArray().copyInto(n, 4 + 13 * c) }
    }
    private val classes = arrayOfNulls<ByteArray>(1026).also {
        it[1] = classOf("a door", "Farewell. ")
        it[1024] = classOf("Farewell. ", "Who are you? ", "", " coins.")
        it[1025] = classOf("Once upon a time*there was a king.")
    }
    private val credits = run {
        val plain = "+CREDITS".encodeToByteArray() + byteArrayOf(0) + "&Someone".encodeToByteArray()
        ByteArray(plain.size) { i -> (plain[i].toInt() xor Credits.key(i)).toByte() }
    }
    private val game = GameFiles(
        mapOf(
            "USECODE/EUSECODE.FLX" to flexOf(ByteArray(0), names, *classes),
            "STATIC/ECREDITS.DAT" to credits,
        ),
    )

    @Test
    fun `i testi uguali diventano uno, con tipo e frammenti`() {
        val catalog = TextExtractor(game, MemoryOutput()).catalog
        assertEquals(listOf("a door", "Farewell. ", "Who are you? ", " coins.", "Once upon a time*there was a king."), catalog.entries.map { it.text })
        val farewell = catalog.entries[1]
        assertEquals(2, farewell.places.size)
        assertEquals(TextKind.ITEM, farewell.kind)
        assertEquals(TextKind.DIALOGUE, catalog.entries[2].kind)
        assertEquals(TextKind.BOOK, catalog.entries[4].kind)
        assertTrue(catalog.entries[0].fragment)
        assertTrue(catalog.entries[3].fragment)
        assertFalse(farewell.fragment)
    }

    @Test
    fun `scrive codice, disassemblato, testi, globali e crediti`() {
        val output = MemoryOutput()
        val report = TextExtractor(game, output).extract()
        assertEquals(setOf("usecode/0001.bin", "usecode/1024.bin", "usecode/1025.bin"), output.binaries.keys)
        assertContentEquals(classes[1], output.binaries["usecode/0001.bin"])
        assertTrue("push str \"Who are you? \"" in output.texts.getValue("usecode/1024.txt"))
        assertEquals("+CREDITS\n&Someone\n", output.texts["credits.txt"])
        val strings = GraphicsJson.json.decodeFromString<UsecodeStringsJson>(output.texts.getValue("usecode-strings.json")).strings
        assertEquals(7, strings.size)
        assertEquals(UsecodeStringJson(1024, "ORLOK", Usecode.CODE_START, "dialogo", "Farewell. "), strings[2])
        assertEquals(9, report.filesWritten)
        assertEquals(5, report.stats.unique.texts)
        assertEquals(7, report.stats.occurrences)
        assertEquals(2, report.creditLines)
    }

    @Test
    fun `le parole si contano anche con gli accenti`() {
        assertEquals(4, TextCatalog.words("Perché non c'è città?"))
    }
}
