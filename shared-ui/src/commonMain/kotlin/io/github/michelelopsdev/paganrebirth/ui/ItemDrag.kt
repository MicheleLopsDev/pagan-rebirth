// Porting di grab_at, drop_item, drag_preview, pile_under_mouse e map_drop di crates/u8view/src/controls.rs.
package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.game.DropKind
import io.github.michelelopsdev.paganrebirth.engine.game.Place
import io.github.michelelopsdev.paganrebirth.engine.game.canMerge
import io.github.michelelopsdev.paganrebirth.engine.game.canPickUp
import io.github.michelelopsdev.paganrebirth.engine.game.CANT_MOVE
import io.github.michelelopsdev.paganrebirth.engine.game.dropKind
import io.github.michelelopsdev.paganrebirth.engine.game.backpack
import io.github.michelelopsdev.paganrebirth.engine.game.equip
import io.github.michelelopsdev.paganrebirth.engine.game.isPile
import io.github.michelelopsdev.paganrebirth.engine.game.letGo
import io.github.michelelopsdev.paganrebirth.engine.game.merge
import io.github.michelelopsdev.paganrebirth.engine.game.moveItem
import io.github.michelelopsdev.paganrebirth.engine.game.splitOnto
import io.github.michelelopsdev.paganrebirth.engine.game.splitTo
import io.github.michelelopsdev.paganrebirth.engine.game.stow
import io.github.michelelopsdev.paganrebirth.engine.game.withinReach
import io.github.michelelopsdev.paganrebirth.engine.render.Picker
import io.github.michelelopsdev.paganrebirth.engine.render.Projection
import io.github.michelelopsdev.paganrebirth.engine.render.ScreenRect
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteSheet
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.holds
import io.github.michelelopsdev.paganrebirth.engine.world.slotOf

/**
 * Una cosa portata dal mouse (dragItem di WORLD.C): presa da una finestra o dalla mappa, tenuta nel punto dove la si è
 * presa ([grabX], [grabY]: il puntatore meno il suo punto di aggancio), lasciata in una finestra, su un mucchio, sulla
 * figura dell'Avatar o sulla mappa (lanciata, se è fuori portata). I punti sono pixel del buffer della vista; [Where]
 * dice anche quale pezzo di mondo mostra il buffer e come si disegna, per cercare le cose sotto il puntatore.
 */
class ItemDrag private constructor(val id: Int, private val grabX: Int, private val grabY: Int) {

    /** Il pezzo di mondo nel buffer ([view]), lo spaccato dei tetti e gli atlanti: servono per sapere cosa c'è sotto. */
    class Where(
        val view: ScreenRect,
        val cutaway: Int?,
        val sheet: (Int) -> SpriteSheet?,
        /** La chiave nascosta sotto la cosa più in alto nel punto (docs/34), o quella cosa. */
        val hidden: (Int, Int, Int) -> Int = { _, _, top -> top },
    )

    /** Cosa si mostra trascinando: la cosa dove andrebbe (nel buffer), oppure un puntatore dell'originale. */
    sealed interface Preview {
        data class Ghost(val x: Int, val y: Int) : Preview
        data class Cursor(val frame: Int) : Preview
        data object Nothing : Preview
    }

    /** Dove andrebbe la cosa con il puntatore in ([bx], [by]), e cosa mostrare (le cose sulla mappa vanno sulla mappa, il mirino per un lancio, la croce rossa dove non va). */
    fun preview(s: GameSession, w: Where, bx: Int, by: Int): Preview {
        val game = s.game ?: return Preview.Nothing
        if (pileUnder(s, w, bx, by) != null) return Preview.Nothing // (su un mucchio con cui si unisce)
        val held = bx - grabX to by - grabY
        val target = s.windows?.dropTarget(s.world, bx, by, held, id)
        val to = when (target) {
            is GumpWindows.Drop.Into -> Place.Into(target.container, target.at)
            GumpWindows.Drop.Wear -> return Preview.Nothing
            GumpWindows.Drop.Nowhere -> null
            null -> mapDrop(s, w, bx, by)
        } ?: return Preview.Cursor(CROSS)
        return when (game.dropKind(id, to)) {
            DropKind.REFUSED -> Preview.Cursor(CROSS)
            DropKind.THROW -> Preview.Cursor(TARGET)
            DropKind.PUT -> if (to is Place.Into && target == null) Preview.Nothing else Preview.Ghost(held.first, held.second)
        }
    }

