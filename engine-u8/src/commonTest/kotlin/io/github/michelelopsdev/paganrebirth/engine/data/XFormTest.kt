package io.github.michelelopsdev.paganrebirth.engine.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class XFormTest {
    private val colors = ByteArray(XForm.COUNT * 4).also {
        it[0] = 63; it[1] = 0; it[2] = 0; it[3] = 63 // indice 8: rosso opaco
        it[27] = 100 // indice 14: alfa oltre 63, si ferma a 63
    }

    @Test
    fun `i colori traslucidi valgono solo per gli indici da 8 a 14`() {
        val xform = XForm.parse(FlexArchive(flexOf(null, colors)))!!
        assertEquals(0xFFFF0000.toInt(), xform.blendColor(8))
        assertEquals(0xFF000000.toInt(), xform.blendColor(14))
        assertNull(xform.blendColor(7))
        assertNull(xform.blendColor(15))
    }

    @Test
    fun `senza la voce 0 la tabella dell'Avatar non visto non cambia nulla`() {
        val xform = XForm.parse(FlexArchive(flexOf(null, colors)))!!
        assertEquals(200, xform.unseenIndex(200))
    }

    @Test
    fun `senza la voce 1 non c'è XForm e si usano i valori del fork`() {
        assertNull(XForm.parse(FlexArchive(flexOf(ByteArray(256)))))
        assertEquals(Palette.argb(109, 109, 109, 101), XForm.DEFAULT.blendColor(8))
    }

    @Test
    fun `dietro l'Avatar non visto il colore diventa quello della tabella`() {
        val table = ByteArray(256) { it.toByte() }.also { it[1] = 2 } // il colore 1 diventa il colore 2
        val paletteBytes = ByteArray(Palette.FILE_SIZE).also {
            it[4 + 3] = 63 // colore 1: rosso
            it[4 + 6 + 2] = 63 // colore 2: blu
        }
        val palette = Palette.parse(paletteBytes)
        val xform = XForm.parse(FlexArchive(flexOf(table, colors)))!!
        assertEquals(palette[2], xform.unseen(palette, Palette.argb(250, 10, 10)))
    }
}
