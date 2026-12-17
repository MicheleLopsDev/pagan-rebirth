// Porting delle stanze (rooms, inside_house, faces_room, walled, under_roof, wall_facing, is_post) e delle ombre delle
// pareti (Sight, sights, casts_shadow, in_wall, Target, targets, lit_points senza cache, shadow_squares) di
// src/lighting.rs, e del pezzo di position_info di src/map.rs che serve, di PaganRebuild (scareglow23,
// GPL-3.0-or-later, attraverso il fork PaganRebuildIItalian); docs/31.
package io.github.michelelopsdev.paganrebirth.engine.light

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFlag
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeInfo
import io.github.michelelopsdev.paganrebirth.engine.data.TypeFlags
import io.github.michelelopsdev.paganrebirth.engine.render.PaintMarks
import io.github.michelelopsdev.paganrebirth.engine.world.World
import kotlin.math.floor
import kotlin.math.sqrt

/** Una scatola nel mondo: ([x], [y]) l'angolo lontano (come gli oggetti), misure [xd], [yd], [zd] dal basso [z]. */
data class WorldBox(val x: Int, val y: Int, val z: Int, val xd: Int, val yd: Int, val zd: Int) {
    fun overlapsXy(o: WorldBox) = x > o.x - o.xd && x - xd < o.x && y > o.y - o.yd && y - yd < o.y
    fun overlaps(o: WorldBox) = overlapsXy(o) && z + zd > o.z && z < o.z + o.zd

    companion object {
        fun of(it: MapItem, si: ShapeInfo): WorldBox {
            val p = si.footpad(it.flags and ItemFlag.FLIPPED != 0)
            return WorldBox(it.x, it.y, it.z, p.x, p.y, p.z)
        }
    }
}

/**
 * Dove cade un punto della griglia nel mondo, per le ombre: per terra ([Point]), sul lato visto di un muro ([Face]),
 * su un'altra cosa ([Box]), su un pilastro ([Post], con il lato: true +x, false +y, null non si sa).
 */
sealed interface Target {
    data class Point(val x: Int, val y: Int, val z: Int) : Target
    data class Face(val x: Int, val y: Int, val z: Int, val acrossX: Boolean, val at: Int) : Target
    data class Box(val x0: Int, val y0: Int, val x1: Int, val y1: Int, val z: Int) : Target
    data class Post(val x0: Int, val y0: Int, val x1: Int, val y1: Int, val z: Int, val side: Boolean?) : Target
}

/**
 * Quello che sta in mezzo alla luce di una lampada: i quadretti di [CELL] unità intorno a lei coperti da un muro alla
 * sua altezza, con la cima del muro ([tops]); [fromX], [fromY] dove partono le sue linee; [wx0]..[wy1] la scatola di
 * tutti i muri (una linea che ne resta fuori non ne incontra).
 */
