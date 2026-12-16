// Porting di crates/u8engine/src/persist.rs e della parte di Game::snapshot (crates/u8engine/src/game.rs) che lo prepara.
package io.github.michelelopsdev.paganrebirth.engine.save

import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.data.ItemCache
import io.github.michelelopsdev.paganrebirth.engine.data.ItemCacheEdit
import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.MapReader
import io.github.michelelopsdev.paganrebirth.engine.data.NpcDataEdit
import io.github.michelelopsdev.paganrebirth.engine.data.SaveGame
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFamily
import io.github.michelelopsdev.paganrebirth.engine.data.readUInt32
import io.github.michelelopsdev.paganrebirth.engine.data.writeUInt32
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.world.ActorFlag
import io.github.michelelopsdev.paganrebirth.engine.world.Origin
import io.github.michelelopsdev.paganrebirth.engine.world.Slot
import io.github.michelelopsdev.paganrebirth.engine.world.Stats
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.contents
import io.github.michelelopsdev.paganrebirth.engine.world.contentsRecords
import io.github.michelelopsdev.paganrebirth.engine.world.facing
import io.github.michelelopsdev.paganrebirth.engine.world.facingBy
import io.github.michelelopsdev.paganrebirth.engine.world.inCombat
import io.github.michelelopsdev.paganrebirth.engine.world.lastAnim
import io.github.michelelopsdev.paganrebirth.engine.world.movableRecords

/** Gli oggetti fissi di una mappa: con i glob espansi e senza (ciò che c'è in più viene da un uovo di glob). */
fun interface FixedItems {
    fun of(map: Int): Pair<List<MapItem>, List<MapItem>>
}

/**
 * Scrive la partita nel formato dell'originale (docs/21, blocco 2e-5a). Si parte dal salvataggio da cui si è caricato
 * e si riscrive quello che il motore conosce: le cose mobili di ogni mappa visitata, dove sono i personaggi, cosa
 * portano e indossano, i loro numeri, le flag globali e l'orologio. Il resto (finestre, processi del kernel) resta com'era.
 */
class SaveWriter(private val fixed: FixedItems) {

    /** La partita di [game] come salvataggio, partendo da [base] (Game::snapshot del fork). */
    fun save(base: SaveGame, game: GameTick): SaveGame {
        // Chi combatte lo dice il mondo; quale piede muove l'Avatar al prossimo passo, l'Avatar.
        val people = game.stats.copy()
        val others = game.elsewhere?.visited?.values.orEmpty()
        for (w in others + game.world) for (id in 1 until Stats.NPCS) {
            if (w.get(id) == null) continue
            people[id]?.let { people[id] = it.copy(inCombat = w.inCombat(id)) }
        }
        val avatar = game.avatar
        val npc = people[World.AVATAR]
        if (avatar != null && npc != null) {
            val (k, bit) = ActorFlag.FIRST_STEP
            val flags = npc.flags.toMutableList()
            flags[k] = if (avatar.firstStep()) flags[k] or bit else flags[k] and bit.inv()
            people[World.AVATAR] = npc.copy(flags = flags)
        }
        return snapshot(base, listOf(game.world) + others, people, game.vm.globals.bytes, game.clock)
    }

    /** Il salvataggio: [worlds] con la mappa attuale per prima, poi le altre visitate (persist::snapshot del fork). */
    fun snapshot(base: SaveGame, worlds: List<World>, people: Stats, globals: ByteArray?, clock: Int): SaveGame {
        var s = base

        // NONFIXED.DAT: una voce per mappa; le mappe dove non si è stati tengono quello che avevano.
        val old = s[NONFIXED]?.let(::flexOrNull)
        val n = maxOf(worlds.maxOfOrNull { it.map + 1 } ?: 0, old?.entryCount ?: 256)
        val maps = MutableList(n) { old?.entry(it) }
        for (w in worlds) maps[w.map] = w.movableRecords().takeIf { it.isNotEmpty() }
        s = s.with(NONFIXED, FlexArchive.build(old?.header(), maps))

        val cache = s[ITEMCACH]?.let(::flexOrNull)
        if (cache != null) s = storeCache(s, cache, worlds, people)

        if (globals != null) {
            val length = minOf(s[FLAG]?.size ?: globals.size, globals.size)
            s = s.with(FLAG, globals.copyOf(length))
        }
        s[KERNEL]?.copyOf()?.let { k -> if (storeClock(k, clock)) s = s.with(KERNEL, k) }
        return s.withExtra(listOf("version" to "$VERSION", "clock" to "$clock", "map" to "${worlds.firstOrNull()?.map ?: 0}"))
    }

