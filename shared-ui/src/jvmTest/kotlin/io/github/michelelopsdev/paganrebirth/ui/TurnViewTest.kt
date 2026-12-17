package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.world.World
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.measureTime

/**
 * La vista girata nella finestra (docs/32, blocco 20-3): la scena di Devon vista dagli altri tre lati si disegna, e
 * dal lato originale resta quella di sempre. Con la cartella estratta games/u8/estratto; senza, non fa nulla.
 * PAGAN_TURN_SHOTS=cartella salva le immagini.
 */
class TurnViewTest {
    private val folder = File("../games/u8/estratto")

    private fun view(): WorldView? {
        if (!folder.resolve("catalog.json").isFile) return null
        val opening = ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() }
        return WorldView((opening as Opening.Ready).game).also { it.render(640, 400) }
    }

    private fun lit(b: FrameBuffer): Float = b.argb.count { it and 0xFFFFFF != 0 }.toFloat() / b.argb.size

    private fun save(b: FrameBuffer, name: String) {
        val dir = System.getenv("PAGAN_TURN_SHOTS")?.let(::File) ?: return
        dir.mkdirs()
        val image = BufferedImage(b.width, b.height, BufferedImage.TYPE_INT_RGB)
        image.setRGB(0, 0, b.width, b.height, b.argb, 0, b.width)
        ImageIO.write(image, "png", dir.resolve("$name.png"))
    }

    @Test
    fun `la scena di Devon dai quattro lati`() {
        val view = view() ?: return
        view.changeOptions(view.options.copy(turnView = true, lights = false))
        val straight = view.render(640, 400).buffer.argb.copyOf()
        for (angle in listOf(0f, 45f, 90f, 180f, 270f)) {
            view.turn.fixed = angle
            lateinit var b: FrameBuffer
            val time = measureTime { b = view.render(640, 400).buffer }
            println("angolo $angle: ${time.inWholeMilliseconds} ms, pieno ${"%.2f".format(lit(b))}")
            save(b, "vista-girata-${angle.toInt()}")
            if (angle == 0f) assertTrue(b.argb.contentEquals(straight), "dal lato originale come sempre")
            else {
                assertTrue(lit(b) > 0.6f, "girata di $angle gradi si vede il mondo (${lit(b)})")
                // I clic trovano le cose nell'immagine girata: l'Avatar c'è.
                val found = (0 until b.height).any { y -> (0 until b.width).any { x -> view.mapThingAt(x, y) == World.AVATAR } }
                assertTrue(found, "girata di $angle gradi l'Avatar si trova col clic")
            }
        }
        // Tempi: di nuovo allo stesso angolo, e un giro (un angolo nuovo a ogni immagine).
        view.turn.fixed = 90f
        println("di nuovo a 90: ${measureTime { view.render(640, 400) }.inWholeMilliseconds} ms")
        val spin = measureTime { for (a in 1..30) { view.turn.fixed = a * 3f; view.render(640, 400) } }
        // Con le luci accese la vista girata si illumina senza rompersi.
        view.changeOptions(view.options.copy(lights = true))
        view.turn.fixed = 90f
        assertTrue(lit(view.render(640, 400).buffer) > 0.6f, "girata con le luci")
        println("giro di 30 immagini: ${spin.inWholeMilliseconds / 30} ms l'una")
    }
}
