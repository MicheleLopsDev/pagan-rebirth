// La guida sulla mappa (docs/54): versione semplice di src/guide.rs di PaganRebuild (scareglow23, GPL-3.0-or-later).
package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.data.ActorAction
import io.github.michelelopsdev.paganrebirth.engine.world.Pathfinder
import io.github.michelelopsdev.paganrebirth.engine.world.Point
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import kotlin.math.abs

/**
 * Un posto scelto sulla mappa grande, sulla mappa [map] in ([x], [y]), e la strada a piedi per arrivarci ([way], i punti
 * ancora davanti all'Avatar). [complete]: la strada arriva al posto; se no arriva fin dove la ricerca è arrivata e si
 * cerca di nuovo da lì. Solo sulla mappa dove sta l'Avatar: niente teletrasporti, niente scale e leve degli script.
 */
class Guide(val map: Int, val x: Int, val y: Int, val name: String) {
    var way: List<Point> = emptyList()
        internal set
    var complete = false
        internal set
    internal var offTicks = 0
    internal var searchedTick = Int.MIN_VALUE
    internal var searched = false
}

/** Abbastanza vicino al posto per esserci; più lontano di così dalla strada l'Avatar l'ha lasciata (unità del mondo). */
const val GUIDE_ARRIVED = 96
private const val OFF_WAY = 192
/** Tick fuori strada prima di cercarla di nuovo; tick almeno fra due ricerche. */
private const val OFF_TICKS = 45
private const val SEARCH_GAP = 30
/** Con la strada a metà: quanto vicino alla sua fine si cerca di nuovo (unità del mondo). */
private const val SEARCH_AGAIN = 192
/**
 * Quanti punti guarda una ricerca: la prima (scelto il posto, a gioco fermo) di più, quelle camminando di meno perché il
 * gioco non si fermi (circa un decimo di secondo). Una città intera non ci sta: si va a pezzi.
 */
const val GUIDE_FIRST_BUDGET = 8000
const val GUIDE_BUDGET = 2000

private fun gap(a: Point, x: Int, y: Int) = maxOf(abs(a.x - x), abs(a.y - y))

/** Cerca la strada dall'Avatar al posto di [g] (o fin dove arriva la ricerca), guardando al massimo [budget] punti. */
fun GameTick.guideSearch(g: Guide, budget: Int = GUIDE_BUDGET) {
    g.searched = true
    g.searchedTick = tick
    g.offTicks = 0
    val route = Pathfinder.find(world, AVATAR, ActorAction.WALK, g.x to g.y, GUIDE_ARRIVED / 2, false, budget, nearest = true)
    g.way = route?.points.orEmpty()
    g.complete = route != null && gap(route.end, g.x, g.y) <= GUIDE_ARRIVED / 2
}

/**
 * Un tick della guida: toglie i punti già passati, cerca di nuovo la strada se l'Avatar l'ha lasciata o è arrivato
 * alla fine di un pezzo. True se l'Avatar è arrivato al posto (la guida è finita).
 */
fun GameTick.guideStep(g: Guide): Boolean {
    if (g.map != world.map || avatar == null) return false
    val av = world.get(AVATAR) ?: return false
    if (gap(Point(av.x, av.y, av.z), g.x, g.y) <= GUIDE_ARRIVED) return true
    if (!g.searched) {
        guideSearch(g, GUIDE_FIRST_BUDGET)
        return false
    }
    val me = Point(av.x, av.y, av.z)
    if (g.way.isNotEmpty()) {
        // (Il punto più vicino all'Avatar: quelli prima sono passati.)
        val near = g.way.indices.minBy { gap(g.way[it], me.x, me.y) }
        if (near > 0) g.way = g.way.drop(near)
        if (gap(g.way[0], me.x, me.y) > OFF_WAY) g.offTicks++ else g.offTicks = 0
    }
    val atEnd = g.way.size <= 1 || (!g.complete && g.way.last().let { gap(it, me.x, me.y) } <= SEARCH_AGAIN)
    if ((g.offTicks >= OFF_TICKS || atEnd) && tick - g.searchedTick >= SEARCH_GAP) guideSearch(g)
    return false
}