class Sight(
    private val x0: Int,
    private val y0: Int,
    private val n: Int,
    private val tops: IntArray,
    val fromX: Int,
    val fromY: Int,
    private val wx0: Int,
    private val wy0: Int,
    private val wx1: Int,
    private val wy1: Int,
) {
    /** C'è un muro più alto di [z] in questo punto? */
    fun wallAt(x: Int, y: Int, z: Int): Boolean {
        val cx = (x - x0).floorDiv(CELL)
        val cy = (y - y0).floorDiv(CELL)
        return cx in 0 until n && cy in 0 until n && tops[cy * n + cx] > z
    }

    /** Il punto [t] è raggiunto dalla luce, senza muri in mezzo? */
    fun sees(t: Target): Boolean {
        val lx = fromX
        val ly = fromY
        val end = if (t is Target.Point) 0f else 12f
        val tx: Int
        val ty: Int
        val tz: Int
        when (t) {
            is Target.Point -> { tx = t.x; ty = t.y; tz = t.z }
            // di un muro si illumina solo il lato visto, dalle luci da quel lato
            is Target.Face -> {
                if ((if (t.acrossX) lx else ly) < t.at) return false
                tx = t.x; ty = t.y; tz = t.z
            }
            is Target.Box -> { tx = lx.coerceIn(t.x0, t.x1); ty = ly.coerceIn(t.y0, t.y1); tz = t.z }
            is Target.Post -> {
                val openX = !wallAt(t.x1 + CELL / 2, (t.y0 + t.y1) / 2, t.z)
                val openY = !wallAt((t.x0 + t.x1) / 2, t.y1 + CELL / 2, t.z)
                val frontX = openX && lx >= t.x1
                val frontY = openY && ly >= t.y1
                val lit = when {
                    t.side == true && openX -> frontX
                    t.side == false && openY -> frontY
                    else -> frontX || frontY
                }
                if (!lit) return false
                tx = lx.coerceIn(t.x0, t.x1); ty = ly.coerceIn(t.y0, t.y1); tz = t.z
            }
        }
        if (maxOf(lx, tx) < wx0 || minOf(lx, tx) > wx1 || maxOf(ly, ty) < wy0 || minOf(ly, ty) > wy1) return true
        val dx = (tx - lx).toFloat()
        val dy = (ty - ly).toFloat()
        val len = sqrt(dx * dx + dy * dy)
        if (len <= end + 1f) return true
        val t1 = (len - end) / len
        val cell = CELL.toFloat()
        val fx = (lx - x0) / cell
        val fy = (ly - y0) / cell
        var cx = floor(fx).toInt()
        var cy = floor(fy).toInt()
        val ux = dx / cell
        val uy = dy / cell
        val sx = if (ux > 0f) 1 else -1
        val sy = if (uy > 0f) 1 else -1
        fun next(f: Float, u: Float, c: Int) = if (u > 0f) (c + 1f - f) / u else if (u < 0f) (c - f) / u else Float.MAX_VALUE
        var nx = next(fx, ux, cx)
        var ny = next(fy, uy, cy)
        val stx = if (ux != 0f) 1f / kotlin.math.abs(ux) else Float.MAX_VALUE
        val sty = if (uy != 0f) 1f / kotlin.math.abs(uy) else Float.MAX_VALUE
        var at = 0f
        while (at < t1) {
            val leave = minOf(nx, ny)
            if (leave > 0f) {
                if (cx < 0 || cy < 0 || cx >= n || cy >= n) return true
                if (tops[cy * n + cx] > tz) return false
            }
            at = leave
            if (nx < ny) { cx += sx; nx += stx } else { cy += sy; ny += sty }
        }
        return true
    }

    companion object {
        /** Il lato di un quadretto, in unità del mondo (un muro è spesso 32). */
        const val CELL = 8
    }
}

/** La mappa vista dai muri: stanze delle case e ombre delle lampade (docs/31). */
class Walls(private val typeFlags: TypeFlags) {

    /** Il risultato di una scatola messa lì: cosa di solido c'è dentro (una), il fondo del tetto più basso sopra. */
    private class Probe(val blocker: MapItem?, val roofZ: Int?)

    /** Come `position_info` del riferimento: con [selfStart] le cose che già toccano la scatola non contano come ostacolo. */
    private fun probe(world: World, target: WorldBox, skip: MapItem?, selfStart: Boolean = false): Probe {
        var blocker: MapItem? = null
        var roofZ: Int? = null
        for (o in world.itemsTouching(target.x - target.xd - 1, target.y - target.yd - 1, target.x + 1, target.y + 1)) {
            if (o == skip) continue
            val si = typeFlags[o.shape]
            val solid = si.has(ShapeFlag.SOLID)
            if (!solid && !si.has(ShapeFlag.LAND) && !si.has(ShapeFlag.ROOF)) continue
            val ib = WorldBox.of(o, si)
            if (solid && !selfStart && target.overlaps(ib) && blocker == null) blocker = o
            if (target.overlapsXy(ib) && si.has(ShapeFlag.ROOF) && ib.z >= target.z + target.zd && (roofZ == null || ib.z < roofZ)) roofZ = ib.z
        }
        return Probe(blocker, roofZ)
    }

