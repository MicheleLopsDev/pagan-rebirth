package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.data.Weapon
import io.github.michelelopsdev.paganrebirth.engine.usecode.Fade
import io.github.michelelopsdev.paganrebirth.engine.usecode.IntrinsicTable
import io.github.michelelopsdev.paganrebirth.engine.usecode.Intrinsics
import io.github.michelelopsdev.paganrebirth.engine.usecode.Translator
import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent
import io.github.michelelopsdev.paganrebirth.engine.usecode.Usecode
import io.github.michelelopsdev.paganrebirth.engine.usecode.traceText
import io.github.michelelopsdev.paganrebirth.engine.world.Stats
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.WorldSource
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
     * cauto, salto al primo tick), ognuno fino al successivo. Nella mappa 3 dalla spiaggia: corre a nord fino al muro,
     * salta e si arrampica in cima (40), cammina sopra, salta da fermo, corre a sud e cade giù dal bordo (40),
     * corre a est con un salto in corsa, passi cauti a ovest, cammina e corre a sud fermandosi prima dell'acqua.
     */
    val AVATAR_SCRIPT = listOf(
        Command(0, -1), Command(30, 0, run = true), Command(170, -1), Command(185, 0, jump = true), Command(215, 0),
        Command(260, -1), Command(275, -1, jump = true), Command(300, 4, run = true), Command(400, -1),
        Command(410, 2, run = true), Command(440, 2, run = true, jump = true), Command(480, -1),
        Command(490, 6, careful = true), Command(520, 4), Command(540, 4, run = true), Command(560, -1),
    )

    /** Un comando di [AVATAR_SCRIPT]: il salto vale solo nel primo tick (come i due tasti premuti insieme). */
    data class Command(val from: Int, val dir: Int, val run: Boolean = false, val careful: Boolean = false, val jump: Boolean = false)

    /** Il comando di [AVATAR_SCRIPT] al tick [t]. */
    fun scriptAt(t: Int): AvatarInput {
        val c = AVATAR_SCRIPT.last { it.from <= t }
        return AvatarInput(dir = c.dir.takeIf { it >= 0 }, run = c.run, careful = c.careful, jump = c.jump && t == c.from)
    }

    fun run(
        world: World,
        stats: Stats,
        usecode: Usecode,
        ticks: Int = TICKS,
        newGame: Boolean = true,
        input: (Int) -> AvatarInput = { AvatarInput.NONE },
        /** Le altre mappe (come nel gioco vero: gli script vedono anche le persone che stanno lì). */
        source: WorldSource? = null,
        /** L'orologio da cui si parte (`--run-travel` parte a pochi secondi dalle 10). */
        startClock: Int = GameTick.NEW_GAME_CLOCK,
        /** Prima di ogni tick (da 0): per chiedere lavoro al gioco come farebbe uno script (`--run-travel`). */
        before: (GameTick, Int) -> Unit = { _, _ -> },
        /** Riceve la partita alla fine (per salvarla: `--save-check`). */
        finished: (GameTick) -> Unit = {},
        /** Le armi della tabella di U8.EXE (vuota: i numeri approssimati del fork). */
        weapons: List<Weapon> = emptyList(),
        /** Chi si sceglie quando il gioco chiede un bersaglio (0: nessuno, come chiudere il mirino). */
        target: () -> Int = { 0 },
        /** La traduzione (le tracce restano uguali: gli script vedono sempre l'inglese, docs/26). */
        translator: Translator? = null,
        trace: (String) -> Unit = {},
    ): OpeningReport {
        val logged = Intrinsics { call ->
            trace("C ${call.pid} ${call.number} ${call.args.toHex()}")
            IntrinsicTable.call(call).also { trace("= ${call.number} ${(it ?: 0).toLong() and 0xFFFFFFFFL}") }
        }
        val game = GameTick(world, stats, usecode, logged, trace, newGame, startClock = startClock, source = source)
        game.weapons = weapons
        game.vm.translator = translator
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
            before(game, t)
            game.step(input(t))
            val world = game.world // (la mappa dove si è adesso)
            while (vm.events.isNotEmpty()) {
                val e = vm.events.removeFirst()
                trace("U ${e.traceText()}")
                when (e) {
                    is UiEvent.Bark -> vm.finish(e.pid, 0).also { barks++ }
                    is UiEvent.Read -> vm.finish(e.pid, 0)
                    is UiEvent.Target -> vm.finish(e.pid, target())
                    is UiEvent.Ask -> vm.answer(e.pid, e.options, maxOf(e.options.size - 1, 0), e.shown).also { asks++ }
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
        finished(game)
        return OpeningReport(ticks, barks, asks, vm.errors, vm.running(), vm.missing.toMap())
    }

    private fun ByteArray.toHex() = joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }
}
