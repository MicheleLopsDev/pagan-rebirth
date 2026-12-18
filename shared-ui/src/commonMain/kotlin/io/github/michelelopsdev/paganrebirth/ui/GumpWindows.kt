// Porting di crates/u8view/src/gumps.rs del fork (finestre, contenuto, posti ricordati, cosa c'è sotto il mouse) e di
// paperdoll_look di crates/u8engine/src/equip.rs, con il bottone delle statistiche, l'indicatore di vita e mana e i
// numeri della paperdoll (paperdoll_stats di draw.rs). Dove si lascia una cosa trascinata: blocco 2g-4.
package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFamily
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFlag
import io.github.michelelopsdev.paganrebirth.engine.data.TypeFlags
import io.github.michelelopsdev.paganrebirth.engine.game.STAT_GROWTH
import io.github.michelelopsdev.paganrebirth.engine.game.STAT_MAX
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.GameFont
import io.github.michelelopsdev.paganrebirth.engine.render.ScreenRect
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteSheet
import io.github.michelelopsdev.paganrebirth.engine.render.TextPainter
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.contents
import io.github.michelelopsdev.paganrebirth.engine.world.container
import io.github.michelelopsdev.paganrebirth.engine.world.holds
import io.github.michelelopsdev.paganrebirth.engine.world.root
import io.github.michelelopsdev.paganrebirth.engine.world.slotOf

/**
 * Le finestre delle cose ("gump"): quello che c'è in un contenitore, o la paperdoll dell'Avatar, aperte dagli script
 * (`Item::openGump`). Le cose stanno dove dice il salvataggio, dentro l'area della finestra (GUMPAGE.DAT). Tutto in
 * pixel del buffer della vista, come frasi e libri (scelta A, docs/19). [typeFlags] dice cosa è un contenitore o un
 * segno dell'editor, [gumps] dà la grafica delle finestre
 * (U8GUMPS), [sheets] quella delle cose, [area] dove ogni finestra mostra il contenuto.
 */
