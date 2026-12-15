// Porting di Ctx e call di crates/u8engine/src/usecode/intrinsics/mod.rs (la tabella sta in IntrinsicTable.kt).
package io.github.michelelopsdev.paganrebirth.engine.usecode

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.Footprint

/**
 * Una chiamata a una funzione nativa (istruzione `calli`): chi chiama, con quale pila, quale numero e quali argomenti,
 * più gli aiuti per leggerli (il Ctx del fork).
 */
class IntrinsicCall(
    val vm: UsecodeVm,
    val pid: Int,
    val stack: UsecodeStack,
    val number: Int,
    /** Gli argomenti così come stanno in cima alla pila (il primo byte è quello in cima). */
    val args: ByteArray,
) {
    val host: Host get() = vm.host
    val usecode: Usecode get() = vm.usecode

    fun arg1(o: Int): Int = args.getOrNull(o)?.toInt()?.and(0xFF) ?: 0
    fun arg2(o: Int): Int = if (o + 2 <= args.size) le16(args, o) else 0
    fun arg4(o: Int): Int = if (o + 4 <= args.size) le32(args, o) else 0

    /** Un argomento a 16 bit con il segno. */
    fun argS(o: Int): Int = arg2(o).toShort().toInt()

    /** Legge [n] byte da un puntatore dello script. */
    fun read(pointer: Int, n: Int): ByteArray = vm.readPointer(pid, stack, pointer, n)

    /** Scrive da un puntatore dello script (i parametri di uscita). */
    fun write(pointer: Int, v: ByteArray) = vm.writePointer(pid, stack, pointer, v)

    /** L'oggetto su cui è chiamata una funzione "membro": il primo argomento punta al suo numero. */
    fun thisId(): Int = le16(read(arg4(0), 2))

    fun item(): MapItem? = host.item(thisId())

    /** La cosa il cui numero è l'argomento in [o]. */
    fun itemArg(o: Int): MapItem? = host.item(arg2(o))

    /** Cambia `this` (niente se non c'è). */
    fun update(change: (MapItem) -> MapItem) {
        val id = thisId()
        host.item(id)?.let { host.setItem(id, change(it)) }
    }

    /** L'impronta in celle di TYPEFLAG (getFootpadData), con x e y scambiate per una cosa specchiata. */
    fun cells(it: MapItem): Footprint {
        val tf = host.typeflag(it.shape)
        val x = (tf[2].toInt() and 0xFF) shr 4
        val y = tf[3].toInt() and 0x0F
        val z = (tf[3].toInt() and 0xFF) shr 4
        return if (it.flags and ItemFlag.FLIPPED != 0) Footprint(y, x, z) else Footprint(x, y, z)
    }

    /** L'impronta in unità del mondo (getFootpadWorld di ScummVM). */
    fun dims(it: MapItem): Footprint = cells(it).let { Footprint(it.x * 32, it.y * 32, it.z * 8) }

    fun family(it: MapItem): Int = (host.typeflag(it.shape)[1].toInt() and 0xFF) shr 4

    /** Dove sta una cosa sulla mappa: una cosa in una borsa (o portata) sta dove il suo contenitore più esterno (getLocationAbsolute). */
    fun abs(id: Int): MapItem? {
        var r = id
        repeat(32) { r = host.container(r) ?: return host.item(r) }
        return host.item(r)
    }

    fun string(id: Int): String = vm.heap.string(id)
}

/**
 * Le funzioni native che gli script chiamano. Restituiscono il valore della chiamata, o null se la funzione non c'è:
 * allora la macchina usa 0 e la conta in [UsecodeVm.missing], come il fork. Quelle vere stanno in [IntrinsicTable].
 */
fun interface Intrinsics {
    fun call(call: IntrinsicCall): Int?

    companion object {
        /** Nessuna funzione nativa: ogni chiamata vale 0 (serve per provare la macchina da sola). */
        val NONE = Intrinsics { null }
    }
}