    /** ITEMCACH.DAT e NPCDATA.DAT: i personaggi, quello che portano, la zona in memoria intorno all'Avatar. */
    private fun storeCache(base: SaveGame, cache: FlexArchive, worlds: List<World>, people: Stats): SaveGame {
        var s = base
        val npcs = cache.entry(0) ?: ByteArray(0)
        val area = cache.entry(1) ?: ByteArray(0)
        ItemCacheEdit.dropFreeObjects(npcs, area)
        // La zona che il gioco teneva si riscrive sotto: prima si lascia andare quello che teneva.
        freeHeldArea(npcs, area)
        val stats = s[NPCDATA]?.let(::flexOrNull)
        val npcData = stats?.entry(0)
        val done = HashSet<Int>()
        val carriers = mutableListOf<Pair<World, Int>>()
        // I personaggi nella zona che il DOS tiene intorno all'Avatar hanno 0x2000 (anche l'Avatar): senza, l'originale
        // li carica fermi (non si girano e non parlano).
        val held = worlds.firstNotNullOfOrNull { w ->
            w.avatar()?.let { w.get(World.AVATAR) }?.let { a -> Triple(w.map, a.x shr 9, a.y shr 9) }
        }
        fun active(map: Int, it: MapItem) =
            held != null && held.first == map && ItemCacheEdit.inGlobWindow(it.x shr 9, it.y shr 9, held.second, held.third)
        // Prima i personaggi della mappa attuale, poi quelli sulle altre mappe, poi quelli nel vuoto delle altre.
        fun actors(pick: (Int, Boolean) -> Boolean) = worlds.withIndex().flatMap { (k, w) ->
            w.entries.filter { it.origin == Origin.ACTOR && !it.gone && pick(k, it.void) }.map { w to it }
        }
        val all = actors { k, _ -> k == 0 } + actors { k, void -> k > 0 && !void } + actors { k, void -> k > 0 && void }
        for ((w, e) in all) {
            val npc = e.item.npc
            if (!done.add(npc)) continue
            val here = !e.void
            val on = if (here) w.map else e.item.mapnum
            // (Chi è messo via o altrove tiene le sue flag, come il DOS nei posti messi via.)
            var it = e.item
            if (here) {
                val flags = if (active(w.map, it)) it.flags or ItemCacheEdit.IN_CACHE else it.flags and ItemCacheEdit.IN_CACHE.inv()
                it = it.copy(flags = flags)
            }
            ItemCacheEdit.storeActor(npcs, npc, on, it)
            carriers += w to npc
            if (npcData != null) {
                NpcDataEdit.storeFrameHigh(npcData, npc, e.item.frame)
                NpcDataEdit.storeLastAnim(npcData, npc, w.lastAnim(npc))
                // Dove guarda (il DOS lo prende da qui, non dal fotogramma).
                val dir = w.facing(npc) ?: w.facingBy(e.item, true) ?: w.facingBy(e.item, false)
                if (dir != null) NpcDataEdit.storeDir(npcData, npc, dir)
            }
        }
        val slots = storeBelongings(npcs, carriers)
        // La mappa dell'Avatar (guardarne un'altra non lo sposta lì).
        val home = worlds.firstOrNull { it.avatar() != null }
        if (home != null) holdArea(home, npcs, area) else ItemCacheEdit.clearArea(area)
        ItemCacheEdit.storeFreeLists(npcs, area)
        if (npcData != null) {
            people.store(npcData)
            // La lista di quello che indossano, con i numeri di oggetto appena dati.
            for ((w, npc) in carriers) {
                val worn = IntArray(NpcDataEdit.EQUIP_SLOTS)
                for (id in w.contents(npc)) {
                    val k = w.get(id)?.let { listedAs(w, it) } ?: continue
                    val slot = slots[id] ?: continue
                    worn[k - 1] = slot
                }
                NpcDataEdit.storeEquipment(npcData, npc, worn)
            }
        }
        val rest = (0 until cache.entryCount).map { i ->
            when {
                i == 0 -> npcs
                i == 1 && area.isNotEmpty() -> area
                else -> cache.entry(i)
            }
        }
        s = s.with(ITEMCACH, FlexArchive.build(cache.header(), rest))
        if (stats != null && npcData != null) {
            s = s.with(NPCDATA, FlexArchive.build(stats.header(), (0 until stats.entryCount).map { if (it == 0) npcData else stats.entry(it) }))
        }
        return s
    }

