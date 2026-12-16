// Porting di crates/u8engine/src/world/contents.rs.
package io.github.michelelopsdev.paganrebirth.engine.world

import io.github.michelelopsdev.paganrebirth.engine.data.Contained
import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFamily

/** Dove finiscono, nella finestra di un contenitore, le cose messe dentro a caso. */
val POP_AREA = 60 to 40

/** Mette [item] dentro [parent] (tiene in x e y la posizione nella finestra). Restituisce il suo numero. */
fun World.addInside(item: MapItem, parent: Int): Int {
    val inside = item.copy(flags = item.flags or ItemFlag.CONTAINED) // (gli script chiedono: "va tenuta in mano")
    val id = newId()
    push(WorldEntry.of(shapes, inside).also {
        it.void = true
        it.parent = parent
    }, id)
    return id
}

/** Aggiunge il contenuto della cache degli oggetti che appartiene a [owners] (e tutto quello che c'è dentro). */
fun World.addCarried(all: List<Contained>, owners: List<Int>) {
    val ids = HashMap<Int, Int>().apply { owners.forEach { put(it, it) } }
    val queue = ArrayDeque(owners)
    while (queue.isNotEmpty()) {
        val p = queue.removeLast()
        for (c in all) {
            if (c.parent != p || c.id in ids) continue // (un giro nei dati)
            ids[c.id] = addInside(c.item, ids.getValue(p))
            queue.addLast(c.id)
        }
    }
}

/** Quello che sta direttamente dentro [id] (un contenitore, o le cose di un personaggio), in ordine. */
fun World.contents(id: Int): List<Int> = entries.indices.filter { !entries[it].gone && entries[it].parent == id }.map { ids[it] }

/** Il contenitore in cui sta [id], se c'è. */
fun World.container(id: Int): Int? = index(id)?.let { entries[it].parent }

/** Il contenitore più esterno in cui sta [id] (sé stesso se è sulla mappa). */
fun World.root(id: Int): Int {
    var r = id
    repeat(64) { r = container(r) ?: return r }
    return r
}

/** [id] sta dentro [outer], a qualunque profondità? */
fun World.isInside(id: Int, outer: Int): Boolean {
    var r = id
    repeat(64) {
        val p = container(r) ?: return false
        if (p == outer) return true
        r = p
    }
    return false
}

/** Mette [id] dentro [parent] alla posizione [at] della finestra (fuori dalla mappa). */
fun World.moveInside(id: Int, parent: Int, at: Pair<Int, Int>) {
    val i = index(id) ?: return
    val it = entries[i].item
    val moved = it.copy(x = at.first, y = at.second, z = 0, flags = (it.flags or ItemFlag.CONTAINED) and ItemFlag.EQUIPPED.inv())
    entries[i].parent = parent
    entries[i].void = true
    update(i, moved)
    ethereal.remove(id)
}

/** Mette [id] sulla mappa a (x, y, z), fuori da dove stava. */
fun World.moveToMap(id: Int, x: Int, y: Int, z: Int) {
    val i = index(id) ?: return
    val it = entries[i].item
    val moved = it.copy(x = x, y = y, z = z, flags = it.flags and (ItemFlag.CONTAINED or ItemFlag.EQUIPPED).inv())
    if (entries[i].parent != null || entries[i].void) requeue(i, moved) // (di nuovo sulla mappa)
    entries[i].parent = null
    entries[i].void = false
    update(i, moved)
    ethereal.remove(id)
}

/** Dentro [parent] in un punto a caso della finestra (moveToContainer di ScummVM); dell'Avatar, se finisce da lui. */
fun World.putInto(id: Int, parent: Int) {
    val spot = roll(POP_AREA.first) to roll(POP_AREA.second)
    moveInside(id, parent, spot)
    if (root(id) == World.AVATAR) own(id)
}

/** [id] e tutto quello che c'è dentro sono dell'Avatar (OWNED: prenderli non è rubare). */
fun World.own(id: Int) {
    get(id)?.let { set(id, it.copy(flags = it.flags or ItemFlag.OWNED)) }
    contents(id).forEach { own(it) }
}

/** Via per sempre. Quello che c'era dentro passa a chi teneva il contenitore, o sulla mappa dove stava. */
fun World.destroy(id: Int) {
    val parent = container(id)
    val at = get(id)
    for (c in contents(id)) {
        when {
            parent != null -> putInto(c, parent)
            at != null -> moveToMap(c, at.x, at.y, at.z)
        }
    }
    remove(id)
}

