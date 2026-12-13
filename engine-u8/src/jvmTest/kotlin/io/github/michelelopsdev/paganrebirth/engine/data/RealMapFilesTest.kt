package io.github.michelelopsdev.paganrebirth.engine.data

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Le mappe, i glob e la partita nuova della copia del maintainer (docs/13-sessione-3-mappe.md, punto 2).
 * La cartella del gioco si legge da local.properties (u8.game.dir): se manca, il test non fa nulla.
 */
class RealMapFilesTest {
    private val gameFolder: File? = System.getProperty("u8.game.dir")?.let(::File)?.takeIf { it.isDirectory }

    private fun read(path: String): ByteArray = path.split('/').fold(gameFolder!!) { parent, name ->
        parent.listFiles()?.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: File(parent, name)
    }.readBytes()

    @Test
    fun `42 mappe, 87603 record, 671943 oggetti con i glob`() {
        gameFolder ?: return
        val fixed = FlexArchive(read("STATIC/FIXED.DAT"))
        val globs = Globs(FlexArchive(read("STATIC/GLOB.FLX")))
        val typeFlags = TypeFlags(read("STATIC/TYPEFLAG.DAT"))
        val maps = (0 until fixed.entryCount).mapNotNull { fixed.entry(it) }
        assertEquals(42, maps.size)
        assertEquals(87_603, maps.sumOf { MapReader.records(it).size })
        assertEquals(1_513, (0 until globs.count).count { globs[it].isNotEmpty() })
        val first = MapReader.records(fixed.entry(3)!!).first()
        assertEquals(MapItem(x = 1023, y = 511, z = 48, shape = 2, quality = 750), first)
        // Il conto dello script di prova: i glob espansi senza togliere il contenuto dei contenitori.
        assertEquals(671_943, maps.sumOf { MapReader.withGlobs(MapReader.records(it), globs, typeFlags).size })
    }

    @Test
    fun `la partita nuova ha 4 file e gli oggetti mobili si leggono`() {
        gameFolder ?: return
        val save = SaveGame.parse(read("SAVEGAME/U8SAVE.000"))
        assertEquals(setOf("NONFIXED.DAT", "NPCDATA.DAT", "ITEMCACH.DAT", "AVATAR.DAT"), save.names)
        assertEquals(242_096, save["NONFIXED.DAT"]!!.size)
        val nonFixed = FlexArchive(save["NONFIXED.DAT"]!!)
        val typeFlags = TypeFlags(read("STATIC/TYPEFLAG.DAT"))
        val onMap = (0 until nonFixed.entryCount).sumOf { m -> nonFixed.entry(m)?.let { MapReader.nonFixed(it, typeFlags).size } ?: 0 }
        val all = (0 until nonFixed.entryCount).sumOf { m -> nonFixed.entry(m)?.let { MapReader.records(it).size } ?: 0 }
        // 12.443 record, di cui 1.730 dentro casse, borse e barili.
        assertEquals(12_443, all)
        assertEquals(10_713, onMap)
    }
}
