// Porting di World di crates/u8engine/src/world.rs.
package io.github.michelelopsdev.paganrebirth.engine.world

import io.github.michelelopsdev.paganrebirth.engine.data.Contained
import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.MapReader
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFamily
import io.github.michelelopsdev.paganrebirth.engine.data.WorldLayers

/**
 * Il mondo vivo di una mappa: ogni cosa con la sua scatola, trovata per numero (i personaggi da 1 a 255, le altre cose
 * dal 256 in su) e messa in una griglia da 256 unità per le ricerche e le collisioni. Le modifiche si segnano, così
 * il disegno si aggiorna solo dove serve ([takeDirty]). Contenitori, ricerche, collisioni e scenario animato sono negli
 * altri file del pacchetto.
 */
class World internal constructor(val map: Int, internal val shapes: WorldShapes) {
    internal val entries = mutableListOf<WorldEntry>()
    internal val ids = mutableListOf<Int>()
    internal val byId = HashMap<Int, Int>()
    private var nextId = FIRST_ITEM
    internal val grid = HashMap<Long, MutableList<Int>>()

    /** Le cose che si animano da sole (indici; si ricontrolla la shape ogni volta). */
    internal val anims = sortedSetOf<Int>()
    private val eggList = mutableListOf<Int>()
    private var rng = 0x12345678 xor map
    private val dirty = mutableListOf<Int>()
    private val marked = mutableListOf<Boolean>()

    /** La pila eterea degli script: cose spinte nel vuoto (o create lì), da tirare fuori di nuovo, l'ultima per prima. */
    internal val ethereal = mutableListOf<Int>()
    internal var seqFront = -1
    internal var seqBack = 0

    /** Fin dove arriva l'area veloce intorno all'Avatar (regioni in x + y e x - y) e intorno a cosa, all'ultimo aggiornamento. */
    var fastReach = FastArea.DOS_REACH
    var fastAt: Pair<Int, Int>? = null

    /**
     * Contenitori "comodi" (nostri, non del DOS): una borsa, uno zaino o un baule dentro un altro, o che ci entra, prende
     * solo il posto di quello che ha dentro (almeno 1), non la sua misura. Falso: come il DOS ([roomTaken]).
     */
    var roomyBags = false

    /**
     * Arrampicarsi "classico", come il DOS: l'Avatar lo regge solo quello che è solido e terra (altrimenti, "migliorato"
     * del fork: qualunque cosa solida o terra). Il gioco lo accende su ogni mappa, come la scelta predefinita del fork.
     */
    var classic = false

    /** Le persone e le creature non entrano nelle fiamme che fanno male (docs/39); l'Avatar sì. */
    var avoidFlames = false

    /**
     * L'Avatar è stato su questa mappa (altrimenti è stata solo costruita: per trovare l'arrivo di un teletrasporto, o
     * per gli script che spostano le persone che ci stanno).
     */
    var entered = false

    /** Chi combatte, le azioni dei personaggi in corso e in coda, l'ultima azione di ognuno ([Acting.kt]). */
    val people = ActorState()

    /** Gli effetti a tempo in corso ([Sprites.kt]). */
    val sprites = Sprites()

    val size: Int get() = entries.size

    fun entry(index: Int): WorldEntry = entries[index]

    fun id(index: Int): Int = ids[index]

    /** L'indice della cosa [id], se c'è ancora. */
    fun index(id: Int): Int? = byId[id]?.takeIf { !entries[it].gone }

    fun get(id: Int): MapItem? = index(id)?.let { entries[it].item }

    /** L'Avatar, se è su questa mappa. */
    fun avatar(): Int? = index(AVATAR)?.let { AVATAR }

    /** I numeri di tutte le cose sulla mappa, in ordine di indice. */
    fun objects(): List<Int> = entries.indices.filter { entries[it].present() }.map { ids[it] }

    /** Le uova che partono (script, mostri e teletrasporto; quelle di glob si espandono al caricamento). */
    fun eggs(): List<Int> = eggList

    internal fun noteEgg(index: Int) {
        val t = entries[index].traits
        if (t.egg && t.family != ShapeFamily.GLOBEGG) eggList += index
    }

