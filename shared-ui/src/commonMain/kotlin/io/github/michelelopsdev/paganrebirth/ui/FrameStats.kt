package io.github.michelelopsdev.paganrebirth.ui

import kotlin.time.TimeSource

/**
 * La velocità sul telefono (docs/60): immagini al secondo e millisecondi per disegnarne una, scritti ogni 10 secondi
 * nel log (su Android `println` finisce in logcat). Il giocatore non vede niente.
 */
class FrameStats(private val log: (String) -> Unit = ::println) {
    private var since = -1L
    private var frames = 0
    private var renders = 0
    private var renderNanos = 0L

    /** Un'immagine dello schermo al tempo [now] (nanosecondi). */
    fun frame(now: Long) {
        if (since < 0) since = now
        frames++
        val span = now - since
        if (span < PERIOD) return
        val fps = frames * 1e9 / span
        val ms = if (renders > 0) renderNanos / 1e6 / renders else 0.0
        log("pagan: ${fps.toInt()} immagini al secondo, ${(ms * 10).toInt() / 10.0} ms per disegnare ($renders disegni)")
        since = now
        frames = 0
        renders = 0
        renderNanos = 0
    }

    /** Misura quanto ci mette [draw]. */
    fun <T> timed(draw: () -> T): T {
        val start = TimeSource.Monotonic.markNow()
        val r = draw()
        renderNanos += start.elapsedNow().inWholeNanoseconds
        renders++
        return r
    }

    private companion object {
        const val PERIOD = 10_000_000_000L
    }
}
