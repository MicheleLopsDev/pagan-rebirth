// Porting di crates/u8engine/src/usecode/intrinsics/palette.rs.
package io.github.michelelopsdev.paganrebirth.engine.usecode

/**
 * Le funzioni `PaletteFaderProcess::` e `invertScreen`: dissolvenze a nero e a bianco, tinte (temporali), lampi e
 * schermo capovolto, con [Fade] e [Inverter]. Ognuna dà un processo che finisce con lei, che gli script aspettano.
 */
object PaletteIntrinsics {
    /** Avvia una dissolvenza e dà un processo che dura altrettanto (0 se ne corre una più importante). */
    private fun run(c: IntrinsicCall, from: IntArray, to: IntArray, ticks: Int, priority: Int): Int {
        if (!c.vm.fade.start(from, to, ticks, priority)) return 0
        return c.vm.spawnTimer(0, ticks + 1)
    }

    /** I tick dati come primo argomento (se c'è), se no quelli soliti. */
    private fun ticks(c: IntrinsicCall): Int = if (c.args.size >= 2) c.arg2(0) else Fade.BLACK_TICKS

    private val WHITE = Fade.solid(255, 255, 255, 0)

    fun toBlack(c: IntrinsicCall): Int = run(c, c.vm.fade.matrix, Fade.BLACK, ticks(c), Fade.PRIORITY_FADE)

    fun fromBlack(c: IntrinsicCall): Int = run(c, Fade.BLACK, c.vm.fade.settled(), ticks(c), Fade.PRIORITY_FADE)

    fun toWhite(c: IntrinsicCall): Int = run(c, c.vm.fade.matrix, WHITE, Fade.BLACK_TICKS, Fade.PRIORITY_FADE)

    fun fromWhite(c: IntrinsicCall): Int = run(c, WHITE, c.vm.fade.settled(), Fade.BLACK_TICKS, Fade.PRIORITY_FADE)

    /** fadeToPaletteTransform(tinta, priorità): 3 pioggia, 4 tempesta di fuoco, 5 saturato...; 0 torna normale. */
    fun toTransform(c: IntrinsicCall): Int {
        val t = c.arg2(0)
        val priority = c.argS(2)
        // (Si mostra la tinta che vuole l'opzione della tempesta; resta segnata quella chiesta.)
        val pid = run(c, c.vm.fade.matrix, Fade.transform(c.vm.fade.shown(t)), Fade.TRANSFORM_TICKS, priority)
        if (pid != 0) c.vm.fade.transform = t
        return pid
    }

    /** invertScreen: lo schermo si capovolge (o torna dritto); un processo che finisce quando ha finito. */
    fun invertScreen(c: IntrinsicCall): Int {
        val live = c.vm.inverterPid?.takeIf { c.vm.alive(it) }
        c.vm.inverter.toggle(live != null)
        val pid = live ?: c.vm.spawnExternal(0, 0)
        c.vm.inverterPid = pid
        return pid
    }

    /** Un lampo (PAL.C LightningBolt): tutto bianco, che torna indietro di 4 passi su 63 a tick. */
    fun lightning(c: IntrinsicCall): Int = run(c, WHITE, c.vm.fade.settled(), Fade.LIGHTNING_TICKS, Fade.PRIORITY_LIGHTNING)
}
