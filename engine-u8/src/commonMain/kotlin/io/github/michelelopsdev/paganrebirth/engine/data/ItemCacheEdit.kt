// Porting delle funzioni store_*, free_*, clear_* e delle liste libere di crates/u8data/src/map.rs.
package io.github.michelelopsdev.paganrebirth.engine.data

/**
 * Le modifiche a ITEMCACH.DAT per scrivere un salvataggio (docs/21, blocco 2e-5a). La voce 0 ([ItemCache]) ha gli
 * oggetti per colonne: i personaggi da 1 a 255, poi le cose fino a [OBJECTS]; la voce 1 ([CachedArea]) la zona in
 * memoria e, nelle ultime parole, le liste libere dell'originale. Le funzioni cambiano i byte che ricevono.
 */
object ItemCacheEdit {
    private val OFF = ItemCache.OFFSETS

    /** Byte di ogni colonna: x, y, z, shape, fotogramma, flag, qualità, npcnum, mappa, next. */
    private val COL_BYTES = intArrayOf(2, 2, 1, 2, 1, 2, 2, 1, 1, 2)

    /** I posti per gli oggetti nella cache (personaggi compresi). */
    val OBJECTS = OFF[1] / 2

    /** La flag che il gioco DOS mette su ciò che tiene in memoria. */
    const val IN_CACHE = CachedArea.IN_CACHE

    /** Le flag di quello che un uovo di glob espande vicino all'Avatar: in memoria, solo nell'area veloce, da buttare. */
    const val GLOB_ITEM = IN_CACHE or 0x0082

    private const val GRID = 64
    private const val AREA_WORDS = 8197
    private const val FREE_WORDS = 8203

    /** Un personaggio messo via: etereo e solo nell'area veloce. */
    private const val PUT_AWAY = 0x0880

    private fun full(d: ByteArray) = d.size >= OFF[9] + OFF[1]

    private fun put(d: ByteArray, column: Int, o: Int, value: Int) {
        val at = OFF[column] + o * COL_BYTES[column]
        d[at] = value.toByte()
        if (COL_BYTES[column] == 2) d[at + 1] = (value shr 8).toByte()
    }

    private fun word(d: ByteArray, column: Int, o: Int) = d.readUInt16(OFF[column] + o * 2)

    /** Il personaggio [npc] sulla mappa [map] nella voce 0 (il contrario di [ItemCache.actor]). */
    fun storeActor(d: ByteArray, npc: Int, map: Int, item: MapItem) {
        if (npc !in 0 until ItemCache.NPCS || d.size < OFF[9]) return
        put(d, 0, npc, item.x.coerceIn(0, 0xFFFF))
        put(d, 1, npc, item.y.coerceIn(0, 0xFFFF))
        put(d, 2, npc, item.z.coerceIn(0, 255))
        put(d, 3, npc, item.shape)
        put(d, 4, npc, item.frame)
        put(d, 5, npc, item.flags)
        put(d, 6, npc, item.quality)
        put(d, 7, npc, item.npcnum)
        put(d, 8, npc, map)
    }

    /** Il posto [slot]: una cosa sulla mappa (flag come date), [next] nella lista del suo blocco. */
    fun storeObject(d: ByteArray, slot: Int, item: MapItem, next: Int) {
        if (slot !in ItemCache.NPCS until OBJECTS || !full(d)) return
        put(d, 0, slot, item.x)
        put(d, 1, slot, item.y)
        put(d, 2, slot, item.z.coerceIn(0, 255))
        put(d, 3, slot, item.shape)
        put(d, 4, slot, item.frame)
        put(d, 5, slot, item.flags)
        put(d, 6, slot, item.quality)
        put(d, 7, slot, item.npcnum)
        put(d, 8, slot, item.mapnum)
        put(d, 9, slot, next)
    }