    /** Un muro (solido, alto, sottile in x o in y e lungo nell'altro): il lato visto, verso +x (1, 0) o +y (0, 1). */
    fun wallFacing(it: MapItem): Pair<Int, Int>? {
        val si = typeFlags[it.shape]
        val p = si.footpad(it.flags and ItemFlag.FLIPPED != 0)
        if (!si.has(ShapeFlag.SOLID) || si.has(ShapeFlag.ROOF) || p.z < 32 || minOf(p.x, p.y) > 32 || maxOf(p.x, p.y) <= 32) return null
        return if (p.x <= 32) 1 to 0 else 0 to 1
    }

    /** Un pilastro o la pietra d'angolo dei muri: solido, alto, piccolo di traverso (non un candelabro o una lampada). */
    fun isPost(it: MapItem): Boolean {
        if (LightFinder.lightOf(it.shape, it.frame) != null) return false
        val si = typeFlags[it.shape]
        val p = si.footpad(it.flags and ItemFlag.FLIPPED != 0)
        return si.has(ShapeFlag.SOLID) && !si.has(ShapeFlag.ROOF) && p.z >= 32 && p.x <= 32 && p.y <= 32
    }

    private fun blockedByWall(p: Probe) = p.blocker?.let { wallFacing(it) != null || isPost(it) } == true

    /** C'è un tetto sopra il mezzo della cosa (come la prova che nasconde i tetti quando l'Avatar ci sta sotto)? */
    fun underRoof(world: World, it: MapItem): Boolean {
        val b = WorldBox.of(it, typeFlags[it.shape])
        val probe = WorldBox(b.x - b.xd / 2 + 16, b.y - b.yd / 2 + 16, it.z, 32, 32, 16)
        return probe(world, probe, it, selfStart = true).roofZ != null
    }

    // ---- Le stanze delle case ----

    /** Per posto nella scena: dove stava la cosa quando si è guardato, e se è in una casa. */
    private val roomsSeen = HashMap<Int, Pair<Long, Boolean>>()
    private var roomsMap = -1

    /**
     * Per le cose disegnate (per id del pixel, come [PaintMarks]): sta in una stanza sotto un tetto ([IN_HOUSE]) o fuori
     * ([OUTSIDE])? Le risposte restano finché la cosa sta lì; ogni immagine guarda la mappa al massimo [ROOM_PROBES]
     * volte, le altre cose restano non note (0) per qualche immagine.
     */
    fun rooms(marks: PaintMarks, world: World): ByteArray {
        if (roomsMap != world.map) {
            roomsSeen.clear()
            roomsMap = world.map
        }
        val out = ByteArray(marks.items.size + 1)
        val probes = IntArray(1)
        marks.items.forEachIndexed { n, e ->
            val it = e.item
            val at = (it.x.toLong() shl 40) xor (it.y.toLong() shl 20) xor it.z.toLong()
            val inside = roomsSeen[e.index]?.takeIf { it.first == at }?.second
                ?: if (probes[0] < ROOM_PROBES) insideHouse(world, it, probes).also { roomsSeen[e.index] = at to it } else null
            out[n + 1] = when (inside) {
                true -> IN_HOUSE
                false -> OUTSIDE
                null -> 0
            }
        }
        return out
    }

    /** Una cosa è dentro una casa? Di un muro o di un pilastro conta il lato che si vede, il resto se è sotto un tetto. */
    private fun insideHouse(world: World, it: MapItem, probes: IntArray): Boolean {
        wallFacing(it)?.let { facing -> return facesRoom(world, it, facing, probes) }
        if (isPost(it)) {
            val open = listOf(1 to 0, 0 to 1).filter { side -> !walled(world, it, side.first, probes) }
            return if (open.isEmpty()) { probes[0]++; underRoof(world, it) } else open.all { side -> facesRoom(world, it, side, probes) }
        }
        probes[0]++
        return underRoof(world, it)
    }

    /** Un muro o un pilastro continua subito accanto a questo lato del pilastro (quel lato non si vede)? */
    private fun walled(world: World, it: MapItem, dx: Int, probes: IntArray): Boolean {
        val b = WorldBox.of(it, typeFlags[it.shape])
        val probe = if (dx != 0) WorldBox(b.x + 8, b.y - 4, it.z + 8, 8, maxOf(b.yd - 8, 1), 24)
        else WorldBox(b.x - 4, b.y + 8, it.z + 8, maxOf(b.xd - 8, 1), 8, 24)
        probes[0]++
        return blockedByWall(probe(world, probe, it))
    }

