package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.world.World
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Il diario nella vista vera (docs/21, blocco 2e-5b), sulla cartella estratta games/u8/estratto (se manca, questi test
 * non fanno niente) e con una cartella dei salvataggi in memoria: J apre il diario per scrivere, si scrive la
 * descrizione e Invio salva; Leggi carica la partita salvata, il primo posto la partita nuova.
 */
class DiaryBookTest {
    private val folder = File("../games/u8/estratto")

    /** Una cartella dei salvataggi in memoria. */
    private class Memory : SaveFolder {
        val files = HashMap<String, ByteArray>()
        override fun exists(name: String) = name in files
        override fun read(name: String) = files[name]
        override fun write(name: String, bytes: ByteArray) {
            files[name] = bytes
        }
    }

    private fun view(saves: SaveFolder): WorldView? {
        if (!folder.resolve("catalog.json").isFile) return null
        val opening = ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() }
        return WorldView((opening as Opening.Ready).game, saves = saves)
    }

    @Test
    fun `J apre il diario, si scrive la descrizione e Invio salva`() {
        val saves = Memory()
        val v = view(saves) ?: return
        repeat(90) { v.update(GameSession.TICK) }
        v.diary()
        assertEquals(MenuBook.Page.WRITE, v.menu.page)
        v.render(WIDTH, HEIGHT)
        assertEquals(2 + DiaryBook.PER_SPREAD, v.menu.targets.size, "due angoli e sei posti")
        v.menuNumber(1)
        assertFalse(v.menu.typing, "il primo posto, la partita nuova, non si sovrascrive")
        v.menuNumber(2)
        assertTrue(v.menu.typing)
        "Sul molo".forEach(v::menuType)
        v.menuBackspace()
        v.menuType('o')
        v.render(WIDTH, HEIGHT)
        v.menuYes()
        assertFalse(v.menu.isOpen, "salvato, il menu si chiude")
        assertEquals("Salvato nel posto 2.", v.notice)
        assertTrue(saves.exists("U8SAVE.001"))
        val slot = SaveSlots(saves).list()[1]
        assertEquals(SaveSlots.Slot(1, "Sul molo", true), slot)
        // Riaprendo il diario la descrizione c'è; Esc smette di scrivere, poi torna al libro.
        v.diary()
        v.menuNumber(2)
        assertEquals(1 to "Sul molo", v.menu.diary.editing)
        v.escape()
        assertFalse(v.menu.typing)
        assertEquals(MenuBook.Page.WRITE, v.menu.page)
        v.escape()
        assertEquals(MenuBook.Page.MAIN, v.menu.page)
    }

    @Test
    fun `Leggi carica la partita salvata, il primo posto quella nuova`() {
        val saves = Memory()
        val v = view(saves) ?: return
        repeat(300) { v.update(GameSession.TICK) }
        val saved = assertNotNull(v.session.world.get(World.AVATAR))
        v.diary()
        v.menuNumber(3)
        v.menuYes()
        assertEquals("Salvato nel posto 3.", v.notice)
        repeat(60) { v.update(GameSession.TICK) }
        // Leggi dal libro: le doppie pagine girano; i posti vuoti non si caricano.
        v.escape()
        v.menuNumber(MenuBook.READ_ENTRY + 1)
        assertEquals(MenuBook.Page.READ, v.menu.page)
        v.menuTurn(1)
        assertEquals(1, v.menu.diary.spread)
        v.menuTurn(1)
        assertEquals(0, v.menu.diary.spread)
        v.menuNumber(2)
        assertEquals(MenuBook.Page.READ, v.menu.page, "il posto 2 è vuoto")
        v.menuNumber(3)
        assertFalse(v.menu.isOpen)
        assertEquals("Caricato il posto 3.", v.notice)
        val back = assertNotNull(v.session.world.get(World.AVATAR))
        assertEquals(Triple(saved.x, saved.y, saved.z), Triple(back.x, back.y, back.z))
        assertEquals(3, v.map)
        // Il primo posto: la partita nuova.
        v.escape()
        v.menuNumber(MenuBook.READ_ENTRY + 1)
        v.menuNumber(1)
        assertEquals("Caricato il posto 1.", v.notice)
        assertEquals(3, v.map)
    }

    private companion object {
        const val WIDTH = 640
        const val HEIGHT = 400
    }
}
