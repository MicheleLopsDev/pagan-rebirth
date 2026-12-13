package io.github.michelelopsdev.paganrebirth.content.text

import kotlin.test.Test
import kotlin.test.assertEquals

class CsvTest {
    private val rows = listOf(
        listOf("id", "inglese", "italiano"),
        listOf("1", "Hello, \"friend\"", "Ciao, \"amico\""),
        listOf("2", "Farewell. ", "Addio. "),
        listOf("3", "two\nlines", ""),
        listOf("4", "", "città"),
    )

    @Test
    fun `virgolette, virgole, a capo e spazi tornano uguali`() {
        assertEquals(rows, Csv.read(Csv.write(rows)))
    }

    @Test
    fun `si legge anche il foglio salvato da Excel con il punto e virgola`() {
        val text = Csv.write(rows, separator = ';')
        assertEquals(';', Csv.separatorOf(text))
        assertEquals(rows, Csv.read(text))
    }

    @Test
    fun `a capo di Linux o di Windows, con o senza l'ultima riga vuota`() {
        assertEquals(listOf(listOf("a", "b"), listOf("c", "d")), Csv.read("a,b\nc,d"))
        assertEquals(listOf(listOf("a", "b"), listOf("c", "d")), Csv.read("a,b\r\nc,d\r\n"))
    }
}
