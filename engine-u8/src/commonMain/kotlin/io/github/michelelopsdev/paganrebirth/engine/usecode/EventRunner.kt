package io.github.michelelopsdev.paganrebirth.engine.usecode

import io.github.michelelopsdev.paganrebirth.engine.data.MapItem

/** Quanti eventi sono girati e come sono andati, più le funzioni native chiamate (numero -> volte). */
data class EventRunReport(
    val events: Int,
    val finished: Int,
    val stillRunning: Int,
    val failed: Int,
    val calls: Map<Int, Int>,
)

/**
 * Fa girare gli eventi delle classi, ognuno su una macchina nuova, in un mondo finto con un solo oggetto (il numero
 * 256, con la shape uguale alla classe) e funzioni native che rispondono 0. Scrive una traccia riga per riga, uguale
 * a quella del programma di confronto con il fork: `E classe evento`, `C pid funzione argomenti` per ogni chiamata,
 * `R errori processi stringhe liste tick` alla fine, `G posizione:valore` per le globali diverse da zero.
 * Con [answers] le funzioni native rispondono (numero + chiamate già fatte nell'evento) % 3, così gli script
 * prendono anche le altre strade.
 */
object EventRunner {
    const val ITEM = 256
    const val MAX_TICKS = 30

    fun run(
        usecode: Usecode,
        events: List<Int> = List(Usecode.EVENT_COUNT) { it },
        answers: Boolean = false,
        /** La traduzione (le tracce devono restare uguali: gli script vedono sempre l'inglese). */
        translator: Translator? = null,
        trace: (String) -> Unit = {},
    ): EventRunReport {
        var count = 0
        var finished = 0
        var stillRunning = 0
        var failed = 0
        val calls = HashMap<Int, Int>()
        for (c in 0 until usecode.classCount) for (e in events) {
            usecode.event(c, e) ?: continue
            count++
            trace("E $c $e")
            val host = OneItemHost(MapItem(x = 1000, y = 1000, shape = c))
            var made = 0
            val log = Intrinsics { call ->
                trace("C ${call.pid} ${call.number} ${call.args.toHex()}")
                calls[call.number] = (calls[call.number] ?: 0) + 1
                (if (answers) (call.number + made) % 3 else 0).also { made++ }
            }
            val vm = UsecodeVm(usecode, host, log)
            vm.translator = translator
            vm.callEvent(c, e, ITEM)
            var ticks = 0
            while (vm.running() > 0 && ticks < MAX_TICKS) {
                vm.tick()
                ticks++
            }
            val (strings, lists) = vm.heapSize()
            trace("R ${vm.errors} ${vm.running()} $strings $lists $ticks")
            val globals = vm.globals.bytes.withIndex().filter { it.value.toInt() != 0 }
                .joinToString(" ") { "${it.index}:${it.value.toInt() and 0xFF}" }
            if (globals.isNotEmpty()) trace("G $globals")
            when {
                vm.errors > 0 -> failed++
                vm.running() > 0 -> stillRunning++
                else -> finished++
            }
        }
        return EventRunReport(count, finished, stillRunning, failed, calls)
    }

    private class OneItemHost(private val only: MapItem) : Host {
        override fun item(id: Int) = only.takeIf { id == ITEM }
        override fun typeflag(shape: Int) = ByteArray(8)
        override fun searchArea(x: Int, y: Int, range: Int, recurse: Boolean) = listOf(ITEM)
    }

    private fun ByteArray.toHex() = joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }
}
