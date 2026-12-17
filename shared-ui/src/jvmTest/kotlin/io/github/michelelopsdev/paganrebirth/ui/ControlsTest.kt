package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.game.AvatarInput
import kotlin.test.Test
import kotlin.test.assertEquals

/** Mouse e tasti che guidano l'Avatar, con i casi del test del fork (u8view/src/mouse.rs). */
class ControlsTest {
    private fun at(x: Int, y: Int) = Controls.aim(x, y, 320, 200).let { (s, r) -> Controls.facing(s) to r }

    @Test
    fun `il puntatore guida come nell'originale`() {
        val walks = listOf((240 to 60) to 0, (240 to 114) to 1, (215 to 165) to 2, (160 to 170) to 3,
            (100 to 154) to 4, (70 to 114) to 5, (80 to 74) to 6, (160 to 50) to 7)
        for ((p, f) in walks) assertEquals(f to Reach.MEDIUM, at(p.first, p.second), "$p")
        for ((p, f) in listOf((312 to 38) to 0, (315 to 114) to 1, (312 to 190) to 2)) assertEquals(f to Reach.LONG, at(p.first, p.second), "$p")
        assertEquals(0 to Reach.SHORT, at(184, 98))
        // I bordi: il riquadro cauto 30 di lato e 25 su e giù; la corsa dai 3/4 della strada a questa misura.
        assertEquals(listOf(Reach.SHORT, Reach.MEDIUM, Reach.MEDIUM), listOf(at(190, 139).second, at(191, 114).second, at(160, 140).second))
        assertEquals(listOf(Reach.MEDIUM, Reach.LONG, Reach.MEDIUM, Reach.LONG), listOf(at(41, 100), at(40, 100), at(279, 100), at(280, 100)).map { it.second })
        assertEquals(listOf(Reach.MEDIUM, Reach.LONG, Reach.MEDIUM, Reach.LONG), listOf(at(160, 30), at(160, 29), at(160, 177), at(160, 178)).map { it.second })
        // Una vista più grande: la corsa tanto lontano sulla mappa quanto nel DOS, non al bordo della finestra.
        fun big(x: Int, y: Int) = Controls.aim(x, y, 1280, 720).second
        assertEquals(listOf(Reach.SHORT, Reach.MEDIUM, Reach.LONG), listOf(big(640, 360), big(790, 374), big(791, 374)))
        assertEquals(listOf(Reach.MEDIUM, Reach.LONG, Reach.LONG), listOf(big(640, 270), big(640, 269), big(640, 451)))
        // Destra sullo schermo cammina come la freccia a destra (1), su come la freccia in su (7).
        assertEquals(1 to 7, Controls.facing(2) to Controls.facing(0))
    }

    @Test
    fun `tasti e tasto destro diventano i comandi dell'Avatar`() {
        val c = Controls()
        assertEquals(AvatarInput.NONE, c.input())
        c.pointAt(312, 114, 320, 200)
        assertEquals(AvatarInput.NONE, c.input(), "senza il tasto destro il puntatore non guida")
        c.moveButton = true
        assertEquals(AvatarInput(dir = 1, run = true), c.input(), "lontano a destra: corre")
        c.pointAt(184, 98, 320, 200)
        assertEquals(AvatarInput(dir = 0, careful = true), c.input(), "vicino: passi cauti")
        // I tasti valgono più del mouse; in diagonale, due tasti insieme.
        c.key(MoveKey.UP, true)
        c.key(MoveKey.RIGHT, true)
        assertEquals(AvatarInput(dir = 0), c.input())
        c.key(MoveKey.SHIFT, true)
        assertEquals(AvatarInput(dir = 0, run = true), c.input())
        c.key(MoveKey.RIGHT, false)
        assertEquals(AvatarInput(dir = 7, run = true), c.input())
        c.release()
        assertEquals(AvatarInput.NONE, c.input())
    }

    @Test
    fun `con i tasti lungo le strade le frecce girano di un ottavo`() {
        val c = Controls()
        c.roadKeys = true
        c.key(MoveKey.UP, true)
        assertEquals(AvatarInput(dir = 0), c.input(), "su: in alto a destra, lungo la strada")
        c.key(MoveKey.RIGHT, true)
        assertEquals(AvatarInput(dir = 1), c.input(), "su e destra: dritto a destra sullo schermo")
        c.key(MoveKey.UP, false)
        c.key(MoveKey.RIGHT, false)
        c.key(MoveKey.LEFT, true)
        assertEquals(AvatarInput(dir = 6), c.input(), "sinistra: in alto a sinistra")
        c.release()
        c.moveButton = true
        c.pointAt(312, 114, 320, 200)
        assertEquals(AvatarInput(dir = 1, run = true), c.input(), "il mouse non cambia")
    }

    @Test
    fun `il salto vale per un tick solo`() {
        val c = Controls()
        c.jump()
        assertEquals(AvatarInput(jump = true), c.input(), "da fermo")
        assertEquals(AvatarInput.NONE, c.input(), "il tick dopo non salta più")
        c.key(MoveKey.LEFT, true)
        c.key(MoveKey.SHIFT, true)
        c.jump()
        assertEquals(AvatarInput(dir = 5, run = true, jump = true), c.input(), "correndo: salto in corsa")
        c.jump()
        c.release()
        assertEquals(AvatarInput.NONE, c.input(), "lasciato tutto, anche il salto chiesto")
    }
}
