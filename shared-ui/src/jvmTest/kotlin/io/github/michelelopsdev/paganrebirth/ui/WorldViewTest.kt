package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.CatalogFileJson
import io.github.michelelopsdev.paganrebirth.content.CatalogJson
import io.github.michelelopsdev.paganrebirth.content.CatalogOutput
import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.content.graphics.FrameJson
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsJson
import io.github.michelelopsdev.paganrebirth.content.graphics.ShapeInfoJson
import io.github.michelelopsdev.paganrebirth.content.graphics.ShapeSheetJson
import io.github.michelelopsdev.paganrebirth.content.graphics.TypeFlagJson
import io.github.michelelopsdev.paganrebirth.content.world.MapItemJson
import io.github.michelelopsdev.paganrebirth.content.world.MapJson
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlinx.serialization.encodeToString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class WorldViewTest {
    private val red = 0xFFFF0000.toInt()

    private fun png(width: Int, height: Int, color: Int): ByteArray {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        image.setRGB(0, 0, width, height, IntArray(width * height) { color }, 0, width)
        return ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()
    }

    // Due mappe: la 3 con una shape rossa 4 x 4 a (64, 64, 0), la 5 vuota.
    private val files: Map<String, ByteArray> = run {
        fun json(value: String) = value.encodeToByteArray()
        val catalog = CatalogJson(null, CatalogOutput.EXTRACTOR_VERSION, 2, 0, listOf("maps/003.json", "maps/005.json").map { CatalogFileJson(it, 0, "") })
        mapOf(
            CatalogOutput.FILE to json(GraphicsJson.json.encodeToString(catalog)),
            "typeflag.json" to json(GraphicsJson.json.encodeToString(TypeFlagJson(List(2) { ShapeInfoJson(shape = it, raw = "0000000000000000") }))),
            "maps/003.json" to json(GraphicsJson.json.encodeToString(MapJson(3, listOf(MapItemJson(x = 64, y = 64, shape = 1))))),
            "maps/005.json" to json(GraphicsJson.json.encodeToString(MapJson(5, emptyList()))),
            "shapes/0001.json" to json(GraphicsJson.json.encodeToString(ShapeSheetJson(1, 4, 4, frames = listOf(FrameJson(0, 0, 4, 4, 3, 3))))),
            "shapes/0001.png" to png(4, 4, red),
        )
    }

    private fun view() = WorldView(assertIs<Opening.Ready>(ExtractedGame.open { files[it] }).game)

    @Test
    fun `si apre sulla prima mappa e la disegna`() {
        val view = view()
        assertEquals(listOf(3, 5), view.maps)
        assertEquals(3, view.map)
        // Senza Avatar la vista parte dal centro della mappa: lo sprite (aggancio in 0, 16) è nel mezzo.
        val frame = view.render(200, 100)
        assertEquals(2.0f, frame.zoom)
        val buffer = frame.buffer
        assertTrue(buffer.argb.count { it == red } == 16, "pixel rossi: ${buffer.argb.count { it == red }}")
        assertTrue(view.status(200, 100).startsWith("Mappa 3 ·"))
    }

    @Test
    fun `mappe in giro, tetti a gradini, mappa vuota`() {
        val view = view()
        view.nextMap(1)
        assertEquals(5, view.map)
        assertTrue(view.isEmpty)
        assertTrue(view.status(200, 100).endsWith("niente da mostrare"))
        view.nextMap(1)
        assertEquals(3, view.map)
        view.nextMap(-1)
        assertEquals(5, view.map)
        val cuts = List(5) { view.cutaway.also { view.cycleRoofs() } }
        assertEquals(listOf(null, 39, 79, 119, null), cuts)
    }
}
