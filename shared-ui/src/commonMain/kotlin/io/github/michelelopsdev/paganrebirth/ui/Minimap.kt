// Porting di src/minimap.rs di PaganRebuild (scareglow23, GPL-3.0-or-later): la minimappa.
package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteSheet
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * La minimappa (docs/43, opzione `minimappa`): una piccola mappa dei dintorni in alto a destra, vista dall'alto ma
 * girata come la vista (in su sulla mappa è in su sullo schermo). Ogni punto ha il colore della cosa più alta lì; i
 * muri fanno un po' d'ombra; sotto un tetto i tetti non ci sono, come nella vista. L'Avatar è il punto giallo in mezzo,
 * i nemici che lo combattono rossi, le altre persone chiare. La mappa si fa a pezzi di 16 x 16 punti, rifatti piano
 * (porte aperte, cose spostate).
 */
class Minimap {
    private class Chunk(val top: IntArray, val colour: IntArray, val made: Int)

    private val chunks = HashMap<Long, Chunk>()
    private val colours = HashMap<Long, Int?>()
    private var madeFor: Pair<Int, Int?>? = null
    private var clock = 0

    /** Dove sta l'ultima minimappa disegnata, cornice compresa (i clic lì non vanno al mondo). */
    var area: IntArray? = null
        private set

    fun clear() {
        area = null
    }

    fun contains(x: Int, y: Int): Boolean = area?.let { x >= it[0] && y >= it[1] && x < it[2] && y < it[3] } == true

    private fun key(cx: Int, cy: Int) = (cx.toLong() shl 32) or (cy.toLong() and 0xFFFFFFFFL)

    /** Il colore medio di un fotogramma, senza il contorno nero; null se non c'è niente da vedere. */
    private fun frameColour(sheet: (Int) -> SpriteSheet?, shape: Int, frame: Int): Int? = colours.getOrPut(key(shape, frame)) {
        val f = sheet(shape)?.framePixels(frame) ?: return@getOrPut null
        var r = 0L
        var g = 0L
        var b = 0L
        var n = 0
        for (p in f.argb) {
            if (p ushr 24 == 0 || p and 0xFFFFFF == 0) continue
            r += p shr 16 and 0xFF
            g += p shr 8 and 0xFF
            b += p and 0xFF
            n++
        }
        if (n == 0) null else ((r / n).toInt() shl 16) or ((g / n).toInt() shl 8) or (b / n).toInt()
    }

    private fun makeChunk(cx: Int, cy: Int, world: World, sheet: (Int) -> SpriteSheet?, zLimit: Int?): Chunk {
        val top = IntArray(SPOTS * SPOTS) { EMPTY }
        val colour = IntArray(SPOTS * SPOTS)
        val x0 = cx * CHUNK
        val y0 = cy * CHUNK
        for (id in world.area(x0 + CHUNK / 2, y0 + CHUNK / 2, CHUNK / 2)) {
            val i = world.index(id) ?: continue
            val e = world.entry(i)
            val t = e.traits
            val it = e.item
            if (t.actor || t.egg || t.editor || it.flags and ItemFlag.INVISIBLE != 0 || e.parent != null) continue
            // (Sulla mappa: il terreno, gli edifici e le altre cose solide; non quello che sta in giro, non le persone.)
            if (!(t.land || t.solid || t.roof)) continue
            if (zLimit != null && it.z >= zLimit && !t.draw) continue
            val gx0 = maxOf((e.x0 - x0).floorDiv(CELL), 0)
            val gx1 = minOf((it.x - 1 - x0).floorDiv(CELL), SPOTS - 1)
            val gy0 = maxOf((e.y0 - y0).floorDiv(CELL), 0)
            val gy1 = minOf((it.y - 1 - y0).floorDiv(CELL), SPOTS - 1)
            if (gx0 > gx1 || gy0 > gy1) continue
            val c = frameColour(sheet, it.shape, it.frame) ?: continue
            for (gy in gy0..gy1) for (gx in gx0..gx1) {
                val k = gy * SPOTS + gx
                if (e.z1 >= top[k]) {
                    top[k] = e.z1
                    colour[k] = c
                }
            }
        }
        return Chunk(top, colour, clock)
    }

    /** Il punto più alto in (x, y): (altezza, colore). */
    private fun spot(x: Int, y: Int): Pair<Int, Int> {
        val c = chunks[key((x).floorDiv(CHUNK), (y).floorDiv(CHUNK))] ?: return EMPTY to 0
        val k = (y).mod(CHUNK) / CELL * SPOTS + (x).mod(CELL * SPOTS) / CELL
        return c.top[k] to c.colour[k]
    }

