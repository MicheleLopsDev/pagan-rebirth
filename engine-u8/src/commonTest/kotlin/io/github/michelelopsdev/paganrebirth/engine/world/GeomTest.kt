package io.github.michelelopsdev.paganrebirth.engine.world

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GeomTest {
    @Test
    fun `le direzioni come le calcola l'originale`() {
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6, 7), Geom.DIRS.map { (dx, dy) -> Geom.dirTowards(dx * 10, dy * 10) })
        assertEquals(1, Geom.dirTowards(0, 0), "senza scarto 1")
        assertEquals(2, Geom.dirTowards(100, 20), "l'asse più lungo")
        assertEquals(3, Geom.dirTowards(100, 50), "metà: ancora in diagonale")
    }

    @Test
    fun `la forza di un colpo`() {
        assertEquals(0, Geom.force(0, 0, 0))
        assertEquals(16, Geom.force(64, 0, 0), "(16 + 16) / 2")
        assertEquals(12, Geom.force(-32, 0, 8), "(8 + 8 + 8) / 2")
    }

    @Test
    fun `un lancio arriva dove mira`() {
        val from = Triple(0, 0, 0)
        val to = Triple(320, 0, 0)
        val t = Geom.missile(from, to, 32, 1)
        assertTrue(t.inRange)
        // Dieci passi alla velocità data portano sopra il bersaglio; la gravità lo riporta circa alla sua altezza.
        var at = from
        var vz = t.vz
        repeat(10) {
            at = Triple(at.first + t.vx, at.second + t.vy, at.third + vz)
            vz -= 1
        }
        assertEquals(320 to 0, at.first to at.second)
        assertTrue(kotlin.math.abs(at.third) <= 8, "altezza ${at.third}")
        assertTrue(!Geom.missile(from, to, 32, 2).inRange, "con più gravità la spinta in su supera un quarto della velocità")
    }
}
