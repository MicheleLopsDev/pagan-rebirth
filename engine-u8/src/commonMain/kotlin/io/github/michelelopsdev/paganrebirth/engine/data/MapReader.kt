// Porting di load_fixed e load_nonfixed di crates/u8data/src/map.rs.
package io.github.michelelopsdev.paganrebirth.engine.data

/**
 * Gli oggetti di una mappa da una voce di FIXED.DAT o di NONFIXED.DAT.
 * Nei due file un contenitore è seguito da ciò che contiene: in quei record x è la profondità
 * (1 = direttamente dentro) e y la posizione nella finestra del contenitore.
 */
object MapReader {
    /** Le flag degli oggetti che un uovo di glob mette sulla mappa (FAST_ONLY 0x80, DISPOSABLE 0x02), come GLOB.C. */
    const val GLOB_FLAGS = 0x82

    /** Tutti i record interi della voce, nell'ordine del file; un record a metà in fondo si ignora. */
    fun records(bytes: ByteArray): List<MapItem> =
        List(bytes.size / MapItem.RECORD_SIZE) { MapItem.read(bytes, it * MapItem.RECORD_SIZE) }

    /** Solo gli oggetti sulla mappa: ciò che sta dentro un contenitore, anche annidato, si salta. */
    fun onMap(records: List<MapItem>, typeFlags: TypeFlags): List<MapItem> {
        val result = mutableListOf<MapItem>()
        var depth = 0
        for (item in records) {
            while (depth > 0 && item.x != depth) depth--
            if (depth == 0) result += item
            if (typeFlags[item.shape].family == ShapeFamily.CONTAINER) depth++
        }
        return result
    }

    /**
     * Ogni uovo di glob preceduto dagli oggetti del suo glob (il numero del glob è la qualità dell'uovo).
     * Posizione come ScummVM GlobEgg: il blocco da 512 dell'uovo, 2 unità per passo, più 1.
     */
    fun withGlobs(items: List<MapItem>, globs: Globs, typeFlags: TypeFlags): List<MapItem> {
        val result = ArrayList<MapItem>(items.size)
        for (item in items) {
            if (typeFlags[item.shape].family == ShapeFamily.GLOBEGG) {
                for (g in globs[item.quality]) {
                    result += MapItem(
                        x = (item.x and 0x1FF.inv()) + 2 * g.x + 1,
                        y = (item.y and 0x1FF.inv()) + 2 * g.y + 1,
                        z = item.z + g.z,
                        shape = g.shape,
                        frame = g.frame,
                        flags = GLOB_FLAGS,
                    )
                }
            }
            result += item
        }
        return result
    }

    /** Gli oggetti fissi di una mappa, glob espansi, come li vede il gioco. */
    fun fixed(bytes: ByteArray, globs: Globs, typeFlags: TypeFlags): List<MapItem> = fixed(records(bytes), globs, typeFlags)

    /** Lo stesso, dai record già letti (maps/NNN.json della cartella estratta). */
    fun fixed(records: List<MapItem>, globs: Globs, typeFlags: TypeFlags): List<MapItem> =
        withGlobs(onMap(records, typeFlags), globs, typeFlags)

    /** Gli oggetti sulla mappa, ognuno con il suo contenuto (load_nonfixed_with_contents del fork). */
    fun withContents(records: List<MapItem>, typeFlags: TypeFlags): List<ItemWithContents> {
        val result = mutableListOf<Pair<MapItem, MutableList<ByteArray>>>()
        var depth = 0
        for (item in records) {
            while (depth > 0 && item.x != depth) depth--
            if (depth > 0 && result.isNotEmpty()) result.last().second += item.toRecord() else result += item to mutableListOf()
            if (typeFlags[item.shape].family == ShapeFamily.CONTAINER) depth++
        }
        return result.map { (item, inside) -> ItemWithContents(item, inside.fold(ByteArray(0)) { a, b -> a + b }) }
    }

    /** Gli oggetti fissi con il loro contenuto, glob espansi prima di ogni uovo (load_fixed_with_contents del fork). */
    fun fixedWithContents(records: List<MapItem>, globs: Globs, typeFlags: TypeFlags): List<ItemWithContents> {
        val result = mutableListOf<ItemWithContents>()
        for (placed in withContents(records, typeFlags)) {
            val egg = placed.item
            if (typeFlags[egg.shape].family == ShapeFamily.GLOBEGG) {
                withGlobs(listOf(egg), globs, typeFlags).dropLast(1).forEach { result += ItemWithContents(it) }
            }
            result += placed
        }
        return result
    }

    /** Gli oggetti mobili sulla mappa (NONFIXED.DAT), senza il contenuto dei contenitori. */
    fun nonFixed(bytes: ByteArray, typeFlags: TypeFlags): List<MapItem> = onMap(records(bytes), typeFlags)
}
