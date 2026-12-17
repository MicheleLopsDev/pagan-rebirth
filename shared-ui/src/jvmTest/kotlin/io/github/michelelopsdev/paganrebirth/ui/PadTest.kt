package io.github.michelelopsdev.paganrebirth.ui

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** La logica del pad, con i test del fork (u8view/src/pad.rs). */
class PadTest {
    @Test
    fun `gli stick camminano in otto direzioni a tre andature`() {
        val ways = listOf((0 to -1) to 7, (1 to -1) to 0, (1 to 0) to 1, (1 to 1) to 2, (0 to 1) to 3, (-1 to 1) to 4,
            (-1 to 0) to 5, (-1 to -1) to 6)
        for ((axes, facing) in ways) {
            val (ax, ay) = axes
            assertEquals(facing, Controls.facingOf(ax, ay), "le frecce sono d'accordo")
            val (x, y) = ax.toFloat() to ay.toFloat()
            for ((tilt, run, careful) in listOf(Triple(0.2f, false, true), Triple(0.6f, false, false), Triple(1f, true, false))) {
                val k = tilt / kotlin.math.hypot(x, y)
                assertEquals(PadWalk(facing, run, careful), stickWalk(Stick(x * k, y * k)), "$ax,$ay a $tilt")
            }
        }
        // (Un po' fuori dall'asse va lo stesso lungo l'asse.)
        assertEquals(1, stickWalk(Stick(0.95f, 0.2f))?.dir)
        assertNull(stickWalk(Stick.STILL))
    }

    @Test
    fun `la zona morta e rotonda e parte da zero`() {
        assertEquals(Stick.STILL, deadzone(Stick(0.15f, 0.1f), 0.2f), "dentro: niente")
        assertEquals(Stick.STILL, deadzone(Stick(0.14f, 0.14f), 0.2f), "rotonda, non quadrata")
        val a = deadzone(Stick(0.21f, 0f), 0.2f)
        assertTrue(a.x > 0f && a.x < 0.02f && a.y == 0f, "appena fuori: poco (${a.x})")
        assertEquals(Stick(1f, 0f), deadzone(Stick(1f, 0f), 0.2f), "tutto: tutto")
        val b = deadzone(Stick(0.6f, 0.6f), 0.2f)
        assertTrue(abs(b.x - b.y) < 1e-6 && b.tilt > 0.6f, "tiene la direzione")
        assertTrue(deadzone(Stick(1f, 1f), 0.2f).tilt <= 1.0001f, "mai oltre il pieno")
    }

    @Test
    fun `il puntatore va piu veloce piu si inclina e resta nella finestra`() {
        val (a, _) = movePointer(640.0, 400.0, Stick(0.3f, 0f), 0.1f, 0.5f, 1280.0, 800.0)
        val (b, _) = movePointer(640.0, 400.0, Stick(0.6f, 0f), 0.1f, 0.5f, 1280.0, 800.0)
        assertTrue(a > 640.0 && b - 640.0 > 2 * (a - 640.0), "più del doppio per il doppio dell'inclinazione")
        assertEquals(640.0 to 400.0, movePointer(640.0, 400.0, Stick.STILL, 0.1f, 0.5f, 1280.0, 800.0), "fermo")
        assertEquals(0.0 to 799.0, movePointer(10.0, 790.0, Stick(-1f, 1f), 1f, 1f, 1280.0, 800.0), "dentro")
        assertEquals(1279.0 to 0.0, movePointer(1270.0, 5.0, Stick(1f, -1f), 1f, 1f, 1280.0, 800.0))
    }

    @Test
    fun `il puntatore ha la stessa sensazione su uno schermo piu grande`() {
        val (a, _) = movePointer(0.0, 0.0, Stick(1f, 0f), 0.1f, 0.5f, 1280.0, 800.0)
        val (b, _) = movePointer(0.0, 0.0, Stick(1f, 0f), 0.1f, 0.5f, 1920.0, 1080.0)
        assertTrue(abs(a - 150.0) < 1e-3 && abs(b / a - 1080.0 / 800.0) < 1e-6, "$a $b")
    }

    @Test
    fun `ogni tasto e legato`() {
        val play = listOf(
            Btn.A to Act.MouseLeft, Btn.B to Act.Key(PadCommand.CLOSE), Btn.X to Act.UseOrStrike,
            Btn.Y to Act.Key(PadCommand.BACKPACK), Btn.LB to Act.Key(PadCommand.PAPERDOLL),
            Btn.RB to Act.JumpOrKick, Btn.LT to Act.Key(PadCommand.COMBAT), Btn.RT to Act.Idle,
            Btn.START to Act.Key(PadCommand.MENU), Btn.BACK to Act.Key(PadCommand.DIARY),
            Btn.L3 to Act.Key(PadCommand.RECENTRE), Btn.R3 to Act.Home, Btn.D_UP to Act.Walk(0, -1),
            Btn.D_DOWN to Act.Walk(0, 1), Btn.D_LEFT to Act.Walk(-1, 0), Btn.D_RIGHT to Act.Walk(1, 0),
        )
        for ((b, a) in play) assertEquals(a, bind(b).act, "$b")
        assertEquals(Nav.Accept, bind(Btn.A).nav)
        for (b in listOf(Btn.B, Btn.START, Btn.BACK)) assertEquals(Nav.Back, bind(b).nav, "$b")
        assertEquals(Nav.Step(-1) to Nav.Step(1), bind(Btn.D_UP).nav to bind(Btn.D_DOWN).nav)
        assertEquals(Btn.entries.toSet(), BINDS.map { it.btn }.toSet(), "ogni tasto una volta")
        assertEquals(Btn.entries.size, BINDS.size)
    }

