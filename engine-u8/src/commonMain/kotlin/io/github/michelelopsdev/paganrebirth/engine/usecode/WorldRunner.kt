package io.github.michelelopsdev.paganrebirth.engine.usecode

import io.github.michelelopsdev.paganrebirth.engine.world.Stats
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.searchArea
import io.github.michelelopsdev.paganrebirth.engine.world.tickActing

/** Com'è andata la prova sul mondo: quante cose, quanti eventi, quante frasi e domande, errori, funzioni mancanti. */
data class WorldRunReport(val items: Int, val events: Int, val barks: Int, val asks: Int, val errors: Int, val missing: Map<Int, Int>)

/**
 * Fa "guarda" e "usa" su ogni cosa entro [WorldRunner.RANGE] dall'Avatar, una dopo l'altra nello stesso mondo, con
 * le funzioni native vere, e scrive una traccia riga per riga, uguale a quella del programma di confronto con il fork
 * (docs/19, punto 3.2): `A` le cose, `I` ogni evento, `C` e `=` ogni chiamata con il suo risultato, `U` quello che
 * vede il giocatore (le frasi si leggono subito, alle domande si dà l'ultima risposta), `Q` il lavoro per il gioco,
 * `R` errori e processi alla fine, `D` le cose cambiate. Le azioni dei personaggi vanno avanti davvero, un passo per
 * tick prima degli script ([tickActing]); camminate, telecamera ed effetti si danno per fatti subito
 * ([InstantRequests]). Ci sono tutte le funzioni native, anche quelle della palette.
 */
object WorldRunner {
    const val RANGE = 2048
    const val MAX_TICKS = 30

    fun run(world: World, stats: Stats, usecode: Usecode, range: Int = RANGE, translator: Translator? = null, trace: (String) -> Unit = {}): WorldRunReport {
        val logged = Intrinsics { call ->
            trace("C ${call.pid} ${call.number} ${call.args.toHex()}")
            IntrinsicTable.call(call).also { trace("= ${call.number} ${(it ?: 0).toLong() and 0xFFFFFFFFL}") }
        }
        val vm = UsecodeVm(usecode, WorldHost(world, stats), logged)
        vm.translator = translator
        world.takeDirty()
        val av = world.get(World.AVATAR) ?: return WorldRunReport(0, 0, 0, 0, 0, emptyMap())
        val items = world.searchArea(av.x, av.y, range)
        trace("A ${items.size} ${items.joinToString(" ")}")
        var barks = 0
        var asks = 0
        for (id in items) for (event in listOf(UsecodeEvent.LOOK, UsecodeEvent.USE)) {
            val shape = world.get(id)?.shape ?: 0
            trace("I $id $shape $event ${vm.itemEvent(id, event) ?: 0}")
            fun drain() {
                while (vm.events.isNotEmpty()) {
                    val e = vm.events.removeFirst()
                    trace("U ${e.traceText()}")
                    when (e) {
                        is UiEvent.Bark -> vm.finish(e.pid, 0).also { barks++ }
                        is UiEvent.Read -> vm.finish(e.pid, 0)
                        is UiEvent.Target -> vm.finish(e.pid, 0)
                        is UiEvent.Ask -> vm.answer(e.pid, e.options, maxOf(e.options.size - 1, 0), e.shown).also { asks++ }
                        is UiEvent.Slider -> vm.finish(e.pid, e.min and 0xFFFF)
                        else -> Unit
                    }
                }
                // Il lavoro con un processo che il gioco finirebbe a cose fatte: fatto subito.
                val work = vm.requests.toList()
                vm.requests.clear()
                for (r in work) {
                    trace("Q ${r.traceText()}")
                    InstantRequests.settle(vm, r)
                }
            }
            drain()
            var t = 0
            while (vm.running() > 0 && t < MAX_TICKS) {
                // Le azioni in corso, come il tick del gioco prima degli script.
                world.tickActing()
                for (pid in world.people.ended.toList().also { world.people.ended.clear() }) vm.finish(pid, 0)
                vm.tick()
                t++
                drain()
            }
            trace("R ${vm.errors} ${vm.running()} $t")
            for (i in world.takeDirty()) {
                val e = world.entry(i)
                val it = e.item
                trace("D ${world.id(i)} ${it.shape} ${it.frame} ${it.x} ${it.y} ${it.z} ${it.flags} ${it.quality} ${it.npcnum} ${it.mapnum} ${e.parent ?: "-"} ${e.void} ${e.gone}")
            }
            vm.killAll()
        }
        return WorldRunReport(items.size, items.size * 2, barks, asks, vm.errors, vm.missing.toMap())
    }

    private fun ByteArray.toHex() = joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }
}