class GumpWindows(
    private val typeFlags: TypeFlags,
    private val gumps: (Int) -> SpriteSheet?,
    private val sheets: (Int) -> SpriteSheet?,
    private val area: (Int) -> IntArray,
    /** I caratteri del gioco, per i numeri della paperdoll (null: senza numeri). */
    private val fonts: (Int) -> GameFont? = { null },
) {
    /** I numeri accanto alla paperdoll: forza, intelligenza, destrezza, armatura, vita, mana, peso portato. */
    data class Stats(val str: Int, val int: Int, val dex: Int, val armour: Int, val hits: Int, val mana: Int, val weight: Int)

    /** Con che cosa si ricorda il posto di una finestra: le cose dell'Avatar per shape (cambiano numero su ogni mappa), le altre per numero. */
    sealed interface Spot {
        data class Carried(val shape: Int) : Spot
        data class OnMap(val id: Int) : Spot
    }

    /** Cosa c'è sotto il mouse: una cosa dentro una finestra, la finestra stessa (il suo posto nell'elenco), l'indicatore. */
    sealed interface Hit {
        data class Item(val id: Int) : Hit
        data class Window(val index: Int) : Hit
        data object Gauge : Hit
    }

    data class ItemDraw(
        val shape: Int,
        val frame: Int,
        val x: Int,
        val y: Int,
        val flipped: Boolean,
        val isGrid: Boolean,
        val rect: ScreenRect,
    )

    fun itemDraw(world: World, id: Int): ItemDraw? {
        gridSpot(world, id)?.let { (w, pile) ->
            val it = world.get(id) ?: return null
            val (sx, sy) = BackpackGrid.slotCorner(pile.slot)
            val rect = ScreenRect(w.x + sx, w.y + sy, BackpackGrid.SLOT, BackpackGrid.SLOT)
            return ItemDraw(it.shape, it.frame, rect.x, rect.y, false, isGrid = true, rect = rect)
        }
        val it = world.get(id) ?: return null
        val parent = world.container(id) ?: return null
        val w = wins.lastOrNull { it.item == parent } ?: return null
        val look = look(world, w, it)
        if (!look.shown) return null
        val rect = itemRect(world, id) ?: return null
        return ItemDraw(
            shape = it.shape,
            frame = look.frame,
            x = look.x,
            y = look.y,
            flipped = it.flags and ItemFlag.FLIPPED != 0,
            isGrid = false,
            rect = rect,
        )
    }

    /** Cosa fa una cosa portata dal mouse lasciata sopra una finestra. */
    sealed interface Drop {
        /** Dentro questo contenitore, a questa posizione della finestra. */
        data class Into(val container: Int, val at: Pair<Int, Int>) : Drop

        /** Sulla paperdoll: indossata (o, se non si indossa, nello zaino). */
        data object Wear : Drop

        /** Sopra una finestra ma da nessuna parte dentro (mai sulla mappa dietro). */
        data object Nowhere : Drop
    }

    private class Win(val item: Int, val gump: Int, var x: Int, var y: Int, val spot: Spot)

    /** Come si mostra una cosa in una finestra: il punto di aggancio (pixel della vista), il fotogramma, se si disegna. */
    private class Look(val x: Int, val y: Int, val frame: Int, val shown: Boolean)

    private val wins = mutableListOf<Win>()

    /** Il contenitore si mostra a caselle (docs/51: lo zaino dell'Avatar con l'inventario migliore). */
    var gridFor: (Int) -> Boolean = { false }

    /** La pagina mostrata da ogni finestra a caselle, e lo zaino allargato (fatto una volta per disegno dello zaino). */
    private val pages = HashMap<Int, Int>()
    private val stretched = HashMap<Int, IntArray?>()

    /** Lo zaino allargato della finestra [w], se si mostra a caselle (null: come l'originale). */
    private fun gridImage(w: Win): IntArray? {
        if (!gridFor(w.item)) return null
        return stretched.getOrPut(w.gump) { BackpackGrid.stretch(gumps(w.gump)?.framePixels(0)) }
    }

    /** Le cose della finestra a caselle per casella, e la pagina mostrata (tenuta fra quelle che ci sono). */
    private fun gridPiles(world: World, w: Win): List<BackpackGrid.Pile> =
        BackpackGrid.piles(contents(world, w).mapNotNull { id -> world.get(id)?.let { id to it } }, ::alike)

    private fun pageOf(w: Win, piles: List<BackpackGrid.Pile>): Int =
        (pages[w.item] ?: 0).coerceIn(0, BackpackGrid.pages(piles) - 1).also { pages[w.item] = it }

    /** Due cose stanno sulla stessa pila: uguali in specie, figura (quella che dice cos'è), qualità e segni che contano. */
    private fun alike(a: MapItem, b: MapItem): Boolean {
        fun pileable(it: MapItem): Boolean {
            val f = typeFlags[it.shape].family
            return it.npc == 0 && f != ShapeFamily.CONTAINER && f != ShapeFamily.QUANTITY && f != ShapeFamily.REAGENT
        }
        return a.shape == b.shape && kindFrame(a) == kindFrame(b) && a.quality == b.quality &&
            a.flags and KIND_FLAGS == b.flags and KIND_FLAGS && pileable(a) && pileable(b)
    }

    /** La parte della figura che dice cos'è: le cose animate nel mondo si fermano su una figura qualsiasi. */
    private fun kindFrame(it: MapItem): Int {
        val si = typeFlags[it.shape]
        val data = si.animData
        return when (si.animType) {
            1, 3, 6 -> if (data > 1) it.frame / data else if (si.animType == 6) (if (it.frame != 0) 1 else 0) else 0
            2, 4 -> 0
            else -> it.frame
        }
    }

    /** La finestra a caselle [index] nel punto ([x], [y]): con il clic su una freccia gira pagina. True se era su una freccia. */
    fun turnPage(world: World, index: Int, x: Int, y: Int): Boolean {
        val w = wins.getOrNull(index) ?: return false
        val image = gridImage(w) ?: return false
        val piles = gridPiles(world, w)
        val page = pageOf(w, piles)
        val by = when (BackpackGrid.hit(image, x - w.x, y - w.y, page)) {
            BackpackGrid.Hit.Back -> -1
            BackpackGrid.Hit.Next -> 1
            else -> return false
        }
        pages[w.item] = (page + by).coerceIn(0, BackpackGrid.pages(piles) - 1)
        return true
    }

    /** La pila (e la sua casella) di [id] nella finestra a caselle in cui sta, se è sulla pagina mostrata. */
    private fun gridSpot(world: World, id: Int): Pair<Win, BackpackGrid.Pile>? {
        val parent = world.container(id) ?: return null
        val w = wins.lastOrNull { it.item == parent } ?: return null
        if (gridImage(w) == null) return null
        val piles = gridPiles(world, w)
        val pile = piles.firstOrNull { id in it.ids } ?: return null
        return (w to pile).takeIf { pile.slot / BackpackGrid.PER_PAGE == pageOf(w, piles) }
    }

    /** Dov'era ogni finestra quando si è chiusa: si riapre lì (l'originale le riapriva sempre da capo). */
    private val spots = HashMap<Spot, Pair<Int, Int>>()

    /** Dov'è l'indicatore di vita e mana (angolo in alto a sinistra), quando si vede. */
    var gauge: Pair<Int, Int>? = null

    /** Le cose che hanno la finestra aperta, dalla più in basso. */
    fun items(): List<Int> = wins.map { it.item }

    val isEmpty: Boolean get() = wins.isEmpty()

    /** La cosa della finestra [index]. */
    fun itemOf(index: Int): Int? = wins.getOrNull(index)?.item

    /**
     * Apre la finestra [gump] di [item] (o la porta davanti) in una vista di [vw] x [vh]: dov'era quando si è chiusa (se
     * lì non c'è già un'altra finestra), altrimenti vicino al centro, o accanto alla finestra in cui sta (o a quella in
     * cima): a destra, se no a sinistra, se no sotto, se c'è posto e non copre altre finestre.
     */
    fun open(world: World, item: Int, gump: Int, vw: Int, vh: Int) {
        val i = wins.indexOfFirst { it.item == item }
        if (i >= 0) {
            wins += wins.removeAt(i)
            return
        }
        val spot = spotOf(world, item)
        val (w, h) = if (gridFor(item)) BackpackGrid.WIDTH to BackpackGrid.HEIGHT else size(gump)
        fun inView(x: Int, y: Int) = maxOf(minOf(x, vw - w), 0) to maxOf(minOf(y, vh - h), 0)
        fun free(at: Pair<Int, Int>) = wins.all { it.x to it.y != at }
        spots[spot]?.let { (x, y) -> inView(x, y) }?.takeIf(::free)?.let { (x, y) ->
            wins += Win(item, gump, x, y, spot)
            return
        }
        val k = wins.size * 16
        var at = (vw - w) / 2 + k - 40 to (vh - h) / 2 + k - 30
        val parentId = world.container(item)
        val parent = parentId?.let { p -> wins.firstOrNull { it.item == p } }
        val top = parent ?: wins.lastOrNull()
        if (top != null) {
            val (tw, th) = size(top)
            fun clear(x: Int, y: Int) = wins.all { o ->
                val (ow, oh) = size(o)
                x + w <= o.x || o.x + ow <= x || y + h <= o.y || o.y + oh <= y
            }
            fun fits(p: Pair<Int, Int>) = p.first >= 0 && p.second >= 0 && p.first + w <= vw && p.second + h <= vh && clear(p.first, p.second)
            val tries = listOf(top.x + tw + 2 to top.y, top.x - w - 2 to top.y, top.x to top.y + th + 2)
            // (Non sopra la paperdoll, però: la finestra dello zaino va a scaletta come prima.)
            val bagIn = parent?.takeIf { it.gump != PAPERDOLL }
            at = tries.firstOrNull(::fits) ?: bagIn?.let { it.x to it.y } ?: at
        }
        val (x, y) = inView(at.first, at.second)
        wins += Win(item, gump, x, y, spot)
    }

    /** Chiude la finestra di [item] (il suo posto si ricorda). True se era aperta. */
    fun close(item: Int): Boolean {
        val i = wins.indexOfFirst { it.item == item }
        if (i < 0) return false
        val w = wins.removeAt(i)
        spots[w.spot] = w.x to w.y
        return true
    }

    /** Le chiude tutte; restituisce le cose che avevano la finestra aperta. */
    fun closeAll(): List<Int> {
        for (w in wins) spots[w.spot] = w.x to w.y
        return wins.map { it.item }.also { wins.clear() }
    }

    /** Una mappa nuova (o una partita): le cose hanno numeri nuovi, quindi solo quelle dell'Avatar tengono il posto. */
    fun newMap() {
        closeAll()
        spots.keys.retainAll { it is Spot.Carried }
    }

    /** Porta davanti la finestra [index]; restituisce il suo nuovo posto (l'ultimo). */
    fun raise(index: Int): Int {
        if (index + 1 < wins.size) wins += wins.removeAt(index)
        return wins.size - 1
    }

    /** Sposta la finestra di [item] (o l'indicatore, [GAUGE_ID]) di ([dx], [dy]). */
    fun moveBy(item: Int, dx: Int, dy: Int) {
        if (item == GAUGE_ID) gauge = gauge?.let { (x, y) -> x + dx to y + dy }
        wins.firstOrNull { it.item == item }?.let {
            it.x += dx
            it.y += dy
        }
    }

    /** Dove sta la finestra di [item] (il suo punto di aggancio, pixel della vista); null se è chiusa. */
    fun windowAt(item: Int): Pair<Int, Int>? = wins.firstOrNull { it.item == item }?.let { it.x to it.y }

    /** Dove si disegna una cosa dentro una finestra aperta (pixel della vista): per le frasi sopra le cose in una borsa. */
    fun itemRect(world: World, id: Int): ScreenRect? {
        gridSpot(world, id)?.let { (w, pile) ->
            val (sx, sy) = BackpackGrid.slotCorner(pile.slot)
            return ScreenRect(w.x + sx, w.y + sy, BackpackGrid.SLOT, BackpackGrid.SLOT)
        }
        val it = world.get(id) ?: return null
        val look = lookOf(world, id) ?: return null
        val f = sheets(it.shape)?.frames?.getOrNull(look.frame)?.takeUnless { it.isEmpty } ?: return null
        return ScreenRect(look.x - f.xoff, look.y - f.yoff, f.width, f.height)
    }

    /** Il punto ([x], [y]) è sul bottone delle statistiche della finestra [index] (la paperdoll)? */
    fun onStatsButton(index: Int, x: Int, y: Int): Boolean {
        val w = wins.getOrNull(index) ?: return false
        return w.gump == PAPERDOLL && x - w.x - STATS_BUTTON[0] in 0 until STATS_BUTTON[2] && y - w.y - STATS_BUTTON[1] in 0 until STATS_BUTTON[3]
    }

    /** Mostra l'indicatore di vita e mana nell'angolo in basso a sinistra di una vista [vw] x [vh], se non si vede già lì. */
    fun showGauge(vw: Int, vh: Int) {
        val (w, h) = size(GAUGE)
        val seen = gauge?.let { (x, y) -> x + w > 2 && y + h > 2 && x < vw - 2 && y < vh - 2 } == true
        if (!seen) gauge = GAUGE_MARGIN to vh - h - GAUGE_MARGIN
    }

    /** Il punto di aggancio di una cosa dentro una finestra aperta (pixel della vista); null se non si vede in una finestra. */
    fun itemAt(world: World, id: Int): Pair<Int, Int>? {
        gridSpot(world, id)?.let { (w, pile) ->
            val (sx, sy) = BackpackGrid.slotCorner(pile.slot)
            return w.x + sx + BackpackGrid.SLOT / 2 to w.y + sy + BackpackGrid.SLOT / 2
        }
        return lookOf(world, id)?.let { it.x to it.y }
    }

    /**
     * Cosa farebbe la cosa [dropped] lasciata con il puntatore in ([x], [y]): su una borsa in una finestra, dentro la
     * borsa; su una finestra, nel suo contenitore con il punto di aggancio in [at] (il puntatore meno dove la si era
     * presa; tenuto dentro l'area); sulla paperdoll, indossata. Null se il punto non è sopra una finestra (va sulla mappa).
     */
    fun dropTarget(world: World, x: Int, y: Int, at: Pair<Int, Int>, dropped: Int): Drop? {
        gridDrop(world, x, y, dropped)?.let { return it }
        val w = when (val hit = hit(world, x, y) ?: return null) {
            is Hit.Item -> {
                if (hit.id != dropped && world.holds(hit.id) && world.get(hit.id)?.npc == 0) return Drop.Into(hit.id, STOW_AT)
                val parent = world.container(hit.id)
                wins.lastOrNull { it.item == parent } ?: return Drop.Nowhere
            }
            is Hit.Window -> wins[hit.index]
            Hit.Gauge -> return Drop.Nowhere
        }
        if (w.gump == PAPERDOLL) return Drop.Wear
        val a = area(w.gump)
        return Drop.Into(w.item, (at.first - w.x - a[0]).coerceIn(0, a[2]) to (at.second - w.y - a[1]).coerceIn(0, a[3]))
    }

    /**
     * Lasciata sulla finestra a caselle più in alto nel punto ([x], [y]): in una borsa che sta in una casella, nella
     * casella se è libera (o è già la sua), se no nella prima libera; null se lì non c'è una finestra a caselle.
     */
    private fun gridDrop(world: World, x: Int, y: Int, dropped: Int): Drop? {
        val i = topWindow(world, x, y) ?: return null
        val w = wins[i]
        val image = gridImage(w) ?: return null
        val piles = gridPiles(world, w)
        val slot = (BackpackGrid.hit(image, x - w.x, y - w.y, pageOf(w, piles)) as? BackpackGrid.Hit.Slot)?.slot
        val pile = piles.firstOrNull { it.slot == slot }
        val first = pile?.ids?.first()
        if (first != null && first != dropped && world.holds(first) && world.get(first)?.npc == 0) return Drop.Into(first, STOW_AT)
        val mine = world.container(dropped) == w.item
        val spot = when {
            slot != null && slot < BackpackGrid.PER_PAGE * BackpackGrid.MAX_PAGES && (pile == null || dropped in pile.ids) -> BackpackGrid.spotOf(slot)
            slot == null && mine -> world.get(dropped)?.let { it.x to it.y } ?: STOW_AT // (accanto alle caselle: resta dov'è)
            else -> STOW_AT // (nella prima casella libera)
        }
        return Drop.Into(w.item, spot)
    }

    /** La finestra più in alto (il suo posto nell'elenco) nel punto ([x], [y]), se c'è. */
    private fun topWindow(world: World, x: Int, y: Int): Int? = when (val h = hit(world, x, y)) {
        is Hit.Window -> h.index
        is Hit.Item -> world.container(h.id)?.let { p -> wins.indexOfLast { it.item == p } }?.takeIf { it >= 0 }
        else -> null
    }

    /** La cosa più in alto nel punto ([x], [y]): l'indicatore, una cosa dentro una finestra, o una finestra. */
    fun hit(world: World, x: Int, y: Int): Hit? {
        gauge?.let { (gx, gy) ->
            val (w, h) = size(GAUGE)
            val px = x - gx
            val py = y - gy
            if (px in 1 until w - 1 && py in 1 until h - 1 && gumps(GAUGE)?.opaque(0, px, py, false) == true) return Hit.Gauge
        }
        for (i in wins.indices.reversed()) {
            val w = wins[i]
            val image = gridImage(w)
            if (image != null) {
                val piles = gridPiles(world, w)
                when (val g = BackpackGrid.hit(image, x - w.x, y - w.y, pageOf(w, piles)) ?: continue) {
                    is BackpackGrid.Hit.Slot -> return piles.firstOrNull { it.slot == g.slot }?.let { Hit.Item(it.ids.first()) } ?: Hit.Window(i)
                    else -> return Hit.Window(i)
                }
            }
            for (id in contents(world, w).asReversed()) {
                if (itemRect(world, id) == null) continue
                val it = world.get(id) ?: continue
                val look = look(world, w, it)
                val on = when {
                    isPack(world, w, it) -> x - w.x - PACK[0] in 0 until PACK[2] && y - w.y - PACK[1] in 0 until PACK[3]
                    look.shown -> sheets(it.shape)?.opaque(look.frame, x - look.x, y - look.y, false) == true
                    else -> false
                }
                if (on) return Hit.Item(id)
            }
            // (Il bottone sta in un buco della paperdoll.)
            if (gumps(w.gump)?.opaque(0, x - w.x, y - w.y, false) == true || onStatsButton(i, x, y)) return Hit.Window(i)
        }
        return null
    }

    /**
     * Disegna le finestre, dalla più in basso, con le cose dentro; accanto alla paperdoll i numeri di [stats] (della
     * persona della finestra) e il bottone, sotto le finestre che le stanno sopra.
     */
    fun draw(target: FrameBuffer, world: World, stats: (Int) -> Stats? = { null }) {
        for (w in wins) {
            gridImage(w)?.let { image ->
                drawGrid(target, world, w, image)
                continue
            }
            gumps(w.gump)?.draw(0, w.x, w.y, false, target)
            if (w.gump == PAPERDOLL) stats(w.item)?.let { drawStats(target, w, it) }
            for (id in contents(world, w)) {
                val it = world.get(id) ?: continue
                val look = look(world, w, it)
                if (!look.shown) continue
                sheets(it.shape)?.draw(look.frame, look.x, look.y, it.flags and ItemFlag.FLIPPED != 0, target)
            }
        }
    }

    /**
     * Disegna l'indicatore: la vita ([hits] su [maxHits]) e il mana ([mana] su [maxMana]) in barre larghe 3 dei
     * colori [colours] del gioco, alte 14 quando sono piene (MiniStatsGump di ScummVM). Grande come nell'originale.
     */
    fun drawGauge(target: FrameBuffer, hits: Int, maxHits: Int, mana: Int, maxMana: Int, colours: IntArray) {
        val (x, y) = gauge ?: return
        gumps(GAUGE)?.draw(0, x, y, false, target)
        val bottom = y + GAUGE_BOTTOM + 1
        for ((bar, values) in GAUGE_BARS.zip(listOf(hits to maxHits, mana to maxMana))) {
            val (now, most) = values
            val h = if (most > 0) now.coerceIn(0, most) * GAUGE_HEIGHT / most else 0
            bar.second.forEachIndexed { i, c ->
                val col = x + bar.first + i
                for (py in bottom - h until bottom) put(target, col, py, colours.getOrElse(c) { 0 })
            }
        }
    }

    /**
     * L'allenamento dell'Avatar (docs/38): i punti verso il prossimo di forza, intelligenza e destrezza (su
     * [STAT_GROWTH]; pieno al massimo), o null con l'opzione spenta.
     */
    var practice: IntArray? = null

    /** La riga di forza (0), intelligenza (1) o destrezza (2) della paperdoll dell'Avatar nel punto ([x], [y]), se in cima; null fuori. */
    fun practiceRow(x: Int, y: Int): Int? = practiceAt(x, y)?.second

    private fun practiceAt(x: Int, y: Int): Pair<Win, Int>? {
        if (practice == null) return null
        val top = wins.lastOrNull { w -> size(w).let { (gw, gh) -> x - w.x in 0 until gw && y - w.y in 0 until gh } } ?: return null
        if (top.gump != PAPERDOLL || top.item != AVATAR) return null
        val row = Math.floorDiv(y - top.y - 23 + 4, 9)
        return if (x - top.x in 88 until 158 && row in 0..2) top to row else null
    }

    /** Col puntatore nel punto ([x], [y]) su una riga dell'allenamento: sotto la paperdoll (o sopra) quanto manca e cosa la fa crescere. */
    fun drawPracticeHint(target: FrameBuffer, x: Int, y: Int, s: Stats) {
        val (w, row) = practiceAt(x, y) ?: return
        val done = practice?.getOrNull(row) ?: return
        val value = listOf(s.str, s.int, s.dex)[row]
        val font = fonts(STAT_NAMES) ?: return
        val name = PRACTICE_NAMES[row]
        val first = if (value >= STAT_MAX) "$name $value: il massimo" else "$name $value: $done punti su $STAT_GROWTH per il ${value + 1}, prima con la fortuna"
        val lines = listOf(font.render(listOf(first)), font.render(listOf(PRACTICE_HOW[row])))
        val width = lines.maxOf { it.width }
        val height = lines.sumOf { it.height + 2 }
        val (_, gh) = size(w.gump)
        val top = if (w.y + gh + 4 + height <= target.height) w.y + gh + 4 else maxOf(0, w.y - 4 - height)
        val left = w.x.coerceIn(2, maxOf(2, target.width - width - 2))
        TextPainter.shade(target, left - 2, top - 2, width + 4, height + 2)
        var ly = top
        for (l in lines) {
            TextPainter.draw(target, l, left, ly)
            ly += l.height + 2
        }
    }

    /** Una barretta 8 x 5 dopo il numero: bordo e solco scuri, oro fin dove arriva [part] su [STAT_GROWTH], oro chiaro se è piena. */
    private fun drawPracticeGauge(target: FrameBuffer, x0: Int, y0: Int, part: Int) {
        val full = part >= STAT_GROWTH
        val filled = (part.coerceIn(0, STAT_GROWTH) * (PRACTICE_W - 2) + STAT_GROWTH - 1) / STAT_GROWTH
        for (dy in 0 until PRACTICE_H) for (dx in 0 until PRACTICE_W) {
            val rim = dx == 0 || dy == 0 || dx == PRACTICE_W - 1 || dy == PRACTICE_H - 1
            val c = when {
                rim -> 0xFF201810.toInt()
                dx - 1 < filled -> if (full) 0xFFFFE890.toInt() else 0xFFD0A030.toInt()
                else -> 0xFF403020.toInt()
            }
            put(target, x0 + dx, y0 + dy, c)
        }
    }

    /** I numeri della paperdoll: i nomi finiscono ai due punti della finestra (x 122), i numeri centrati tra lì e il bordo. */
    private fun drawStats(target: FrameBuffer, w: Win, s: Stats) {
        val rows = listOf("STR" to s.str, "INT" to s.int, "DEX" to s.dex, "ARMR" to maxOf(s.armour, 0), "HITS" to maxOf(s.hits, 0), "MANA" to maxOf(s.mana, 0), "WGHT" to s.weight)
        val names = fonts(STAT_NAMES)
        val values = fonts(STAT_VALUES)
        rows.forEachIndexed { k, (name, value) ->
            val mid = w.y + 23 + k * 9
            names?.render(listOf(name))?.let { TextPainter.draw(target, it, w.x + 122 - it.width, mid - it.height / 2) }
            values?.render(listOf(value.toString()))?.let { TextPainter.draw(target, it, w.x + 136 - it.width / 2, mid - it.height / 2) }
        }
        practice?.takeIf { w.item == AVATAR }?.forEachIndexed { k, part ->
            drawPracticeGauge(target, w.x + PRACTICE_X, w.y + 23 + k * 9 - PRACTICE_H / 2, if (listOf(s.str, s.int, s.dex)[k] >= STAT_MAX) STAT_GROWTH else part)
        }
        gumps(STATS_BUTTON_SHAPE)?.draw(0, w.x + STATS_BUTTON[0], w.y + STATS_BUTTON[1], false, target)
    }

    private fun drawGrid(target: FrameBuffer, world: World, w: Win, image: IntArray) {
        val piles = gridPiles(world, w)
        val page = pageOf(w, piles)
        val numbers = fonts(STAT_VALUES)
        fun count(p: BackpackGrid.Pile): Int {
            val it = world.get(p.ids.first()) ?: return 0
            val f = typeFlags[it.shape].family
            return if (f == ShapeFamily.QUANTITY || f == ShapeFamily.REAGENT) p.ids.sumOf { id -> maxOf(world.get(id)?.quality ?: 1, 1) } else p.ids.size
        }
        BackpackGrid.draw(
            target, image, w.x, w.y, page, BackpackGrid.pages(piles), piles,
            pictures = { id -> world.get(id)?.let { sheets(it.shape)?.framePixels(it.frame) } },
            counts = ::count,
            hints = { shape, frame -> sheets(shape)?.framePixels(frame) },
            number = { text -> numbers?.render(listOf(text)) },
            words = { text -> fonts(STAT_NAMES)?.render(listOf(text)) }, // (i numeri piccoli non hanno il trattino)
        )
    }

    private fun put(target: FrameBuffer, x: Int, y: Int, argb: Int) {
        if (x in 0 until target.width && y in 0 until target.height) target.argb[y * target.width + x] = argb
    }

    private fun size(w: Win): Pair<Int, Int> = if (gridImage(w) != null) BackpackGrid.WIDTH to BackpackGrid.HEIGHT else size(w.gump)

    private fun size(gump: Int): Pair<Int, Int> =
        gumps(gump)?.frames?.getOrNull(0)?.let { it.width to it.height } ?: (0 to 0)

    /** [it] è lo zaino che porta la figura della paperdoll? */
    private fun isPack(world: World, w: Win, it: MapItem): Boolean =
        w.gump == PAPERDOLL && it.flags and ItemFlag.EQUIPPED != 0 && typeFlags[it.shape].family == ShapeFamily.CONTAINER

    /**
     * Quello che c'è nella finestra, dal basso. Nella paperdoll solo le cose indossate: arma, gambe, corpo, testa,
     * braccia, scudo (CONTGUMP.C disegna dal posto 5 allo 0: lo scudo sopra il resto), poi lo zaino sopra i vestiti.
     * I segni dell'editor (la trappola di un baule) non ci sono (ContainerGump di ScummVM).
     */
    private fun contents(world: World, w: Win): List<Int> {
        var c = world.contents(w.item).filter { id -> world.get(id)?.let { typeFlags[it.shape].has(ShapeFlag.EDITOR) } != true }
        if (w.gump == PAPERDOLL) {
            c = c.filter { id -> world.get(id)?.let { it.flags and ItemFlag.EQUIPPED != 0 } == true }
            fun slot(id: Int) = world.get(id)?.let { world.slotOf(it.shape)?.code } ?: 0
            c = c.sortedWith(compareBy<Int>({ world.holds(it) }, { -slot(it) }))
        }
        return c
    }

    /** Come si vede una cosa nella finestra (la figura della paperdoll fa da zaino: lo zaino non si disegna). */
    private fun look(world: World, w: Win, it: MapItem): Look {
        if (isPack(world, w, it)) {
            val f = sheets(it.shape)?.frames?.getOrNull(it.frame)
            val (fx, fy, fw, fh) = f?.let { listOf(it.xoff, it.yoff, it.width, it.height) } ?: listOf(0, 0, 0, 0)
            val cx = PACK[0] + PACK[2] / 2
            val cy = PACK[1] + PACK[3] / 2
            return Look(w.x + cx + fx - fw / 2, w.y + cy + fy - fh / 2, it.frame, false)
        }
        val a = area(w.gump)
        val worn = if (w.gump == PAPERDOLL) paperdollLook(world, it) else null
        val (at, frame) = worn ?: ((it.x to it.y) to it.frame)
        return Look(w.x + a[0] + at.first, w.y + a[1] + at.second, frame, true)
    }

    /** Dove e come si vede una cosa indossata nella paperdoll: il suo posto, e il fotogramma dispari (quello "indossato") se c'è. */
    private fun paperdollLook(world: World, it: MapItem): Pair<Pair<Int, Int>, Int>? {
        val slot = world.slotOf(it.shape)?.takeIf { _ -> it.flags and ItemFlag.EQUIPPED != 0 } ?: return null
        val count = sheets(it.shape)?.frames?.size ?: 0
        val frame = if ((it.frame or 1) < count) it.frame or 1 else it.frame
        return slot.spot to frame
    }

    private fun lookOf(world: World, id: Int): Look? {
        val parent = world.container(id) ?: return null
        val w = wins.lastOrNull { it.item == parent } ?: return null
        return look(world, w, world.get(id) ?: return null)
    }

    companion object {
        /** I segni che fanno diversa una cosa per le pile (usa e getta, invisibile, nell'elenco delle persone, solo vicino). */
        private const val KIND_FLAGS = ItemFlag.DISPOSABLE or ItemFlag.INVISIBLE or ItemFlag.IN_NPC_LIST or ItemFlag.FAST_ONLY

        /** La paperdoll dell'Avatar (U8GUMPS 1). */
        const val PAPERDOLL = 1

        /** Lo zaino disegnato sulla schiena della figura ([x, y, w, h] nella finestra): fa da zaino (prenderlo, aprirlo, lasciarci cose). */
        private val PACK = intArrayOf(49, 25, 10, 25)

        /** Il bottone delle statistiche della paperdoll ([x, y, w, h] nella finestra; U8GUMPS 38) apre l'indicatore. */
        private val STATS_BUTTON = intArrayOf(81, 84, 70, 15)
        private const val STATS_BUTTON_SHAPE = 38

        /** I caratteri dei nomi e dei numeri della paperdoll. */
        private const val STAT_NAMES = 0

        /** L'allenamento (docs/38): dove e quanto è grande la barretta, i nomi e cosa fa crescere ogni riga. */
        private const val PRACTICE_X = 146
        private const val PRACTICE_W = 8
        private const val PRACTICE_H = 5
        private val PRACTICE_NAMES = listOf("Forza", "Intelligenza", "Destrezza")
        private val PRACTICE_HOW = listOf(
            "Cresce colpendo con le armi",
            "Cresce con le magie, le letture e i rompicapi",
            "Cresce attaccando e saltando",
        )
        private const val STAT_VALUES = 12

        /** L'indicatore di vita e mana (U8GUMPS 33): barre da x 6 (vita) e 13 (mana), fondo a y 19, alte 14 piene, in questi colori. */
        const val GAUGE = 33
        private val GAUGE_BARS = listOf(6 to intArrayOf(41, 39, 37), 13 to intArrayOf(138, 139, 141))
        private const val GAUGE_BOTTOM = 19
        private const val GAUGE_HEIGHT = 14
        private const val GAUGE_MARGIN = 5

        /** Dove va una cosa lasciata su una borsa (non nella sua finestra aperta). */
        val STOW_AT = 20 to 20

        /** Fa le veci dell'indicatore dove le finestre si chiamano con la loro cosa (spostarlo, doppio clic). */
        const val GAUGE_ID = 0xFFFF

        /** Le finestre di cose più lontane di così dall'Avatar (di traverso, in altezza) si chiudono, come nel fork. */
        const val RANGE_XY = 1024
        const val RANGE_Z = 256

        /** Con che cosa si ricorda il posto della finestra di [id]. */
        fun spotOf(world: World, id: Int): Spot {
            val it = world.get(id)
            return if (it != null && world.root(id) == AVATAR) Spot.Carried(it.shape) else Spot.OnMap(id)
        }
    }
}
