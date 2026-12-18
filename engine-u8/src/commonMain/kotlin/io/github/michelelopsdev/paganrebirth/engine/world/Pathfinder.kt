// Porting di crates/u8engine/src/path.rs: la ricerca della strada come camminano davvero i personaggi.
package io.github.michelelopsdev.paganrebirth.engine.world

import io.github.michelelopsdev.paganrebirth.engine.data.AnimFrame
import kotlin.math.abs
import kotlin.math.sqrt

/** Un passo di una strada: l'azione verso [dir], [frames] suoi fotogrammi (0: il passo intero). */
data class PathStep(val dir: Int, val frames: Int)

/** I passi, e dove finiscono; [points]: dove finisce ognuno (per l'Avatar mandato col clic, docs/48). */
data class Route(val steps: List<PathStep>, val end: Point, val points: List<Point> = emptyList())

/**
 * La ricerca della strada (il Pathfinder di ScummVM): A* sui passi interi e a metà dell'azione di camminata (in
 * combattimento l'avanzata) nelle 8 direzioni, ogni passo provato fotogramma per fotogramma contro il mondo, salendo e
 * scendendo come camminando, un piede dopo l'altro. Così una strada è una lista di passi che chi cammina fa esattamente.
 * Gli altri personaggi non contano, se non con `actors` (quando si rifà la strada intorno a uno che è in mezzo).
 */
object Pathfinder {
    /** Al massimo tante posizioni allargate (ScummVM: 200). */
    const val MAX_EXPANDED = 300

    private const val SQRT_2 = 1.4142135f

    private class Node(val at: Point, val first: Boolean, val dir: Int?, val cost: Int, val parent: Int, val frames: Int)

    /** La distanza con le sole 8 direzioni (il costo stimato di ScummVM), in Float come il fork. */
    private fun octile(ax: Int, ay: Int, bx: Int, by: Int): Int {
        val x = abs(ax - bx).toFloat()
        val y = abs(ay - by).toFloat()
        return (abs(x - y) + minOf(x, y) * SQRT_2).toInt()
    }

    /** I posti già raggiunti (entro 8 unità), divisi in caselle da 8. */
    private class Visited {
        private val cells = HashMap<Long, MutableList<Point>>()

        private fun key(cx: Int, cy: Int) = (cx.toLong() shl 32) or (cy.toLong() and 0xFFFFFFFFL)

        fun has(p: Point): Boolean {
            val cx = p.x shr 3
            val cy = p.y shr 3
            for (i in -1..1) for (j in -1..1) {
                val v = cells[key(cx + i, cy + j)] ?: continue
                if (v.any { q ->
                        val dx = q.x - p.x
                        val dy = q.y - p.y
                        val dz = q.z - p.z
                        dx * dx + dy * dy + dz * dz < 64
                    }
                ) return true
            }
            return false
        }

        fun add(p: Point) {
            cells.getOrPut(key(p.x shr 3, p.y shr 3)) { mutableListOf() } += p
        }
    }

    /** Una coda a priorità minima di (costo, indice), come la BinaryHeap di Reverse del fork. */
    private class Open {
        private var heap = LongArray(64)
        private var size = 0

        fun push(total: Int, index: Int) {
            if (size == heap.size) heap = heap.copyOf(size * 2)
            var i = size++
            heap[i] = (total.toLong() shl 32) or index.toLong()
            while (i > 0) {
                val parent = (i - 1) / 2
                if (heap[parent] <= heap[i]) break
                heap[parent] = heap[i].also { heap[i] = heap[parent] }
                i = parent
            }
        }

        /** L'indice con il costo più basso (a parità, il primo aggiunto); null se è vuota. */
        fun pop(): Int? {
            if (size == 0) return null
            val top = heap[0]
            heap[0] = heap[--size]
            var i = 0
            while (true) {
                val l = 2 * i + 1
                val r = l + 1
                var m = i
                if (l < size && heap[l] < heap[m]) m = l
                if (r < size && heap[r] < heap[m]) m = r
                if (m == i) break
                heap[m] = heap[i].also { heap[i] = heap[m] }
                i = m
            }
            return (top and 0xFFFFFFFFL).toInt()
        }
    }

