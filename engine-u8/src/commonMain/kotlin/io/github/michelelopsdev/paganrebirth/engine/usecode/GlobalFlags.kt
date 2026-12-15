// Porting della parte "global flag bits" di crates/u8engine/src/usecode/vm/memory.rs.
package io.github.michelelopsdev.paganrebirth.engine.usecode

/**
 * Il blocco delle variabili globali degli script, salvato con la partita. Gli script lo leggono a byte
 * (puntatori nel segmento delle globali) o a bit (istruzioni 0x4E e 0x4F). Fuori dal blocco si legge zero
 * e non si scrive niente.
 */
class GlobalFlags(size: Int, initial: ByteArray? = null) {
    val bytes = ByteArray(size)

    init {
        initial?.copyInto(bytes, 0, 0, minOf(initial.size, size))
    }

    fun read(at: Int, n: Int): ByteArray = ByteArray(n) { i -> bytes.getOrElse(at + i) { 0 } }

    fun write(at: Int, v: ByteArray) {
        for (i in v.indices) if (at + i in bytes.indices) bytes[at + i] = v[i]
    }

    /** [n] bit (al massimo 32) dal bit [offset]; il primo è il bit più basso del risultato. */
    fun bits(offset: Int, n: Int): Int {
        var v = 0
        for (i in 0 until minOf(n, 32)) {
            val b = offset + i
            val byte = bytes.getOrElse(b / 8) { 0 }.toInt()
            v = v or (((byte shr (b % 8)) and 1) shl i)
        }
        return v
    }

    fun setBits(offset: Int, n: Int, v: Int) {
        for (i in 0 until minOf(n, 32)) {
            val b = offset + i
            if (b / 8 !in bytes.indices) continue
            val mask = 1 shl (b % 8)
            val old = bytes[b / 8].toInt()
            bytes[b / 8] = (if ((v ushr i) and 1 != 0) old or mask else old and mask.inv()).toByte()
        }
    }

    companion object {
        /** Il blocco per [usecode], con i valori salvati se ci sono (come Vm::new del fork). */
        fun of(usecode: Usecode, saved: ByteArray? = null) =
            GlobalFlags(maxOf((usecode.globalsSize + 7) / 8, 1024), saved)
    }
}
