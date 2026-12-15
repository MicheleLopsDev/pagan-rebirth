package io.github.michelelopsdev.paganrebirth.engine.render

import kotlin.test.Test
import kotlin.test.assertEquals

/** I test di font.rs del fork, con un carattere finto: ogni lettera larga 5 e alta 9 (righe a 9 di distanza). */
class GameFontTest {
    private val ink = 0xFF101010.toInt()
    private val font = GameFont(9, SpriteSheet(5, 9, IntArray(45) { ink }, List(256) { SpriteFrame(0, 0, 5, 9, 0, 7) }))

    private fun set(text: String, w: Int, h: Int = 0, paging: Boolean = false) = font.typeset(text, w, h, paging)

    @Test
    fun `le lettere tradotte sono un disegno ciascuna`() {
        assertEquals(25, font.width("città"))
        assertEquals(listOf("Grandi", "ssimam", "ente"), set("Grandissimamente", 30).first)
    }

    @Test
    fun `tilde e asterisco vanno a capo`() {
        assertEquals(listOf("GUARD LOG:", "", "Bloodwatch: quiet."), set("GUARD LOG: ~~Bloodwatch: quiet.", 0).first)
        assertEquals(listOf("SIVLE", "THE MINSTREL"), set("SIVLE*THE MINSTREL", 0).first)
    }

    @Test
    fun `un asterisco finisce la pagina di un libro`() {
        assertEquals(listOf("one") to 4, set("one*two", 0, paging = true))
    }

    @Test
    fun `percento rientra e accento circonflesso è uno spazio`() {
        assertEquals(listOf("a.    Next word"), set("a.%Next^word", 0).first)
        assertEquals(listOf("    Indented"), set("%Indented", 0).first)
        assertEquals(listOf("Centred"), font.typeset("%Centred", 0, centre = true).first)
    }

    @Test
    fun `le parole vanno a capo e quelle lunghe si spezzano`() {
        assertEquals(listOf("aa bb", "cc dd"), set("aa bb cc dd", 30).first)
        assertEquals(listOf("abcdef", "ghij"), set("abcdefghij", 30).first)
    }

    @Test
    fun `una pagina piena dice dove comincia la prossima`() {
        val text = "one~two~three~four"
        val (lines, used) = set(text, 0, 20, paging = true)
        assertEquals(listOf("one", "two"), lines)
        assertEquals("three~four", text.substring(used))
    }

    @Test
    fun `le righe disegnate sono a lineSkip di distanza`() {
        val image = font.render(listOf("ab", "c"))
        assertEquals(10 to 18, image.width to image.height)
        // La lettera pende dalla linea di base: la riga 0 comincia in y 0, la seconda in y 9.
        assertEquals(ink, image.argb[0])
        assertEquals(ink, image.argb[9 * 10])
        assertEquals(0, image.argb[9 * 10 + 5], "la seconda riga ha una lettera sola")
    }

    @Test
    fun `centrato nella larghezza data`() {
        val image = font.render(listOf("a"), width = 15, centre = true)
        assertEquals(0, image.argb[4])
        assertEquals(ink, image.argb[5])
        assertEquals(ink, image.argb[9])
        assertEquals(0, image.argb[10])
    }
}
