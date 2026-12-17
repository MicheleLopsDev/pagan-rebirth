package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.render.Outfit
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.addInside
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** L'Avatar vestito (docs/46) con la shape 1 vera: le piastre cambiano solo la tunica, il bagliore c'è, spento niente. */
class AvatarDressTest {
    private val folder = File("../games/u8/estratto")

    @Test
    fun `con le piastre cambia solo la tunica, con l'elmo alato brilla, senza niente e l'originale`() {
        if (!folder.resolve("catalog.json").isFile) return
        val game = (ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() } as Opening.Ready).game
        val orig = assertNotNull(game.spriteSheet(Outfit.AVATAR_SHAPE, ::decodePng))
        val view = WorldView(game)
        view.changeOptions(view.options.copy(showArmour = false, showHelm = false, magicGlow = false))
        view.render(320, 200)
        val world = view.session.world
        val dress = AvatarDress(game.colours, game::anim) { game.spriteSheet(it, ::decodePng) }
        dress.update(world, true, true, true)
        assertNull(dress.dressed, "senza niente indosso: l'originale")

        val plate = world.addInside(MapItem(shape = 523, frame = 0, flags = ItemFlag.CONTAINED or ItemFlag.EQUIPPED), AVATAR)
        assertTrue(dress.update(world, true, true, true))
        val dressed = assertNotNull(dress.dressed)
        assertEquals(orig.frames.size, dressed.frames.size)
        val red = (32..47).map { game.colours[it] or (0xFF shl 24) }.toSet()
        var changed = 0
        for (i in orig.frames.indices) {
            val a = orig.framePixels(i) ?: continue
            val b = assertNotNull(dressed.framePixels(i))
            assertEquals(a.width, b.width)
            for (p in a.argb.indices) if (a.argb[p] != b.argb[p]) {
                assertTrue(a.argb[p] in red, "cambia solo la tunica")
                changed++
            }
        }
        assertTrue(changed > 1000, "pixel della tunica cambiati: $changed")
        assertTrue(!dress.update(world, true, true, true), "uguale: non si rifà")

        // (La testa si trova in piedi: azione 0, in tutte le direzioni.)
        val standing = game.anim(Outfit.AVATAR_SHAPE, 0)!!.frames.map { it.first().frame }.toSet()
        // (L'elmo alato, magico: l'immagine cresce di un pixel per lato e c'è il blu.)
        world.addInside(MapItem(shape = 843, frame = 0, flags = ItemFlag.CONTAINED or ItemFlag.EQUIPPED), AVATAR)
        assertTrue(dress.update(world, true, true, true))
        val glowing = assertNotNull(dress.dressed)
        val blue = game.colours[Outfit.GLOW] or (0xFF shl 24)
        for (f in standing) {
            val a = orig.framePixels(f) ?: continue
            val b = assertNotNull(glowing.framePixels(f))
            assertEquals(a.width + 2, b.width)
            assertTrue(b.argb.any { it == blue }, "bagliore nel fotogramma $f")
        }
        // (Spente le opzioni: di nuovo l'originale.)
        assertTrue(dress.update(world, false, false, false))
        assertNull(dress.dressed)
        assertTrue(plate > 0)
    }
}