    /**
     * Il lato visto di un muro dà su una stanza? Da appena davanti, dritto fuori e ai due lati lungo il muro sotto il
     * tetto: una stanza se ogni strada incontra un altro muro prima che il tetto finisca (un portico è aperto da un lato).
     */
    private fun facesRoom(world: World, it: MapItem, facing: Pair<Int, Int>, probes: IntArray): Boolean {
        val (dx, dy) = facing
        val b = WorldBox.of(it, typeFlags[it.shape])
        val mx = b.x - b.xd / 2 + dx * (b.xd / 2 + 64)
        val my = b.y - b.yd / 2 + dy * (b.yd / 2 + 64)
        fun closed(wx: Int, wy: Int): Boolean {
            var open = 0
            for (k in 0 until STEPS) {
                val cx = mx + wx * k * STEP
                val cy = my + wy * k * STEP
                val hx = if (wx != 0) 16 else 48
                val hy = if (wx != 0) 48 else 16
                val probe = WorldBox(cx + hx, cy + hy, it.z + 8, 2 * hx, 2 * hy, 24)
                probes[0]++
                val pi = probe(world, probe, it)
                if (pi.roofZ == null) {
                    open++
                    if (open >= 5) return false
                } else open = 0
                if (k >= 2 && blockedByWall(pi)) return true
            }
            return true
        }
        return closed(dx, dy) && closed(dy, dx) && closed(-dy, -dx)
    }

    // ---- Le ombre delle pareti ----

    /**
     * Una cosa fa ombra a una luce all'altezza [z]: un muro o un pilastro che sta a quell'altezza? La sua scatola.
     * (Le figure non sono mai muri né pilastri: non serve escluderle a parte come fa il riferimento.)
     */
    private fun castsShadow(it: MapItem, z: Int): WorldBox? {
        if (LightFinder.lightOf(it.shape, it.frame) != null) return null
        val b = WorldBox.of(it, typeFlags[it.shape])
        val wall = wallFacing(it) != null || isPost(it)
        return if (wall && it.z <= z && it.z + b.zd > z) b else null
    }

    /** Un pilastro fa ombra solo se un muro lo tocca (l'angolo di una casa), non da solo (il palo di un lampione). */
    private fun inWall(post: WorldBox, walls: List<WorldBox>) = walls.any { w ->
        w.x + 8 > post.x - post.xd && w.x - w.xd < post.x + 8 && w.y + 8 > post.y - post.yd && w.y - w.yd < post.y + 8
    }

    /** I muri intorno a una luce (null: nessuno, o una luce piatta come la lava). */
    fun sight(world: World, l: Light): Sight? {
        if (l.soft) return null
        val reach = ((4f * l.radius).toInt() + 64 + 63) / 64 * 64
        val n = 2 * reach / Sight.CELL + 2
        val x0 = (l.wx - reach).floorDiv(Sight.CELL) * Sight.CELL
        val y0 = (l.wy - reach).floorDiv(Sight.CELL) * Sight.CELL
        val tops = IntArray(n * n) { Int.MIN_VALUE }
        var any = false
        var ax0 = Int.MAX_VALUE; var ay0 = Int.MAX_VALUE; var ax1 = Int.MIN_VALUE; var ay1 = Int.MIN_VALUE
        val walls = ArrayList<WorldBox>()
        val posts = ArrayList<WorldBox>()
        for (it in world.itemsAt(l.wx, l.wy, reach + 128)) {
            val b = castsShadow(it, l.z) ?: continue
            if (wallFacing(it) != null) walls += b else posts += b
        }
        posts.retainAll { inWall(it, walls) }
        for (b in walls + posts) {
            fun first(lo: Int) = (lo - Sight.CELL / 2).floorDiv(Sight.CELL) + 1
            fun last(hi: Int) = (hi - Sight.CELL / 2).floorDiv(Sight.CELL)
            val cx0 = maxOf(first(b.x - b.xd - x0), 0)
            val cx1 = minOf(last(b.x - x0), n - 1)
            val cy0 = maxOf(first(b.y - b.yd - y0), 0)
            val cy1 = minOf(last(b.y - y0), n - 1)
            for (cy in cy0..cy1) for (cx in cx0..cx1) {
                ax0 = minOf(ax0, x0 + cx * Sight.CELL); ay0 = minOf(ay0, y0 + cy * Sight.CELL)
                ax1 = maxOf(ax1, x0 + (cx + 1) * Sight.CELL); ay1 = maxOf(ay1, y0 + (cy + 1) * Sight.CELL)
                val k = cy * n + cx
                tops[k] = maxOf(tops[k], b.z + b.zd)
                any = true
            }
        }
        if (!any) return null
        // Una lampada a muro: le sue linee partono un po' staccate dal muro, dal lato dove è appesa.
        fun wallAt(x: Int, y: Int): Boolean {
            val cx = (x - x0).floorDiv(Sight.CELL)
            val cy = (y - y0).floorDiv(Sight.CELL)
            return cx in 0 until n && cy in 0 until n && tops[cy * n + cx] > l.z
        }
        var fromX = l.wx
        var fromY = l.wy
        l.thin?.let { acrossX ->
            for (d in intArrayOf(-1, 1)) {
                val hit = (8..24 step 8).any { k -> if (acrossX) wallAt(l.wx + d * k, l.wy) else wallAt(l.wx, l.wy + d * k) }
                if (hit) {
                    if (acrossX) fromX = l.wx - d * 24 else fromY = l.wy - d * 24
                    break
                }
            }
        }
        return Sight(x0, y0, n, tops, fromX, fromY, ax0, ay0, ax1, ay1)
    }

