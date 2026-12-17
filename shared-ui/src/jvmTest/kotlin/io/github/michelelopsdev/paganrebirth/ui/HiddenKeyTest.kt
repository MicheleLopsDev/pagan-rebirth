package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * Le chiavi nascoste e la domanda del richiamo (docs/34, blocco 22-2), sulla scena di Devon. Con la cartella estratta
 * games/u8/estratto; senza, non fa nulla.
 */
class HiddenKeyTest {
    private val folder = File("../games/u8/estratto")

    private fun view(): WorldView? {
        if (!folder.resolve("catalog.json").isFile) return null
        val opening = ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() }
        return WorldView((opening as Opening.Ready).game).also { it.render(640, 400) }
    }

    @Test
    fun `una chiave nascosta dietro qualcosa si vede e si prende`() {
        val view = view() ?: return
        view.changeOptions(view.options.copy(lights = false, enemyHealth = false))
        val w = view.session.world
        val av = w.get(AVATAR)!!
        // Una chiave dietro una cosa grande vicino all'Avatar: si prova con le cose lì intorno finché una la copre.
        val key = w.add(MapItem(shape = HiddenKeys.KEY, frame = 0, x = av.x, y = av.y, z = av.z), onMap = true)
        val near = w.area(av.x, av.y, 160).filter { it != AVATAR && it != key && it >= 256 }
        var cover: Int? = null
        for (id in near) {
            val it = w.get(id) ?: continue
            w.set(key, w.get(key)!!.copy(x = it.x - 16, y = it.y - 16, z = it.z))
            view.update(1f / 30)
            view.render(640, 400)
            if (view.hiddenKeys.keys.any { k -> k.id == key }) {
                cover = id
                break
            }
        }
        if (cover == null) return println("nessuna cosa vicina copre la chiave")
        val k = view.hiddenKeys.keys.first { it.id == key }
        val lit = view.render(640, 400).buffer.argb.copyOf()
        view.changeOptions(view.options.copy(hiddenKeys = false))
        val plain = view.render(640, 400).buffer.argb
        val changed = lit.indices.count { lit[it] != plain[it] }
        assertTrue(changed > 0, "il bordo della chiave si vede attraverso la cosa $cover")
        assertTrue(view.hiddenKeys.keys.isEmpty(), "spenta niente chiavi")
        view.changeOptions(view.options.copy(hiddenKeys = true))
        view.render(640, 400)
        // Un clic sulla cosa che la copre, sopra un pixel coperto della chiave, prende la chiave.
        val i = k.hidden.first()
        val x = i % 320.coerceAtLeast(1)
        val width = view.render(640, 400).buffer.width
        val (bx, by) = i % width to i / width
        assertEquals(key, view.hiddenUnder(bx, by, cover), "il clic prende la chiave")
        // Lontana dall'Avatar niente.
        w.set(key, w.get(key)!!.copy(x = av.x + 2000, y = av.y + 2000))
        view.update(1f / 30)
        view.render(640, 400)
        assertTrue(view.hiddenKeys.keys.none { it.id == key })
        if (x < 0) println(x)
    }

    @Test
    fun `la domanda del richiamo va sopra l'Avatar`() {
        val view = view() ?: return
        val s = view.session
        val w = s.world
        val av = w.get(AVATAR)!!
        val recall = w.add(MapItem(shape = GameSession.RECALL, x = av.x + 64, y = av.y, z = av.z), onMap = true)
        val ask = UiEvent.Bark(7, recall, "What is your destination?")
        s.recallAbove = true
        assertEquals(AVATAR, (s.shownAt(ask) as UiEvent.Bark).item)
        assertEquals(recall, (s.shownAt(ask.copy(text = "Something else")) as UiEvent.Bark).item, "le altre frasi restano")
        s.recallAbove = false
        assertNotEquals(AVATAR, (s.shownAt(ask) as UiEvent.Bark).item, "spenta resta sull'oggetto")
        if (abs(0) > 0) println()
    }
}
