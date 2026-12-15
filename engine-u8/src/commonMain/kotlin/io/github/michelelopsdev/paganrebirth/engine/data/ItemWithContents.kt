// Porting di Contained, load_cache_contents, cache_contents_records e load_*_with_contents di crates/u8data/src/map.rs.
package io.github.michelelopsdev.paganrebirth.engine.data

/**
 * Un oggetto della mappa con quello che contiene: i record da 16 byte che nel file lo seguono, annidati per profondità
 * (in ogni record x è la profondità, 1 = direttamente dentro, e y la posizione nella finestra del contenitore).
 */
data class ItemWithContents(val item: MapItem, val inside: ByteArray = ByteArray(0)) {
    override fun equals(other: Any?) = other is ItemWithContents && item == other.item && inside.contentEquals(other.inside)

    override fun hashCode() = 31 * item.hashCode() + inside.contentHashCode()
}

/**
 * Una cosa dentro un contenitore o portata da qualcuno, dalla voce 0 di ITEMCACH.DAT. [id] è il suo numero di oggetto,
 * [parent] quello del contenitore (i personaggi da 1 a 255); x e y di [item] sono la posizione nella finestra.
 */
data class Contained(val id: Int, val parent: Int, val item: MapItem) {
    /** Il record come lo scrivono i file, a profondità [depth]: x la profondità, y la posizione (x nel byte basso). */
    fun record(depth: Int): ByteArray = item.copy(x = depth, y = (item.y.coerceIn(0, 255) shl 8) or item.x.coerceIn(0, 255)).toRecord()

    companion object {
        /** Da un record di contenuto: il contenitore in x, la posizione in y (x nel byte basso, y in quello alto). */
        fun of(id: Int, record: MapItem): Contained =
            Contained(id, record.x, record.copy(x = record.y and 0xFF, y = (record.y shr 8) and 0xFF))

        /** Quello che sta dentro [parent], anche annidato, come record per profondità (cache_contents_records del fork). */
        fun records(all: List<Contained>, parent: Int): ByteArray {
            if (parent == 0 || all.isEmpty()) return ByteArray(0)
            val out = mutableListOf<ByteArray>()
            val seen = mutableSetOf(parent)
            fun walk(p: Int, depth: Int) {
                for (c in all) {
                    if (c.parent != p || !seen.add(c.id)) continue
                    out += c.record(depth)
                    walk(c.id, depth + 1)
                }
            }
            walk(parent, 1)
            return out.fold(ByteArray(0)) { a, b -> a + b }
        }
    }
}