/** Porta via da questa mappa le cose di [id], annidate: (numero vecchio, contenitore vecchio, cosa). Qui spariscono. */
fun World.takeContents(id: Int): List<Triple<Int, Int, MapItem>> {
    val out = mutableListOf<Triple<Int, Int, MapItem>>()
    val queue = ArrayDeque(listOf(id))
    while (queue.isNotEmpty()) {
        val p = queue.removeLast()
        for (c in contents(p)) {
            get(c)?.let { out += Triple(c, p, it) }
            queue.addLast(c)
            remove(c)
        }
    }
    return out
}

/** Rimette sotto [id] le cose prese con [takeContents]. */
fun World.giveContents(id: Int, items: List<Triple<Int, Int, MapItem>>) {
    val ids = hashMapOf(id to id)
    for ((old, parent, item) in items) {
        val p = ids[parent] ?: continue
        ids[old] = addInside(item, p)
    }
}

/** Quello che c'è dentro [id] come record annidati per profondità (vuoto se non è un contenitore). */
fun World.contentsRecords(id: Int): ByteArray {
    val i = index(id) ?: return ByteArray(0)
    val out = mutableListOf<ByteArray>()
    nest(insideMap(), i, 1, out)
    return out.fold(ByteArray(0)) { a, b -> a + b }
}

/**
 * Le cose mobili della mappa come record di NONFIXED.DAT, ognuna seguita dal suo contenuto (movable_records del fork):
 * quello che si salva della mappa. Le cose da buttare (i glob espansi, gli effetti) non si salvano.
 */
fun World.movableRecords(): ByteArray {
    val inside = insideMap()
    val out = mutableListOf<ByteArray>()
    entries.forEachIndexed { i, e ->
        if (e.origin == Origin.MOVABLE && e.present() && !disposable(ids[i])) {
            out += e.item.toRecord()
            nest(inside, i, 1, out)
        }
    }
    val bytes = ByteArray(out.sumOf { it.size })
    var at = 0
    for (r in out) {
        r.copyInto(bytes, at)
        at += r.size
    }
    return bytes
}

private fun World.insideMap(): Map<Int, List<Int>> {
    val inside = HashMap<Int, MutableList<Int>>()
    entries.forEachIndexed { k, e -> e.parent?.takeIf { !e.gone }?.let { inside.getOrPut(it) { mutableListOf() } += k } }
    return inside
}

private fun World.nest(inside: Map<Int, List<Int>>, k: Int, depth: Int, out: MutableList<ByteArray>) {
    if (entries[k].traits.family != ShapeFamily.CONTAINER) return
    for (c in inside[ids[k]].orEmpty()) {
        out += Contained(ids[c], ids[k], entries[c].item).record(depth)
        nest(inside, c, depth + 1, out)
    }
}

/** Nel vuoto (fuori dalla mappa, ma ancora conosciuta)? */
fun World.isVoid(id: Int): Boolean = index(id)?.let { entries[it].void } == true

/** Toglie una cosa dalla mappa senza dimenticarla (il vuoto etereo degli script), o la rimette. */
fun World.setVoid(id: Int, void: Boolean) {
    index(id)?.let { i ->
        if (entries[i].void && !void) requeue(i, entries[i].item)
        entries[i].void = void
        touch(i)
    }
    if (!void) ethereal.remove(id)
}

/** Spinge [id] nel vuoto, in cima alla pila eterea (gli script la tirano fuori da qualche parte). */
fun World.pushEthereal(id: Int) {
    if (index(id) == null) return
    setVoid(id, true)
    ethereal.remove(id)
    ethereal += id
}

/** La cosa in cima alla pila eterea (quelle sparite nel frattempo si buttano). */
fun World.etherealTop(): Int? {
    while (ethereal.isNotEmpty()) {
        val id = ethereal.last()
        if (index(id) != null) return id
        ethereal.removeAt(ethereal.size - 1)
    }
    return null
}

/** Uscendo dalla mappa: quello che resta nella pila eterea si butta. */
fun World.clearEthereal() {
    val all = ethereal.toList()
    ethereal.clear()
    all.forEach { remove(it) }
}
