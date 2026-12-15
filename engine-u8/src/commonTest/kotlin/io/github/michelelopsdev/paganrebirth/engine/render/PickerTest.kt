package io.github.michelelopsdev.paganrebirth.engine.render

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.TypeFlags
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PickerTest {
    private val red = 0xFFFF0000.toInt()

    // Shape 4 x 4 con l'aggancio nell'angolo in basso a destra; [hole] è un pixel trasparente (colonna, riga).
    private fun sheet(hole: Pair<Int, Int>? = null) = SpriteSheet(
        4, 4, IntArray(16) { if (hole != null && it == hole.second * 4 + hole.first) 0 else red }, listOf(SpriteFrame(0, 0, 4, 4, 3, 3)),
    )

    private fun flags(ignore: Boolean = false) = TypeFlags(ByteArray(3 * TypeFlags.RECORD_SIZE).also {
        if (ignore) it[2 * TypeFlags.RECORD_SIZE + 1] = 0x02
    })

    // La 1 ha l'aggancio in (0, 8) sullo schermo, la 2 (più avanti) in (0, 10): si coprono nelle righe 7 e 8.
    private val items = listOf(MapItem(x = 32, y = 32, shape = 1), MapItem(x = 40, y = 40, shape = 2))

    private fun pick(sheets: Map<Int, SpriteSheet>, x: Int, y: Int, typeFlags: TypeFlags = flags()): Int? {
        val scene = MapScene(items, typeFlags, { sheets[it]?.frames.orEmpty() })
        return Picker.pick(scene, { sheets[it] }, x, y)?.index
    }

    @Test
    fun `trova la cosa disegnata sopra, solo dove ha pixel`() {
        val sheets = mapOf(1 to sheet(), 2 to sheet())
        assertEquals(1, pick(sheets, 0, 8), "dove si coprono vince quella davanti")
        assertEquals(0, pick(sheets, 0, 5), "sopra c'è solo la prima")
        assertNull(pick(sheets, 5, 5), "fuori dagli sprite non c'è niente")
    }

    @Test
    fun `un pixel trasparente lascia passare il clic`() {
        // Il punto (0, 8) è la colonna 3, riga 1 dello sprite della 2.
        val sheets = mapOf(1 to sheet(), 2 to sheet(hole = 3 to 1))
        assertEquals(0, pick(sheets, 0, 8))
    }

    @Test
    fun `il clic attraversa le cose segnate IGNORE`() {
        val sheets = mapOf(1 to sheet(), 2 to sheet())
        assertEquals(0, pick(sheets, 0, 8, flags(ignore = true)))
    }

    @Test
    fun `uno sprite specchiato si colpisce dall'altra parte`() {
        // Specchiato, l'aggancio è nell'angolo in basso a sinistra: lo sprite va da x 0 a 3.
        val sheet = sheet(hole = 3 to 3)
        assertTrue(sheet.opaque(0, -3, 0, flip = false))
        assertTrue(!sheet.opaque(0, 0, 0, flip = false), "il buco è proprio sull'aggancio")
        assertTrue(!sheet.opaque(0, 0, 0, flip = true), "specchiato il buco resta sull'aggancio")
        assertTrue(sheet.opaque(0, 3, 0, flip = true))
        assertTrue(!sheet.opaque(0, -1, 0, flip = true))
        val flipped = MapItem(x = 32, y = 32, shape = 1, flags = ItemFlag.FLIPPED)
        val scene = MapScene(listOf(flipped), flags(), { sheet.frames })
        assertEquals(0, Picker.pick(scene, { sheet }, 3, 8)?.index)
        assertNull(Picker.pick(scene, { sheet }, -2, 8))
    }
}
