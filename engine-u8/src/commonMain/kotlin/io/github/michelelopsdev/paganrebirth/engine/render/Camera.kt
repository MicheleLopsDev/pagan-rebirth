// Porting di View (centro, zoom, world_view, min_zoom) di crates/u8view/src/view.rs.
package io.github.michelelopsdev.paganrebirth.engine.render

import kotlin.math.ceil
import kotlin.math.floor

/**
 * Dove guarda la vista: il centro sullo schermo del gioco (pixel del gioco) e il gradino dello zoom
 * (pixel della finestra per pixel del gioco). Non sa niente della finestra: le misure arrivano da fuori.
 */
class Camera(var centreX: Int = 0, var centreY: Int = 0, zoomStep: Int = DEFAULT_STEP) {
    var zoomStep: Int = zoomStep.coerceIn(ZOOMS.indices)
        private set

    /** Lo zoom per una finestra di [windowWidth] x [windowHeight]: il gradino scelto, ma mai meno di [minZoom]. */
    fun zoom(windowWidth: Int, windowHeight: Int): Float = maxOf(ZOOMS[zoomStep], minZoom(windowWidth, windowHeight))

    /** Il rettangolo del mondo visto da una finestra di quelle misure, in pixel del gioco interi (un po' arrotondato in fuori). */
    fun view(windowWidth: Int, windowHeight: Int): ScreenRect {
        val zoom = zoom(windowWidth, windowHeight)
        val width = windowWidth / zoom
        val height = windowHeight / zoom
        val left = floor(centreX - width / 2).toInt()
        val top = floor(centreY - height / 2).toInt()
        return ScreenRect(left, top, ceil(width).toInt() + 1, ceil(height).toInt() + 1)
    }

    fun zoomIn() {
        zoomStep = (zoomStep + 1).coerceAtMost(ZOOMS.lastIndex)
    }

    fun zoomOut() {
        zoomStep = (zoomStep - 1).coerceAtLeast(0)
    }

    /** Sceglie il gradino più vicino a [zoom] (per esempio 2 per ogni punto dello schermo, come il fork). */
    fun zoomNear(zoom: Float) {
        zoomStep = ZOOMS.indices.minBy { kotlin.math.abs(ZOOMS[it] - zoom) }
    }

    /** Sposta il centro di ([dx], [dy]) pixel del gioco, senza uscire da [limits] (se c'è). */
    fun move(dx: Int, dy: Int, limits: ScreenRect? = null) {
        centreX += dx
        centreY += dy
        if (limits != null) {
            centreX = centreX.coerceIn(limits.x, limits.right)
            centreY = centreY.coerceIn(limits.y, limits.bottom)
        }
    }

    /** Centra sul punto (x, y, z) del mondo. */
    fun lookAt(x: Int, y: Int, z: Int) {
        centreX = Projection.screenX(x, y)
        centreY = Projection.screenY(x, y, z)
    }

    companion object {
        /** I gradini dello zoom del fork: tutti i valori interi ci sono, così ogni pixel del gioco ha la stessa misura. */
        val ZOOMS = floatArrayOf(1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f, 3.5f, 4.0f, 5.0f, 6.0f, 7.0f, 8.0f)

        /** Si parte da zoom 2, come il fork su uno schermo normale. */
        const val DEFAULT_STEP = 4

        /** Al massimo si vede tanto così (pixel del gioco; l'originale ne mostrava 320 x 200). */
        const val MOST_SEEN_WIDTH = 1920
        const val MOST_SEEN_HEIGHT = 1200

        /** Lo zoom più piccolo per una finestra: su uno schermo grande la mappa non si vede tutta insieme. */
        fun minZoom(windowWidth: Int, windowHeight: Int): Float =
            maxOf(windowWidth.toFloat() / MOST_SEEN_WIDTH, windowHeight.toFloat() / MOST_SEEN_HEIGHT, ZOOMS[0])
    }
}