    @Test
    fun `un puntatore fermo non fa camminare`() {
        val pointer = PadWalk(3, run = true, careful = false)
        assertNull(steer(null, pointer, false))
        assertEquals(pointer, steer(null, pointer, true))
        val pad = Pad()
        assertNull(pad.walk())
        assertNull(steer(pad.walk(), pointer, false), "niente tenuto, niente inclinato")
        pad.dpad(1, 0, true)
        pad.dpad(0, -1, true)
        assertEquals(PadWalk(0, run = false, careful = false), steer(pad.walk(), pointer, true), "su e destra: nord-est, al passo")
        pad.dpad(1, 0, false)
        assertEquals(PadWalk(7, run = false, careful = false), pad.walk())
        pad.sticks = listOf(Stick(0f, 0.5f), Stick.STILL)
        assertEquals(3, pad.walk()?.dir, "lo stick prima della croce")
        pad.swap = true
        assertEquals(7, pad.walk()?.dir, "scambiati: cammina lo stick destro")
        assertNotEquals(Stick.STILL, pad.pointerStick(), "e il sinistro muove il puntatore")
    }

    @Test
    fun `un puntatore fermo non mira`() {
        assertEquals(Aim.FACING, aim(walking = false, pointed = false))
        assertEquals(Aim.WALK, aim(walking = true, pointed = true))
        assertEquals(Aim.POINTER, aim(walking = false, pointed = true))
    }

    @Test
    fun `un pad alla volta`() {
        val f = Follow()
        val presses = mutableListOf<PadEvent>()
        for ((k, b) in listOf(Btn.Y, Btn.START, Btn.RB).withIndex()) {
            val t = 100L * k
            for (pad in listOf(7, 9)) {
                presses += f.event(pad, Raw.Press(b), t)
                presses += f.event(pad, Raw.Release(b), t)
            }
        }
        fun p(b: Btn) = PadEvent.Press(b)
        fun r(b: Btn) = PadEvent.Release(b)
        assertEquals(listOf(p(Btn.Y), r(Btn.Y), p(Btn.START), r(Btn.START), p(Btn.RB), r(Btn.RB)), presses)
        assertEquals(7, f.pad)
        assertEquals(listOf<PadEvent>(p(Btn.A)), f.event(7, Raw.Press(Btn.A), 500))
        assertTrue(f.event(7, Raw.Press(Btn.A), 510).isEmpty(), "già giù")
        assertTrue(f.event(9, Raw.Press(Btn.X), 2000).isEmpty(), "l'altro, troppo presto")
        assertEquals(listOf(PadEvent.Gone, p(Btn.X)), f.event(9, Raw.Press(Btn.X), 2600), "zitto da 2 s: preso il posto")
        assertEquals(listOf<PadEvent>(PadEvent.Gone), f.event(9, Raw.Gone, 2700))
        assertEquals(listOf<PadEvent>(p(Btn.B)), f.event(7, Raw.Press(Btn.B), 2710), "staccato: un altro subito")
    }

    @Test
    fun `niente pad senza il fuoco della finestra`() {
        val pad = Pad()
        assertEquals(listOf<PadEvent>(PadEvent.Press(Btn.RT)),
            pad.input(listOf(1 to Raw.Press(Btn.RT)), listOf(Stick.STILL, Stick(0.9f, 0f)), true, 0))
        pad.dpad(0, -1, true)
        assertTrue(pad.active())
        assertEquals(listOf<PadEvent>(PadEvent.Gone),
            pad.input(listOf(1 to Raw.Press(Btn.Y)), listOf(Stick(0.9f, 0f), Stick(0.9f, 0f)), false, 0))
        assertTrue(!pad.active(), "stick e croce lasciati")
        assertTrue(pad.input(listOf(1 to Raw.Press(Btn.Y)), null, false, 0).isEmpty(), "niente mentre è via")
        assertTrue(pad.input(listOf(1 to Raw.Release(Btn.RT)), null, true, 0).isEmpty(), "già lasciato")
        assertEquals(listOf<PadEvent>(PadEvent.Press(Btn.Y)), pad.input(listOf(1 to Raw.Press(Btn.Y)), null, true, 0))
    }

    @Test
    fun `i tasti che si cambiano fanno l'azione scelta, i menu restano`() {
        val pad = Pad()
        for (b in REMAPPABLE) assertEquals(bind(b).act, pad.act(b), "di serie: $b")
        pad.actions = DEFAULT_ACTIONS + (Btn.Y to PadAction.JUMP) + (Btn.A to PadAction.NOTHING)
        assertEquals(Act.JumpOrKick, pad.act(Btn.Y))
        assertEquals(Act.Idle, pad.act(Btn.A))
        assertEquals(Nav.Accept, bind(Btn.A).nav, "nei menu A conferma sempre")
        assertEquals(Act.Key(PadCommand.MENU), pad.act(Btn.START), "Start non si cambia")
    }
}
