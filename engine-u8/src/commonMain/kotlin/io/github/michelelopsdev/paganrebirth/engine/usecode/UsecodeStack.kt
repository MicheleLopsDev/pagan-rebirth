// Porting di crates/u8engine/src/usecode/stack.rs.
package io.github.michelelopsdev.paganrebirth.engine.usecode

/** Un errore di uno script (pila piena o vuota, istruzione rotta): il processo finisce, la macchina va avanti. */
class UsecodeException(message: String) : Exception(message)

/** Un intero little endian da 2 byte all'inizio di [bytes] (zeri se mancano). */
internal fun le16(bytes: ByteArray, at: Int = 0): Int =
    (bytes.getOrElse(at) { 0 }.toInt() and 0xFF) or ((bytes.getOrElse(at + 1) { 0 }.toInt() and 0xFF) shl 8)

internal fun le32(bytes: ByteArray, at: Int = 0): Int = le16(bytes, at) or (le16(bytes, at + 2) shl 16)

internal fun bytes16(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte())

internal fun bytes32(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte())

/**
 * La pila di un processo: 4 KB che crescono verso il basso, indirizzati con posizioni a 16 bit.
 * Un frame: bp+0 il bp salvato, bp+2 l'ip salvato, bp+4 la classe salvata, bp+6 il puntatore `this`,
 * da bp+10 gli argomenti; le variabili locali sotto bp. Leggere e scrivere fuori dalla pila non fa danni
 * (zeri, o niente); push e pop invece si controllano.
 */
class UsecodeStack {
    var classId: Int = 0xFFFF
    var ip: Int = 0xFFFF
    var bp: Int = 0
    var sp: Int = SIZE
    val memory = ByteArray(SIZE)

    fun push(v: ByteArray) {
        if (sp < v.size) throw UsecodeException("stack overflow")
        sp -= v.size
        v.copyInto(memory, sp)
    }

    fun push2(v: Int) = push(bytes16(v))

    fun push4(v: Int) = push(bytes32(v))

    fun pop(n: Int): ByteArray {
        if (sp + n > SIZE) throw UsecodeException("stack underflow")
        return memory.copyOfRange(sp, sp + n).also { sp += n }
    }

    fun pop2(): Int = le16(pop(2))

    fun pop4(): Int = le32(pop(4))

    /** Riserva [n] byte a zero. */
    fun alloc(n: Int) {
        if (n < 0 || sp < n) throw UsecodeException("stack overflow")
        sp -= n
        memory.fill(0, sp, sp + n)
    }

    /** Toglie [n] byte (negativo: li riserva, senza azzerarli). */
    fun dropN(n: Int) {
        val to = sp + n
        if (to < 0 || to > SIZE) throw UsecodeException("stack pointer out of range")
        sp = to
    }

    fun read(at: Int, n: Int): ByteArray = ByteArray(n) { i -> if (at >= 0 && at + i in 0 until SIZE) memory[at + i] else 0 }

    fun read2(at: Int): Int = le16(read(at, 2))

    fun write(at: Int, v: ByteArray) {
        if (at < 0) return
        for (i in v.indices) if (at + i < SIZE) memory[at + i] = v[i]
    }

    /** L'indirizzo di bp + [offset]; fuori dai limiti dà -1, che non corrisponde a niente. */
    fun bpAt(offset: Int): Int = (bp + offset).takeIf { it >= 0 } ?: -1

    /** Una copia indipendente (lo spawn inline fa girare il resto della funzione su una copia del frame). */
    fun copy() = UsecodeStack().also {
        it.classId = classId
        it.ip = ip
        it.bp = bp
        it.sp = sp
        memory.copyInto(it.memory)
    }

    fun call(classId: Int, ip: Int) {
        push2(this.classId)
        push2(this.ip)
        push2(bp)
        this.classId = classId
        this.ip = ip
        bp = sp
    }

    /** Toglie un frame. True quando è tornato il frame più esterno (il processo finisce). */
    fun ret(): Boolean {
        sp = minOf(bp, SIZE)
        fun popOr() = try { pop2() } catch (_: UsecodeException) { 0xFFFF }
        val savedBp = popOr()
        val savedIp = popOr()
        val savedClass = popOr()
        bp = savedBp
        ip = savedIp
        classId = savedClass
        return savedIp == 0xFFFF && savedClass == 0xFFFF
    }

    companion object {
        const val SIZE = 0x1000
    }
}
