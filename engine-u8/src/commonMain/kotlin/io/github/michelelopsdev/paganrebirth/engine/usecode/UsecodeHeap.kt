// Porting di crates/u8engine/src/usecode/heap.rs.
package io.github.michelelopsdev.paganrebirth.engine.usecode

/** Una lista dello heap: elementi di [elem] byte uno dopo l'altro. */
class HeapList(val elem: Int, var data: ByteArray) {
    val size: Int get() = data.size / maxOf(elem, 1)

    operator fun get(i: Int): ByteArray = data.copyOfRange(i * elem, (i + 1) * elem)

    fun handle(i: Int): Int = le16(data, i * elem)

    fun handles(): List<Int> = List(size) { handle(it) }

    fun copy() = HeapList(elem, data.copyOf())
}

/**
 * Stringhe e liste che gli script tengono con un numero a 16 bit. Le "liste di stringhe" tengono numeri di
 * stringhe e ne sono padrone: copiarle copia le stringhe, liberarle le libera.
 *
 * Una stringa può avere anche un **testo da mostrare** diverso (la traduzione, docs/26): unire e copiare lo portano
 * con sé, ma confronti ed elenchi usano solo il testo degli script (l'inglese), così gli script fanno quello che
 * facevano.
 */
class UsecodeHeap {
    /** Una copia di tutto lo heap, per rimetterlo com'era ([LookName]). */
    internal class Saved(val strings: Map<Int, String>, val shown: Map<Int, String>, val lists: Map<Int, HeapList>, val nextString: Int, val nextList: Int)

    internal fun save() = Saved(HashMap(strings), HashMap(shown), lists.mapValues { it.value.copy() }, nextString, nextList)

    internal fun restore(s: Saved) {
        strings.clear()
        strings.putAll(s.strings)
        shown.clear()
        shown.putAll(s.shown)
        lists.clear()
        s.lists.forEach { (k, v) -> lists[k] = v.copy() }
        nextString = s.nextString
        nextList = s.nextList
    }

    private val strings = HashMap<Int, String>()

    /** I testi da mostrare delle stringhe che ne hanno uno diverso dal loro. */
    private val shown = HashMap<Int, String>()
    private val lists = HashMap<Int, HeapList>()
    private var nextString = 1
    private var nextList = 1

    fun clear() {
        strings.clear()
        shown.clear()
        lists.clear()
    }

    /** Quante stringhe e quante liste sono vive (per trovare quelle mai liberate). */
    fun counts(): Pair<Int, Int> = strings.size to lists.size

    // --- stringhe ---

    /** Una stringa nuova [s]; [show] è il suo testo da mostrare, se è diverso. */
    fun newString(s: String, show: String? = null): Int = alloc(strings, s, nextString).also { id ->
        nextString = next(id)
        if (show != null && show != s) shown[id] = show else shown.remove(id)
    }

    fun string(id: Int): String = strings[id].orEmpty()

    /** Il testo da mostrare della stringa [id] (il suo, se non ne ha un altro). */
    fun shownString(id: Int): String = shown[id] ?: string(id)

    fun dupString(id: Int): Int = newString(string(id), shown[id])

    fun freeString(id: Int) {
        strings.remove(id)
        shown.remove(id)
    }

    /** y += x, e x si libera. */
    fun concat(y: Int, x: Int) {
        val s = string(y) + string(x)
        val show = if (y in shown || x in shown) shownString(y) + shownString(x) else null
        freeString(x)
        strings[y] = s
        if (show != null) shown[y] = show
    }

    /** Confronta due stringhe e le libera tutte e due. */
    fun stringsEqual(x: Int, y: Int): Boolean {
        val equal = string(x) == string(y)
        freeString(x)
        freeString(y)
        return equal
    }

    // --- liste ---

    fun newList(elem: Int, data: ByteArray): Int = alloc(lists, HeapList(elem, data), nextList).also { nextList = next(it) }

