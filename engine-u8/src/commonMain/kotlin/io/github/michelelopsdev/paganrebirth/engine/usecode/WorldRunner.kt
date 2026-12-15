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
 * ([InstantRequests]). Le funzioni della palette non ci sono ancora e il fork per il confronto le lascia fuori.
 */
object WorldRunner {
    const val RANGE = 2048
    const val MAX_TICKS = 30

    fun run(world: World, stats: Stats, usecode: Usecode, range: Int = RANGE, trace: (String) -> Unit = {}): WorldRunReport {
        val logged = Intrinsics { call ->
            trace("C ${call.pid} ${call.number} ${call.args.toHex()}")
            IntrinsicTable.call(call).also { trace("= ${call.number} ${(it ?: 0).toLong() and 0xFFFFFFFFL}") }
        }
        val vm = UsecodeVm(usecode, WorldHost(world, stats), logged)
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
                    trace("U ${ui(e)}")
                    when (e) {
                        is UiEvent.Bark -> vm.finish(e.pid, 0).also { barks++ }
                        is UiEvent.Read -> vm.finish(e.pid, 0)
                        is UiEvent.Target -> vm.finish(e.pid, 0)
                        is UiEvent.Ask -> vm.answer(e.pid, e.options, maxOf(e.options.size - 1, 0)).also { asks++ }
                        is UiEvent.Slider -> vm.finish(e.pid, e.min and 0xFFFF)
                        else -> Unit
                    }
                }
                // Il lavoro con un processo che il gioco finirebbe a cose fatte: fatto subito.
                val work = vm.requests.toList()
                vm.requests.clear()
                for (r in work) {
                    trace("Q ${request(r)}")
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

    private fun p(at: WorldPoint) = "${at.first},${at.second},${at.third}"

    private fun request(r: Request): String = when (r) {
        is Request.Teleported -> "Teleported ${r.id} ${r.by} ${p(r.at)}"
        is Request.Fetch -> "Fetch ${r.id} ${p(r.at)} ${r.pid}"
        is Request.Walk -> "Walk ${r.pid} ${r.actor} ${p(r.to)} ${r.target ?: "-"}"
        is Request.CameraFollow -> "CameraFollow ${r.id ?: "-"}"
        is Request.CameraScroll -> "CameraScroll ${r.pid} ${p(r.to)}"
        is Request.CameraMove -> "CameraMove ${p(r.to)}"
        is Request.Hit -> "Hit ${r.target} ${r.by} ${r.dir} ${r.damage} ${r.kind}"
        is Request.StopActing -> "StopActing ${r.id}"
        is Request.SetDead -> "SetDead ${r.id} ${r.dead}"
        is Request.Hurl -> "Hurl ${r.id} ${p(r.v)} ${r.gravity} ${r.pid}"
        is Request.Fall -> "Fall ${r.id}"
        is Request.StopFlight -> "StopFlight ${r.id}"
        is Request.Explode -> "Explode ${r.id} ${r.destroy}"
        is Request.Ignite -> "Ignite ${r.x} ${r.y}"
        is Request.Created -> "Created ${r.id}"
        is Request.TeleportToEgg -> "TeleportToEgg ${r.map} ${r.id}"
        is Request.AvatarTo -> "AvatarTo ${r.map} ${p(r.at)} ${r.by} ${r.pid}"
        is Request.Fireball -> "Fireball ${r.kind} ${r.variety} ${p(r.at)}"
        Request.GrantPeace -> "GrantPeace"
        is Request.Moved -> "Moved ${r.id}"
        is Request.Hatch -> "Hatch ${p(Triple(r.egg.x, r.egg.y, r.egg.z))} ${r.egg.shape}"
        is Request.Loiter -> "Loiter ${r.id}"
        is Request.Grow -> "Grow ${r.stat} ${r.amount}"
        is Request.Feed -> "Feed ${r.food}"
        is Request.SetHour -> "SetHour ${r.hours}"
        is Request.Sprite -> "Sprite ${r.pid} ${r.shape} ${r.first} ${r.last} ${r.repeats} ${r.delay} ${p(r.at)}"
    }

    private fun ui(e: UiEvent): String = when (e) {
        is UiEvent.OpenGump -> "OpenGump ${e.item} ${e.gump}"
        is UiEvent.CloseGump -> "CloseGump ${e.item}"
        UiEvent.CloseItemGumps -> "CloseItemGumps"
        is UiEvent.Slider -> "Slider ${e.pid} ${e.min} ${e.max} ${e.step}"
        is UiEvent.Bark -> "Bark ${e.pid} ${e.item} ${e.text}"
        is UiEvent.Ask -> "Ask ${e.pid} ${e.item} ${e.options.joinToString("|")}"
        is UiEvent.Read -> "Read ${e.pid} ${e.kind.name.lowercase().replaceFirstChar { it.uppercase() }} ${e.item} ${e.gump} ${e.text}"
        is UiEvent.Music -> "Music ${e.track}"
        is UiEvent.Sfx -> "Sfx ${e.sfx} ${e.item} ${e.looping}"
        is UiEvent.Step -> "Step ${e.sfx} ${e.item} ${e.run}"
        is UiEvent.StopSfx -> "StopSfx ${e.sfx} ${e.item ?: "-"}"
        is UiEvent.SfxVolume -> "SfxVolume ${e.sfx} ${e.volume}"
        is UiEvent.Target -> "Target ${e.pid}"
        UiEvent.Endgame -> "Endgame"
        UiEvent.Victory -> "Victory"
    }

    private fun ByteArray.toHex() = joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }
}