    /** Svuota le cose che la zona in memoria tiene, e quello che hanno dentro. */
    private fun freeHeldArea(cache: ByteArray, area: ByteArray) {
        val held = ItemCacheEdit.heldObjects(cache, area).toSet()
        val inside = ItemCache(cache).contents()
        val parent = inside.associate { it.id to it.parent }
        for (c in inside) {
            if (rootOf(c.parent, parent) { true } in held) ItemCacheEdit.freeObject(cache, c.id)
        }
        for (o in held) ItemCacheEdit.freeObject(cache, o)
    }

    /**
     * Scrive la mappa attuale nella cache come la zona che il DOS tiene in memoria (carica la partita da lì, non da
     * NONFIXED.DAT): ogni record di FIXED.DAT e ogni cosa mobile della mappa con il contenuto, i personaggi, e vicino
     * all'Avatar quello che espandono gli uovi di glob; ogni blocco con la sua lista legata da next.
     */
    private fun holdArea(w: World, cache: ByteArray, area: ByteArray) {
        val avatar = w.get(World.AVATAR) ?: return
        val ax = avatar.x shr 9
        val ay = avatar.y shr 9
        fun list(it: MapItem): Int? {
            val cx = it.x shr 9
            val cy = it.y shr 9
            return if (cx in 0 until 64 && cy in 0 until 64) cx * 64 + cy else null
        }
        val heads = IntArray(64 * 64)
        val free = ItemCacheEdit.freeSlots(cache).iterator()
        // Una cosa nel prossimo posto libero, prima nella lista del suo blocco (null: fuori dalla mappa, o niente più
        // posto: l'originale tiene 9216 oggetti, e quello che non ci sta resta fuori, non scritto a metà).
        fun hold(it: MapItem): Int? {
            val c = list(it) ?: return null
            if (!free.hasNext()) return null
            val o = free.next()
            ItemCacheEdit.storeObject(cache, o, it, heads[c])
            heads[c] = o
            return o
        }
        fun key(it: MapItem) = listOf(it.x, it.y, it.z, it.shape, it.frame)
        // Quello che espandono gli uovi di glob (quello di FIXED.DAT ha un suo record).
        val (withGlobs, plain) = fixed.of(w.map)
        val globbed = HashMap<List<Int>, Int>()
        withGlobs.forEach { globbed.merge(key(it), 1, Int::plus) }
        plain.forEach { p -> globbed[key(p)]?.let { globbed[key(p)] = maxOf(it - 1, 0) } }
        val contents = mutableListOf<Pair<Int, ByteArray>>()
        w.entries.forEachIndexed { i, e ->
            if (e.origin != Origin.FIXED || e.gone) return@forEachIndexed
            val n = globbed[key(e.item)]
            val glob = n != null && n > 0
            if (n != null) globbed[key(e.item)] = maxOf(n - 1, 0)
            if (glob && !ItemCacheEdit.inGlobWindow(e.item.x shr 9, e.item.y shr 9, ax, ay)) return@forEachIndexed
            val flags = if (glob) ItemCacheEdit.GLOB_ITEM else e.item.flags or ItemCacheEdit.IN_CACHE
            val o = hold(e.item.copy(flags = flags, objid = 0, npc = 0))
            if (o != null && e.traits.family == ShapeFamily.CONTAINER) contents += o to w.contentsRecords(w.id(i))
        }
        // Le cose mobili.
        for ((it, inside) in MapReader.withContents(MapReader.records(w.movableRecords()), w.shapes.typeFlags)) {
            val o = hold(it.copy(flags = it.flags or ItemCacheEdit.IN_CACHE, objid = 0)) ?: continue
            contents += o to inside
        }
        // Quello che hanno dentro (anche i bauli fissi).
        val freeAgain = ItemCacheEdit.freeSlots(cache).iterator()
        for ((o, inside) in contents) {
            val stack = mutableListOf(o)
            for ((depth, c) in ItemCacheEdit.parseContents(inside)) {
                while (stack.size > minOf(depth, stack.size)) stack.removeAt(stack.size - 1)
                val p = stack.lastOrNull() ?: break
                if (!freeAgain.hasNext()) break
                val slot = freeAgain.next()
                ItemCacheEdit.storeItem(cache, slot, p, c.copy(flags = c.flags or ItemFlag.CONTAINED))
                if (w.shapes.typeFlags[c.shape].family == ShapeFamily.CONTAINER) stack += slot
            }
        }
        // I personaggi che sono qui.
        for (e in w.entries) {
            if (e.origin != Origin.ACTOR || !e.present()) continue
            val c = list(e.item) ?: continue
            ItemCacheEdit.setNext(cache, e.item.npc, heads[c])
            heads[c] = e.item.npc
        }
        ItemCacheEdit.storeArea(area, w.map, ax, ay, heads)
    }