    /** Dove portano i teletrasporti con questo numero: l'uovo di arrivo corrispondente (fotogramma 1). */
    fun teleportDestination(id: Int): Triple<Int, Int, Int>? = eggList.map { entries[it] }.firstOrNull { e ->
        e.present() && e.traits.family == ShapeFamily.TELEPORTEGG && e.item.frame == 1 && e.item.quality and 0xFF == id
    }?.item?.let { Triple(it.x, it.y, it.z) }

    /** Gli indici cambiati dall'ultimo [takeDirty] (ognuno una volta). */
    fun dirty(): List<Int> = dirty

    fun takeDirty(): List<Int> {
        dirty.forEach { marked[it] = false }
        return dirty.toList().also { dirty.clear() }
    }

    internal fun touch(index: Int) {
        if (!marked[index]) {
            marked[index] = true
            dirty += index
        }
    }

    internal fun file(index: Int) {
        val e = entries[index]
        if (e.parent != null) return // dentro qualcosa: non sulla mappa
        cells(e.x0, e.y0, e.item.x, e.item.y) { grid.getOrPut(it) { mutableListOf() } += index }
    }

    internal fun unfile(index: Int) {
        val e = entries[index]
        cells(e.x0, e.y0, e.item.x, e.item.y) { c -> grid[c]?.remove(index) }
    }

    /** Gli indici nelle celle della griglia che toccano il rettangolo (possono ripetersi: chi chiama filtra). */
    internal fun near(x0: Int, y0: Int, x1: Int, y1: Int): Sequence<Int> = sequence {
        for (cx in x0.floorDiv(CELL)..x1.floorDiv(CELL)) for (cy in y0.floorDiv(CELL)..y1.floorDiv(CELL)) {
            grid[key(cx, cy)]?.let { yieldAll(it.toList()) }
        }
    }

    /** [id] è nell'area veloce (ha avuto il suo enterFastArea)? */
    fun isFast(id: Int): Boolean = index(id)?.let { entries[it].fast } == true

    /** Un punto sarebbe nell'area veloce (intorno a dove sta l'Avatar adesso)? */
    fun inFastArea(x: Int, y: Int): Boolean {
        val at = fastAt ?: get(AVATAR)?.let { it.x to it.y } ?: return false
        return FastArea.holds(fastReach, at, x, y)
    }

    fun setFast(id: Int, on: Boolean) {
        index(id)?.let { entries[it].fast = on }
    }

    /** Sostituisce una cosa (scatola e caratteristiche si ricalcolano dalla shape nuova). */
    fun set(id: Int, item: MapItem) {
        index(id)?.let { update(it, item) }
    }

    internal fun update(index: Int, item: MapItem) {
        val old = entries[index]
        val e = old.replaced(shapes, item)
        val moved = old.x0 != e.x0 || old.y0 != e.y0 || old.item.x != e.item.x || old.item.y != e.item.y
        if (old.parent == null && chunk(old.item) != chunk(e.item)) requeue(index, e.item) // (nella lista di un altro blocco; come nel fork, la voce nuova tiene il posto vecchio)
        if (moved) unfile(index)
        entries[index] = e
        if (moved) file(index)
        if (e.traits.anim) anims += index
        touch(index)
    }

    /** Toglie una flag a tutte le cose (per esempio "finestra aperta" quando non ce n'è nessuna). */
    fun clearFlag(flag: Int) {
        for (i in entries.indices) {
            val it = entries[i].item
            if (it.flags and flag != 0) {
                entries[i] = entries[i].replaced(shapes, it.copy(flags = it.flags and flag.inv()))
                touch(i)
            }
        }
    }

    /** Sulla mappa (non dentro qualcosa) e usa e getta: non si salva e non si tiene uscendo. */
    fun disposable(id: Int): Boolean = index(id)?.let { entries[it] }?.let {
        it.origin == Origin.MOVABLE && it.parent == null && it.item.flags and ItemFlag.DISPOSABLE != 0
    } == true

    /**
     * L'Avatar è andato su un'altra mappa: qui non è più vivo niente (l'originale scarica la mappa intera, dumpMapLevel
     * di ITEMCACH.C), così tornando tutti rientrano nell'area veloce, e quello che stavano facendo si ferma dov'era (il
     * suo processo è andato con la mappa). Quello che è usa e getta sulla mappa non si tiene.
     */
    fun left() {
        entries.forEach { it.fast = false }
        people.acting.clear()
        people.starting.clear()
        for (id in objects().filter { it >= FIRST_ITEM && disposable(it) }) {
            takeContents(id)
            remove(id)
        }
        sprites.running.clear() // (i loro script sono andati con la mappa; i pezzi sono usa e getta)
    }

