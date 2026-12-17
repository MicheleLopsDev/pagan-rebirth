package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * La partita nuova come l'originale (docs/23, blocco 2g-5b, scelta 3.3.2 A), sulla cartella estratta
 * games/u8/estratto (se manca, il test non fa niente): il filmato iniziale, poi "Give thy name:"; il nome lo dicono gli
 * script e resta nel salvataggio, che ricaricato non lo chiede più.
 */
class NewGameTest {
    private val folder = File("../games/u8/estratto")

    @Test
    fun `filmato poi nome e il nome resta nel salvataggio`() {
        if (!folder.resolve("catalog.json").isFile || !folder.resolve("films/intro.json").isFile) return
        val game = (ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() } as Opening.Ready).game
        assertNull(game.save?.avatarName(), "la partita nuova non ha un nome")
        val view = WorldView(game, askName = true)
        val film = assertNotNull(view.film, "prima il filmato")
        assertEquals(FilmPlayer.After.NAME, film.after)
        view.update(1f)
        assertEquals(0, view.session.game!!.tick, "il gioco aspetta")
        view.skipShow()
        assertEquals(MenuBook.Page.NAME, view.menu.page)
        view.escape()
        assertEquals(MenuBook.Page.NAME, view.menu.page, "senza nome non si comincia")
        view.menuYes()
        assertTrue(view.menu.isOpen, "un nome vuoto non basta")
        "Micheal".forEach(view::menuType)
        view.menuBackspace()
        view.menuBackspace()
        "le".forEach(view::menuType)
        view.render(640, 400)
        view.menuYes()
        assertTrue(!view.menu.isOpen)
        assertEquals("Michele", view.session.avatarName)
        assertEquals("Michele", view.menu.avatar)
        repeat(60) { view.update(1f / 30) }
        val save = assertNotNull(view.session.snapshot())
        assertEquals("Michele", save.avatarName())
        val again = WorldView(game.withSave(save.toBytes()), askName = true)
        assertNull(again.film, "ricaricata non lo chiede più")
        assertTrue(!again.menu.isOpen)
        assertEquals("Michele", again.session.avatarName)
    }

    private class Memory : SaveFolder {
        val files = HashMap<String, ByteArray>()
        override fun exists(name: String) = name in files
        override fun read(name: String) = files[name]
        override fun write(name: String, bytes: ByteArray) {
            files[name] = bytes
        }
    }

    @Test
    fun `con un salvataggio all'avvio si sceglie dal diario`() {
        if (!folder.resolve("catalog.json").isFile || !folder.resolve("films/intro.json").isFile) return
        val game = (ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() } as Opening.Ready).game
        val saves = Memory()
        assertNotNull(WorldView(game, askName = true, saves = saves).film, "senza salvataggi il filmato")
        SaveSlots(saves).write(3, "Prova", assertNotNull(WorldView(game).session.snapshot()))
        val view = WorldView(game, askName = true, saves = saves)
        assertNull(view.film, "con un salvataggio niente filmato")
        assertEquals(MenuBook.Page.READ, view.menu.page, "il diario per caricare")
        // Chiuso senza scegliere: la partita nuova, con il filmato.
        view.escape()
        if (view.menu.isOpen) view.escape()
        assertNotNull(view.film, "chiuso il diario parte la partita nuova")
    }
}