    /**
     * Quello che portano i personaggi che si salvano: le cose vecchie escono dalla cache, quelle di ora entrano (nel loro
     * posto di prima se è libero, altrimenti in uno libero). Dà il numero di oggetto dato a ognuna.
     */
    private fun storeBelongings(cache: ByteArray, carriers: List<Pair<World, Int>>): Map<Int, Int> {
        val old = ItemCache(cache).contents()
        val parent = old.associate { it.id to it.parent }
        val ours = carriers.map { it.second }.toSet()
        for (c in old) {
            if (rootOf(c.parent, parent) { it >= ItemCache.NPCS } in ours) ItemCacheEdit.clearItem(cache, c.id)
        }
        val used = HashSet<Int>()
        val given = HashMap<Int, Int>()
        var nextFree = ItemCache.NPCS
        for ((w, npc) in carriers) {
            val queue = mutableListOf(npc to npc)
            while (queue.isNotEmpty()) {
                val (id, slot) = queue.removeAt(queue.size - 1)
                for (child in w.contents(id)) {
                    val it = w.get(child) ?: continue
                    val wanted = it.objid
                    val s = if (ItemCacheEdit.slotFree(cache, wanted) && used.add(wanted)) {
                        wanted
                    } else {
                        while (!(ItemCacheEdit.slotFree(cache, nextFree) && nextFree !in used)) {
                            nextFree++
                            if (nextFree >= ItemCacheEdit.OBJECTS) return given // (piena: il limite dell'originale)
                        }
                        used += nextFree
                        nextFree
                    }
                    ItemCacheEdit.storeItem(cache, s, slot, it.copy(flags = it.flags or ItemFlag.CONTAINED, objid = s))
                    given[child] = s
                    queue += child to s
                }
            }
        }
        return given
    }

    /** Il contenitore più esterno risalendo da [start] (al massimo 64 passi, finché [climb] lo permette). */
    private inline fun rootOf(start: Int, parent: Map<Int, Int>, climb: (Int) -> Boolean): Int {
        var root = start
        repeat(64) {
            val p = parent[root]
            if (p == null || !climb(root)) return root
            root = p
        }
        return root
    }

    /** Dove [item] sta nella lista di NPCDATA delle cose indossate (1-6 il suo posto, 7 lo zaino), se è indossato. */
    private fun listedAs(w: World, item: MapItem): Int? {
        if (item.flags and ItemFlag.EQUIPPED == 0) return null
        val info = w.shapes.typeFlags[item.shape]
        return Slot.of(info.equip)?.code ?: if (info.family == ShapeFamily.CONTAINER) 7 else null
    }

    companion object {
        /** La versione del formato nel nostro file OPENU8.DAT, come nel fork. */
        const val VERSION = 2

        private const val NONFIXED = "NONFIXED.DAT"
        private const val ITEMCACH = "ITEMCACH.DAT"
        private const val NPCDATA = "NPCDATA.DAT"
        private const val FLAG = "FLAG.DAT"
        private const val KERNEL = "KERNEL.DAT"

        /** Tick in un'ora del gioco. */
        private const val TICKS_PER_HOUR = 27000

        private fun flexOrNull(bytes: ByteArray): FlexArchive? = runCatching { FlexArchive(bytes) }.getOrNull()

        /**
         * L'orologio (e il numero dell'ora) dove lo tiene l'originale in KERNEL.DAT (voce 20, u32 a 64 e 68); il contatore
         * a 60 Hz (voce 1, u32 a 42) avanza del doppio del tempo giocato. False se il kernel non ha quelle voci.
         */
        fun storeClock(kernel: ByteArray, clock: Int): Boolean {
            val flex = flexOrNull(kernel) ?: return false
            val c = flex.entrySpan(20)?.takeIf { it.last + 1 - it.first >= 72 }?.let { it.first + 64 } ?: return false
            val was = kernel.readUInt32(c)
            val ticks = clock.toLong() and 0xFFFFFFFFL
            flex.entrySpan(1)?.takeIf { it.last + 1 - it.first >= 46 }?.let { it.first + 42 }?.let { f ->
                val frames = (kernel.readUInt32(f) + 2 * maxOf(ticks - was, 0)) and 0xFFFFFFFFL
                kernel.writeUInt32(f, frames)
            }
            kernel.writeUInt32(c, ticks)
            kernel.writeUInt32(c + 4, ticks / TICKS_PER_HOUR)
            return true
        }
    }
}
