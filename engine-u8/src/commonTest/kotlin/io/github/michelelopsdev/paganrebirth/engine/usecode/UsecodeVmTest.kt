// Porting di crates/u8engine/tests/vm_fuzz.rs del fork, più qualche istruzione controllata a mano.
package io.github.michelelopsdev.paganrebirth.engine.usecode

import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.bytesOf
import io.github.michelelopsdev.paganrebirth.engine.data.flexOf
import io.github.michelelopsdev.paganrebirth.engine.data.writeUInt32
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** La macchina deve sopravvivere a qualunque bytecode, e i programmi scritti a mano controllano le istruzioni come UCMachine di ScummVM. */
class UsecodeVmTest {
    private class Stub : Host {
        val items = HashMap<Int, MapItem>()
        override fun item(id: Int) = items[id]
        override fun typeflag(shape: Int) = bytesOf(0x0B, 0x10, 0x20, 0x22, 0, 0, 3, 0)
        override fun searchArea(x: Int, y: Int, range: Int, recurse: Boolean) = items.keys.sorted()
    }

    /** Usecode con una classe (0) il cui evento `look` è [code]. */
    private fun usecode(code: ByteArray): Usecode {
        val head = ByteArray(Usecode.CODE_START)
        head.writeUInt32(Usecode.BASE, START) // evento 0: subito dopo la tabella
        return Usecode(FlexArchive(flexOf(null, ByteArray(4 + 13), head + code)))
    }

    private fun vmFor(code: ByteArray, intrinsics: Intrinsics = Intrinsics.NONE): UsecodeVm {
        val host = Stub().apply { items[256] = MapItem(x = 100, y = 100) }
        return UsecodeVm(usecode(code), host, intrinsics).also { it.callEvent(0, 0, 256) }
    }

    private fun run(code: ByteArray, ticks: Int): UsecodeVm = vmFor(code).also { vm -> repeat(ticks) { vm.tick() } }

    private fun UsecodeVm.global16() = le16(globals.bytes)

    @Test
    fun randomBytecodeNeverCrashes() {
        var seed = 0x12345679
        fun rnd(): Int {
            seed = seed xor (seed shl 13)
            seed = seed xor (seed ushr 17)
            seed = seed xor (seed shl 5)
            return seed
        }
        val rounds = 300
        var errors = 0
        repeat(rounds) {
            val length = 1 + (rnd().toUInt() % 300u).toInt()
            // Più istruzioni vere (0x00-0x7A), così i programmi vanno oltre la prima.
            val code = ByteArray(length) {
                if (rnd().toUInt() % 4u == 0u) rnd().toByte() else (rnd().toUInt() % 0x7Bu).toInt().toByte()
            }
            errors += run(code, 8).errors
        }
        assertTrue(errors > rounds / 2, "la maggior parte dei programmi a caso deve fallire in modo pulito, non far niente in silenzio")
    }

    @Test
    fun runawaySpawningIsCapped() {
        // giro: spawn inline (0x58) di una copia di sé, poi salto indietro.
        val vm = run(bytesOf(0x58, 0, 0, 0, 0, 0, 0, 0, 0, 0x52, 0xF4, 0xFF), 3)
        assertTrue(vm.errors > 0, "il limite dei processi deve rifiutare gli spawn")
        assertTrue(vm.running() <= UsecodeVm.MAX_PROCESSES)
    }

    @Test
    fun stackOverflowIsAnErrorNotACrash() {
        // push.w 1 per sempre.
        val vm = run(bytesOf(0x0B, 1, 0, 0x52, 0xFA, 0xFF), 2)
        assertEquals(0, vm.running())
        assertTrue(vm.errors > 0)
    }

    @Test
    fun inlineSpawnPushesTheNewPidAndImpliesLeavesTheTarget() {
        // push pid (io); spawn inline -> pid del figlio; implies (io aspetto il figlio, il suo pid resta);
        // pop nelle globali 0-15; ret.   figlio: suspend; ret.
        val k = 1 + 9 + 3 + 4 + 1
        val code = bytesOf(0x59) +
            bytesOf(0x58, 0, 0, START, START shr 8, k, 0, 0, 0) +
            bytesOf(0x54, 1, 1) +
            bytesOf(0x4F, 0, 0, 16) +
            bytesOf(0x50) +
            bytesOf(0x53, 0x50)
        val vm = run(code, 3)
        assertEquals(0, vm.errors, vm.lastError)
        assertEquals(2, vm.global16(), "il pid del figlio (il padre è 1)")
        assertEquals(0, vm.running(), "il padre si è svegliato quando il figlio è finito")
    }

    @Test
    fun byteLocalsPushSignExtended() {
        // init 2; push.b -2; pop.b bp-1; push.b bp-1 (-> 0xFFFE); pop nelle globali 0-15; ret.
        val vm = run(bytesOf(0x5A, 2, 0x0A, 0xFE, 0x00, 0xFF, 0x3E, 0xFF, 0x4F, 0, 0, 16, 0x50), 1)
        assertEquals(0, vm.errors, vm.lastError)
        assertEquals(0xFFFE, vm.global16())
    }

