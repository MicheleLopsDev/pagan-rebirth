package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFlag
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.PaintMarks
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteSheet
import io.github.michelelopsdev.paganrebirth.engine.render.turn.TurnRenderer
import io.github.michelelopsdev.paganrebirth.engine.render.turn.Xform
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import java.util.stream.IntStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * La vista girata a Tenebrae (docs/32, blocco 20-4): case con i tetti, lampioni con le lampade sui pali, dai
 * quattro lati. Con la cartella estratta games/u8/estratto; senza, non fa nulla. PAGAN_TURN_SHOTS=cartella salva
 * le immagini.
 */
class RealTurnViewTest {
    private val folder = File("../games/u8/estratto")

    private fun decode(png: ByteArray): IntArray? {
        val image = ImageIO.read(ByteArrayInputStream(png)) ?: return null
        return image.getRGB(0, 0, image.width, image.height, null, 0, image.width)
    }

    @Test
    fun `tenebrae dai quattro lati`() {
        if (!folder.resolve("catalog.json").isFile) return
        val game = assertIs<Opening.Ready>(ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() }).game
        val scene = game.scene(3)
        val sheets = HashMap<Int, SpriteSheet?>()
        val renderer = TurnRenderer({ s -> sheets.getOrPut(s) { game.spriteSheet(s, ::decode) } }, 4) { n, job ->
            IntStream.range(0, n).parallel().forEach { job(it) }
        }.also { it.black = game.colours[0] }
        // Un lampione di Tenebrae, tra le case.
        val lamp = scene.entries.filter { !it.gone && it.item.shape == 690 }.minBy { it.item.x + it.item.y }.item
        val target = FrameBuffer(320, 200)
        val marks = PaintMarks()
        renderer.render(target, Xform(lamp.x, lamp.y, lamp.z, 90f, 320, 200), scene, null, { _, _ -> null }, marks)
        assertTrue(renderer.lastCrowns > 0, "le lampade stanno sui pali")
        // E una casa col tetto, nella città (mappa 41): il primo pezzo di tetto di tegole (412) che diventa un tetto intero.
        val town = game.scene(41)
        val roof = town.entries.filter { !it.gone && it.info.has(ShapeFlag.ROOF) && it.info.z == 0 && it.info.x >= 2 && it.info.y >= 2 && it.item.z >= 32 && it.item.shape == 412 }
            .take(400).firstOrNull {
                renderer.render(target, Xform(it.item.x, it.item.y, it.item.z, 90f, 320, 200), town, null, { _, _ -> null }, marks)
                renderer.lastRoofs > 0
            }?.item
        assertTrue(roof != null, "un tetto spiovente diventa intero")
        for ((name, at) in listOf("lampione" to (scene to lamp), "casa" to (town to roof!!))) for (angle in listOf(45f, 90f, 180f, 270f)) {
            renderer.render(target, Xform(at.second.x, at.second.y, at.second.z, angle, 320, 200), at.first, null, { _, _ -> null }, marks)
            val lit = target.argb.count { it and 0xFFFFFF != 0 }.toFloat() / target.argb.size
            assertTrue(lit > 0.6f, "$name girata di $angle gradi si vede ($lit)")
            System.getenv("PAGAN_TURN_SHOTS")?.let(::File)?.let { dir ->
                dir.mkdirs()
                val image = BufferedImage(320, 200, BufferedImage.TYPE_INT_RGB)
                image.setRGB(0, 0, 320, 200, target.argb, 0, 320)
                ImageIO.write(image, "png", dir.resolve("$name-${angle.toInt()}.png"))
            }
        }
    }
}
