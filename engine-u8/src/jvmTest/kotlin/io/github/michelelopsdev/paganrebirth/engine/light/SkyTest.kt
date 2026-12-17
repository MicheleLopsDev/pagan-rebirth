package io.github.michelelopsdev.paganrebirth.engine.light

import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * La luce generale (docs/31-sessione-19-illuminazione.md): ore, sottoterra, stanze e tabelle dei pixel non raggiunti
 * uguali, bit per bit, a lighting.rs di PaganRebuild (righe e impronta calcolate nel container).
 */
class SkyTest {
    @Test
    fun `luce generale e tabelle uguali al Rust`() {
        val lines = ArrayList<String>()
        val all = java.io.ByteArrayOutputStream()
        fun bits(a: FloatArray) = a.joinToString(" ") { "%08x".format(it.toRawBits()) }
        for (h in floatArrayOf(0f, 5.5f, 6f, 7.25f, 12f, 18f, 20f, 22.5f)) for (sky in listOf(true, false)) {
            val a = Sky.ambient(h, sky)
            val name = if (h == h.toInt().toFloat()) h.toInt().toString() else h.toString()
            lines += "$name $sky ${bits(a)}"
            all.write(Sky.unlitTable(a))
            lines += "indoor ${bits(Sky.indoor(a))}"
        }
        assertEquals(EXPECTED.split('|'), lines)
        val sha = MessageDigest.getInstance("SHA-256").digest(all.toByteArray()).joinToString("") { "%02x".format(it) }
        assertEquals(UNLIT_SHA256, sha)
    }

    @Test
    fun `l'ora viene dall'orologio e le lampade contano di più al buio`() {
        assertEquals(0f, Sky.hour(0))
        assertEquals(1f, Sky.hour(Sky.TICKS_PER_HOUR))
        assertEquals(13.5f, Sky.hour(Sky.TICKS_PER_HOUR * 37 + Sky.TICKS_PER_HOUR / 2))
        assertTrue(Look(Sky.ambient(0f, true)).lamp > Look(Sky.ambient(12f, true)).lamp)
    }

    @Test
    fun `la luce scivola verso quella nuova`() {
        val watch = SkyWatch()
        val day = Sky.ambient(12f, true)
        assertEquals(day.toList(), watch.ease(day, 0).toList())
        val half = watch.ease(Sky.UNDERGROUND, 6)
        assertTrue(half[0] < day[0] && half[0] > Sky.UNDERGROUND[0], "a metà strada")
        assertEquals(Sky.UNDERGROUND.toList(), watch.ease(Sky.UNDERGROUND, 200).toList())
    }

    @Test
    fun `di notte il mondo si scurisce e va verso il blu`() {
        val target = io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer(2, 1)
        target.argb[0] = 0xFF808080.toInt()
        target.argb[1] = 0xFF101010.toInt()
        Lighting(io.github.michelelopsdev.paganrebirth.engine.data.TypeFlags(ByteArray(0))).apply(target, emptyList(), Look(Sky.ambient(0f, true)), Sky.unlitTable(Sky.ambient(0f, true)), null)
        val c = target.argb[0]
        val r = (c shr 16) and 0xFF
        val b = c and 0xFF
        assertTrue(r < 0x80 && b > r, "piu scuro e piu blu: %08x".format(c))
        assertEquals(0xFF, c ushr 24)
        // I colori scuri restano un po' piu chiari, in proporzione.
        val dark = target.argb[1] and 0xFF
        assertTrue(dark.toFloat() / 0x10 >= b.toFloat() / 0x80 - 0.07f)
        // Di giorno all'aperto resta tutto com'era.
        val day = io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer(1, 1).apply { argb[0] = 0xFF345678.toInt() }
        Lighting(io.github.michelelopsdev.paganrebirth.engine.data.TypeFlags(ByteArray(0))).apply(day, emptyList(), Look(Sky.ambient(12f, true)), Sky.unlitTable(Sky.ambient(12f, true)), null)
        assertEquals(0xFF345678.toInt(), day.argb[0])
    }

    private companion object {
        const val EXPECTED = "0 true 3eb851ec 3ee147ae 3f2e147b|indoor 3f19999a 3f07ae14 3eeb851f|0 false 3f428f5c 3f400000 3f4ccccd|indoor 3f3c6e12 3f2edd1c 3f1e651c|5.5 true 3efd585f 3f0734b8 3f30bc1d|indoor 3f23e9a3 3f13481f 3f01ca9b|5.5 false 3f428f5c 3f400000 3f4ccccd|indoor 3f3c6e12 3f2edd1c 3f1e651c|6 true 3f3ec475 3f311d34 3f35aa4a|indoor 3f371090 3f28d3e9 3f1822ae|6 false 3f428f5c 3f400000 3f4ccccd|indoor 3f3c6e12 3f2edd1c 3f1e651c|7.25 true 3f70a3d7 3f63d70a 3f5c28f6|indoor 3f4c356b 3f409d60 3f30cdaf|7.25 false 3f428f5c 3f400000 3f4ccccd|indoor 3f3c6e12 3f2edd1c 3f1e651c|12 true 3f800000 3f800000 3f800000|indoor 3f570a3d 3f4ccccd 3f3d70a4|12 false 3f428f5c 3f400000 3f4ccccd|indoor 3f3c6e12 3f2edd1c 3f1e651c|18 true 3f75c290 3f5eb852 3f4f5c29|indoor 3f4af6ac 3f3f36ca 3f2f59d0|18 false 3f428f5c 3f400000 3f4ccccd|indoor 3f3c6e12 3f2edd1c 3f1e651c|20 true 3f23d70a 3f170a3e 3f266666|indoor 3f2c3e5a 3f1ca76c 3f0b82c5|20 false 3f428f5c 3f400000 3f4ccccd|indoor 3f3c6e12 3f2edd1c 3f1e651c|22.5 true 3eb851ec 3ee147ae 3f2e147b|indoor 3f19999a 3f07ae14 3eeb851f|22.5 false 3f428f5c 3f400000 3f4ccccd|indoor 3f3c6e12 3f2edd1c 3f1e651c"
        const val UNLIT_SHA256 = "e951b1241405b3b33b782ac3f2cead80bdc79513e6fb43ce13a7c696fbf6b15a"
    }
}