    /**
     * Lascia la cosa con il puntatore in ([bx], [by]): su un mucchio con cui si unisce, nella finestra (o nella borsa in
     * una finestra) sotto, indossata sulla paperdoll, o su quello che c'è sotto sulla mappa. Se non va, l'avviso in alto
     * dice perché (lasciata sull'Avatar resta dov'era senza dire niente, come il DOS). Un mucchio non va subito:
     * l'originale chiede quanti, e la barra della quantità da aprire è il risultato (chi ha visto è già avvisato).
     */
    fun drop(s: GameSession, w: Where, bx: Int, by: Int): QuantitySlider? {
        val game = s.game ?: return null
        val held = bx - grabX to by - grabY
        val wearable = s.world.get(id)?.let { s.world.slotOf(it.shape) } != null
        val dest = pileUnder(s, w, bx, by)?.let { QuantitySlider.Dest.Pile(it) } ?: when (val target = s.windows?.dropTarget(s.world, bx, by, held, id)) {
            is GumpWindows.Drop.Into -> QuantitySlider.Dest.To(Place.Into(target.container, target.at))
            GumpWindows.Drop.Wear -> if (wearable) return null.also { game.equip(id)?.let(s.overlay::notice) } else QuantitySlider.Dest.Stow
            GumpWindows.Drop.Nowhere -> return null.also { s.overlay.notice(WONT_GO) }
            null -> mapDrop(s, w, bx, by)?.let { QuantitySlider.Dest.To(it) } ?: return null.also { s.overlay.notice(WONT_GO) }
        }
        val pile = s.world.get(id)?.takeIf { game.isPile(id) }
        if (pile != null) {
            game.letGo(id)
            return QuantitySlider.forPile(id, pile.quality, dest)
        }
        put(s, id, null, dest)
        return null
    }

    /** Il mucchio su cui si lascerebbe la cosa (in una finestra o sulla mappa), se si unisce con lei ed è a portata. */
    private fun pileUnder(s: GameSession, w: Where, bx: Int, by: Int): Int? {
        val game = s.game ?: return null
        val under = when (val hit = s.windowHit(bx, by)) {
            is GumpWindows.Hit.Item -> hit.id
            is GumpWindows.Hit.Window, GumpWindows.Hit.Gauge -> null
            null -> targets(s, w, bx, by).firstOrNull { it != id }
        }
        // (Un mucchio fuori portata: quello che ci si lascia sopra si lancia.)
        return under?.takeIf { game.canMerge(id, it) && game.withinReach(it) }
    }

    /**
     * Dove va la cosa lasciata sulla mappa con il puntatore in ([bx], [by]): dentro la borsa o il baule disegnato lì,
     * sulla figura dell'Avatar, altrimenti sulla superficie più in alto disegnata lì (un pavimento, un tavolo: non un
     * muro, una porta o una persona), con il punto di aggancio nel punto tenuto a quell'altezza (calculateLocation di
     * EDITEM.C).
     */
    private fun mapDrop(s: GameSession, w: Where, bx: Int, by: Int): Place? {
        val world = s.world
        val top = targets(s, w, bx, by).firstOrNull { it != id } ?: return null
        if (top == AVATAR) return Place.Avatar
        val e = world.index(top)?.let { world.entry(it) } ?: return null
        if (!e.traits.actor && world.holds(top)) return Place.Into(top, GumpWindows.STOW_AT)
        if (!e.traits.land) return null
        val z = e.z1
        // Dallo schermo al mondo a quell'altezza (sx = x/4 - y/4, sy = x/8 + y/8 - z).
        val atX = bx - grabX + w.view.x
        val atY = by - grabY + w.view.y
        val sum = 4 * (atY + z)
        val diff = 2 * atX
        return Place.Map(sum + diff, sum - diff, z)
    }

