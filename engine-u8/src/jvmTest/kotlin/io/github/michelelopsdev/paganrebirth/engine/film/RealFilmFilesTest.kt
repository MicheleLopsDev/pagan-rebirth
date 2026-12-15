package io.github.michelelopsdev.paganrebirth.engine.film

import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.data.WeaponTable
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** Filmati e tabella delle armi della copia del maintainer (docs/16). Senza u8.game.dir il test non fa nulla. */
class RealFilmFilesTest {
    private val gameFolder: File? = System.getProperty("u8.game.dir")?.let(::File)?.takeIf { it.isDirectory }

    private fun file(path: String): File? = path.split('/').fold<String, File?>(gameFolder) { parent, name ->
        parent?.listFiles()?.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }

    private fun count(path: String): Map<String, Int> {
        val skf = Skf(FlexArchive(file(path)!!.readBytes()))
        val screen = FilmScreen()
        val counts = (0 until skf.objectCount).map { skf.objectAt(it) }.onEach { (it as? SkfObject.Picture)?.let { p -> screen.draw(p.frame) } }
            .groupingBy { it::class.simpleName!! }.eachCount()
        return counts + ("events" to skf.events.size)
    }

    @Test
    fun `introduzione e finale`() {
        gameFolder ?: return
        val intro = count("STATIC/EINTRO.SKF")
        assertEquals(mapOf("PaletteChange" to 3, "Picture" to 294, "Line" to 8, "Subtitle" to 8, "events" to 53), intro - "Other")
        val end = count("STATIC/ENDGAME.SKF")
        assertEquals(mapOf("PaletteChange" to 6, "Picture" to 410, "Line" to 2, "Subtitle" to 2, "events" to 25), end - "Other")
    }

    @Test
    fun `15 armi e 7 impugnature in U8_EXE`() {
        val exe = file("U8.EXE") ?: return
        val table = WeaponTable.parse(exe.readBytes())!!
        assertEquals(listOf(241, 243, 244, 245, 398, 399, 400), table.holdShapes)
        assertEquals(15, table.weapons.size)
        assertEquals(540, table.weapons.first().shape)
    }
}
