package io.github.michelelopsdev.paganrebirth.engine.data

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Tutte le shape della copia del maintainer si decodificano (docs/12-sessione-2-palette-e-shape.md, punto 2).
 * La cartella del gioco si legge da local.properties (u8.game.dir): se manca, il test non fa nulla.
 */
class RealShapeFilesTest {
    private val gameFolder: File? = System.getProperty("u8.game.dir")?.let(::File)?.takeIf { it.isDirectory }

    private fun read(path: String): ByteArray = path.split('/').fold(gameFolder!!) { parent, name ->
        parent.listFiles()?.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: File(parent, name)
    }.readBytes()

    /** Shape piene, fotogrammi pieni e shape rotte di un Flex di shape. */
    private fun count(path: String): Triple<Int, Int, Int> {
        val flex = FlexArchive(read(path))
        var shapes = 0
        var frames = 0
        var broken = 0
        for (i in 0 until flex.entryCount) {
            val bytes = flex.entry(i) ?: continue
            try {
                frames += ShapeReader.read(bytes).count { !it.isEmpty }
                shapes++
            } catch (_: ShapeFormatException) {
                broken++
            }
        }
        return Triple(shapes, frames, broken)
    }

    @Test
    fun `le shape, le finestre e i caratteri si decodificano tutti`() {
        gameFolder ?: return
        assertEquals(Triple(855, 21_450, 0), count("STATIC/U8SHAPES.FLX"))
        assertEquals(Triple(73, 186, 0), count("STATIC/U8GUMPS.FLX"))
        assertEquals(Triple(16, 3_172, 0), count("STATIC/U8FONTS.FLX"))
    }

    @Test
    fun `i puntatori del mouse sono 42`() {
        gameFolder ?: return
        assertEquals(42, ShapeReader.read(read("STATIC/U8MOUSE.SHP")).count { !it.isEmpty })
    }

    @Test
    fun `il primo fotogramma dell'Avatar`() {
        gameFolder ?: return
        val avatar = ShapeReader.read(FlexArchive(read("STATIC/U8SHAPES.FLX")).entry(1)!!)
        assertEquals(1_550, avatar.size)
        val first = avatar[0]
        assertEquals(listOf(24, 50, 14, 53), listOf(first.width, first.height, first.xoff, first.yoff))
    }
}
