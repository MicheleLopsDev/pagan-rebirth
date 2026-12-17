package io.github.michelelopsdev.paganrebirth.engine.render

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** L'armatura, l'elmo e il bagliore sull'Avatar (docs/46), su un Avatar finto: testa grigia sopra, tunica rossa sotto. */
class OutfitTest {
    private val T = Outfit.TRANSPARENT

    /** Una palette di prova: grigi, rossi, marroni, acciaio con luminosità che scende lungo ogni scala. */
    private val pal = IntArray(256) { i ->
        val v = 255 - (i % 16) * 12
        when (i) {
            in 16..31 -> (0xFF shl 24) or (v shl 16) or (v shl 8) or v
            in 32..47 -> (0xFF shl 24) or (v shl 16)
            in 208..223 -> (0xFF shl 24) or (v shl 16) or ((v / 2) shl 8)
            in 240..255 -> (0xFF shl 24) or ((v * 3 / 4) shl 16) or ((v * 3 / 4) shl 8) or v
            else -> (0xFF shl 24) or (i shl 8)
        }
    }

    /** 12 x 24: testa grigia 8 x 8 in alto (righe 1-8), tunica rossa (righe 10-17), gambe grigie sotto. */
    private fun avatar(): IndexFrame {
        val w = 12
        val h = 24
        val px = IntArray(w * h) { T }
        for (y in 1..8) for (x in 2..9) px[y * w + x] = 20
        for (y in 10..17) for (x in 1..10) px[y * w + x] = 36
        for (y in 18..22) for (x in 3..8) px[y * w + x] = 24
        return IndexFrame(w, h, 6, 23, px)
    }

    @Test
    fun `le piastre cambiano solo la tunica`() {
        val f = avatar()
        val out = Outfit.dress(listOf(f), Look.Plate, Helm.PLAIN, Glow(), pal, emptyList(), emptySet()).single()
        for (i in f.px.indices) {
            if (f.px[i] == 36) assertTrue(out.px[i] in 240..254, "tunica in acciaio") else assertEquals(f.px[i], out.px[i])
        }
    }

    @Test
    fun `la maglia ha gli anellini e senza niente resta uguale`() {
        val f = avatar()
        val chain = Outfit.dress(listOf(f), Look.Chain, Helm.PLAIN, Glow(), pal, emptyList(), emptySet()).single()
        val tunic = f.px.indices.filter { f.px[it] == 36 }.map { chain.px[it] }.toSet()
        assertTrue(tunic.size >= 2, "anellini: $tunic")
        val plain = Outfit.dress(listOf(f), Look.Plain, Helm.PLAIN, Glow(), pal, emptyList(), emptySet()).single()
        assertTrue(plain.px.contentEquals(f.px))
    }

    @Test
    fun `la testa si trova e l'elmo scuro la cambia`() {
        val f = avatar()
        val head = assertNotNull(Outfit.headPixels(f, 0, emptySet()))
        assertEquals(64, head.size)
        val out = Outfit.dress(listOf(f), Look.Plain, Helm.DARK, Glow(), pal, emptyList(), emptySet()).single()
        assertNotEquals(f.px[2 * 12 + 4], out.px[2 * 12 + 4])
        assertEquals(f.px[20 * 12 + 4], out.px[20 * 12 + 4], "le gambe restano")
    }

    @Test
    fun `il bagliore allarga di un pixel e mette il blu solo fuori dalla figura`() {
        val f = avatar()
        val out = Outfit.dress(listOf(f), Look.Plain, Helm.PLAIN, Glow(body = true), pal, emptyList(), emptySet()).single()
        assertEquals(f.width + 2, out.width)
        assertEquals(f.height + 2, out.height)
        assertEquals(f.xoff + 1, out.xoff)
        val blue = out.px.indices.filter { out.px[it] == Outfit.GLOW }
        assertTrue(blue.isNotEmpty())
        for (i in blue) {
            val x = i % out.width - 1
            val y = i / out.width - 1
            assertTrue(x !in 0 until f.width || y !in 0 until f.height || f.px[y * f.width + x] == T, "blu fuori dalla figura")
        }
        // (Solo vicino alla tunica: niente blu accanto ai piedi.)
        assertTrue(blue.none { it / out.width - 1 >= 21 })
    }
}
