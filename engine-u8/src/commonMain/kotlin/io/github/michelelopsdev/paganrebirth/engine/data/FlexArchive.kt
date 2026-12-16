// Porting di crates/u8data/src/flex.rs.
package io.github.michelelopsdev.paganrebirth.engine.data

/**
 * Un archivio Flex: quasi tutti i file di Ultima VIII sono fatti così.
 * 128 byte di intestazione (il numero di voci a 0x54), poi per ogni voce posizione e lunghezza,
 * poi i dati. Vedi docs/07-analisi-dei-formati.md, punto 2.
 */
class FlexArchive(private val bytes: ByteArray) {
    val entryCount: Int
    private val spans: List<IntRange?>

    init {
        if (bytes.size < HEADER_SIZE) {
            throw FlexFormatException("file troppo corto per un Flex: ${bytes.size} byte")
        }
        val count = bytes.readUInt32(COUNT_OFFSET)
        if (HEADER_SIZE + count * INDEX_ENTRY_SIZE > bytes.size) {
            throw FlexFormatException("l'indice di $count voci esce dal file")
        }
        entryCount = count.toInt()
        spans = List(entryCount) { index -> readSpan(index) }
    }

    /** I byte della voce, in una copia; null se la voce è vuota o non esiste. */
    fun entry(index: Int): ByteArray? {
        val span = entrySpan(index) ?: return null
        return bytes.copyOfRange(span.first, span.last + 1)
    }

    /** Dove sta la voce nel file; null se è vuota o non esiste. */
    fun entrySpan(index: Int): IntRange? = spans.getOrNull(index)

    /** I 128 byte di intestazione: servono per riscrivere un archivio uguale (salvataggi). */
    fun header(): ByteArray = bytes.copyOfRange(0, HEADER_SIZE)

    // Una voce con posizione o lunghezza zero, o che esce dal file, è vuota: non è un errore.
    private fun readSpan(index: Int): IntRange? {
        val indexOffset = HEADER_SIZE + index * INDEX_ENTRY_SIZE
        val offset = bytes.readUInt32(indexOffset)
        val size = bytes.readUInt32(indexOffset + 4)
        if (offset == 0L || size == 0L || offset + size > bytes.size) return null
        return offset.toInt() until (offset + size).toInt()
    }

    companion object {
        const val HEADER_SIZE = 0x80
        const val COUNT_OFFSET = 0x54
        const val INDEX_ENTRY_SIZE = 8

        /**
         * Un archivio Flex nuovo (flex::build del fork): l'intestazione di [header] se c'è (128 byte), altrimenti una di
         * 0x1A come quelle dell'originale; le voci null o vuote restano vuote nell'indice.
         */
        fun build(header: ByteArray?, entries: List<ByteArray?>): ByteArray {
            val head = if (header != null && header.size >= HEADER_SIZE) {
                header.copyOf(HEADER_SIZE)
            } else {
                ByteArray(HEADER_SIZE).also {
                    it.fill(0x1A, 0, 0x52)
                    it[0x58] = 1
                }
            }
            head.writeUInt32(COUNT_OFFSET, entries.size.toLong())
            val index = ByteArray(entries.size * INDEX_ENTRY_SIZE)
            var offset = HEADER_SIZE + index.size
            entries.forEachIndexed { i, e ->
                val size = e?.size ?: 0
                index.writeUInt32(i * INDEX_ENTRY_SIZE, if (size > 0) offset.toLong() else 0)
                index.writeUInt32(i * INDEX_ENTRY_SIZE + 4, size.toLong())
                offset += size
            }
            val out = ByteArray(offset)
            head.copyInto(out)
            index.copyInto(out, HEADER_SIZE)
            var at = HEADER_SIZE + index.size
            for (e in entries) if (e != null) {
                e.copyInto(out, at)
                at += e.size
            }
            return out
        }
    }
}
