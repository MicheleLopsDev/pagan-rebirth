package io.github.michelelopsdev.paganrebirth.ui

import androidx.compose.ui.geometry.Offset
import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** I comandi a tocco del telefono (docs/58) sulla scena di Devon: stick virtuale, pizzico, dito tenuto. */
class TouchTest {
    private val folder = File("../games/u8/estratto")

    private fun view(): WorldView? {
        if (!folder.resolve("catalog.json").isFile) return null
        val v = WorldView((ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() } as Opening.Ready).game, touch = true)
        v.changeOptions(v.options.copy(minimap = false))
        v.render(640, 400)
        return v
    }

    @Test
    fun `lo stick fa camminare e correre verso il bordo, lasciato ferma`() {
        val v = view() ?: return
        assertTrue(v.options.modernControls, "sul telefono i comandi moderni sono accesi")
        v.touchStick(Stick(0.7f, -0.7f))
        val walk = assertNotNull(v.controls.touchWalk, "lo stick a nord-est")
        assertEquals(Controls.facingOf(1, -1), walk.dir)
        assertTrue(walk.run, "verso il bordo corre")
        assertEquals(walk.dir, v.controls.input().dir, "l'Avatar va dove dice lo stick")
        v.touchStick(Stick(0.3f, 0f))
        assertFalse(assertNotNull(v.controls.touchWalk).run, "vicino al centro cammina")
        v.touchStick(Stick(0.05f, 0f))
        assertNull(v.controls.touchWalk, "il pollice che trema non muove")
        v.touchStick(Stick.STILL)
        assertNull(v.controls.touchWalk)
    }

    @Test
    fun `due dita che si allontanano ingrandiscono, che si avvicinano rimpiccioliscono`() {
        val v = view() ?: return
        val touch = TouchInput(v)
        val start = v.camera.zoom(640, 400)
        assertFalse(touch.pinch(Offset(200f, 200f), Offset(300f, 200f)), "il primo contatto non cambia niente")
        assertTrue(touch.pinch(Offset(180f, 200f), Offset(320f, 200f)))
        val bigger = v.camera.zoom(640, 400)
        assertTrue(bigger > start, "più grande: $start -> $bigger")
        assertTrue(touch.pinch(Offset(240f, 200f), Offset(260f, 200f)))
        assertTrue(v.camera.zoom(640, 400) < bigger, "più piccolo")
        touch.end()
        assertFalse(touch.pinching)
    }

    @Test
    fun `il dito tenuto sull'Avatar lo guarda e lasciarlo non e un tocco`() {
        val v = view() ?: return
        val (ax, ay) = assertNotNull(v.avatarPoint())
        v.hover(ax, ay - 10)
        v.leftPress()
        Thread.sleep(WorldView.HOLD_MS + 50)
        v.update(1 / 30f)
        assertFalse(v.following, "su una cosa che si usa non segue")
        assertTrue(v.swallowClick, "ha guardato: lasciare non usa")
    }

    @Test
    fun `un tasto del pad sullo schermo fa come quello vero`() {
        val v = view() ?: return
        v.render(640, 400)
        v.padInput.touch(Btn.RB, true, 1000L) // (RB di serie: salta o calcia)
        v.padInput.touch(Btn.RB, false, 1100L)
        assertTrue(v.controls.input().jump, "RB dallo schermo salta")
    }
}
