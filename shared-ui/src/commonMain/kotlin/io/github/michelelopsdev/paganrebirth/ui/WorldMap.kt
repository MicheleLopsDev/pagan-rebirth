// La mappa grande della mappa con guida (docs/54): versione semplice di src/worldmap.rs di PaganRebuild (scareglow23,
// GPL-3.0-or-later).
package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.GameFont
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteSheet
import io.github.michelelopsdev.paganrebirth.engine.render.TextPainter
import io.github.michelelopsdev.paganrebirth.engine.world.Point
import io.github.michelelopsdev.paganrebirth.engine.world.World

/**
 * La mappa grande (tasto O): a sinistra l'elenco dei luoghi, a destra la mappa dove sta l'Avatar vista dall'alto come
 * la minimappa, centrata su [centre]. Un clic su un luogo di questa mappa, o su un punto della mappa, sceglie dove
 * andare; i luoghi di altre mappe si vedono soltanto. Si trascina, si ingrandisce con la rotella o con + e -.
 */
class WorldMap(private val fonts: (Int) -> GameFont?, var centre: Pair<Int, Int>, private val map: Int) {
    /** Una riga dell'elenco. */
    sealed interface Row {
        data object Stop : Row
        data class Heading(val text: String) : Row
        data class Place(val place: GuidePlace, val here: Boolean) : Row
    }

    /** Quello che il giocatore ha scelto: smettere di guidare, o andare in un posto di questa mappa. */
    sealed interface Choice {
        data object Stop : Choice
        data class Go(val x: Int, val y: Int, val name: String) : Choice
    }

    private val terrain = Minimap()
    var zoom = ZOOM_START
        private set
    private var scroll = 0
    private var pointer: Pair<Int, Int>? = null
    private var list = IntArray(4)
    private var mapRect = IntArray(4)
    private var rows: List<Row> = emptyList()
    private var angle = 0f
    private var rowHeight = 12

    private fun inside(r: IntArray, x: Int, y: Int) = x >= r[0] && y >= r[1] && x < r[2] && y < r[3]

    private fun look(): Minimap.Look = Minimap.Look(centre.first, centre.second, avatarZ, ZOOMS[zoom], angle)
    private var avatarZ = 0

    /** Le righe dell'elenco: "Ferma la guida" se si guida, i luoghi di questa mappa, poi quelli altrove. */
    fun rows(guiding: Boolean, italian: Boolean): List<Row> = buildList {
        if (guiding) add(Row.Stop)
        val (here, there) = GuidePlaces.PLACES.partition { it.map == map }
        add(Row.Heading(if (italian) "Qui: ${GuidePlaces.mapName(map, true)}" else "Here: ${GuidePlaces.mapName(map, false)}"))
        if (here.isEmpty()) add(Row.Heading(if (italian) "(nessun luogo: clic sulla mappa)" else "(no places: click the map)"))
        here.sortedBy { it.name(italian) }.forEach { add(Row.Place(it, true)) }
        add(Row.Heading(if (italian) "Altrove" else "Elsewhere"))
        there.sortedWith(compareBy({ it.map }, { it.name(italian) })).forEach { add(Row.Place(it, false)) }
    }

    private fun text(row: Row, italian: Boolean): String = when (row) {
        Row.Stop -> if (italian) "Ferma la guida" else "Stop guiding"
        is Row.Heading -> row.text
        is Row.Place -> {
            val name = row.place.name(italian)
            val mapName = GuidePlaces.mapName(row.place.map, italian)
            // (Altrove il nome della mappa davanti, se non è già il nome del luogo.)
            if (row.here || mapName == name) name else "$mapName: $name"
        }
    }

    private fun rowAt(x: Int, y: Int): Row? {
        if (!inside(list, x, y)) return null
        return rows.getOrNull((y - list[1] - 2) / rowHeight + scroll)
    }

    /** Il mezzo della riga [i] dell'elenco nell'ultima immagine (pixel del buffer), o null se non si vede. */
    fun rowPoint(i: Int): Pair<Int, Int>? {
        val shown = maxOf((list[3] - list[1] - 4) / rowHeight, 1)
        if (i - scroll !in 0 until shown) return null
        return (list[0] + list[2]) / 2 to list[1] + 2 + (i - scroll) * rowHeight + rowHeight / 2
    }

