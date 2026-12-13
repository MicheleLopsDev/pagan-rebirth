package io.github.michelelopsdev.paganrebirth.engine.data

/** Un Flex come lo scrive il gioco, per i test; una voce null resta vuota (posizione e lunghezza zero). */
internal fun flexOf(vararg entries: ByteArray?): ByteArray {
    val header = ByteArray(FlexArchive.HEADER_SIZE) { 0x1A }
    header.writeUInt32(FlexArchive.COUNT_OFFSET, entries.size)
    val index = ByteArray(entries.size * FlexArchive.INDEX_ENTRY_SIZE)
    var offset = header.size + index.size
    entries.forEachIndexed { i, entry ->
        if (entry != null && entry.isNotEmpty()) {
            index.writeUInt32(i * 8, offset)
            index.writeUInt32(i * 8 + 4, entry.size)
            offset += entry.size
        }
    }
    return header + index + entries.filterNotNull().fold(ByteArray(0)) { all, entry -> all + entry }
}

internal fun ByteArray.writeUInt32(offset: Int, value: Int) {
    for (i in 0..3) this[offset + i] = (value shr (8 * i)).toByte()
}

/** Byte da una lista di Int, per scrivere i dati dei test in modo leggibile. */
internal fun bytesOf(vararg values: Int): ByteArray = ByteArray(values.size) { values[it].toByte() }
