// Porting di light_of, core_of, lights, covered, storey_floor, is_lava e glows di src/lighting.rs di PaganRebuild
// (scareglow23, GPL-3.0-or-later, attraverso il fork PaganRebuildIItalian); docs/31.
package io.github.michelelopsdev.paganrebirth.engine.light

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFlag
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeInfo
import io.github.michelelopsdev.paganrebirth.engine.data.TypeFlags
import io.github.michelelopsdev.paganrebirth.engine.render.Projection
import io.github.michelelopsdev.paganrebirth.engine.render.SceneItem
import io.github.michelelopsdev.paganrebirth.engine.render.ScreenRect
import io.github.michelelopsdev.paganrebirth.engine.world.World
import kotlin.math.sin

/**
 * Una luce sullo schermo (pixel della vista): [radius] verso i lati, metà in su e in giù (il terreno si vede di
 * sbieco); [rgb] colore e forza; [z] altezza del suo mezzo e [top] della sua cima nel mondo; ([wx], [wy]) il suo
 * mezzo nel mondo; [thin] una cosa piatta (lampada a muro) sottile in x (true) o in y; [soft] una luce piatta (lava,
 * campo di fuoco) che sfuma con l'altezza; [floor] l'altezza del pavimento del piano su cui sta (`Int.MIN_VALUE`:
 * nessuno).
 */
data class Light(
    val x: Float,
    val y: Float,
    val radius: Float,
    val rgb: FloatArray,
    val z: Int,
    val top: Int,
    val wx: Int,
    val wy: Int,
    val thin: Boolean?,
    val soft: Boolean,
    val floor: Int,
)

/** Che luce dà una cosa: raggio, colore, se tremola. */
data class LightKind(val radius: Float, val rgb: FloatArray, val flickers: Boolean)

/** Le luci della vista: lampade, fuochi, candele, lava, magie di fuoco; con quello che resta da un'immagine all'altra. */
class LightFinder(private val typeFlags: TypeFlags) {
    /** Per posto nella scena: (coperta, tick della risposta, la cosa com'era). */
    private val coveredSeen = HashMap<Int, Triple<Boolean, Int, MapItem>>()
    private var coveredMap = -1

    /**
     * Le luci in [near] (le cose della scena vicino alla vista [view]) come stanno per essere disegnate; [world] serve
     * a sapere se una luce è coperta da un pavimento o sta a un piano di sopra. Con la vista girata (docs/32)
     * [turned] dà dove cade sullo schermo un punto del mondo.
     */
    fun lights(near: List<SceneItem>, view: ScreenRect, world: World, tick: Int, turned: ((Int, Int, Int) -> Pair<Int, Int>)? = null): List<Light> {
        if (coveredMap != world.map) {
            coveredSeen.clear()
            coveredMap = world.map
        }
        val w = view.width.toFloat()
        val h = view.height.toFloat()
        val t = tick.toFloat()
        fun onScreen(x: Float, y: Float, r: Float) = x >= -r && x <= w + r && y >= -r && y <= h + r
        fun screen(x: Int, y: Int, z: Int) = turned?.invoke(x, y, z)?.let { (sx, sy) -> sx.toFloat() to sy.toFloat() }
            ?: ((Projection.screenX(x, y) - view.x).toFloat() to (Projection.screenY(x, y, z) - view.y).toFloat())
        val out = ArrayList<Light>()
        for (e in near) {
            if (e.gone) continue
            val it = e.item
            val kind = lightOf(it.shape, it.frame) ?: continue
            val si = typeFlags[it.shape]
            val pad = si.footpad(it.flags and ItemFlag.FLIPPED != 0)
            val xd = pad.x
            val yd = pad.y
            val zd = pad.z
            val soft = zd <= 8
            val radius = if (soft) kind.radius * FURTHER * SOFT_REACH else kind.radius * FURTHER
            val rgb = if (soft) FloatArray(3) { kind.rgb[it] * SOFT_STRENGTH } else kind.rgb
            val mid = if (kind.flickers) minOf(zd / 2, 16) else zd / 2
            val (sx, sy) = screen(it.x - xd / 2, it.y - yd / 2, it.z + mid)
            val post = it.shape == 690 || it.shape == 691
            val ground = maxOf(it.z - POST, 0)
            val (gx, gy) = screen(it.x - xd / 2, it.y - yd / 2, ground)
            val groundRadius = 150f * FURTHER
            val lampSeen = onScreen(sx, sy, radius)
            val groundSeen = post && onScreen(gx, gy, groundRadius)
            if (!lampSeen && !groundSeen) continue
            if (coveredCached(e.index, it, si, world, tick)) continue
            val strength = when {
                kind.flickers -> {
                    val p = e.index * 1.7f
                    0.85f + 0.1f * sin(t * 0.31f + p) + 0.05f * sin(t * 0.83f + 2f * p)
                }
                isLava(it.shape) -> 0.88f + 0.12f * sin(t * 0.05f + (it.x + it.y) / 300f)
                else -> 1f
            }
            val z = it.z + mid
            val wx = it.x - xd / 2
            val wy = it.y - yd / 2
            val thin = if (xd != yd && minOf(xd, yd) <= 32) xd < yd else null
            val top = it.z + when {
                zd <= 8 -> FLAT_REACH
                kind.flickers -> minOf(zd, FIRE_REACH)
                else -> zd
            }
            val floor = if (soft || post || it.shape == 661) Int.MIN_VALUE else storeyFloor(it, wx, wy, world)
            if (lampSeen) {
                out += Light(sx, sy, radius * (0.95f + 0.05f * strength), FloatArray(3) { rgb[it] * strength }, z, top, wx, wy, thin, soft, floor)
                coreOf(it.shape)?.let { (coreRadius, coreRgb) ->
                    out += Light(sx, sy, coreRadius * FURTHER, FloatArray(3) { coreRgb[it] * strength }, z, top, wx, wy, thin, soft, floor)
                }
            }
            if (groundSeen) {
                out += Light(gx, gy, groundRadius, FloatArray(3) { rgb[it] * 0.9f }, ground, top, wx, wy, thin, soft, floor)
            }
        }
        return out
    }