    fun remove(id: Int) {
        people.fighting.remove(id)
        people.overlays.remove(id)
        dropActing(id)
        people.lastAnim.remove(id)
        people.lastDir.remove(id)
        people.firstStep.remove(id)
        ethereal.remove(id)
        index(id)?.let {
            entries[it].gone = true
            touch(it)
        }
    }

    /** Aggiunge una cosa; con [onMap] falso comincia nel vuoto. Restituisce il suo numero nuovo. */
    fun add(item: MapItem, onMap: Boolean): Int = newId().also { insert(item, it, onMap) }

    /** Un numero libero (dal 256 in su; dopo il giro si saltano quelli in uso). */
    internal fun newId(): Int {
        var id = nextId
        while (id in byId) id = nextAfter(id)
        nextId = nextAfter(id)
        return id
    }

    /** Mette un personaggio su questa mappa alla posizione di [item]. */
    fun putActor(item: MapItem) {
        if (index(item.npc) != null) {
            set(item.npc, item)
        } else {
            insert(item, item.npc, true)
        }
    }

    internal fun insert(item: MapItem, id: Int, onMap: Boolean) {
        val idx = entries.size
        entries += WorldEntry.of(shapes, item).also { it.void = !onMap }
        requeue(idx, item)
        ids += id
        marked += false
        byId[id] = idx
        file(idx)
        noteEgg(idx)
        if (entries[idx].traits.anim) anims += idx
        touch(idx)
    }

    /** Aggiunge una voce (con lo stato già deciso) senza metterla nella griglia: per il contenuto dei contenitori. */
    internal fun push(entry: WorldEntry, id: Int) {
        entries += entry
        ids += id
        marked += false
        byId[id] = entries.size - 1
        touch(entries.size - 1)
    }

    /** I numeri delle cose la cui impronta tocca il quadrato di lato 2 [range] intorno a (x, y), in ordine di indice. */
    fun area(x: Int, y: Int, range: Int): List<Int> {
        val x0 = x - range
        val y0 = y - range
        val x1 = x + range
        val y1 = y + range
        return near(x0, y0, x1, y1).filter { i ->
            val e = entries[i]
            e.present() && e.x0 <= x1 && x0 <= e.item.x && e.y0 <= y1 && y0 <= e.item.y
        }.toSortedSet().map { ids[it] }
    }

    /**
     * Le cose presenti il cui punto (x, y) sta nel quadrato di lato 2 [range] intorno a (x, y), in ordine di indice:
     * come `items_near` di PaganRebuild (luci, cielo aperto; docs/31).
     */
    fun itemsAt(x: Int, y: Int, range: Int): List<MapItem> =
        near(x - range, y - range, x + range, y + range).filter { i ->
            val e = entries[i]
            e.present() && kotlin.math.abs(e.item.x - x) <= range && kotlin.math.abs(e.item.y - y) <= range
        }.toSortedSet().map { entries[it].item }

    /** Le cose presenti la cui impronta tocca il rettangolo da (x0, y0) a (x1, y1), in ordine di indice (luci, docs/31). */
    fun itemsTouching(x0: Int, y0: Int, x1: Int, y1: Int): List<MapItem> =
        near(x0, y0, x1, y1).filter { i ->
            val e = entries[i]
            e.present() && e.x0 <= x1 && x0 <= e.item.x && e.y0 <= y1 && y0 <= e.item.y
        }.toSortedSet().map { entries[it].item }

    /** Un numero a caso sotto [n] (0 per 0). */
    fun roll(n: Int): Int = if (n <= 0) 0 else ((random().toLong() and 0xFFFFFFFFL) % n).toInt()

    /** Le cose sulla mappa (non segni né uova) la cui scatola si sovrappone a [b]. */
    fun touching(b: Bounds): List<Int> = near(b.x0, b.y0, b.x1, b.y1).filter { i ->
        val e = entries[i]
        e.present() && !e.marker() && e.bounds().overlaps(b)
    }.toSortedSet().map { ids[it] }

    internal fun random(): Int {
        rng = rng xor (rng shl 13)
        rng = rng xor (rng ushr 17)
        rng = rng xor (rng shl 5)
        return rng
    }