    companion object {
        /** I puntatori dell'originale (U8MOUSE.SHP): il mirino di un lancio e la croce rossa. */
        const val TARGET = 34
        const val CROSS = 40

        private const val WONT_GO = "It won't go there."

        /** Sposta [id] (o [n] del mucchio) in [dest]; se non va, l'avviso in alto dice perché (sull'Avatar niente). */
        fun put(s: GameSession, id: Int, n: Int?, dest: QuantitySlider.Dest) {
            val game = s.game ?: return
            val why = when (dest) {
                is QuantitySlider.Dest.Pile -> if (n == null) game.merge(id, dest.onto) else game.splitOnto(id, n, dest.onto)
                is QuantitySlider.Dest.To -> if (n == null) game.moveItem(id, dest.place) else game.splitTo(id, n, dest.place)
                QuantitySlider.Dest.Stow -> when {
                    n == null -> game.stow(id)
                    else -> game.backpack()?.let { pack -> game.splitTo(id, n, Place.Into(pack, GumpWindows.STOW_AT)) } ?: NO_BACKPACK
                }
                is QuantitySlider.Dest.Script -> null
            }
            if (why != null && dest != QuantitySlider.Dest.To(Place.Avatar)) s.overlay.notice(why)
        }

        private const val NO_BACKPACK = "You have no backpack."

        /** Le cose della mappa disegnate nel punto ([bx], [by]) del buffer, dalla più in alto. */
        private fun targets(s: GameSession, w: Where, bx: Int, by: Int): List<Int> =
            Picker.pickAll(s.scene, w.sheet, w.view.x + bx, w.view.y + by, w.cutaway).map { s.idOf(it.index) }

        /**
         * Il tasto sinistro trascina dal punto ([bx], [by]): la cosa lì in una finestra, o sulla mappa se il giocatore
         * guida l'Avatar (non chi è vivo; un corpo sì: preDragItem di WORLD.C); mai con l'Avatar fermo per uno script.
         * Restituisce la cosa portata, o il motivo per cui non si prende; (null, null) se lì non c'è niente da prendere.
         */
        fun start(s: GameSession, w: Where, bx: Int, by: Int): Pair<ItemDrag?, String?> {
            val game = s.game ?: return null to null
            if (game.inStasis() || s.peeking) return null to null
            val (id, origin) = when (val hit = s.windowHit(bx, by)) {
                is GumpWindows.Hit.Item -> hit.id to s.windows?.itemAt(s.world, hit.id)
                is GumpWindows.Hit.Window, GumpWindows.Hit.Gauge -> return null to null
                null -> {
                    if (!s.hasAvatar) return null to null
                    val id = targets(s, w, bx, by).firstOrNull()?.let { w.hidden(bx, by, it) } ?: return null to null
                    val e = s.world.index(id)?.let { s.world.entry(it) } ?: return null to null
                    val dead = game.stats[id]?.dead == true
                    if (e.traits.actor && !dead) return null to null
                    val it = e.item
                    id to (Projection.screenX(it.x, it.y) - w.view.x to Projection.screenY(it.x, it.y, it.z) - w.view.y)
                }
            }
            val at = origin ?: return null to null
            // (Il pavimento e le cose fisse non si trascinano e basta, senza avviso: docs/35.)
            game.canPickUp(id)?.let { return null to it.takeIf { why -> why != CANT_MOVE } }
            return ItemDrag(id, bx - at.first, by - at.second) to null
        }
    }
}