    /**
     * [covered], ricordato per un po': in un'immagine ci sono centinaia di pezzi di lava. Ogni risposta si riguarda
     * dopo due-quattro secondi (non tutte insieme), così un pavimento che crolla mostra la lava sotto.
     */
    private fun coveredCached(index: Int, it: MapItem, si: ShapeInfo, world: World, tick: Int): Boolean {
        if (si.z != 0) return false
        coveredSeen[index]?.let { (was, at, of) ->
            if (of.x == it.x && of.y == it.y && of.z == it.z && of.shape == it.shape && tick - at < 60 + index % 60) return was
        }
        val now = covered(it, si, world)
        coveredSeen[index] = Triple(now, tick, it)
        return now
    }

    /** Una luce piatta coperta da un pavimento appena sopra (lava sotto un corridoio non crollato): non si vede. */
    private fun covered(it: MapItem, si: ShapeInfo, world: World): Boolean {
        if (si.z != 0) return false
        val me = si.footpad(it.flags and ItemFlag.FLIPPED != 0)
        val cx = it.x - me.x / 2
        val cy = it.y - me.y / 2
        return world.itemsAt(it.x, it.y, 512).any { o ->
            val oi = typeFlags[o.shape]
            val b = oi.footpad(o.flags and ItemFlag.FLIPPED != 0)
            o.z > it.z && o.z <= it.z + 48 && oi.has(ShapeFlag.LAND) && !oi.has(ShapeFlag.ROOF) &&
                lightOf(o.shape, o.frame) == null && cx < o.x && cx >= o.x - b.x && cy < o.y && cy >= o.y - b.y
        }
    }

    /**
     * L'altezza del pavimento di un piano di sopra (una cosa piatta di terra che fa anche da soffitto alla stanza
     * sotto, segnata come tetto) su cui sta una luce in ([wx], [wy]), con una stanza sotto; `Int.MIN_VALUE` se no.
     */
    private fun storeyFloor(it: MapItem, wx: Int, wy: Int, world: World): Int {
        val items = world.itemsAt(it.x, it.y, 256)
        fun under(test: (MapItem, ShapeInfo, Int) -> Boolean) = items.any { o ->
            val oi = typeFlags[o.shape]
            val b = oi.footpad(o.flags and ItemFlag.FLIPPED != 0)
            oi.has(ShapeFlag.LAND) && wx < o.x && wx >= o.x - b.x && wy < o.y && wy >= o.y - b.y && test(o, oi, b.z)
        }
        val onFloor = under { o, oi, zd -> oi.has(ShapeFlag.ROOF) && zd <= 8 && o.z + zd == it.z }
        val roomBelow = onFloor && under { o, _, zd -> o.z + zd in (it.z - STOREY_MAX)..(it.z - STOREY_MIN) }
        return if (roomBelow) it.z else Int.MIN_VALUE
    }