    /** Le righe dell'ultima immagine. */
    val shownRows: List<Row> get() = rows

    fun hover(x: Int, y: Int) {
        pointer = x to y
    }

    /** Un clic in ([x], [y]) del buffer: una riga che si sceglie, o un punto della mappa. */
    fun click(x: Int, y: Int, italian: Boolean): Choice? {
        pointer = x to y
        when (val row = rowAt(x, y)) {
            Row.Stop -> return Choice.Stop
            is Row.Place -> if (row.here) {
                centre = row.place.x to row.place.y
                return Choice.Go(row.place.x, row.place.y, row.place.name(italian))
            }
            else -> Unit
        }
        if (!inside(mapRect, x, y)) return null
        val (wx, wy) = look().toWorld(x - (mapRect[0] + mapRect[2]) / 2, y - (mapRect[1] + mapRect[3]) / 2)
        return Choice.Go(wx, wy, if (italian) "Punto sulla mappa" else "Point on the map")
    }

    /** Il mouse trascina di ([dx], [dy]) pixel del buffer: la mappa lo segue. */
    fun dragBy(dx: Int, dy: Int) {
        val l = look()
        val (ox, oy) = l.toWorld(0, 0)
        val (wx, wy) = l.toWorld(-dx, -dy)
        centre = centre.first + wx - ox to centre.second + wy - oy
    }

    /** Le frecce: la mappa si sposta di 40 pixel per passo. */
    fun move(dx: Int, dy: Int) = dragBy(-dx * 40, -dy * 40)

    /** + e - (o la rotella, [at] il punto sotto il puntatore): più vicino o più lontano, intorno a quel punto. */
    fun zoomBy(step: Int, at: Pair<Int, Int>? = null) {
        val p = at?.takeIf { inside(mapRect, it.first, it.second) }
        val du = p?.let { it.first - (mapRect[0] + mapRect[2]) / 2 } ?: 0
        val dv = p?.let { it.second - (mapRect[1] + mapRect[3]) / 2 } ?: 0
        val before = look().toWorld(du, dv)
        zoom = (zoom + step).coerceIn(0, ZOOMS.size - 1)
        val after = look().toWorld(du, dv)
        centre = centre.first + before.first - after.first to centre.second + before.second - after.second
    }

    /** La rotella sull'elenco lo fa scorrere; sulla mappa ingrandisce. */
    fun wheel(x: Int, y: Int, step: Int) {
        if (inside(list, x, y)) {
            val shown = maxOf((list[3] - list[1] - 4) / rowHeight, 1)
            scroll = (scroll + step * 3).coerceIn(0, maxOf(rows.size - shown, 0))
        } else {
            zoomBy(step, x to y)
        }
    }

