package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.usecode.Request
import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Dormire fino a un'ora (docs/38, blocco 26-3). Nel gioco vero all'inizio i letti dicono "non è il momento di
 * riposare": la frase e la domanda del letto si danno a mano, come le manderebbe il suo script.
 */
class SleepTest {
    private val folder = File("../games/u8/estratto")

    private fun view(): WorldView? {
        if (!folder.resolve("catalog.json").isFile) return null
        val opening = ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() }
        return WorldView((opening as Opening.Ready).game).also { it.render(640, 400) }
    }

    @Test
    fun `il letto chiede fino a che ora e lo script si sveglia a quell'ora`() {
        val view = view() ?: return
        val s = view.session
        val g = s.game!!
        s.italian = false
        val av = s.world.get(AVATAR)!!
        val bed = s.world.add(MapItem(shape = 175, x = av.x + 64, y = av.y, z = av.z), onMap = true)
        val hours = g.hours
        val bark = s.shownAt(UiEvent.Bark(50, bed, "Rest for how many periods of time? ")) as UiEvent.Bark
        assertEquals(AVATAR, bark.item, "la domanda la fa l'Avatar")
        assertTrue(bark.shown.startsWith("It is "), bark.shown)
        val ask = s.shownAt(UiEvent.Ask(51, bed, (0..5).map { "$it" })) as UiEvent.Ask
        assertEquals("Do not rest", ask.shown.last())
        assertEquals(List(5) { "1" } + "0", ask.options, "allo script: dorme o no")
        val period = hours % 24 / SleepUntil.PERIOD_HOURS
        val target = hours - hours % 24 + (period + 2) * SleepUntil.PERIOD_HOURS
        assertEquals(SleepUntil.hourName(target % 24, false), ask.shown[1])
        s.overlay.push(ask)
        assertTrue(view.answer(1))
        assertEquals(target, g.sleepUntil)
        // Lo script del letto poi chiede la sua ora: vale quella scelta.
        g.vm.requests += Request.SetHour(hours + 4)
        g.step()
        assertEquals(target, g.hours)
        assertNull(g.sleepUntil)
    }

    @Test
    fun `non dormire, opzione spenta e altre cose restano come sono`() {
        val view = view() ?: return
        val s = view.session
        val g = s.game!!
        val av = s.world.get(AVATAR)!!
        val bed = s.world.add(MapItem(shape = 175, x = av.x + 64, y = av.y, z = av.z), onMap = true)
        val ask = s.shownAt(UiEvent.Ask(51, bed, (0..5).map { "$it" })) as UiEvent.Ask
        s.overlay.push(ask)
        assertTrue(view.answer(5))
        assertNull(g.sleepUntil, "non dormire")
        val other = UiEvent.Bark(52, AVATAR, "Rest for how many periods of time? ")
        assertSame(other, s.shownAt(other), "solo dei letti")
        view.changeOptions(view.options.copy(sleepUntil = false))
        val plain = UiEvent.Bark(53, bed, "Rest for how many periods of time? ")
        assertSame(plain, s.shownAt(plain), "spenta come l'originale")
    }
}
