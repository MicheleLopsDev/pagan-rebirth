package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Il filmato iniziale e i titoli di coda (docs/23, blocco 2g-5a), sulla cartella estratta games/u8/estratto (se manca,
 * questi test non fanno niente): il filmato va fino in fondo come nel fork, i titoli scorrono e finiscono, le voci del
 * menu li fanno partire e un tasto li salta.
 */
class FilmAndCreditsTest {
    private val folder = File("../games/u8/estratto")

    private fun game(): ExtractedGame? {
        if (!folder.resolve("catalog.json").isFile || !folder.resolve("films/intro.json").isFile) return null
        return (ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() } as Opening.Ready).game
    }

    @Test
    fun `il filmato iniziale va fino in fondo con le battute del Guardiano`() {
        val game = game() ?: return
        val film = FilmPlayer(assertNotNull(game.film("intro")), game::read, ::decodePng, FilmPlayer.After.MENU)
        var lines = 0
        val songs = mutableListOf<Int>()
        val subs = mutableListOf<String>()
        var seconds = 0f
        val target = FrameBuffer(320, 200)
        var lit = false
        while (!film.done && seconds < 300f) {
            for (c in film.tick(0.05f)) when (c) {
                is FilmPlayer.Cue.Line -> lines++
                is FilmPlayer.Cue.Music -> songs += c.track
                else -> Unit
            }
            film.subtitle?.second?.takeIf { it != subs.lastOrNull() }?.let { subs += it }
            if (!lit && seconds > 20f) {
                film.draw(target) { game.font(it, ::decodePng) }
                lit = target.argb.any { it and 0xFFFFFF != 0 }
            }
            seconds += 0.05f
        }
        assertTrue(film.done, "finito")
        assertEquals(8, lines, "le otto battute del Guardiano")
        assertTrue(subs.any { "world of Pagan" in it }, "$subs")
        assertEquals(49, songs.first())
        assertTrue(seconds in 80f..100f, "circa un minuto e mezzo: $seconds s")
        assertTrue(lit, "le immagini si vedono")
    }

    @Test
    fun `i titoli di coda scorrono e finiscono`() {
        val game = game() ?: return
        val roll = CreditsRoll(CreditsRoll.Kind.CREDITS, game.rollLines("credits.txt")) { game.font(it, ::decodePng) }
        assertTrue(roll.length > 1000, "${roll.length} pixel")
        val target = FrameBuffer(320, 200)
        repeat(30 * 20) { roll.tick(1f / 30) }
        roll.draw(target)
        assertTrue(target.argb.any { it and 0xFFFFFF != 0 }, "si legge qualcosa")
        var seconds = 20f
        while (!roll.tick(0.5f) && seconds < 2000f) seconds += 0.5f
        assertTrue(seconds < 2000f, "finiscono")
    }

    @Test
    fun `dal menu il filmato e i titoli partono e un tasto li salta`() {
        val game = game() ?: return
        val view = WorldView(game)
        view.escape()
        assertTrue(view.menu.isOpen)
        view.menuNumber(1)
        assertNotNull(view.film, "voce 1: il filmato")
        assertTrue(!view.menu.isOpen)
        view.update(5f)
        view.render(640, 400)
        view.skipShow()
        assertNull(view.film)
        assertTrue(view.menu.isOpen, "dopo il filmato il libro")
        view.menuNumber(5)
        assertNotNull(view.roll, "voce 5: i titoli di coda")
        view.update(1f)
        view.escape()
        assertNull(view.roll)
        assertTrue(view.menu.isOpen)
    }
}