    /** Una cosa portata o in un contenitore nel posto [slot], dentro l'oggetto [parent] (x e y di [item]: la finestra). */
    fun storeItem(d: ByteArray, slot: Int, parent: Int, item: MapItem) {
        if (slot !in ItemCache.NPCS until OBJECTS || d.size < OFF[9] + (slot + 1) * 2) return
        put(d, 0, slot, parent)
        put(d, 1, slot, (item.y.coerceIn(0, 255) shl 8) or item.x.coerceIn(0, 255))
        put(d, 2, slot, item.z.coerceIn(0, 255))
        put(d, 3, slot, item.shape)
        put(d, 4, slot, item.frame)
        put(d, 5, slot, item.flags)
        put(d, 6, slot, item.quality)
        put(d, 7, slot, item.npcnum)
        put(d, 8, slot, item.mapnum)
    }

    /** Libera il posto [slot] di una cosa portata (shape e flag a zero). */
    fun clearItem(d: ByteArray, slot: Int) {
        if (slot !in ItemCache.NPCS until OBJECTS || d.size < OFF[9] + (slot + 1) * 2) return
        put(d, 3, slot, 0)
        put(d, 5, slot, 0)
    }

    /** Svuota il posto [slot] (tutte le colonne). */
    fun freeObject(d: ByteArray, slot: Int) {
        if (slot !in ItemCache.NPCS until OBJECTS || !full(d)) return
        for (column in 0 until 10) put(d, column, slot, 0)
    }

    /** Il next dell'oggetto [o] (nella lista del suo blocco o in quella libera). */
    fun next(d: ByteArray, o: Int): Int = if (o in 0 until OBJECTS && full(d)) word(d, 9, o) else 0

    /** Cambia il next dell'oggetto [o] (anche di un personaggio). */
    fun setNext(d: ByteArray, o: Int, next: Int) {
        if (o in 0 until OBJECTS && full(d)) put(d, 9, o, next)
    }

    /** Il posto [slot] è libero (senza shape; l'ultimo è la coda della lista libera e non si usa mai)? */
    fun slotFree(d: ByteArray, slot: Int): Boolean =
        slot in ItemCache.NPCS until OBJECTS - 1 && d.size >= OFF[9] && word(d, 3, slot) == 0

    /** I posti liberi per le cose, dal più basso. */
    fun freeSlots(d: ByteArray): List<Int> = (ItemCache.NPCS until OBJECTS).filter { slotFree(d, it) }

    /** Le cose (non i personaggi) nelle liste della zona in memoria. */
    fun heldObjects(e0: ByteArray, e1: ByteArray): List<Int> {
        if (!full(e0) || e1.size < 2 * AREA_WORDS) return emptyList()
        val out = mutableListOf<Int>()
        val seen = HashSet<Int>()
        for (c in 0 until GRID * GRID) {
            var o = e1.readUInt16(2 * (5 + c))
            while (o in 1 until OBJECTS && seen.add(o)) {
                if (o >= ItemCache.NPCS) out += o
                o = word(e0, 9, o)
            }
        }
        return out
    }

    /** Scrive la zona in memoria della voce 1: la mappa, la finestra intorno al blocco ([cx], [cy]) dell'Avatar, le teste. */
    fun storeArea(e1: ByteArray, map: Int, cx: Int, cy: Int, heads: IntArray) {
        if (e1.size < 2 * AREA_WORDS || heads.size != GRID * GRID) return
        val s = cx + cy
        val d = cx - cy
        e1.writeUInt16(0, map)
        intArrayOf(s - 7, s + 7, d - 3, d + 3).forEachIndexed { i, v -> e1.writeUInt16(2 * (1 + i), v) }
        heads.forEachIndexed { c, h ->
            e1.writeUInt16(2 * (5 + c), h)
            e1.writeUInt16(2 * (5 + GRID * GRID + c), if (h != 0) 1 else 0)
        }
    }

    /** Nessuna zona in memoria (dopo averne liberato gli oggetti): tutte le liste vuote. */
    fun clearArea(e1: ByteArray) {
        if (e1.size >= 2 * AREA_WORDS) e1.fill(0, 2 * 5, 2 * AREA_WORDS)
    }

