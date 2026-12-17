package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Il movimento morbido (docs/47): gli scivolamenti da soli e sulla scena di Devon. */
class GlidesTest {
    @Test
    fun `un passo scivola a meta strada a meta del tempo e arriva alla fine`() {
        val g = Glides()
        g.move(5, 1000, 1000, 0, 0)
        g.move(5, 1000, 1000, 0, 100) // (fermo: niente)
        assertNull(g.offset(5, 100))
        g.move(5, 1080, 1000, 0, 200) // (un passo di 80 verso x: 20 pixel a destra, 10 in giù; dura 150 ms)
        assertEquals(-20 to -10, g.offset(5, 200), "all'inizio si vede dove era")
        assertEquals(-10 to -5, g.offset(5, 275), "a metà tempo, a metà strada")
        assertNull(g.offset(5, 350), "arrivato")
        assertTrue(!g.active(350))
    }

    @Test
    fun `un salto lontano non scivola e un passo nuovo riparte da dove si vede`() {
        val g = Glides()
        g.move(7, 0, 0, 0, 0)
        g.move(7, 5000, 0, 0, 100)
        assertNull(g.offset(7, 100), "teletrasporto: subito là")
        g.move(7, 5080, 0, 0, 200)
        // (A metà del passo un altro passo: parte da metà strada.)
        g.move(7, 5160, 0, 0, 250)
        val (dx, _) = assertNotNull(g.offset(7, 250))
        assertTrue(dx in -35..-25, "da metà del primo passo: $dx")
    }

    @Test
    fun `sulla scena di Devon una persona spostata si vede ancora dov'era, spenta l'opzione no`() {
        val folder = File("../games/u8/estratto")
        if (!folder.resolve("catalog.json").isFile) return
        val view = WorldView((ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() } as Opening.Ready).game)
        view.render(320, 200)
        view.update(0f)
        val w = view.session.world
        val id = (1 until 256).first { it != AVATAR && w.index(it)?.let { i -> w.entry(i).present() && w.entry(i).traits.actor } == true }
        val it = w.get(id)!!
        w.set(id, it.copy(x = it.x + 32))
        view.update(0f)
        assertNotNull(view.glides.offset(id, 0L), "al primo istante: dove era")
        view.changeOptions(view.options.copy(smoothMoves = false))
        view.update(0f)
        assertTrue(view.glides.isEmpty)
    }
}
