package io.github.michelelopsdev.paganrebirth.engine.audio

import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import java.io.File
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * La musica della copia del maintainer (docs/15-sessione-5-suoni-parlato-musica.md). L'impronta è quella
 * degli eventi letti dal codice del fork (una riga "brano.xmi tick stato d1 d2" per evento): la lettura
 * in Kotlin è identica. Senza u8.game.dir il test non fa nulla.
 */
class RealMusicFilesTest {
    private val gameFolder: File? = System.getProperty("u8.game.dir")?.let(::File)?.takeIf { it.isDirectory }

    private fun file(path: String): File? = path.split('/').fold<String, File?>(gameFolder) { parent, name ->
        parent?.listFiles()?.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }

    @Test
    fun `33 brani letti come nel fork, circa 66 minuti`() {
        val flex = FlexArchive((file("SOUND/MUSIC.FLX") ?: return).readBytes())
        val songs = XMidi.songs(flex)
        assertEquals(33, songs.size)
        assertEquals("intro", songs.first().name)
        val text = StringBuilder()
        var seconds = 0.0
        var events = 0
        for (song in songs) {
            val list = XMidi.parse(flex.entry(song.index)!!) ?: error("${song.name} non si legge")
            list.forEach { text.append("${song.name}.xmi ${it.tick} ${it.status} ${it.d1} ${it.d2}\n") }
            seconds += MidiFile.seconds(list)
            events += list.size
            MidiFile.bytes(list)
        }
        assertEquals(254_655, events)
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toString().toByteArray())
        assertEquals("31f80feef2f98e76b96241e983fb25b642abc3d6d4330faca55c82fe7f9b64df", digest.toHexString())
        assertTrue(seconds / 60 in 65.0..67.0, "minuti: ${seconds / 60}")
        assertTrue(XMidi.transitions(flex).isNotEmpty())
    }
}