    companion object {
        /** Le luci arrivano tanto più in là del loro raggio di [lightOf]. */
        const val FURTHER = 1.35f

        /** Le luci piatte (lava) stanno in campi di decine di pezzi: ognuna arriva più in là, più debole, sfuma prima. */
        const val SOFT_REACH = 1.8f
        const val SOFT_STRENGTH = 0.9f

        /** Le luci piatte illuminano fino a tanto sopra il loro terreno; i fuochi fino a tanto. */
        const val FLAT_REACH = 40
        const val FIRE_REACH = 48

        /** Il palo di un lampione sotto la sua lampada. */
        const val POST = 80

        /** Il pavimento della stanza sotto un piano sta tanto più in basso (case: 48). */
        const val STOREY_MIN = 24
        const val STOREY_MAX = 120

        private val LAMP = floatArrayOf(1.5f, 1.25f, 0.8f)
        private val FIRE = floatArrayOf(1.1f, 0.6f, 0.25f)
        private val CANDLE = floatArrayOf(1.0f, 0.8f, 0.45f)
        private val LAVA = floatArrayOf(0.5f, 0.18f, 0.05f)
        private val BLUE = floatArrayOf(0.45f, 0.6f, 1.0f)

        /** Un dardo di fuoco (e la palla 260): cuore caldo in un alone arancio che finisce in rosso. */
        private val BOLT_EDGE = floatArrayOf(1.15f, 0.38f, 0.1f)

        private fun k(r: Float, c: FloatArray, f: Boolean) = LightKind(r, c, f)
        private fun scaled(c: FloatArray, s: Float) = FloatArray(3) { c[it] * s }

        /** Il piccolo cuore caldo di alcuni fuochi, come seconda luce nello stesso posto: raggio e colore. */
        fun coreOf(shape: Int): Pair<Float, FloatArray>? =
            if (shape == 260 || shape == 261) 26f to floatArrayOf(1.05f, 0.6f, 0.22f) else null

        /** Che luce dà una cosa (null: nessuna). */
        fun lightOf(shape: Int, frame: Int): LightKind? = when (shape) {
            // lampioni (la lampada in cima), lampade a muro accese, la lampada in fondo
            690, 691 -> k(90f, LAMP, false)
            // una torretta su un tetto con una finestra accesa
            661 -> k(70f, CANDLE, false)
            314, 317, 640 -> k(95f, LAMP, false)
            216 -> k(60f, LAMP, false)
            // fuoco da campo, camini, braciere, campo di fuoco
            267 -> k(140f, FIRE, true)
            276, 277 -> k(120f, FIRE, true)
            318 -> k(150f, FIRE, true)
            400 -> k(110f, FIRE, true)
            // un falò che si consuma nei suoi fotogrammi (0 alto .. 10 brace)
            381 -> k(140f * (1f - minOf(frame, 10) / 12f), FIRE, true)
            // torcia, getti di fiamma, fiammelle, braci
            840 -> k(80f, FIRE, true)
            166, 265 -> k(80f, FIRE, true)
            230, 569 -> k(55f, CANDLE, true)
            786, 804 -> k(45f, FIRE, true)
            // magie: esplosioni, tempesta di fuoco, palle e dardi di fuoco
            480, 483, 660 -> k(100f, FIRE, true)
            110 -> k(180f, FIRE, true)
            260, 261 -> k(65f, BOLT_EDGE, true)
            // esplosioni: grande (0-19), piccola (20-34), lo scoppio di un dardo (40-65), che crescono e calano
            578 -> explosion(frame)
            59, 372, 697 -> k(60f, FIRE, true)
            // candele e candelieri accesi
            454 -> if (frame and 3 != 0) k(55f, CANDLE, true) else null
            452 -> if (frame and 3 != 0) k(75f, CANDLE, true) else null
            // candelabri alti accesi (il primo fotogramma di ogni quattro è spento): candela, fiammella blu, nera
            453 -> when {
                frame and 3 == 0 -> null
                frame < 4 -> k(75f, CANDLE, true)
                frame < 8 -> k(45f, BLUE, true)
                else -> k(45f, CANDLE, true)
            }
            // lava, per terra e giù dai muri
            111, 409, 479, 487, 413, 486, 528 -> k(90f, LAVA, false)
            603 -> k(60f, LAVA, true)
            // lastre rotte sopra la lava: buchi grandi, uno medio, crepe sottili (è la lava del buco che brilla)
            478 -> when (frame) {
                in 0..3, in 5..7 -> k(90f, LAVA, false)
                4, 28 -> k(70f, scaled(LAVA, 0.6f), false)
                else -> k(50f, scaled(LAVA, 0.35f), false)
            }
            else -> null
        }

        private fun explosion(frame: Int): LightKind? {
            val (first, last, peak, radius) = when (frame) {
                in 0..19 -> listOf(0, 19, 2, 200)
                in 20..34 -> listOf(20, 34, 23, 140)
                in 40..65 -> listOf(40, 58, 46, 150)
                else -> return null
            }
            if (frame > last) return null
            val k = if (frame <= peak) (frame - first + 1).toFloat() / (peak - first + 1) else (last - frame + 1).toFloat() / (last - peak + 1)
            return LightKind(radius * (0.4f + 0.6f * k), scaled(FIRE, k), true)
        }

        fun isLava(shape: Int): Boolean = shape in LAVA_SHAPES
        private val LAVA_SHAPES = setOf(111, 409, 478, 479, 487, 413, 486, 528, 603)

        /** Un pixel di lava che brilla (rosso, arancio, giallo, quasi bianco), non una lastra grigia del bordo. */
        fun glows(px: Int): Boolean {
            val r = (px shr 16) and 0xFF
            val g = (px shr 8) and 0xFF
            return r >= 240 || r > g + 15
        }
    }
}
