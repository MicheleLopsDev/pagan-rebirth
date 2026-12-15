// Porting di cached_area di crates/u8data/src/map.rs e della sua parte in GameData::map_layers (crates/u8data/src/lib.rs).
package io.github.michelelopsdev.paganrebirth.engine.data

/**
 * La zona che il gioco DOS aveva in memoria quando ha salvato (anche nella partita nuova, intorno all'Avatar).
 * La voce 1 di ITEMCACH.DAT (parole u16) ha la mappa (parola 0) e due griglie 64 x 64 per blocchi da 512 unità
 * (indice (x / 512) * 64 + y / 512): le teste delle liste (parole 5-4100), catene di numeri di oggetto attraverso la
 * colonna next della voce 0, e una seconda griglia (parole 4101-8196), non zero per ogni blocco tenuto.
 * Per quei blocchi gli oggetti giusti sono questi, non quelli di NONFIXED.DAT.
 */
class CachedArea(
    val map: Int,
    val chunks: Set<Int>,
    val items: List<MapItem>,
    /** Il numero di oggetto di ogni elemento di [items] nella voce 0 (il contenuto si aggancia a questo). */
    val objects: List<Int> = List(items.size) { 0 },
) {

    /**
     * Gli oggetti fissi e mobili della mappa con la zona in memoria al posto di quella dei file, come map_layers del fork.
     * [plain] sono gli oggetti fissi senza glob espansi, [fixed] con i glob; [animates] dice se una shape si anima
     * (lo scenario animato si salva con il fotogramma del momento, quindi si confronta senza fotogramma).
     */
    fun merge(plain: List<MapItem>, fixed: List<MapItem>, movable: List<MapItem>, animates: (Int) -> Boolean): Pair<List<MapItem>, List<MapItem>> {
        val (f, m) = mergeWithContents(plain, fixed.map(::ItemWithContents), movable.map(::ItemWithContents), emptyList(), animates)
        return f.map { it.item } to m.map { it.item }
    }

    /**
     * Lo stesso con il contenuto dei contenitori: gli oggetti in memoria tengono quello che la voce 0 ha dentro di loro
     * ([inside], da [ItemCache.contents]); un baule svuotato resta vuoto.
     */
    fun mergeWithContents(
        plain: List<MapItem>,
        fixed: List<ItemWithContents>,
        movable: List<ItemWithContents>,
        inside: List<Contained>,
        animates: (Int) -> Boolean,
    ): Pair<List<ItemWithContents>, List<ItemWithContents>> {
        fun key(it: MapItem) = listOf(it.x, it.y, it.z, it.shape, if (animates(it.shape)) -1 else it.frame)
        fun held(it: MapItem) = chunkOf(it.x, it.y) in chunks
        val inCache = HashMap<List<Int>, Int>()
        items.forEach { inCache.merge(key(it), 1, Int::plus) }
        // Ogni record di FIXED.DAT di quei blocchi è tenuto in memoria: uno che non c'è è cambiato, e la memoria lo ha com'è ora.
        val changed = HashMap<List<Int>, Int>()
        for (item in plain.filter(::held)) {
            val k = key(item)
            if ((inCache[k] ?: 0) > 0) inCache[k] = inCache.getValue(k) - 1 else changed.merge(k, 1, Int::plus)
        }
        val newFixed = fixed.filter { (item) ->
            val k = key(item)
            val n = changed[k] ?: 0
            if (n > 0 && held(item)) {
                changed[k] = n - 1
                false
            } else {
                true
            }
        }.toMutableList()
        // Ciò che resta degli oggetti in memoria oltre a quelli fissi è lo strato mobile.
        val fixedHere = HashMap<List<Int>, Int>()
        newFixed.filter { held(it.item) }.forEach { fixedHere.merge(key(it.item), 1, Int::plus) }
        val newMovable = movable.filterNot { held(it.item) }.toMutableList()
        val slots = HashMap<List<Int>, MutableList<Int>>()
        items.forEachIndexed { i, item ->
            val k = key(item)
            val n = fixedHere[k]
            when {
                n != null && n > 0 -> {
                    fixedHere[k] = n - 1
                    slots.getOrPut(k) { mutableListOf() } += objects[i]
                }
                // Una seconda copia di uno scenario animato nello stesso punto: si butta.
                n != null && animates(item.shape) -> Unit
                else -> newMovable += ItemWithContents(item, Contained.records(inside, objects[i]))
            }
        }
        for (i in newFixed.indices) {
            val item = newFixed[i].item
            if (!held(item)) continue
            val o = slots[key(item)]?.removeLastOrNull() ?: continue
            newFixed[i] = ItemWithContents(item, Contained.records(inside, o))
        }
        return newFixed to newMovable
    }

    companion object {
        /** La flag che il gioco DOS mette su ciò che tiene in memoria. */
        const val IN_CACHE = 0x2000
        private const val GRID = 64
        private const val CHUNK_SHIFT = 9
        private const val HEADS = 5
        private const val HELD = 4101

        fun chunkOf(x: Int, y: Int): Int = (x shr CHUNK_SHIFT) * GRID + (y shr CHUNK_SHIFT)

        /** La zona dalla voce 0 e dalla voce 1 di ITEMCACH.DAT; null se le voci sono corte o la zona è vuota. */
        fun parse(entry0: ByteArray, entry1: ByteArray): CachedArea? {
            val offsets = ItemCache.OFFSETS
            if (entry0.size < offsets[9] + offsets[1] || entry1.size < 2 * HELD + 2 * GRID * GRID) return null
            val objects = offsets[1] / 2
            fun word(i: Int) = entry1.readUInt16(2 * i)
            val chunks = (0 until GRID * GRID).filter { word(HEADS + it) != 0 || word(HELD + it) != 0 }.toSet()
            val items = mutableListOf<MapItem>()
            val numbers = mutableListOf<Int>()
            val seen = HashSet<Int>()
            for (head in HEADS until HEADS + GRID * GRID) {
                var o = word(head)
                while (o in 1 until objects && seen.add(o)) {
                    fun w(column: Int) = entry0.readUInt16(offsets[column] + o * 2)
                    fun b(column: Int) = entry0.readUInt8(offsets[column] + o)
                    if (o >= ItemCache.NPCS && w(3) != 0) {
                        items += MapItem(
                            x = w(0), y = w(1), z = b(2), shape = w(3), frame = b(4),
                            flags = w(5) and IN_CACHE.inv(), quality = w(6), npcnum = b(7), mapnum = b(8),
                        )
                        numbers += o
                    }
                    o = w(9)
                }
            }
            return if (items.isEmpty()) null else CachedArea(word(0), chunks, items, numbers)
        }
    }
}
