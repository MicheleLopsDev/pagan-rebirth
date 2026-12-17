package io.github.michelelopsdev.paganrebirth.engine.render

import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.measureTime

/**
 * Il filtro xBR (docs/29-sessione-18-filtri-grafici.md): le prove del Rust di PaganRebuild e lo stesso risultato,
 * pixel per pixel, su un disegno di prova con cerchi e diagonali (impronta calcolata nel container con `xbr.rs`).
 */
class XbrTest {
    @Test
    fun `una zona piatta resta piatta e gli scalini si levigano`() {
        val out = IntArray(4 * 16 * 10)
        Xbr().scale2x(IntArray(16 * 10) { OPAQUE or 0x336699 }, 16, 10, out)
        assertTrue(out.all { it == OPAQUE or 0x336699 })
        val w = 16
        val src = IntArray(w * w) { if (it % w > it / w) OPAQUE else OPAQUE or 0xFFFFFF }
        val big = IntArray(4 * w * w)
        Xbr().scale2x(src, w, w, big)
        assertTrue(big.any { it != OPAQUE && it != (OPAQUE or 0xFFFFFF) }, "gli scalini vanno levigati")
    }

    @Test
    fun `uguale al Rust sul disegno di prova`() {
        val src = testPicture()
        assertEquals(INPUT_SHA256, sha(src))
        val out = IntArray(4 * W * H)
        val xbr = Xbr()
        xbr.scale2x(src, W, H, out)
        assertEquals(OUTPUT_SHA256, sha(out))
        // Una seconda immagine con gli stessi buffer dà lo stesso risultato.
        out.fill(0)
        xbr.scale2x(src, W, H, out)
        assertEquals(OUTPUT_SHA256, sha(out))
        assertTrue(out.all { it ushr 24 == 0xFF }, "l'alfa resta pieno")
        // A bande, su più core insieme: lo stesso risultato.
        out.fill(0)
        parallel(7).scale2x(src, W, H, out)
        assertEquals(OUTPUT_SHA256, sha(out))
    }

    private fun parallel(parts: Int) = Xbr(parts) { n, job -> java.util.stream.IntStream.range(0, n).parallel().forEach { job(it) } }

    @Test
    fun `una schermata grande si leviga in fretta`() {
        val (w, h) = 700 to 450
        val src = IntArray(w * h) { OPAQUE or ((it * 2654435761L).toInt() and 0x0F0F0F) }
        val out = IntArray(4 * w * h)
        val xbr = parallel(Runtime.getRuntime().availableProcessors())
        repeat(3) { xbr.scale2x(src, w, h, out) }
        val time = measureTime { xbr.scale2x(src, w, h, out) }
        println("xBR 700x450 a bande: $time")
        assertTrue(time.inWholeMilliseconds < 500, "troppo lento: $time")
    }

    /** Lo stesso disegno di `gen.py` del container: cerchi e diagonali di sei colori, con un generatore LCG. */
    private fun testPicture(): IntArray {
        var s = 12345L
        fun next(m: Int): Int {
            s = (s * 1103515245 + 12345) and 0x7fffffff
            return ((s shr 16) % m).toInt()
        }
        val img = IntArray(W * H) { PALETTE[0] }
        repeat(14) {
            val cx = next(W); val cy = next(H); val r = 3 + next(14); val c = PALETTE[next(6)]
            for (y in 0 until H) for (x in 0 until W) {
                if ((x - cx) * (x - cx) + (y - cy) * (y - cy) <= r * r) img[y * W + x] = c
            }
        }
        repeat(6) {
            var x = next(W); var y = next(H); val dx = 1 + next(3); val c = PALETTE[next(6)]
            while (x in 0 until W && y in 0 until H) {
                img[y * W + x] = c
                x += dx; y += 1
            }
        }
        return IntArray(W * H) { OPAQUE or img[it] }
    }

    /** L'impronta dei colori senza l'alfa, quattro byte per pixel in little endian, come li scrive il Rust. */
    private fun sha(pixels: IntArray): String {
        val bytes = ByteArray(pixels.size * 4)
        pixels.forEachIndexed { i, p ->
            val v = p and 0xFFFFFF
            bytes[4 * i] = v.toByte(); bytes[4 * i + 1] = (v shr 8).toByte(); bytes[4 * i + 2] = (v shr 16).toByte()
        }
        return MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val W = 97
        const val H = 61
        const val OPAQUE = 0xFF000000.toInt()
        val PALETTE = intArrayOf(0x203040, 0xE0C080, 0x80A040, 0x402010, 0xF0F0F0, 0x6080C0)
        const val INPUT_SHA256 = "8fa543bcb9bfff625f98b5a6f1f12d0b1e6440cdff4f6fffe904b33663fbaf62"
        const val OUTPUT_SHA256 = "4f29215b01af25b545bb76285e398cabb085ee19186278a03ec11e5d4b3d76c5"
    }
}