    /**
     * Dove cade nel mondo ogni punto della griglia (ogni [cell] pixel; il pixel x è a x + [dx] nella griglia) che una luce
     * con muri raggiunge ([wanted]); [toWorldX]/[toWorldY] portano un pixel della vista a un'altezza nel mondo.
     */
    fun targets(
        marks: PaintMarks, w: Int, h: Int, cell: Int, dx: Int, dy: Int, wanted: BooleanArray,
        toWorld: (Int, Int, Int) -> Pair<Int, Int>,
    ): Array<Target?> {
        val tw = (w + dx) / cell + 2
        val th = (h + dy) / cell + 2
        val out = arrayOfNulls<Target>(tw * th)
        val ids = marks.ids
        for (gy in 0 until th) for (gx in 0 until tw) {
            val sx = gx * cell - dx
            val sy = gy * cell - dy
            if (sx < 0 || sy < 0 || sx >= w || sy >= h || !wanted[gy * tw + gx]) continue
            val id = ids.getOrNull(sy * w + sx) ?: 0
            val it = marks.items.getOrNull(id - 1)?.item ?: continue
            val si = typeFlags[it.shape]
            val b = WorldBox.of(it, si)
            val facing = wallFacing(it)
            out[gy * tw + gx] = when {
                facing?.first == 1 -> {
                    val (x0, _) = toWorld(sx, sy, 0)
                    val (_, y) = toWorld(sx, sy, (it.x - x0) / 4)
                    Target.Face(it.x, y, it.z, true, it.x)
                }
                facing != null -> {
                    val (_, y0) = toWorld(sx, sy, 0)
                    val (x, _) = toWorld(sx, sy, (it.y - y0) / 4)
                    Target.Face(x, it.y, it.z, false, it.y)
                }
                isPost(it) -> {
                    val (x, y) = toWorld(sx, sy, 0)
                    val side = (x - y).compareTo(b.x - b.y).let { if (it < 0) false else if (it > 0) true else null }
                    Target.Post(b.x - b.xd, b.y - b.yd, b.x, b.y, it.z, side)
                }
                si.has(ShapeFlag.LAND) -> {
                    val (x, y) = toWorld(sx, sy, it.z + b.zd)
                    Target.Point(x, y, it.z + b.zd)
                }
                else -> Target.Box(b.x - b.xd, b.y - b.yd, b.x, b.y, it.z)
            }
        }
        return out
    }

    companion object {
        const val IN_HOUSE: Byte = 2
        const val OUTSIDE: Byte = 1
        const val ROOM_PROBES = 150
        private const val STEP = 32
        private const val STEPS = 40
    }
}
