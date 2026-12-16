// Porting di crates/u8engine/src/npc.rs: camminare fino a un posto.
package io.github.michelelopsdev.paganrebirth.engine.world

import io.github.michelelopsdev.paganrebirth.engine.data.ActorAction
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFlag
import kotlin.math.abs

/**
 * Una camminata. Quelle degli script (`pathfindToItem`, `pathfindToPoint`) vanno come il pathfinder dell'originale
 * (PATHFIND.C, il modo "DOS"): un passo alla volta, verso la meta o la prossima direzione libera, seguendo il muro una
 * volta deviato. Le altre (il gironzolare, più avanti) fanno la strada di [Pathfinder] un passo alla volta, come il
 * PathfinderProcess di ScummVM. In tutti e due i casi è l'animazione che muove chi cammina, e chi aspetta sa se è
 * arrivato.
 */
class Walk private constructor(
    val pid: Int,
    val actor: Int,
    private var to: Point,
    private val range: Int,
    private val dos: Dos?,
) {
    private var route: List<PathStep>? = null
    private var next = 0

    /** Da che parte cammina. */
    var dir = 0
        private set
    private var ticks = 0
    private var replans = 0

    /** Le azioni fallite di chi cammina quando ha cominciato l'ultimo passo (una in più: quel passo è fallito). */
    private var fails = 0

    /** Il pathfinder dell'originale (PATHFIND.C) per una camminata chiesta da uno script. */
    private class Dos(
        /** Verso una cosa: quale, e se è solida (allora finisce urtandola, seguendola se si muove; se no, o verso un punto, quando un passo arriva entro [NEAR]). */
        val target: Int?,
        val solid: Boolean,
        /** Il più vicino che è stato (la distanza maggiore in x o y), le ultime due direzioni, se segue un muro e da che parte. */
        var best: Int,
        var last: Int = 8,
        var before: Int = 8,
        var sweeping: Boolean = false,
        var left: Boolean = false,
        /** Il passo che arriva è partito. */
        var arrived: Boolean = false,
        /** I passi fatti, e al massimo quanti (un combattente verso la sua preda: 12; nessun limite per uno script). */
        var steps: Int = 0,
        var max: Int? = null,
    )

    /** Al massimo [n] passi (se ne servono di più fallisce). */
    fun capped(n: Int): Walk {
        dos?.max = n
        return this
    }

    private fun reach() = maxOf(range, 0) + SLACK

    /** Un tick. true = arrivato, false = ha rinunciato, null = cammina ancora. */
    fun step(world: World): Boolean? {
        if (dos != null) return stepDos(world, dos)
        ticks++
        if (world.isActing(actor)) return null // (a metà passo)
        val it = world.get(actor) ?: return null
        if (maxOf(abs(it.x - to.x), abs(it.y - to.y)) <= reach()) {
            stand(world)
            return true
        }
        if (ticks > MAX_TICKS) {
            stand(world)
            return false
        }
        val act = action(world, actor)
        if (route != null && world.fails(actor) != fails) {
            // L'ultimo passo ha urtato qualcosa per strada (ANIMPRIM.C lo fa fallire): si rifà la strada.
            replan(world)?.let { return it }
        }
        if (route == null) {
            // Dopo un passo che non andava, si conta anche la gente.
            val r = Pathfinder.find(world, actor, act, to.x to to.y, reach(), replans > 0)
            if (r == null) {
                stand(world)
                return false // (nessuna strada: anche ScummVM non cammina a metà)
            }
            route = r.steps
            next = 0
        }
        val s = route?.getOrNull(next) ?: return replan(world) // (passi finiti ma non è arrivato: di nuovo)
        if (world.walkFits(actor, act, s.dir, s.frames) != null) {
            dir = s.dir
            fails = world.fails(actor)
            world.playPart(actor, act, s.dir, s.frames)
            next++
            return null
        }
        return replan(world)
    }

    /**
     * Un passo di una camminata di uno script (process di PATHFIND.C): niente se chi cammina è fuori dall'area attiva o
     * sta facendo qualcosa; finita quando parte il passo che arriva, o se è in piedi proprio sul posto della meta (alla
     * sua altezza; se no fallisce); se no il passo dopo ([nextWay]), e fallisce se nessuna direzione va o i passi sono
     * finiti. Prima di ogni passo si gira (se di più di una direzione, o prima del passo che arriva in ogni caso); alla
     * fine si gira verso la meta e sta in piedi (end di PATHFIND.C).
     */
    private fun stepDos(world: World, d: Dos): Boolean? {
        if (!world.isFast(actor) || world.isActing(actor)) return null
        val it = world.get(actor) ?: return null
        if (d.solid) d.target?.let { world.get(it) }?.let { to = Point(it.x, it.y, it.z) }
        var done: Boolean? = when {
            d.arrived -> true
            it.x == to.x && it.y == to.y -> it.z == to.z
            else -> null
        }
        if (done == null) {
            val way = nextWay(world, d)
            done = when {
                way == null -> false
                !d.arrived && d.max == d.steps -> false
                else -> {
                    dir = way
                    d.before = d.last
                    d.last = way
                    d.steps++
                    turnTo(world, actor, way, d.arrived)
                    world.queue(actor, action(world, actor), way, 0)
                    null
                }
            }
        }
        if (done != null) {
            val at = d.target?.let { world.get(it) }?.let { Point(it.x, it.y, it.z) } ?: to
            dir = Geom.dirTowards(at.x - it.x, at.y - it.y)
            if (!turnTo(world, actor, dir, true)) world.queue(actor, standOf(world, actor), 8, 0)
        }
        return done
    }

    /**
     * Da che parte va il prossimo passo (getLegalDir di PATHFIND.C): più vicino che mai alla meta, se la sua direzione
     * è libera smette di seguire il muro; poi le direzioni in ordine (da quella della meta, o girando dall'ultimo passo
     * mentre segue un muro) finché una va. Un passo che urterebbe una meta solida, o arriverebbe entro [NEAR] dalla
     * meta, è l'ultimo. Deviato, comincia a seguire il muro da quella parte. Null: nessuna direzione va.
     */
    private fun nextWay(world: World, d: Dos): Int? {
        val act = action(world, actor)
        val it = world.get(actor) ?: return null
        val goal = Geom.dirTowards(to.x - it.x, to.y - it.y)
        val far = chess(it.x, it.y, to.x, to.y)
        if (far < d.best) {
            d.best = far
            if (world.walkFits(actor, act, goal, 0) != null) d.sweeping = false
        }
        fun turn(base: Int, by: Int) = (base + by).mod(8)
        val side = if (d.left) -1 else 1
        val ways = if (d.sweeping) (0 until 8).map { i -> turn(d.last, 4 + side * (i + 1)) } else TURNS.map { turn(goal, it) }
        val first = if (d.sweeping && d.last != d.before) 1 else 0
        for ((i, way) in ways.withIndex()) {
            if (i < first) continue
            val landed = world.walkFits(actor, act, way, 0)
            val target = d.target
            val there = if (d.solid && target != null) {
                world.walkMeets(actor, act, way, target)
            } else {
                landed != null && chess(landed.x, landed.y, to.x, to.y) <= NEAR
            }
            if (there) {
                d.arrived = true
                return way
            }
            if (landed != null) {
                if (way != goal && !d.sweeping) {
                    d.sweeping = true
                    d.left = i % 2 == 1
                }
                return way
            }
        }
        return null
    }

    /** Rifà la strada al prossimo tick (contando la gente), o rinuncia dopo [REPLANS] volte: false. */
    private fun replan(world: World): Boolean? {
        if (replans >= REPLANS) {
            stand(world)
            return false
        }
        replans++
        route = null
        return null
    }

    /**
     * Di nuovo in piedi, girato da dove andava, per una camminata interrotta (il suo script fermato, il gironzolare
     * finito). La camminata resta la sua ultima azione (un pathfinder ucciso non fa la posa in piedi): Corinth,
     * interrotto dall'arrivo di Beren, dice "That person is a thief!" come nel DOS.
     */
    fun stand(world: World) {
        val it = world.get(actor) ?: return
        val f = world.animFrame(it.shape, ActorAction.STAND, dir, 0) ?: return
        world.set(actor, it.copy(frame = f.first, flags = if (f.second) it.flags or FLIPPED else it.flags and FLIPPED.inv()))
    }

    companion object {
        /** Le strade rifatte prima di rinunciare (un passo che non va: qualcuno in mezzo). */
        const val REPLANS = 3

        /** Si rinuncia comunque dopo tanto. */
        const val MAX_TICKS = 30 * 60

        /** Il margine d'arrivo per le due impronte. */
        const val SLACK = 48

        /** Un passo che arriva così vicino a un punto (o a una cosa non solida) è arrivato. */
        const val NEAR = 64

        /** Le direzioni provate, da quella della meta: una, due, tre di lato da ogni parte, poi dietro. */
        private val TURNS = listOf(0, -1, 1, -2, 2, -3, 3, -4)

        private const val FLIPPED = 0x0020

        /** Una camminata con la strada del [Pathfinder], entro [range] (più il margine) da [to]. */
        fun route(pid: Int, actor: Int, to: Point, range: Int) = Walk(pid, actor, to, range, null)

        /** La camminata di uno script verso [target] (in [to]) o verso il punto [to], come quella dell'originale. */
        fun script(world: World, pid: Int, actor: Int, to: Point, target: Int?): Walk {
            val solid = target?.let { world.get(it) }?.let { t ->
                val tf = world.shapes.typeFlags[t.shape]
                tf.has(ShapeFlag.SOLID) && tf.dims().z > 0
            } == true
            val best = world.get(actor)?.let { chess(it.x, it.y, to.x, to.y) } ?: Int.MAX_VALUE
            return Walk(pid, actor, to, 0, Dos(target, solid, best))
        }

        /** Camminare, o in combattimento avanzare. */
        private fun action(world: World, id: Int): Int {
            val shape = world.get(id)?.shape ?: 0
            return if (world.inCombat(id) && world.shapes.anim(shape, ActorAction.ADVANCE) != null) ActorAction.ADVANCE else ActorAction.WALK
        }

        /** La posa in piedi con cui [id] si gira e finisce una camminata: combattendo, quella di guardia. */
        private fun standOf(world: World, id: Int) = if (world.inCombat(id)) ActorAction.COMBAT_STAND else ActorAction.STAND

        /**
         * Gira [id] verso [to] (turnToFace di ANIM.C), in coda a quello che fa: di più di una direzione (o con [force],
         * di qualsiasi), uno sguardo a sinistra o a destra (combattendo la posa di guardia) per ogni direzione passata,
         * poi in piedi verso [to], dopo un passo di camminata se correva; con [force] e già girato, in piedi se non lo era.
         * True se ha messo in coda qualcosa.
         */
        fun turnTo(world: World, id: Int, to: Int, force: Boolean): Boolean {
            val dir = world.facing(id) ?: to
            val stand = standOf(world, id)
            val last = world.lastAnim(id)
            if (to != dir && (force || (to != (dir + 7) % 8 && to != (dir + 1) % 8))) {
                val clockwise = (1..4).any { k -> (dir + k) % 8 == to }
                val n = if (clockwise) (to + 8 - dir) % 8 else (dir + 8 - to) % 8
                if (last == ActorAction.RUN || last == ActorAction.RUNNING_JUMP) world.queue(id, ActorAction.WALK, dir, 0)
                val look = when {
                    world.inCombat(id) -> stand
                    clockwise -> ActorAction.LOOK_RIGHT
                    else -> ActorAction.LOOK_LEFT
                }
                for (k in 0 until n) world.queue(id, look, if (clockwise) (dir + k) % 8 else (dir + 8 - k) % 8, 0)
                world.queue(id, stand, to, 0)
                return true
            }
            if (force && last != stand) {
                world.queue(id, stand, dir, 0)
                return true
            }
            return false
        }

        /** La maggiore delle due distanze (DIST.C). */
        private fun chess(ax: Int, ay: Int, bx: Int, by: Int) = maxOf(abs(ax - bx), abs(ay - by))
    }
}
