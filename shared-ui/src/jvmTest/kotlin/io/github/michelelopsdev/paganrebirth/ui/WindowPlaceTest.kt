package io.github.michelelopsdev.paganrebirth.ui

import kotlin.test.Test
import kotlin.test.assertEquals

/** Il file della finestra (docs/35, blocco 23-1). */
class WindowPlaceTest {
    @Test
    fun `il file si rilegge uguale e i valori strani restano nei limiti`() {
        val p = WindowPlace(x = 40, y = -8, width = 1600, height = 900, maximized = true)
        assertEquals(p, WindowPlace.parse(p.toText()))
        assertEquals(WindowPlace(), WindowPlace.parse(null), "senza file le misure di sempre")
        assertEquals(WindowPlace(width = 320, height = 10000), WindowPlace.parse("larghezza = 5\naltezza = 99999\nx = 3\n"), "x senza y: il posto lo sceglie il sistema")
    }
}
