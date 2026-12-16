package io.github.michelelopsdev.paganrebirth.engine.usecode

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IntrinsicTableTest {
    @Test
    fun `la tabella e in ordine e senza doppioni`() {
        val numbers = IntrinsicTable.rows.map { it.number }
        assertTrue(numbers.zipWithNext().all { (a, b) -> a < b })
        assertEquals(196, numbers.size, "tutte le funzioni che conosce il fork")
    }

    @Test
    fun `le funzioni del fork ci sono tutte, anche la palette`() {
        val item = IntrinsicTable.rows.filter { it.run != null }
        assertEquals(192, item.size, "tutte le 192 che il fork sa fare (4 righe del fork non hanno funzione)")
        assertEquals("Item::legalMoveToPoint", IntrinsicTable.name(0x40))
        assertNull(IntrinsicTable.lookup(0x01))
    }

    @Test
    fun `una riga senza funzione vale zero e si conta`() {
        val vm = UsecodeVm(Usecode(io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive(ByteArray(0x80))), object : Host {
            override fun item(id: Int) = null
            override fun typeflag(shape: Int) = ByteArray(8)
        }, IntrinsicTable)
        assertEquals(0, vm.callIntrinsic(0x17, ByteArray(4)))
        assertEquals(mapOf(0x17 to 1), vm.missing.toMap())
    }
}
