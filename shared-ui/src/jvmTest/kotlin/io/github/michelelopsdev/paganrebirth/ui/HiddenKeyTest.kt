package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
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
        view.changeOptions(view.options.copy(lights = false, enemyHealth = false, hoverMode = 0))
        val w = view.session.world
        val av = w.get(AVATAR)!!
        // Una chiave dietro una cosa (non una persona) vicino all'Avatar: si prova dietro le cose lì intorno.
        val key = w.add(MapItem(shape = HiddenKeys.KEY, frame = 0, x = av.x, y = av.y, z = av.z), onMap = true)
        val near = w.area(av.x, av.y, 200).filter { it != key && it >= 256 }
        var found: Pair<HiddenKeys.Key, Int>? = null
        search@ for (id in near) for (dx in -40..0 step 8) for (dy in -40..0 step 8) {
            val it = w.get(id) ?: continue
            w.set(key, w.get(key)!!.copy(x = it.x + dx, y = it.y + dy, z = it.z))
            view.update(1f / 30)
            val width = view.render(640, 400).buffer.width
            val k = view.hiddenKeys.keys.firstOrNull { k -> k.id == key } ?: continue
            val i = k.hidden.first()
            val cover = view.mapThingAt(i % width, i / width) ?: continue
            if (cover == key || w.index(cover)?.let { c -> w.entry(c).traits.actor } != false) continue
            found = k to cover
            break@search
        }
        val (k, cover) = assertNotNull(found, "una cosa vicina copre la chiave")
        val lit = view.render(640, 400).buffer.argb.copyOf()
        view.changeOptions(view.options.copy(hiddenKeys = false))
        val plain = view.render(640, 400).buffer.argb
        assertTrue(lit.indices.any { lit[it] != plain[it] }, "il bordo della chiave si vede attraverso la cosa $cover")
        assertTrue(view.hiddenKeys.keys.isEmpty(), "spenta niente chiavi")
        view.changeOptions(view.options.copy(hiddenKeys = true))
        val width = view.render(640, 400).buffer.width
        // Un clic sulla cosa che la copre, sopra un pixel coperto della chiave, prende la chiave.
        val i = k.hidden.first()
        assertEquals(key, view.hiddenUnder(i % width, i / width, cover), "il clic prende la chiave")
        // Lontana dall'Avatar niente.
        w.set(key, w.get(key)!!.copy(x = av.x + 2000, y = av.y + 2000))
        view.update(1f / 30)
        view.render(640, 400)
        assertTrue(view.hiddenKeys.keys.none { it.id == key })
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
    }
}
