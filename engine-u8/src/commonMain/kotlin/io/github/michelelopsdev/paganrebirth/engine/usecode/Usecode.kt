// Porting di crates/u8data/src/usecode/mod.rs del fork (la parte che legge il file).
package io.github.michelelopsdev.paganrebirth.engine.usecode

import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.data.readUInt16
import io.github.michelelopsdev.paganrebirth.engine.data.readUInt32

/** Una variabile globale degli script: un pezzo del blocco delle globali, salvato con la partita. */
data class UsecodeGlobal(val name: String, val offset: Int, val size: Int)

/**
 * USECODE/EUSECODE.FLX, la logica del gioco. Voce 0: le variabili globali (nome, zero, u16 posizione,
 * u16 dimensione); voce 1: i nomi delle classi (4 byte, poi 13 per classe: 9 di nome e 4);
 * la classe c sta nella voce c + 2. Una classe ha 12 byte di intestazione, 32 eventi
 * (u32, posizione rispetto a [BASE]) e poi il codice.
 */
class Usecode(private val flex: FlexArchive) {
    val globals: List<UsecodeGlobal> = readGlobals(flex.entry(0))

    /** Dove finisce l'ultima globale, almeno 0x1000 (globals_size del fork). */
    val globalsSize: Int get() = maxOf(globals.maxOfOrNull { it.offset + it.size } ?: 0, 0x1000)

    /** Quante classi può contenere il file (comprese quelle vuote). */
    val classCount: Int get() = maxOf(flex.entryCount - 2, 0)

    /** I byte della classe, o null se è vuota o troppo corta per avere gli eventi. */
    fun classBytes(c: Int): ByteArray? = classes.getOrNull(c)

    // Le classi lette una volta sola: la macchina degli script le legge a ogni istruzione.
    private val classes: Array<ByteArray?> by lazy {
        Array(classCount) { c -> flex.entry(c + 2)?.takeIf { it.size > CODE_START } }
    }

    /** Il nome della classe ("ORLOK"), o null se la classe non c'è. */
    fun className(c: Int): String? {
        classBytes(c) ?: return null
        val names = flex.entry(1) ?: return null
        val at = 4 + 13 * c
        if (at + 9 > names.size) return null
        val end = (at until at + 9).firstOrNull { names[it].toInt() == 0 } ?: (at + 9)
        return names.decodeToString(at, end)
    }

    /** La posizione nella classe del codice dell'evento [event], o null se la classe non lo gestisce. */
    fun event(c: Int, event: Int): Int? {
        val bytes = classBytes(c) ?: return null
        if (event !in 0 until EVENT_COUNT) return null
        val offset = bytes.readUInt32(BASE + event * 4)
        return (BASE + offset).takeIf { offset != 0L && it < bytes.size }?.toInt()
    }

    companion object {
        /** Le posizioni degli eventi e delle funzioni sono contate da qui. */
        const val BASE = 0x0C
        const val EVENT_COUNT = 32
        /** Dove comincia il codice: dopo l'intestazione e la tabella degli eventi. */
        const val CODE_START = BASE + EVENT_COUNT * 4

        /** I nomi degli eventi, come nel fork. */
        val EVENTS: List<String> = listOf(
            "look", "use", "anim", "setActivity", "cachedIn", "hit", "gotHit", "hatch",
            "schedule", "release", "equip", "unequip", "combine", "func0D", "calledFromAnim", "enterFastArea",
            "leaveFastArea", "cast", "justMoved", "AvatarStoleSomething", "animGetHit", "guardianBark", "func16", "func17",
            "func18", "func19", "func1A", "func1B", "func1C", "func1D", "func1E", "func1F",
        )

        private fun readGlobals(bytes: ByteArray?): List<UsecodeGlobal> {
            bytes ?: return emptyList()
            val result = mutableListOf<UsecodeGlobal>()
            var at = 0
            while (at < bytes.size) {
                val end = (at until bytes.size).firstOrNull { bytes[it].toInt() == 0 } ?: break
                if (end == at || end + 5 > bytes.size) break
                result += UsecodeGlobal(bytes.decodeToString(at, end), bytes.readUInt16(end + 1), bytes.readUInt16(end + 3))
                at = end + 5
            }
            return result
        }
    }
}