    companion object {
        const val AVATAR = 1
        const val FIRST_ITEM = 256

        /** Lato di una cella della griglia, in unità del mondo. */
        const val CELL = 256

        /** Il gradino più alto su cui un personaggio sale senza saltare. */
        const val STEP = 16

        private fun nextAfter(id: Int) = maxOf((id + 1) and 0xFFFF, FIRST_ITEM)

        internal fun key(cx: Int, cy: Int): Long = (cx.toLong() shl 32) or (cy.toLong() and 0xFFFFFFFFL)

        private inline fun cells(x0: Int, y0: Int, x1: Int, y1: Int, f: (Long) -> Unit) {
            for (cx in x0.floorDiv(CELL)..x1.floorDiv(CELL)) for (cy in y0.floorDiv(CELL)..y1.floorDiv(CELL)) f(key(cx, cy))
        }

        /**
         * Tutto quello che c'è sulla mappa: gli oggetti fissi, quelli mobili della partita e i personaggi, nell'ordine in
         * cui li carica l'originale; poi il contenuto dei contenitori e quello che portano i personaggi.
         */
        fun build(layers: WorldLayers, shapes: WorldShapes): World {
            val w = World(layers.map, shapes)
            fun keyOf(it: MapItem) = listOf(it.x, it.y, it.z, it.shape, it.frame)
            // I record di FIXED.DAT; oltre a questi, quello che c'è viene da un uovo di glob.
            val records = HashMap<List<Int>, Int>()
            layers.plainFixed.forEach { records.merge(keyOf(it), 1, Int::plus) }
            val nested = mutableListOf<Pair<Int, ByteArray>>()
            for ((item, inside) in layers.fixed) {
                if (inside.isNotEmpty()) nested += w.entries.size to inside
                val n = records[keyOf(item)] ?: 0
                val glob = if (n > 0) {
                    records[keyOf(item)] = n - 1
                    false
                } else {
                    true
                }
                w.entries += WorldEntry.of(shapes, item).also {
                    it.origin = Origin.FIXED
                    it.glob = glob
                }
            }
            for ((item, inside) in layers.movable) {
                if (inside.isNotEmpty()) nested += w.entries.size to inside
                w.entries += WorldEntry.of(shapes, item)
            }
            // I personaggi messi via nel vuoto restano lì (i mostri parcheggiati dei salvataggi).
            for (actor in layers.actors) {
                w.entries += WorldEntry.of(shapes, actor).also { it.void = actor.flags and ItemFlag.ETHEREAL != 0 }
            }
            for (e in w.entries) {
                val id = if (e.item.npc != 0) e.item.npc else w.nextId++
                w.ids += id
            }
            w.entries.forEachIndexed { i, _ -> w.byId[w.ids[i]] = i }
            w.marked.addAll(List(w.entries.size) { false })
            // Caricati in ordine: fissi, mobili, personaggi (loadMap di ScummVM).
            w.entries.forEachIndexed { i, e -> e.seq = i }
            w.seqBack = w.entries.size
            // Quello che hanno fatto per ultimo, come salvato.
            for (id in w.ids) if (id in 1 until FIRST_ITEM) layers.lastAnims[id]?.let { w.people.lastAnim[id] = it }
            for (i in w.entries.indices) {
                w.file(i)
                w.noteEgg(i)
                if (w.entries[i].traits.anim) w.anims += i
            }
            // Il contenuto dei contenitori sulla mappa, annidato per profondità...
            for ((index, raw) in nested) {
                val stack = mutableListOf(w.ids[index])
                for (record in MapReader.records(raw)) {
                    val depth = maxOf(record.x, 1)
                    val inner = Contained.of(0, record).item
                    while (stack.size > minOf(depth, stack.size)) stack.removeAt(stack.size - 1)
                    val parent = stack.lastOrNull() ?: break
                    val id = w.addInside(inner, parent)
                    if (shapes.typeFlags[inner.shape].family == ShapeFamily.CONTAINER) stack += id
                }
            }
            // ...e quello che portano i personaggi di questa mappa (dalla cache degli oggetti).
            val actors = w.ids.filter { it in 1 until FIRST_ITEM }
            w.addCarried(layers.carried, actors)
            return w
        }
    }
}
