package io.github.michelelopsdev.paganrebirth.engine.audio

import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import java.io.File
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Effetti e parlato della copia del maintainer (docs/15-sessione-5-suoni-parlato-musica.md).
 * Le impronte sono quelle dei campioni decodificati dal codice del fork (con la correzione dei campioni
 * lunghi presa da ScummVM): la decodifica in Kotlin è identica byte per byte.
 * La cartella del gioco si legge da local.properties (u8.game.dir): se manca, il test non fa nulla.
 */
class RealSoundFilesTest {
    private val gameFolder: File? = System.getProperty("u8.game.dir")?.let(::File)?.takeIf { it.isDirectory }

    private fun file(path: String): File? = path.split('/').fold<String, File?>(gameFolder) { parent, name ->
        parent?.listFiles()?.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }

    private fun decodeAll(flex: FlexArchive, digest: MessageDigest): Pair<Int, Int> {
        var count = 0
        var samples = 0
        for (i in 1 until flex.entryCount) {
            val bytes = flex.entry(i) ?: continue
            val sample = Sonarc.decode(bytes) ?: error("voce $i non decodificata")
            assertEquals(Sonarc.length(bytes)!!.first, sample.pcm.size, "voce $i")
            digest.update(sample.pcm)
            count++
            samples += sample.pcm.size
        }
        return count to samples
    }

    @Test
    fun `132 effetti decodificati come nel fork`() {
        val flex = FlexArchive((file("SOUND/SOUND.FLX") ?: return).readBytes())
        val digest = MessageDigest.getInstance("SHA-256")
        assertEquals(132 to 2_196_467, decodeAll(flex, digest))
        assertEquals("35857dd7cc009a4607c66991f8257706bd8ebd140d6eee019c2e5267a808ebb4", digest.digest().toHexString())
        assertEquals("ARMHIT1A", SoundArchive.names(flex)[1])
    }

    @Test
    fun `172 battute del parlato, anche le 7 lunghe`() {
        val speakers = listOf(44, 80, 109, 129, 289, 385, 433, 597, 666)
        val files = speakers.map { file("SOUND/E$it.FLX") ?: return }
        val digest = MessageDigest.getInstance("SHA-256")
        var lines = 0
        var samples = 0
        var phrases = 0
        for (f in files) {
            val flex = FlexArchive(f.readBytes())
            val (n, s) = decodeAll(flex, digest)
            lines += n
            samples += s
            phrases += SoundArchive.phrases(flex).size
        }
        assertEquals(172, lines)
        assertEquals(172, phrases)
        assertEquals(7_046_348, samples)
        assertEquals("a8e8aad26f0de6221fbd5b67f578121a8c0e0ac5e8f3be066a458698fb7989f7", digest.digest().toHexString())
    }
}
