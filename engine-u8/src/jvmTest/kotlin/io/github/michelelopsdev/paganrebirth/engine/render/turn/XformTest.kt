package io.github.michelelopsdev.paganrebirth.engine.render.turn

import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class XformTest {
    /** Le stesse righe del programma di prova nel container, fatto con Xform di turnview.rs. */
    private fun lines(): String = buildString {
        val cams = listOf(Triple(0, 0, 0), Triple(11516, 1660, 40), Triple(8000, 9000, 0), Triple(1234, 5677, 13))
        val angles = floatArrayOf(0f, 90f, 180f, 270f, -90f, 45f, 33.3f, 12.5f, 359f)
        val pts = listOf(Triple(0, 0, 0), Triple(100, -50, 8), Triple(11500, 1700, 0), Triple(8001, 8999, 24), Triple(-3, 7, 1))
        for ((cx, cy, cz) in cams) for (a in angles) {
            val xf = Xform(cx, cy, cz, a, 640, 400)
            append("q ${xf.quarter}\n")
            for ((x, y, z) in pts) {
                val (sx, sy) = xf.toScreen(x, y, z)
                val (wx, wy) = xf.toWorld(sx, sy, z)
                append("$sx $sy $wx $wy\n")
            }
            for ((sx, sy) in listOf(0 to 0, 320 to 200, 639 to 399, 17 to 250)) {
                val (wx, wy) = xf.toWorld(sx, sy, 10)
                append("w $wx $wy\n")
            }
        }
    }

    @Test
    fun proiezione_uguale_al_rust() {
        val sha = MessageDigest.getInstance("SHA-256").digest(lines().toByteArray()).joinToString("") { "%02x".format(it) }
        assertEquals(RUST_SHA256, sha)
    }

    @Test
    fun senza_giro_come_il_disegno_di_sempre() {
        val xf = Xform(11516, 1660, 40, 0f, 640, 400)
        assertFalse(xf.turned)
        assertEquals((11500 / 4 - 1700 / 4 - xf.cornerX) to (11500 / 8 + 1700 / 8 - 0 - xf.cornerY), xf.toScreen(11500, 1700, 0))
        // (x e y divisi a parte: il punto della camera può cadere un pixel sopra il mezzo, come nel Rust.)
        assertEquals(320 to 199, xf.toScreen(11516, 1660, 40))
    }

    @Test
    fun direzioni_girate() {
        assertEquals(5, Xform.unturnDir(7, 1))
        assertEquals(7, Xform.turnDir(5, 1))
        for (q in 0..3) for (d in 0..7) assertEquals(d, Xform.turnDir(Xform.unturnDir(d, q), q))
        assertEquals(3, Xform(0, 0, 0, 270f, 10, 10).quarter)
        assertEquals(3, Xform(0, 0, 0, -90f, 10, 10).quarter)
    }

    @Test
    fun il_giro_dura_450_ms_e_va_piano_ai_lati() {
        val t = TurnView()
        assertEquals(0f, t.angle(1000))
        t.turn(1, 1000)
        assertTrue(t.turning(1100))
        assertEquals(45f, t.angle(1225), 0.01f)
        assertTrue(t.angle(1050) < 9f)
        assertEquals(90f, t.angle(1450))
        t.settle(1500)
        assertFalse(t.turning(1500))
        t.turn(-1, 2000)
        t.turn(-1, 2100) // (a metà strada si riparte dall'angolo di adesso)
        t.settle(3000)
        assertEquals(3, t.target)
        assertEquals(270f, t.angle(3000))
        t.reset()
        assertEquals(0f, t.angle(3000))
    }

    private companion object {
        const val RUST_SHA256 = "64469a293cbad1408bc8184d5fabaa381647a881435934d3173cbc4b6a9c8346"
    }
}
