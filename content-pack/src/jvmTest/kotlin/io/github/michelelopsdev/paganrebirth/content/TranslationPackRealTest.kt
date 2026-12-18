package io.github.michelelopsdev.paganrebirth.content

import io.github.michelelopsdev.paganrebirth.content.text.TranslationPack
import io.github.michelelopsdev.paganrebirth.content.text.Translation
import io.github.michelelopsdev.paganrebirth.content.text.TranslationSheet
import io.github.michelelopsdev.paganrebirth.engine.data.GameFiles
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** Col gioco vero e il foglio del PC: il foglio ricomposto sul telefono traduce come quello del PC (docs/61). */
class TranslationPackRealTest {
    @Test
    fun `il foglio ricomposto traduce come quello del PC`() {
        val game = File("/tmp/u8cd/en")
        val sheetFile = File("../games/u8/traduzione.csv")
        if (!game.resolve("USECODE").isDirectory || !sheetFile.isFile) return
        val files = GameFiles(listOf("USECODE/EUSECODE.FLX", "STATIC/EINTRO.SKF").associateWith { game.resolve(it).readBytes() })
        val sheet = TranslationSheet.parse(sheetFile.readText())!!
        val english = TranslationSheet.parse(TranslationPack.englishSheet(files))!!
        val merged = TranslationPack.merge(english, TranslationPack.write(sheet))!!
        val pc = Translation.of(sheet)
        val phone = Translation.of(merged)
        for (row in sheet) {
            if (row.address.isEmpty()) assertEquals(pc.text(row.english), phone.text(row.english), "id ${row.id}")
            else {
                val (c, at) = row.address.split(':').map(String::toInt)
                assertEquals(pc.show(c, at, row.english), phone.show(c, at, row.english), "id ${row.id} ${row.address}")
            }
        }
        assertEquals(english.map { it.english }, merged.filter { it.address.isEmpty() }.map { it.english })
    }
}
