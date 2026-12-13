package io.github.michelelopsdev.paganrebirth.engine.data

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Palette, colori traslucidi e TYPEFLAG della copia del maintainer (docs/12-sessione-2-palette-e-shape.md).
 * La cartella del gioco si legge da local.properties (u8.game.dir): se manca, il test non fa nulla.
 */
class RealGraphicsFilesTest {
    private val gameFolder: File? = System.getProperty("u8.game.dir")?.let(::File)?.takeIf { it.isDirectory }

    private fun read(path: String): ByteArray {
        val file = path.split('/').fold(gameFolder!!) { parent, name ->
            parent.listFiles()?.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: File(parent, name)
        }
        return file.readBytes()
    }

    @Test
    fun `la palette comincia col nero`() {
        gameFolder ?: return
        val palette = Palette.parse(read("STATIC/U8PAL.PAL"))
        assertEquals(0xFF000000.toInt(), palette[0])
    }

    @Test
    fun `i colori traslucidi del file sono quelli del fork`() {
        gameFolder ?: return
        val xform = assertNotNull(XForm.parse(FlexArchive(read("STATIC/XFORMPAL.DAT"))))
        for (index in 8..14) assertEquals(XForm.DEFAULT.blendColor(index), xform.blendColor(index), "indice $index")
    }

    @Test
    fun `TYPEFLAG ha 2048 shape, 66 traslucide, e l'Avatar è 2 x 2 x 5`() {
        gameFolder ?: return
        val typeFlags = TypeFlags(read("STATIC/TYPEFLAG.DAT"))
        assertEquals(2048, typeFlags.count)
        assertEquals(66, (0 until typeFlags.count).count { typeFlags[it].has(ShapeFlag.TRANSL) })
        val avatar = typeFlags[1]
        assertEquals(Footprint(64, 64, 40), avatar.dims())
        assertTrue(avatar.has(ShapeFlag.SOLID))
    }
}
