package io.github.michelelopsdev.paganrebirth.engine.render

import kotlin.test.Test
import kotlin.test.assertEquals

class CameraTest {
    @Test
    fun `gradini dello zoom e limiti`() {
        val camera = Camera()
        assertEquals(2.0f, camera.zoom(800, 600))
        repeat(20) { camera.zoomIn() }
        assertEquals(8.0f, camera.zoom(800, 600))
        repeat(20) { camera.zoomOut() }
        assertEquals(1.0f, camera.zoom(800, 600))
        // Su uno schermo 4K lo zoom 1 mostrerebbe troppo: non si scende sotto 3840 / 1920.
        assertEquals(2.0f, camera.zoom(3840, 2160))
    }

    @Test
    fun `il rettangolo visto è centrato`() {
        val camera = Camera(centreX = 1000, centreY = 500)
        assertEquals(ScreenRect(800, 350, 401, 301), camera.view(800, 600))
        camera.zoomIn()
        assertEquals(ScreenRect(840, 380, 321, 241), camera.view(800, 600))
    }

    @Test
    fun `spostare, fermarsi ai limiti, guardare un punto`() {
        val camera = Camera()
        camera.move(50, -20, ScreenRect(0, 0, 100, 100))
        assertEquals(50 to 0, camera.centreX to camera.centreY)
        camera.move(500, 500, ScreenRect(0, 0, 100, 100))
        assertEquals(100 to 100, camera.centreX to camera.centreY)
        camera.lookAt(14527, 5887, 8)
        assertEquals(Projection.screenX(14527, 5887) to Projection.screenY(14527, 5887, 8), camera.centreX to camera.centreY)
    }
}
