// Porting di u16le, i16le e u32le di crates/u8data/src/lib.rs.
// Tutti i file di Ultima VIII scrivono gli interi in little endian: il byte meno significativo prima.
package io.github.michelelopsdev.paganrebirth.engine.data

fun ByteArray.readUInt8(offset: Int): Int = this[offset].toInt() and 0xFF

fun ByteArray.readUInt16(offset: Int): Int = readUInt8(offset) or (readUInt8(offset + 1) shl 8)

fun ByteArray.readInt16(offset: Int): Int = readUInt16(offset).toShort().toInt()

// Le shape scrivono la posizione dei fotogrammi su tre byte.
fun ByteArray.readUInt24(offset: Int): Int = readUInt16(offset) or (readUInt8(offset + 2) shl 16)

fun ByteArray.readUInt32(offset: Int): Long = readUInt16(offset).toLong() or (readUInt16(offset + 2).toLong() shl 16)

// Posizioni e lunghezze dentro i file: stanno sempre in un Int, perché nessun file del gioco supera i 2 GB.
fun ByteArray.readUInt32AsInt(offset: Int): Int {
    val value = readUInt32(offset)
    require(value <= Int.MAX_VALUE) { "valore $value troppo grande alla posizione $offset" }
    return value.toInt()
}

// Per scrivere i salvataggi: i bit oltre la misura si perdono, come nei cast del fork.
fun ByteArray.writeUInt16(offset: Int, value: Int) {
    this[offset] = value.toByte()
    this[offset + 1] = (value shr 8).toByte()
}

fun ByteArray.writeUInt32(offset: Int, value: Long) {
    writeUInt16(offset, value.toInt())
    writeUInt16(offset + 2, (value shr 16).toInt())
}
