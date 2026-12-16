package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.usecode.Fade
import io.github.michelelopsdev.paganrebirth.engine.usecode.IntrinsicTable
import io.github.michelelopsdev.paganrebirth.engine.usecode.Intrinsics
import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent
import io.github.michelelopsdev.paganrebirth.engine.usecode.Usecode
import io.github.michelelopsdev.paganrebirth.engine.usecode.traceText
import io.github.michelelopsdev.paganrebirth.engine.world.Stats
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.takeSounds

/** Com'è andato l'inizio della partita: tick, frasi, domande, errori, processi rimasti, funzioni mancanti. */
data class OpeningReport(val ticks: Int, val barks: Int, val asks: Int, val errors: Int, val running: Int, val missing: Map<Int, Int>)

/**
 * Fa girare l'inizio della partita nuova per [OpeningRunner.TICKS] tick con [GameTick] e scrive una traccia riga per
 * riga, uguale a quella del programma di confronto con il fork (docs/20, punto 3.2): `T` il tick, `E` gli eventi
 * partiti, `C` e `=` le chiamate alle funzioni native, `Q` il lavoro chiesto, `U` quello che vede il giocatore (le
 * frasi si leggono subito, alle domande si dà l'ultima risposta), `S` i suoni dei fotogrammi, `D` le cose cambiate,
 * `K` dove guarda la telecamera quando cambia, `P` la matrice dei colori e `V` lo schermo capovolto quando cambiano, `A`
 * l'Avatar quando cambia (direzione, azione mostrata, ultima azione, occupato), `R` errori e processi alla fine.
 *
 * Con [newGame] falso non parte l'uovo FIRST e l'Avatar segue i comandi di [input] (tick da 0): è `--run-avatar`
 * (docs/21, punto 3.2).
 */
object OpeningRunner {
    const val TICKS = 900

    /** I tick di `--run-avatar`. */
    const val AVATAR_TICKS = 620

    /**
     * I comandi fissi di `--run-avatar`, uguali a quelli del programma di confronto: (dal tick, direzione o -1, corsa,
     * cauto), ognuno fino al successivo. Nella mappa 3 dalla spiaggia: cammina e corre a sud, si ferma, si gira e
     * cammina a nord, passi cauti, corre a est salendo un gradino fino a sbattere, cammina a nord-est, corre a ovest,
     * passi cauti e cammina a nord-ovest.
     */
    val AVATAR_SCRIPT = listOf(
        Quad(0, -1, false, false), Quad(30, 4, false, false), Quad(90, 4, true, false), Quad(120, -1, false, false),
        Quad(140, 0, false, false), Quad(230, 0, false, true), Quad(270, -1, false, false), Quad(280, 2, true, false),
        Quad(380, 1, false, false), Quad(450, 6, true, false), Quad(540, 5, false, true), Quad(580, 7, false, false),
        Quad(600, -1, false, false),
    )

    /** Un comando di [AVATAR_SCRIPT]. */
    data class Quad(val from: Int, val dir: Int, val run: Boolean, val careful: Boolean)

    /** Il comando di [AVATAR_SCRIPT] al tick [t]. */
    fun scriptAt(t: Int): AvatarInput {
        val q = AVATAR_SCRIPT.last { it.from <= t }
        return AvatarInput(dir = q.dir.takeIf { it >= 0 }, run = q.run, careful = q.careful)
    }

    fun run(
        world: World,
        stats: Stats,
        usecode: Usecode,
        ticks: Int = TICKS,
        newGame: Boolean = true,
        input: (Int) -> AvatarInput = { AvatarInput.NONE },
        trace: (String) -> Unit = {},
    ): OpeningReport {
        val logged = Intrinsics { call ->
            trace("C ${call.pid} ${call.number} ${call.args.toHex()}")
            IntrinsicTable.call(call).also { trace("= ${call.number} ${(it ?: 0).toLong() and 0xFFFFFFFFL}") }
        }
        val game = GameTick(world, stats, usecode, logged, trace, newGame)
        val vm = game.vm
        world.takeDirty()
        var barks = 0
        var asks = 0
        var focus: WorldAt? = null
        var colours = Fade.IDENTITY
        var inverted = 0
        var avatarLine = ""
        repeat(ticks) { t ->
            trace("T ${game.tick + 1}")
            game.step(input(t))
            while (vm.events.isNotEmpty()) {
                val e = vm.events.removeFirst()
                trace("U ${e.traceText()}")
                when (e) {
                    is UiEvent.Bark -> vm.finish(e.pid, 0).also { barks++ }
                    is UiEvent.Read -> vm.finish(e.pid, 0)
                    is UiEvent.Target -> vm.finish(e.pid, 0)
                    is UiEvent.Ask -> vm.answer(e.pid, e.options, maxOf(e.options.size - 1, 0)).also { asks++ }
                    is UiEvent.Slider -> vm.finish(e.pid, e.min and 0xFFFF)
                    else -> Unit
                }
            }
            for ((sfx, who, step) in world.takeSounds()) trace("S $sfx $who ${step?.let { if (it) 1 else 0 } ?: "-"}")
            for (i in world.takeDirty()) {
                val e = world.entry(i)
                val it = e.item
                trace("D ${world.id(i)} ${it.shape} ${it.frame} ${it.x} ${it.y} ${it.z} ${it.flags} ${it.quality} ${it.npcnum} ${it.mapnum} ${e.parent ?: "-"} ${e.void} ${e.gone}")
            }
            val f = game.camera.focus(world)
            if (f != focus) {
                trace("K ${f?.let { "${it.first},${it.second},${it.third}" } ?: "-"}")
                focus = f
            }
            val m = vm.fade.matrix
            if (!m.contentEquals(colours)) {
                trace("P ${m.joinToString(" ")}")
                colours = m
            }
            if (vm.inverter.state != inverted) {
                trace("V ${vm.inverter.state}")
                inverted = vm.inverter.state
            }
            game.avatar?.let { a ->
                val l = "A ${a.dir} ${a.action()} ${a.lastAction()} ${a.busy()}"
                if (l != avatarLine) {
                    trace(l)
                    avatarLine = l
                }
            }
        }
        trace("R ${vm.errors} ${vm.running()}")
        return OpeningReport(ticks, barks, asks, vm.errors, vm.running(), vm.missing.toMap())
    }

    private fun ByteArray.toHex() = joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }
}