    /**
     * I passi di [action] che portano [id] entro [reach] (in x e in y) da [goal]; null se non ci si arriva (o non entro
     * la ricerca), come il Pathfinder di ScummVM: niente camminate a metà strada. Nel DOS Jenna, chiamata quando si
     * colpisce Orlok dietro il banco, grida e resta dov'è. [budget] quanti punti guarda al massimo; con [nearest] (la
     * guida sulla mappa, docs/54), se non ci arriva, la strada fino al punto trovato più vicino a [goal].
     */
    fun find(world: World, id: Int, action: Int, goal: Pair<Int, Int>, reach: Int, actors: Boolean, budget: Int = MAX_EXPANDED, nearest: Boolean = false): Route? {
        val it = world.get(id) ?: return null
        val anim = world.shapes.anim(it.shape, action) ?: return null
        fun reached(p: Point) = maxOf(abs(p.x - goal.first), abs(p.y - goal.second)) <= reach
        val last = world.lastAnim(id)
        val start = Node(Point(it.x, it.y, it.z), world.firstStep(id), null, 0, 0, 0)
        val nodes = mutableListOf(start)
        val open = Open()
        open.push(0, 0)
        val visited = Visited()
        visited.add(start.at)
        var found: Int? = null
        var best = 0 to octile(start.at.x, start.at.y, goal.first, goal.second)
        var expanded = 0
        while (true) {
            val n = open.pop() ?: break
            val node = nodes[n]
            if (reached(node.at)) {
                found = n
                break
            }
            if (nearest) octile(node.at.x, node.at.y, goal.first, goal.second).let { if (it < best.second) best = n to it }
            expanded++
            if (expanded > budget) break
            for ((dir, unit) in Geom.DIRS.withIndex()) {
                val frames = anim.frames.getOrNull(dir) ?: continue
                // (Dopo il primo passo l'ultima azione è sempre questa.)
                val ks = ActorState.animRange(anim.flags, frames.size, node.first, node.dir != null || last == action)
                // (Un fotogramma staccato da terra sale o scende di quanto dice.)
                fun air(k: Int) = if (!frames[k].has(AnimFrame.ON_GROUND)) frames[k].dz else 0
                fun fwd(k: Int) = 4 * frames[k].ddir
                fun step(p: Point, k: Int) = Point(p.x + unit.first * fwd(k), p.y + unit.second * fwd(k), p.z + air(k))
                // Un posto dove questo passo arriverebbe (senza ostacoli) già raggiunto.
                if (visited.has(ks.fold(node.at, ::step))) continue
                var at = node.at
                var blocked = false
                var closest = Triple(octile(at.x, at.y, goal.first, goal.second), 0, at)
                for ((taken, k) in ks.withIndex()) {
                    val q = world.frameStep(id, at, frames[k], dir, actors)
                    if (q == null) {
                        blocked = true
                        break
                    }
                    at = q
                    val d = octile(at.x, at.y, goal.first, goal.second)
                    if (d < closest.first) closest = Triple(d, taken + 1, at)
                }
                fun add(to: Point, first: Boolean, frameCount: Int) {
                    val dx = (to.x - node.at.x).toFloat()
                    val dy = (to.y - node.at.y).toFloat()
                    val dz = (to.z - node.at.z).toFloat()
                    val turn = node.dir?.let { d -> minOf((d - dir).mod(8), (dir - d).mod(8)) } ?: 0
                    val cost = node.cost + sqrt(dx * dx + dy * dy + dz * dz).toInt() + 64 * turn
                    val left = octile(to.x, to.y, goal.first, goal.second)
                    val total = if (reached(to)) 0 else 2 * cost + 3 * left
                    nodes += Node(to, first, dir, cost, n, frameCount)
                    open.push(total, nodes.size - 1)
                }
                if (!blocked && !visited.has(at)) add(at, node.first xor (anim.flags and ActorState.TWO_STEP != 0), 0)
                visited.add(at)
                // Un pezzo di passo: dove arriva più vicino, se è prima della fine (o il passo è bloccato).
                if (closest.second != 0 && (closest.second != ks.size || blocked) && !visited.has(closest.third)) {
                    add(closest.third, node.first, closest.second)
                    visited.add(closest.third)
                }
            }
        }
        var n = found ?: best.first.takeIf { nearest && it != 0 } ?: return null
        val end = nodes[n].at
        val steps = mutableListOf<PathStep>()
        val points = mutableListOf<Point>()
        while (n != 0) {
            steps += PathStep(nodes[n].dir ?: return null, nodes[n].frames)
            points += nodes[n].at
            n = nodes[n].parent
        }
        steps.reverse()
        points.reverse()
        return if (steps.isEmpty()) null else Route(steps, end, points)
    }
}
