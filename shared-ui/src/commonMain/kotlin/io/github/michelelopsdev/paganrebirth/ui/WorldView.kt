package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.render.Camera
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.ScreenRect
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteSheet
import io.github.michelelopsdev.paganrebirth.engine.render.WorldPainter
import kotlin.math.floor

/** Un'immagine della vista: il buffer, dove va nella finestra (in pixel della finestra, anche negativo) e lo zoom. */
class ViewFrame(val buffer: FrameBuffer, val offsetX: Float, val offsetY: Float, val zoom: Float)

/**
 * Lo stato della vista del mondo, senza Compose (docs/17-sessione-7-mondo-nella-finestra.md): mappa, telecamera,
 * spaccato dei tetti, atlanti caricati. Parte dalla mappa dell'Avatar, centrata su di lui.
 */
class WorldView(private val game: ExtractedGame, private val decode: (ByteArray) -> IntArray? = ::decodePng) {
    val maps: List<Int> = game.maps
    val camera = Camera()
    private val avatar: Pair<Int, MapItem>? = game.avatar()
    private val sheets = HashMap<Int, SpriteSheet?>()

    var map: Int = avatar?.first?.takeIf { it in maps } ?: maps.firstOrNull() ?: 0
        private set

    /** L'altezza sopra cui non si disegna niente (lo spaccato); null: tutto, tetti compresi. */
    var cutaway: Int? = null
        private set

    private var painter = WorldPainter(game.scene(map)) { sheet(it) }
    private var limits: ScreenRect? = null
    private var buffer: FrameBuffer? = null

    /** La mappa non ha niente da mostrare. */
    val isEmpty: Boolean get() = limits == null

    init {
        open(map)
    }

    /** Passa alla mappa piena dopo (+1) o prima (-1), in giro. */
    fun nextMap(step: Int) {
        if (maps.isEmpty()) return
        val at = maps.indexOf(map).coerceAtLeast(0)
        open(maps[(at + step).mod(maps.size)])
    }

    /** Sposta la vista di ([dx], [dy]) pixel del gioco, senza perdersi oltre i bordi della mappa. */
    fun move(dx: Int, dy: Int) = camera.move(dx, dy, limits)

    /** Spaccato a gradini: tutto, poi sopra 40, 80, 120 unità, poi di nuovo tutto. */
    fun cycleRoofs() {
        cutaway = CUTAWAYS[(CUTAWAYS.indexOf(cutaway) + 1) % CUTAWAYS.size]
    }

    /** Disegna la vista per una finestra di [width] x [height] pixel; il buffer si riusa se le misure non cambiano. */
    fun render(width: Int, height: Int): ViewFrame {
        val view = camera.view(width, height)
        val zoom = camera.zoom(width, height)
        val target = buffer?.takeIf { it.width == view.width && it.height == view.height } ?: FrameBuffer(view.width, view.height)
        buffer = target
        painter.paint(view, target, cutaway)
        // Il rettangolo comincia a un pixel intero: lo spostamento rimette il centro nel mezzo della finestra.
        val exactLeft = camera.centreX - width / zoom / 2
        val exactTop = camera.centreY - height / zoom / 2
        return ViewFrame(target, (view.x - exactLeft) * zoom, (view.y - exactTop) * zoom, zoom)
    }

    /** La riga in alto: mappa, posizione nel mondo al centro (a livello del suolo), zoom, tetti. */
    fun status(width: Int, height: Int): String {
        val sx = camera.centreX
        val sy = camera.centreY
        val zoom = camera.zoom(width, height)
        val zoomText = if (zoom == floor(zoom)) "${zoom.toInt()}x" else "${zoom}x"
        val roofs = cutaway?.let { "tagliati sopra ${it + 1}" } ?: "tutti"
        val empty = if (isEmpty) " · niente da mostrare" else ""
        return "Mappa $map · x ${2 * sx + 4 * sy} y ${4 * sy - 2 * sx} · zoom $zoomText · tetti: $roofs$empty"
    }

    private fun open(newMap: Int) {
        map = newMap
        val scene = game.scene(newMap)
        painter = WorldPainter(scene) { sheet(it) }
        val bounds = scene.bounds()
        limits = bounds?.let { ScreenRect(it.x - MARGIN, it.y - MARGIN, it.width + 2 * MARGIN, it.height + 2 * MARGIN) }
        val focus = avatar?.takeIf { it.first == newMap }?.second
        when {
            focus != null -> camera.lookAt(focus.x, focus.y, focus.z)
            bounds != null -> {
                camera.centreX = bounds.x + bounds.width / 2
                camera.centreY = bounds.y + bounds.height / 2
            }
            else -> {
                camera.centreX = 0
                camera.centreY = 0
            }
        }
    }

    private fun sheet(shape: Int): SpriteSheet? = sheets.getOrPut(shape) { game.spriteSheet(shape, decode) }

    companion object {
        /** Quanto si può andare oltre i bordi della mappa, in pixel del gioco. */
        const val MARGIN = 200
        private val CUTAWAYS = listOf(null, 39, 79, 119)
    }
}