    fun list(id: Int): HeapList? = lists[id]

    /** L'elemento [i] (null se fuori dalla lista). */
    fun elem(id: Int, i: Int): ByteArray? = lists[id]?.takeIf { i in 0 until it.size }?.get(i)

    fun setElem(id: Int, i: Int, v: ByteArray) {
        val l = lists[id] ?: return
        if (i !in 0 until l.size) return
        v.copyInto(l.data, i * l.elem, 0, minOf(v.size, l.elem))
    }

    /** Copia una lista (le liste di stringhe con le loro copie delle stringhe). */
    fun dupList(id: Int, strings: Boolean): Int {
        val l = lists[id]?.copy() ?: HeapList(2, ByteArray(0))
        if (strings) for (i in 0 until l.size) bytes16(dupString(l.handle(i))).copyInto(l.data, i * 2)
        return alloc(lists, l, nextList).also { nextList = next(it) }
    }

    fun freeList(id: Int, strings: Boolean) {
        val l = lists.remove(id) ?: return
        if (strings) l.handles().forEach(::freeString)
    }

    /** Le stringhe di una lista di stringhe. */
    fun stringList(id: Int): List<String> = lists[id]?.handles()?.map(::string).orEmpty()

    /** I testi da mostrare di una lista di stringhe. */
    fun shownList(id: Int): List<String> = lists[id]?.handles()?.map(::shownString).orEmpty()

    /** y += x, e x si consuma. Le liste di stringhe saltano le stringhe che y ha già (e le liberano). */
    fun append(y: Int, x: Int, strings: Boolean) {
        val l = lists.remove(x) ?: return
        if (!strings) {
            lists[y]?.let { it.data += l.data }
            return
        }
        for (k in 0 until l.size) {
            val s = string(l.handle(k))
            val present = lists[y]?.handles()?.any { string(it) == s } == true
            if (present) freeString(l.handle(k)) else lists[y]?.let { it.data += l[k] }
        }
    }

    /** Toglie da y ogni elemento che sta in x, e x si consuma. Le liste di stringhe confrontano il testo e liberano le stringhe. */
    fun removeAll(y: Int, x: Int, strings: Boolean) {
        val l = lists.remove(x) ?: return
        val gone = List(l.size) { l[it].toList() }
        val goneText = if (strings) l.handles().map(::string) else emptyList()
        if (strings) l.handles().forEach(::freeString)
        val ly = lists[y] ?: return
        val keep = mutableListOf<Byte>()
        val dropped = mutableListOf<ByteArray>()
        for (k in 0 until ly.size) {
            val el = ly[k]
            val hit = if (strings) string(le16(el)) in goneText else el.toList() in gone
            if (hit) dropped += el else keep += el.toList()
        }
        ly.data = keep.toByteArray()
        if (strings) dropped.forEach { freeString(le16(it)) }
    }

    /** [elem] sta nella lista [id]? Consuma la lista (e, per le stringhe, la stringa cercata). */
    fun contains(id: Int, elem: ByteArray, strings: Boolean): Boolean {
        val l = lists[id]
        val found = when {
            l == null -> false
            strings -> {
                val s = string(le16(elem))
                l.handles().any { string(it) == s }
            }
            else -> (0 until l.size).any { l[it].contentEquals(elem) }
        }
        if (strings) freeString(le16(elem))
        freeList(id, strings)
        return found
    }

    private companion object {
        /** Il primo numero libero da [start] in poi, mai 0 (una tabella piena sovrascrive invece di girare all'infinito). */
        fun <T> alloc(map: HashMap<Int, T>, value: T, start: Int): Int {
            var id = start
            var tries = 0
            while (id in map && tries++ < 0xFFFF) id = next(id)
            map[id] = value
            return id
        }

        fun next(id: Int): Int = ((id + 1) and 0xFFFF).coerceAtLeast(1)
    }
}
