package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.game.foesOfAvatar
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import io.github.michelelopsdev.paganrebirth.engine.world.setTarget
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * La barra della salute dei nemici (docs/33, blocco 21-2): una guardia che combatte contro l'Avatar vicino a lui ha la
 * barra, più corta quando è ferita; con l'opzione spenta niente. Con la cartella estratta games/u8/estratto; senza, non
 * fa nulla. PAGAN_BAR_SHOTS=cartella salva l'immagine.
 */
class HealthBarTest {
    private val folder = File("../games/u8/estratto")

    private fun view(): WorldView? {
        if (!folder.resolve("catalog.json").isFile) return null
        val opening = ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() }
        return WorldView((opening as Opening.Ready).game).also { it.render(640, 400) }
    }

    private fun count(b: FrameBuffer, colour: Int): Int = b.argb.count { it == colour }

    @Test
    fun `chi combatte contro l'Avatar ha la barra della salute`() {
        val view = view() ?: return
        view.changeOptions(view.options.copy(lights = false))
        val g = view.session.game ?: return
        val w = g.world
        val id = (2 until 256).first { id ->
            w.get(id) != null && !w.isVoid(id) && g.stats[id]?.let { !it.dead && !it.immortal && !it.invincible } == true
        }
        val av = w.get(AVATAR)!!
        w.set(id, w.get(id)!!.copy(shape = GUARD, frame = 0, x = av.x + 96, y = av.y + 96, z = av.z))
        g.stats[id] = g.stats[id]!!.copy(hp = 30, dex = 20)
        w.setFast(id, true)
        w.setTarget(id, AVATAR)
        repeat(2) { view.update(1f / 30) } // (il gioco va avanti e la scena si aggiorna)
        assertEquals(listOf(id), g.foesOfAvatar(), "la guardia combatte contro l'Avatar")
        val gold = HealthBars.colour(0, -1, 0)
        val red = HealthBars.colour(0, 0, 1)
        val full = view.render(640, 400).buffer
        save(full)
        assertTrue(count(full, gold) >= HealthBars.WIDTH, "il bordo d'oro della barra si vede")
        val whole = count(full, red)
        assertTrue(whole > 0, "la barra è rossa")
        g.stats[id] = g.stats[id]!!.copy(hp = 10)
        val hurt = count(view.render(640, 400).buffer, red)
        assertTrue(hurt in 1 until whole, "ferita la barra si accorcia: da $whole a $hurt pixel")
        view.changeOptions(view.options.copy(enemyHealth = false))
        assertEquals(0, count(view.render(640, 400).buffer, gold), "con l'opzione spenta niente barra")
    }

    private fun save(b: FrameBuffer) {
        val dir = System.getenv("PAGAN_BAR_SHOTS")?.let(::File) ?: return
        dir.mkdirs()
        val image = BufferedImage(b.width, b.height, BufferedImage.TYPE_INT_RGB)
        image.setRGB(0, 0, b.width, b.height, b.argb, 0, b.width)
        ImageIO.write(image, "png", dir.resolve("salute-dei-nemici.png"))
    }

    private companion object {
        const val GUARD = 574
    }
}
