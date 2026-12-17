package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.content.text.EngineTexts
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * L'italiano nella finestra (docs/26, blocco 3a-3), sul gioco vero in games/u8/estratto e con il foglio tradotto in
 * games/u8/traduzione.csv (se manca uno dei due, i test non fanno niente).
 */
class ItalianTest {
    private val folder = File("../games/u8/estratto")
    private val sheet = File("../games/u8/traduzione.csv")

    /** La cartella delle opzioni in memoria, con il foglio. */
    private class Memory(sheet: ByteArray) : SaveFolder {
        val files = hashMapOf(WorldView.SHEET to sheet)
        override fun exists(name: String) = name in files
        override fun read(name: String) = files[name]
        override fun write(name: String, bytes: ByteArray) {
            files[name] = bytes
        }
    }

    private fun view(): WorldView? {
        if (!folder.resolve("catalog.json").isFile || !sheet.isFile) return null
        val opening = ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() }
        return WorldView((opening as Opening.Ready).game, optionsFolder = Memory(sheet.readBytes())).takeIf { it.hasItalian }
    }

    private fun WorldView.until(seconds: Int, done: () -> Boolean): Boolean {
        repeat(seconds * 30) {
            if (done()) return true
            update(GameSession.TICK)
        }
        return done()
    }

    @Test
    fun `la domanda di Devon si vede in italiano, in inglese se si sceglie English`() {
        val view = view() ?: return
        assertTrue(view.until(60) { view.asking }, "Devon fa la sua domanda")
        val italian = assertNotNull(view.session.overlay.shownOptions)
        assertTrue(view.answer(1), "si risponde con il numero")
        // English: le domande dopo restano inglesi.
        view.changeSetting(OptionsPanel.Setting.LANGUAGE, 1, true)
        assertEquals(GameOptions.ENGLISH, view.options.language)
        val english = WorldView(view.let { ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() } as Opening.Ready }.game)
        assertTrue(english.until(60) { english.asking })
        assertNotEquals(english.session.overlay.shownOptions, italian, "senza foglio le risposte sono inglesi")
        assertEquals(EngineTexts.TOMBSTONE, english.tr(EngineTexts.TOMBSTONE))
    }

    @Test
    fun `i testi del motore si traducono e la lingua si tiene nelle opzioni`() {
        val view = view() ?: return
        assertNotEquals(EngineTexts.ASK_NAME, view.tr(EngineTexts.ASK_NAME))
        assertEquals("Testo che non c'è", view.tr("Testo che non c'è"), "senza traduzione resta com'è")
        view.changeSetting(OptionsPanel.Setting.LANGUAGE, 1, true)
        assertEquals(EngineTexts.ASK_NAME, view.tr(EngineTexts.ASK_NAME), "in inglese")
        assertTrue(GameOptions.parse(view.options.toText()).language == GameOptions.ENGLISH)
        view.changeSetting(OptionsPanel.Setting.LANGUAGE, 1, true)
        assertEquals(GameOptions.ITALIAN, view.options.language)
    }

    @Test
    fun `lapidi e targhe senza accenti`() {
        assertEquals("QUI GIACE*L'AVATAR*E' qui. Citta'", ScriptOverlay.foldAccents("QUI GIACE*L'AVATAR*è qui. Città").replaceFirst("e'", "E'"))
        assertFalse('à' in ScriptOverlay.foldAccents("àèéìòù"))
    }
}