    /**
     * Disegna la mappa su [target]: [world] la mappa dove sta l'Avatar, [angle] la vista girata, [way] la strada della
     * guida e [goal] il posto (se si guida su questa mappa).
     */
    fun draw(
        target: FrameBuffer, world: World, sheet: (Int) -> SpriteSheet?, angle: Float, zLimit: Int?,
        way: List<Point>, goal: Pair<Int, Int>?, italian: Boolean,
    ) {
        this.angle = angle
        val w = target.width
        val h = target.height
        val font = fonts(LIGHT)
        rowHeight = (font?.height ?: 9) + 3
        val bottom = h - MARGIN - rowHeight - 2
        val listW = (w / 3).coerceIn(110, 200)
        list = intArrayOf(MARGIN, MARGIN, MARGIN + listW, bottom)
        mapRect = intArrayOf(MARGIN * 2 + listW, MARGIN, w - MARGIN, bottom)
        TextPainter.shade(target, 0, 0, w, h)
        val av = world.get(World.AVATAR)
        avatarZ = av?.z ?: 0
        rows = rows(goal != null || way.isNotEmpty(), italian)
        // La mappa.
        val mw = mapRect[2] - mapRect[0]
        val mh = mapRect[3] - mapRect[1]
        if (mw > 8 && mh > 8) {
            terrain.frame(target, mapRect[0], mapRect[1], mw, mh)
            val l = look()
            terrain.paintTerrain(target, mapRect[0], mapRect[1], mw, mh, l, world, sheet, zLimit, NEW_CHUNKS)
            val mx = mapRect[0] + mw / 2
            val my = mapRect[1] + mh / 2
            fun at(x: Int, y: Int): Pair<Int, Int>? {
                val (u, v) = l.toMap(x, y)
                return (mx + u to my + v).takeIf { inside(mapRect, it.first, it.second) }
            }
            for (p in GuidePlaces.PLACES) if (p.map == map) at(p.x, p.y)?.let { (x, y) -> square(target, x, y, 1, PLACE) }
            way.forEachIndexed { i, p -> if (i % 2 == 0) at(p.x, p.y)?.let { (x, y) -> square(target, x, y, 0, WAY) } }
            goal?.let { (gx, gy) -> at(gx, gy)?.let { (x, y) -> cross(target, x, y) } }
            if (av != null) at(av.x, av.y)?.let { (x, y) -> terrain.avatarDot(target, x, y) }
        }
        // L'elenco.
        terrain.frame(target, list[0], list[1], list[2] - list[0], list[3] - list[1])
        fill(target, list, BACK)
        val shown = maxOf((list[3] - list[1] - 4) / rowHeight, 1)
        scroll = scroll.coerceIn(0, maxOf(rows.size - shown, 0))
        val lit = pointer?.let { (x, y) -> rowAt(x, y) }
        for (i in scroll until minOf(rows.size, scroll + shown)) {
            val row = rows[i]
            val y = list[1] + 2 + (i - scroll) * rowHeight
            val pick = row == Row.Stop || (row is Row.Place && row.here)
            if (pick && row == lit) fill(target, intArrayOf(list[0], y - 1, list[2], y + rowHeight - 1), ROW_LIT)
            val fontNo = if (row is Row.Heading || pick) GOLD else LIGHT
            put(target, fontNo, clip(fontNo, text(row, italian), list[2] - list[0] - 8), list[0] + 4, y)
        }
        val help = if (italian) "Clic: vai   Rotella: zoom   Trascina: sposta   Esc: chiudi"
        else "Click: go   Wheel: zoom   Drag: move   Esc: close"
        put(target, LIGHT, clip(LIGHT, help, w - 2 * MARGIN), MARGIN, h - MARGIN - rowHeight + 2)
    }

    private fun clip(font: Int, s: String, width: Int): String {
        val f = fonts(font) ?: return s
        var t = s
        while (t.isNotEmpty() && f.width(t) > width) t = t.dropLast(1)
        return t
    }

    private fun put(target: FrameBuffer, font: Int, text: String, x: Int, y: Int) {
        fonts(font)?.render(listOf(text))?.let { TextPainter.draw(target, it, x, y) }
    }

    private fun fill(target: FrameBuffer, r: IntArray, colour: Int) {
        for (y in maxOf(0, r[1]) until minOf(target.height, r[3])) for (x in maxOf(0, r[0]) until minOf(target.width, r[2])) {
            target.argb[y * target.width + x] = colour or OPAQUE
        }
    }

    private fun square(target: FrameBuffer, x: Int, y: Int, r: Int, colour: Int) {
        for (dy in -r..r + 1) for (dx in -r..r + 1) if (inside(mapRect, x + dx, y + dy)) terrain.put(target, x + dx, y + dy, colour)
    }

    private fun cross(target: FrameBuffer, x: Int, y: Int) {
        for (d in -3..3) for (t in 0..1) {
            if (inside(mapRect, x + d, y + d + t)) terrain.put(target, x + d, y + d + t, TARGET)
            if (inside(mapRect, x + d, y - d + t)) terrain.put(target, x + d, y - d + t, TARGET)
        }
    }

    companion object {
        /** Unità del mondo per pixel (in orizzontale): dal più vicino al più lontano. */
        val ZOOMS = intArrayOf(8, 16, 32, 64, 128)
        const val ZOOM_START = 2
        private const val MARGIN = 8
        private const val NEW_CHUNKS = 24
        private const val GOLD = 8
        private const val LIGHT = 0
        private const val OPAQUE = 0xFF000000.toInt()
        private const val BACK = 0x1C1008
        private const val ROW_LIT = 0x4A3010
        const val WAY = 0xFFE060
        const val TARGET = 0xF03020
        private const val PLACE = 0xE8E8D8
    }
}