    /**
     * Disegna la minimappa in alto a destra di [target]: [angle] quanto è girata la vista (gradi), [zLimit] il tetto
     * sopra l'Avatar, [foes] i nemici che lo combattono, [alive] chi è vivo.
     */
    fun draw(target: FrameBuffer, world: World, sheet: (Int) -> SpriteSheet?, angle: Float, zLimit: Int?, foes: Set<Int>, alive: (Int) -> Boolean) {
        val x0 = target.width - WIDTH - 6
        val y0 = 6
        val av = world.get(World.AVATAR)?.takeIf { !world.isVoid(World.AVATAR) }
        if (x0 < 3 || y0 + HEIGHT + 3 > target.height || av == null) {
            area = null
            return
        }
        area = intArrayOf(x0 - 3, y0 - 3, x0 + WIDTH + 3, y0 + HEIGHT + 3)
        val look = Look(av.x, av.y, av.z, 4 * ZOOM, angle)
        val hw = WIDTH / 2
        val hh = HEIGHT / 2
        frame(target, x0, y0, WIDTH, HEIGHT)
        paintTerrain(target, x0, y0, WIDTH, HEIGHT, look, world, sheet, zLimit, Int.MAX_VALUE)
        // Le persone.
        for (id in world.area(av.x, av.y, 6000)) {
            if (id == World.AVATAR || world.isVoid(id)) continue
            val i = world.index(id) ?: continue
            val e = world.entry(i)
            if (!e.traits.actor || e.parent != null || e.item.flags and ItemFlag.INVISIBLE != 0 || !alive(id)) continue
            if (zLimit != null && e.item.z >= zLimit) continue // (di sopra, sotto il tetto nascosto alla vista)
            val (u, v) = look.toMap(e.item.x, e.item.y)
            if (abs(u) >= hw - 1 || abs(v) >= hh - 1) continue
            val col = if (id in foes) 0xF03020 else 0xD8D8C8
            for ((dx, dy) in listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1)) put(target, x0 + hw + u + dx, y0 + hh + v + dy, col)
        }
        avatarDot(target, x0 + hw, y0 + hh)
    }

    /**
     * Come si guarda la mappa: il punto del mondo ([cx], [cy], all'altezza [cz]) nel mezzo, [scale] unità del mondo per
     * pixel in orizzontale (in verticale il doppio, come la vista), girata di [angle] gradi come la vista.
     */
    class Look(val cx: Int, val cy: Int, val cz: Int, val scale: Int, val angle: Float) {
        private val s = sin(angle * kotlin.math.PI / 180).toFloat()
        private val c = cos(angle * kotlin.math.PI / 180).toFloat()

        /** Il punto del mondo al pixel ([du], [dv]) dal mezzo della mappa. */
        fun toWorld(du: Int, dv: Int): Pair<Int, Int> {
            val a = (du * scale).toFloat()
            val b = (dv * 2 * scale).toFloat()
            val rx = (a + b) / 2
            val ry = (b - a) / 2
            return (cx + (c * rx + s * ry).roundToInt()) to (cy + (-s * rx + c * ry).roundToInt())
        }

        /** Il pixel (dal mezzo della mappa) del punto del mondo ([x], [y]). */
        fun toMap(x: Int, y: Int): Pair<Int, Int> {
            val dx = (x - cx).toFloat()
            val dy = (y - cy).toFloat()
            val rx = c * dx - s * dy
            val ry = s * dx + c * dy
            return ((rx - ry) / scale).roundToInt() to ((rx + ry) / (2 * scale)).roundToInt()
        }
    }

    /**
     * La terra nel rettangolo ([x0], [y0], [width], [height]) di [target], vista come dice [look]: più alta più chiara,
     * più bassa più scura, all'ombra di un muro più scura; dove i pezzi della mappa non sono ancora fatti, buio. Fa al
     * massimo [newChunks] pezzi nuovi (la mappa grande si riempie in qualche immagine senza fermare tutto).
     */
    fun paintTerrain(target: FrameBuffer, x0: Int, y0: Int, width: Int, height: Int, look: Look, world: World, sheet: (Int) -> SpriteSheet?, zLimit: Int?, newChunks: Int) {
        val hw = width / 2
        val hh = height / 2
        // I pezzi sotto la mappa: fatti se mancano (i più vicini al mezzo prima), i più vecchi rifatti.
        if (madeFor != world.map to zLimit) {
            chunks.clear()
            madeFor = world.map to zLimit
        }
        clock++
        val corners = listOf(look.toWorld(-hw, -hh), look.toWorld(hw, -hh), look.toWorld(-hw, hh), look.toWorld(hw, hh))
        val cx0 = (corners.minOf { it.first }).floorDiv(CHUNK) - 1
        val cx1 = (corners.maxOf { it.first }).floorDiv(CHUNK) + 1
        val cy0 = (corners.minOf { it.second }).floorDiv(CHUNK) - 1
        val cy1 = (corners.maxOf { it.second }).floorDiv(CHUNK) + 1
        val stale = mutableListOf<Pair<Int, Long>>()
        val missing = mutableListOf<Long>()
        for (cy in cy0..cy1) for (cx in cx0..cx1) {
            val k = key(cx, cy)
            val ch = chunks[k]
            if (ch == null) missing += k
            else if (clock - ch.made > STALE) stale += ch.made to k
        }
        val mx = look.cx.floorDiv(CHUNK)
        val my = look.cy.floorDiv(CHUNK)
        val first = if (missing.size <= newChunks) missing else missing.sortedBy { k -> abs((k shr 32).toInt() - mx) + abs(k.toInt() - my) }.take(newChunks)
        for (k in first) chunks[k] = makeChunk((k shr 32).toInt(), k.toInt(), world, sheet, zLimit)
        for ((_, k) in stale.sortedBy { it.first }.take(REFRESH_PER_PICTURE)) chunks[k] = makeChunk((k shr 32).toInt(), k.toInt(), world, sheet, zLimit)
        chunks.keys.removeAll { k -> (k shr 32).toInt() !in cx0 - 4..cx1 + 4 || k.toInt() !in cy0 - 4..cy1 + 4 }
        for (py in 0 until height) for (px in 0 until width) {
            val (wx, wy) = look.toWorld(px - hw, py - hh)
            val (top, colour) = spot(wx, wy)
            val col = if (top == EMPTY) 0x0C0804 else {
                var f = 1f + ((top - look.cz) / 200f).coerceIn(-0.45f, 0.3f)
                val behind = spot(wx - CELL, wy - CELL).first
                if (behind != EMPTY && behind > top + 16) f *= 0.6f
                shade(colour, f)
            }
            put(target, x0 + px, y0 + py, col)
        }
    }

    /** La cornice, nell'oro del menu, intorno al rettangolo ([x0], [y0], [width], [height]). */
    fun frame(target: FrameBuffer, x0: Int, y0: Int, width: Int, height: Int) {
        for (y in -3 until height + 3) for (x in -3 until width + 3) {
            val ring = maxOf(-x - 1, x - width, -y - 1, y - height)
            val col = when (ring) {
                2 -> 0x301800
                1 -> 0xE0A830
                0 -> 0x805010
                else -> continue
            }
            put(target, x0 + x, y0 + y, col)
        }
    }

    /** L'Avatar: un punto giallo con l'orlo scuro, in ([x], [y]). */
    fun avatarDot(target: FrameBuffer, x: Int, y: Int) {
        for (dy in -2..2) for (dx in -2..2) {
            if (abs(dx) == 2 && abs(dy) == 2) continue
            put(target, x + dx, y + dy, if (abs(dx) == 2 || abs(dy) == 2) 0x201000 else 0xFFE040)
        }
    }

    internal fun put(t: FrameBuffer, x: Int, y: Int, rgb: Int) {
        if (x in 0 until t.width && y in 0 until t.height) t.argb[y * t.width + x] = rgb or 0xFF000000.toInt()
    }

    private fun shade(c: Int, f: Float): Int {
        fun ch(v: Int) = (v * f).roundToInt().coerceIn(0, 255)
        return (ch(c shr 16 and 0xFF) shl 16) or (ch(c shr 8 and 0xFF) shl 8) or ch(c and 0xFF)
    }

    companion object {
        const val WIDTH = 112
        const val HEIGHT = 80
        private const val ZOOM = 12
        private const val CELL = 32
        private const val CHUNK = 512
        private const val SPOTS = CHUNK / CELL
        private const val STALE = 90
        private const val REFRESH_PER_PICTURE = 3
        private const val EMPTY = Int.MIN_VALUE
    }
}
