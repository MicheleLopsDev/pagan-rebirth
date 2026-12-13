package io.github.michelelopsdev.paganrebirth.engine.data

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class FlexArchiveTest {
    @Test
    fun `le voci piene si leggono e quella vuota è null`() {
        val flex = FlexArchive(flexOf(byteArrayOf(1, 2, 3), null, byteArrayOf(9)))
        assertEquals(3, flex.entryCount)
        assertContentEquals(byteArrayOf(1, 2, 3), flex.entry(0))
        assertNull(flex.entry(1))
        assertContentEquals(byteArrayOf(9), flex.entry(2))
    }

    @Test
    fun `una voce fuori dall'indice è null`() {
        assertNull(FlexArchive(flexOf(byteArrayOf(1))).entry(5))
    }

    @Test
    fun `cambiare i byte di una voce non rovina l'archivio`() {
        val flex = FlexArchive(flexOf(byteArrayOf(1, 2)))
        flex.entry(0)!![0] = 99
        assertContentEquals(byteArrayOf(1, 2), flex.entry(0))
    }

    @Test
    fun `un file più corto di 128 byte non è un Flex`() {
        assertFailsWith<FlexFormatException> { FlexArchive(ByteArray(0x7F)) }
    }

    @Test
    fun `un indice che esce dal file non è un Flex`() {
        val bytes = flexOf(byteArrayOf(1))
        bytes[FlexArchive.COUNT_OFFSET] = 100
        assertFailsWith<FlexFormatException> { FlexArchive(bytes) }
    }

    @Test
    fun `una voce che esce dal file è vuota, non un errore`() {
        val bytes = flexOf(byteArrayOf(1, 2, 3))
        bytes[FlexArchive.HEADER_SIZE + 4] = 50 // la lunghezza della voce 0
        assertNull(FlexArchive(bytes).entry(0))
    }

    @Test
    fun `l'intestazione si conserva così com'è`() {
        val bytes = flexOf(byteArrayOf(1))
        assertContentEquals(bytes.copyOfRange(0, 0x80), FlexArchive(bytes).header())
    }

    // Come parsers_survive_garbage del fork: byte a caso danno un Flex o FlexFormatException, mai altro.
    @Test
    fun `byte a caso non fanno mai bloccare il lettore`() {
        val random = Random(8)
        repeat(500) {
            val bytes = random.nextBytes(random.nextInt(0, 400))
            try {
                val flex = FlexArchive(bytes)
                for (i in 0 until flex.entryCount) flex.entry(i)
            } catch (expected: FlexFormatException) {
            }
        }
    }
}
