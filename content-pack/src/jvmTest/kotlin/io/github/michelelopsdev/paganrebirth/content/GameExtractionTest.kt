package io.github.michelelopsdev.paganrebirth.content

import io.github.michelelopsdev.paganrebirth.content.graphics.ExtractOutput
import io.github.michelelopsdev.paganrebirth.engine.data.GameFiles
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** L'estrazione nell'app (docs/61) scrive gli stessi file di --extract del PC. */
class GameExtractionTest {
    private class Memory : ExtractOutput {
        val files = HashMap<String, ByteArray>()
        override fun writePng(path: String, width: Int, height: Int, argb: IntArray) { files[path] = ByteArray(1) }
        override fun writeText(path: String, text: String) { files[path] = text.encodeToByteArray() }
        override fun writeBytes(path: String, bytes: ByteArray) { files[path] = bytes }
    }

    private fun read(folder: File): GameFiles {
        val map = HashMap<String, ByteArray>()
        folder.listFiles().orEmpty().forEach { f ->
            if (f.isFile) map[f.name] = f.readBytes()
            else if (f.name.uppercase() in setOf("STATIC", "USECODE", "SOUND", "SAVEGAME")) {
                f.listFiles().orEmpty().filter { it.isFile }.forEach { map["${f.name}/${it.name}"] = it.readBytes() }
            }
        }
        return GameFiles(map)
    }

    @Test
    fun `gli stessi file dell'estrazione del PC`() {
        val game = File("/tmp/u8cd/en")
        val pc = File("../games/u8/estratto/catalog.json")
        if (!game.resolve("STATIC").isDirectory || !pc.isFile) return
        val out = Memory()
        val steps = mutableListOf<Int>()
        val r = GameExtraction.run(read(game), out, { out.files.getValue(it) }) { steps += it }
        val done = assertIs<GameExtraction.Result.Done>(r)
        val expected = Regex("\"path\":\\s*\"([^\"]+)\"").findAll(pc.readText()).map { it.groupValues[1] }.toSortedSet()
        assertEquals(expected, done.catalog.files.map { it.path }.toSortedSet())
        assertEquals((0..GameExtraction.STEPS).toList(), steps)
        println("estratti ${done.catalog.fileCount} file")
    }
}