    @Test
    fun aWaitingIntrinsicReturnsTheAnswer() {
        // Come getSliderInput del fork: push degli argomenti; calli 0x4B; push ret.w; pop nelle globali 0-15; ret.
        val code = bytesOf(0x0B, 1, 0, 0x0B, 10, 0, 0x0B, 2, 0) +
            bytesOf(0x0C, 0, 1, 0, 0x80) +
            bytesOf(0x0F, 10, 0x4B, 0x00) +
            bytesOf(0x5E, 0x4F, 0, 0, 16, 0x50)
        var asked = 0
        val slider = Intrinsics { call ->
            if (call.number != 0x4B) return@Intrinsics null
            asked = call.vm.spawnNative(0)
            call.vm.waitOn(call.pid, asked)
            call.vm.wakeWithValue(call.pid)
            0
        }
        val vm = vmFor(code, slider)
        vm.tick()
        assertTrue(asked != 0)
        repeat(5) { vm.tick() }
        assertEquals(2, vm.running(), "aspetta la risposta")
        vm.finish(asked, 7)
        vm.tick()
        assertEquals(0 to 0, vm.errors to vm.running())
        assertEquals(7, vm.global16(), "la scelta, come risultato della chiamata")
    }

    @Test
    fun missingIntrinsicsCountAndGiveZero() {
        // calli 0x123 con 0 argomenti; push ret.w; pop nelle globali 0-15; ret.
        val vm = run(bytesOf(0x0F, 0, 0x23, 0x01, 0x5E, 0x4F, 0, 0, 16, 0x50), 1)
        assertEquals(mapOf(0x123 to 1), vm.missing.toMap())
        assertEquals(0, vm.global16())
    }

    @Test
    fun shiftsTakeTheValueFromTheTop() {
        // push.w 2 (conteggio); push.w 0x0010 (valore); shl -> 0x40; pop nelle globali; ret.
        val vm = run(bytesOf(0x0B, 2, 0, 0x0B, 0x10, 0, 0x3C, 0x4F, 0, 0, 16, 0x50), 1)
        assertEquals(0x40, vm.global16())
    }

    @Test
    fun loopFindsTheItemsAndLeavesZeroAtTheEnd() {
        // init 2 (la variabile a bp-2); lo script "1$" (vero per tutti); la ricerca di tipo 2 intorno all'oggetto 256,
        // raggio 64; se trova qualcosa lo mette nelle globali 0-15; il passo dopo finisce la ricerca; ret.
        val code = bytesOf(0x5A, 2) +
            bytesOf(0x74, '$'.code, 0x74, 1) + // lo script "1$" sulla pila (2 byte)
            bytesOf(0x0B, 64, 0, 0x0B, 0, 1) + // b = 64, a = 256 (a in cima)
            bytesOf(0x70, 0xFE, 2, 2) + // loop: variabile bp-2, script di 2 byte, tipo 2
            bytesOf(0x51, 7, 0) + // finito? salta alla fine
            bytesOf(0x3F, 0xFE, 0x4F, 0, 0, 16) + // globali 0-15 = la variabile
            bytesOf(0x73) + // prossimo (rimette 0 o 1)
            bytesOf(0x50)
        val vm = run(code, 1)
        assertEquals(0, vm.errors, vm.lastError)
        assertEquals(256, vm.global16(), "l'unico oggetto trovato")
        assertEquals(0 to 0, vm.heapSize(), "la lista della ricerca si libera alla fine")
    }

    @Test
    fun processesOfAnItemAreCountedAndKilled() {
        val vm = vmFor(bytesOf(0x53, 0x52, 0xFC, 0xFF)) // suspend; salta indietro: non finisce mai
        val timer = vm.spawnTimer(256, 2)
        val walk = vm.spawnExternal(300, UsecodeVm.PATHFINDER)
        assertEquals(2, vm.countProcesses(256, UsecodeVm.PROC_TYPE_ALL))
        assertEquals(1, vm.countProcesses(0, UsecodeVm.PATHFINDER))
        vm.tick()
        vm.tick()
        assertEquals(false, vm.alive(timer), "il timer finisce da solo")
        vm.killItemProcesses(256, UsecodeVm.PROC_TYPE_ALL, except = 0)
        assertEquals(0, vm.countProcesses(256, UsecodeVm.PROC_TYPE_ALL))
        assertTrue(vm.alive(walk), "la camminata di un altro oggetto resta")
    }

    private companion object {
        /** Il codice comincia alla posizione dell'evento 0; uno spawn inline nomina il codice a `offset + delta` (+ BASE). */
        const val START = 32 * 4
    }
}
