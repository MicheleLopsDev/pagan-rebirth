// Porting di Globs di crates/u8data/src/map.rs.
package io.github.michelelopsdev.paganrebirth.engine.data

/** Un oggetto di un glob: posizione relativa all'uovo (un byte per asse), shape e fotogramma. */
data class GlobItem(val x: Int, val y: Int, val z: Int, val shape: Int, val frame: Int)

/**
 * STATIC/GLOB.FLX: pezzi di scenario già pronti. Ogni voce: u16 numero di oggetti, poi 6 byte
 * per oggetto (x, y, z, u16 shape, fotogramma). Sulla mappa un "uovo di glob" dice quale mettere e dove.
 * Si costruisce dal file originale o dalla lista già letta (globs.json della cartella estratta).
 */
class Globs(private val globs: List<List<GlobItem>>) {
    constructor(flex: FlexArchive) : this(List(flex.entryCount) { parse(flex.entry(it)) })

    val count: Int get() = globs.size

    /** Gli oggetti del glob; vuoto se il glob non c'è. */
    operator fun get(glob: Int): List<GlobItem> = globs.getOrNull(glob).orEmpty()

    private companion object {
        const val ITEM_SIZE = 6

        fun parse(bytes: ByteArray?): List<GlobItem> {
            if (bytes == null || bytes.size < 2) return emptyList()
            val count = minOf(bytes.readUInt16(0), (bytes.size - 2) / ITEM_SIZE)
            return List(count) { i ->
                val at = 2 + i * ITEM_SIZE
                GlobItem(bytes.readUInt8(at), bytes.readUInt8(at + 1), bytes.readUInt8(at + 2), bytes.readUInt16(at + 3), bytes.readUInt8(at + 5))
            }
        }
    }
}
