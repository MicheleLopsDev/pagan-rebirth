package io.github.michelelopsdev.paganrebirth.engine.data

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * ANIM.DAT e WPNOVLAY.DAT della copia del maintainer (docs/13-sessione-3-mappe.md, punto 2).
 * La cartella del gioco si legge da local.properties (u8.game.dir): se manca, il test non fa nulla.
 */
class RealAnimFilesTest {
    private val gameFolder: File? = System.getProperty("u8.game.dir")?.let(::File)?.takeIf { it.isDirectory }

    private fun read(path: String): ByteArray = path.split('/').fold(gameFolder!!) { parent, name ->
        parent.listFiles()?.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: File(parent, name)
    }.readBytes()

    @Test
    fun `57 shape animate e 13 azioni con l'arma`() {
        gameFolder ?: return
        val anims = AnimDat(read("STATIC/ANIM.DAT"))
        assertEquals(57, (0 until anims.shapeCount).count { anims.actions(it) != null })
        val walk = assertNotNull(anims[1, ActorAction.WALK], "l'Avatar cammina")
        assertEquals(8, walk.frames.size)
        val overlays = WeaponOverlays(FlexArchive(read("STATIC/WPNOVLAY.DAT")), anims)
        assertEquals(13, (0 until overlays.actionCount).count { overlays.has(it) })
    }
}
