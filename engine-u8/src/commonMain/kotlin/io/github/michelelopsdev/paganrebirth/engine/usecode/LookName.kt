// Porting di look_name di src/hover.rs di PaganRebuild (scareglow23, GPL-3.0-or-later).
package io.github.michelelopsdev.paganrebirth.engine.usecode

/**
 * Il nome di una cosa, come lo direbbe guardarla (docs/36), senza che lo script faccia niente: lo script LOOK gira "di
 * lato", solo le funzioni native che chiedono passano ([HARMLESS]), la prima frase si prende come nome invece di
 * mostrarla, e alla fine si rimette tutto com'era. Null: nessun nome (niente script, script che voleva cambiare
 * qualcosa, o che non ha detto niente).
 */
fun UsecodeVm.lookName(id: Int): String? {
    val globalBytes = globals.bytes.copyOf()
    val heapSaved = heap.save()
    val pid = nextPid
    val seedSaved = seed
    val counts = intArrayOf(events.size, requests.size, sounds.size, errors)
    val error = lastError
    val missed = HashMap(missing)
    val start = processes.size
    val p = LookProbe()
    probe = p
    try {
        if (itemEvent(id, UsecodeEvent.LOOK) != null) {
            for (pass in 0 until PASSES) if (p.done || !probePass(start, p)) break
        }
    } finally {
        probe = null
        while (processes.size > start) processes.removeAt(processes.size - 1)
        globalBytes.copyInto(globals.bytes)
        heap.restore(heapSaved)
        nextPid = pid
        seed = seedSaved
        while (events.size > counts[0]) events.removeLast()
        while (requests.size > counts[1]) requests.removeAt(requests.size - 1)
        while (sounds.size > counts[2]) sounds.removeAt(sounds.size - 1)
        errors = counts[3]
        lastError = error
        missing.clear()
        missing.putAll(missed)
    }
    return p.text
}

/** Una passata sui processi nati dalla prova (da [start]); false se non ne è girato nessuno. */
private fun UsecodeVm.probePass(start: Int, p: LookProbe): Boolean {
    var ran = false
    var i = start
    while (i < processes.size && !p.done) {
        val proc = processes[i++]
        if (proc.done || proc.waitFor != null || proc.body !is Body.Script) continue
        run(proc)
        ran = true
    }
    return ran
}

/** Il filtro delle funzioni native durante la prova. */
internal class LookProbe {
    var text: String? = null
    var stopped = false
    val done: Boolean get() = text != null || stopped

    /** Prima della funzione [n]: null la lascia fare; un numero la sostituisce. Le funzioni che cambiano qualcosa fermano lo script. */
    fun before(n: Int): Int? = when {
        done -> throw UsecodeException(STOP)
        n == BARK || n in HARMLESS -> null
        n in SKIPPED -> 0
        else -> {
            stopped = true
            throw UsecodeException(STOP)
        }
    }

    /** Dopo la funzione [n]: la frase diventa il nome e lo script si ferma. */
    fun after(vm: UsecodeVm, n: Int) {
        if (n != BARK) return
        val bark = vm.events.removeLastOrNull() as? UiEvent.Bark ?: return
        val t = bark.shown.trim()
        if (t.isEmpty()) return
        text = t
        throw UsecodeException(STOP)
    }
}

private const val STOP = "prova del nome finita"
private const val PASSES = 16
private const val BARK = 0x49

/** Le funzioni native che uno script LOOK può chiamare di lato: chiedono di cose, persone, ora e simili. */
private val HARMLESS = setOf(
    0x03, 0x04, 0x05, 0x06, 0x07, 0x08, 0x09, 0x0A, 0x0C, 0x0D, 0x0F, 0x11, 0x12, 0x13, 0x14, 0x15, 0x16, 0x17, 0x19,
    0x1E, 0x1F, 0x20, 0x23, 0x2C, 0x2D, 0x2E, 0x2F, 0x30, 0x42, 0x56, 0x57, 0x58, 0x59, 0x5A, 0x5B, 0x72, 0x73, 0x76,
    0x7A, 0x7B, 0x7C, 0x86, 0x88, 0x8A, 0x8C, 0x9A, 0x9C, 0x9D, 0xA0, 0xA3, 0xA4, 0xA5, 0xA6, 0xA7, 0xB0, 0xB2, 0xB6,
    0xB9, 0xBC, 0xC3, 0xC4, 0xC5, 0xCA, 0xCF, 0xD1, 0xD2, 0xD7, 0xD8, 0xEB, 0xFC,
)

/** Le funzioni che cambierebbero qualcosa ma che di lato non fanno niente e lo script va avanti (la granata guardata rimette la miccia). */
private val SKIPPED = setOf(0xCB, 0xCD)