    /** Il blocco ([cx], [cy]) è nella finestra dove il DOS espande i glob, intorno al blocco ([ax], [ay])? */
    fun inGlobWindow(cx: Int, cy: Int, ax: Int, ay: Int): Boolean =
        kotlin.math.abs((cx + cy) - (ax + ay)) <= 7 && kotlin.math.abs((cx - cy) - (ax - ay)) <= 3

    /** Svuota i posti della lista libera (tengono record vecchi, alcuni CONTAINED, che sembrerebbero cose portate). */
    fun dropFreeObjects(e0: ByteArray, e1: ByteArray) {
        if (e1.size < 2 * FREE_WORDS || !full(e0)) return
        var o = e1.readUInt16(2 * 8199)
        val seen = HashSet<Int>()
        while (o in ItemCache.NPCS until OBJECTS && seen.add(o)) {
            val next = word(e0, 9, o)
            freeObject(e0, o)
            o = next
        }
    }

    /**
     * Riscrive le due liste libere da quello che è libero ora, dal più basso, con le code fisse per ultime. Cose: numero
     * alla parola 8197, testa 8199, coda 8201 (sempre 9215); personaggi: 8198, 8200, 8202 (sempre 255).
     */
    fun storeFreeLists(e0: ByteArray, e1: ByteArray) {
        if (e1.size < 2 * FREE_WORDS || !full(e0)) return
        val people = (1 until 255).filter { word(e0, 3, it) == 0 || word(e0, 5, it) and PUT_AWAY == PUT_AWAY } + 255
        val objects = freeSlots(e0) + (OBJECTS - 1)
        for ((list, words) in listOf(people to intArrayOf(8198, 8200, 8202), objects to intArrayOf(8197, 8199, 8201))) {
            list.forEachIndexed { i, o -> put(e0, 9, o, list.getOrElse(i + 1) { 0 }) }
            e1.writeUInt16(2 * words[0], list.size)
            e1.writeUInt16(2 * words[1], list.first())
            e1.writeUInt16(2 * words[2], list.last())
        }
    }

    /** I record che seguono un contenitore nei file, come (profondità, cosa con la posizione nella finestra in x e y). */
    fun parseContents(raw: ByteArray): List<Pair<Int, MapItem>> =
        MapReader.records(raw).map { maxOf(it.x, 1) to Contained.of(0, it).item }
}

/**
 * Le modifiche alla voce 0 di NPCDATA.DAT: 0x31 byte per personaggio. Byte 4 la direzione, 5-6 l'ultima azione,
 * 7 la parte alta del fotogramma, da 0x1D i sette posti indossati (numeri di oggetto u16: scudo, braccia, testa, corpo,
 * gambe, arma, zaino). I numeri e le flag li scrive [io.github.michelelopsdev.paganrebirth.engine.world.Stats.store].
 */
object NpcDataEdit {
    private const val RECORD = ItemCache.NPC_RECORD
    private const val EQUIPMENT = 0x1D
    const val EQUIP_SLOTS = 7

    fun storeFrameHigh(d: ByteArray, npc: Int, frame: Int) {
        val at = npc * RECORD + 7
        if (at < d.size) d[at] = (frame shr 8).toByte()
    }

    fun storeLastAnim(d: ByteArray, npc: Int, action: Int) {
        val at = npc * RECORD + 5
        if (at + 2 <= d.size) d.writeUInt16(at, action)
    }

    fun storeDir(d: ByteArray, npc: Int, dir: Int) {
        val at = npc * RECORD + 4
        if (at < d.size) d[at] = dir.toByte()
    }

    fun storeEquipment(d: ByteArray, npc: Int, worn: IntArray) {
        val at = npc * RECORD
        if (at + RECORD > d.size) return
        for (k in 0 until EQUIP_SLOTS) d.writeUInt16(at + EQUIPMENT + 2 * k, worn.getOrElse(k) { 0 })
    }
}
