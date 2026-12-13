package io.github.michelelopsdev.paganrebirth.engine.data

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * I Flex della copia del maintainer (docs/08-la-copia-del-maintainer.md, punto 4).
 * La cartella del gioco si legge da local.properties (u8.game.dir): se manca, il test non fa nulla.
 */
class RealFlexFilesTest {
    private val gameFolder: File? = System.getProperty("u8.game.dir")?.let(::File)?.takeIf { it.isDirectory }

    /** Percorso, voci, voci piene. */
    private val expected = listOf(
        Triple("STATIC/U8SHAPES.FLX", 2048, 855),
        Triple("STATIC/U8GUMPS.FLX", 256, 73),
        Triple("STATIC/U8FONTS.FLX", 16, 16),
        Triple("STATIC/GLOB.FLX", 3072, 2129),
        Triple("STATIC/FIXED.DAT", 256, 42),
        Triple("STATIC/WPNOVLAY.DAT", 64, 13),
        Triple("STATIC/XFORMPAL.DAT", 2, 2),
        Triple("USECODE/EUSECODE.FLX", 1433, 518),
        Triple("SOUND/SOUND.FLX", 256, 133),
        Triple("SOUND/MUSIC.FLX", 261, 71),
        Triple("STATIC/EINTRO.SKF", 354, 352),
        Triple("STATIC/ENDGAME.SKF", 422, 421),
    )

    private fun readFlex(path: String): FlexArchive {
        val folder = gameFolder!!
        val file = path.split('/').fold(folder) { parent, name ->
            parent.listFiles()?.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: File(parent, name)
        }
        assertTrue(file.isFile, "manca $path in $folder")
        return FlexArchive(file.readBytes())
    }

    @Test
    fun `i Flex veri hanno le voci attese`() {
        if (gameFolder == null) return
        for ((path, count, full) in expected) {
            val flex = readFlex(path)
            assertEquals(count, flex.entryCount, "voci di $path")
            assertEquals(full, (0 until flex.entryCount).count { flex.entrySpan(it) != null }, "voci piene di $path")
        }
    }

    @Test
    fun `la voce 0 di MUSIC_FLX è l'indice dei brani`() {
        if (gameFolder == null) return
        val index = readFlex("SOUND/MUSIC.FLX").entry(0)!!.decodeToString()
        assertTrue(index.startsWith("intro.xmi 1 10 5"), index.take(40))
    }
}
