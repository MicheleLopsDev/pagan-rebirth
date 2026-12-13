// Porting di operand_len e mnemonic di crates/u8data/src/usecode/mod.rs del fork.
package io.github.michelelopsdev.paganrebirth.engine.usecode

import io.github.michelelopsdev.paganrebirth.engine.data.readUInt16

/** Le istruzioni dello script: quanti byte di operandi hanno e come si chiamano. */
object Opcodes {
    const val PUSH_STRING = 0x0D
    const val END = 0x79

    // Byte di operandi per istruzione; -1 = istruzione sconosciuta. 0x0D ha lunghezza variabile.
    private val LENGTHS = IntArray(256) { -1 }.also { t ->
        fun set(length: Int, vararg ops: Int) = ops.forEach { t[it] = length }
        fun set(length: Int, ops: IntRange) = ops.forEach { t[it] = length }
        set(1, 0x00, 0x01, 0x02, 0x0A, 0x19, 0x1A, 0x1B, 0x43, 0x5A, 0x69, 0x6E, 0x6F, 0x74)
        set(1, 0x3E..0x41); set(1, 0x4B..0x4D); set(1, 0x62..0x67)
        set(2, 0x03, 0x0B, 0x0E, 0x38, 0x42, 0x44, 0x45, 0x51, 0x52, 0x54, 0x5B, 0x6C)
        set(3, 0x09, 0x0F, 0x4E, 0x4F, 0x70)
        set(4, 0x0C, 0x11, 0x75, 0x76)
        set(6, 0x57)
        set(8, 0x58)
        set(0, 0x08, 0x12, 0x13, 0x50, 0x53, 0x59, 0x6B, 0x6D, 0x73)
        set(0, 0x14..0x18); set(0, 0x1C..0x37); set(0, 0x39..0x3D); set(0, 0x5D..0x61); set(0, 0x77..0x7A)
    }

    /**
     * I byte di operandi dopo l'istruzione alla posizione [at] di [code]; null se l'istruzione
     * è sconosciuta o se il testo di un push string esce dal codice.
     */
    fun operandLength(code: ByteArray, at: Int): Int? {
        if (at !in code.indices) return null
        val op = code[at].toInt() and 0xFF
        if (op == PUSH_STRING) {
            if (at + 3 > code.size) return null
            return (2 + code.readUInt16(at + 1) + 1).takeIf { at + 1 + it <= code.size }
        }
        return LENGTHS[op].takeIf { it >= 0 && at + 1 + it <= code.size }
    }

    /** Il nome leggibile dell'istruzione, "?" se sconosciuta. */
    fun name(op: Int): String = NAMES[op] ?: "?"

    private val NAMES: Map<Int, String> = mapOf(
        0x00 to "pop.b bp", 0x01 to "pop.w bp", 0x02 to "pop.d bp", 0x03 to "pop.n bp", 0x08 to "pop.d result",
        0x09 to "assign elem", 0x0A to "push.b", 0x0B to "push.w", 0x0C to "push.d", 0x0D to "push str",
        0x0E to "create list", 0x0F to "calli", 0x11 to "call", 0x12 to "pop.w temp", 0x13 to "pop.d temp",
        0x14 to "add", 0x15 to "add.d", 0x16 to "str concat", 0x17 to "list append", 0x19 to "slist append",
        0x1A to "slist remove", 0x1B to "list remove", 0x1C to "sub", 0x1D to "sub.d", 0x1E to "mul",
        0x1F to "mul.d", 0x20 to "div", 0x21 to "div.d", 0x22 to "mod", 0x23 to "mod.d", 0x24 to "eq",
        0x25 to "eq.d", 0x26 to "str eq", 0x28 to "lt", 0x29 to "lt.d", 0x2A to "le", 0x2B to "le.d",
        0x2C to "gt", 0x2D to "gt.d", 0x2E to "ge", 0x2F to "ge.d", 0x30 to "not", 0x31 to "not.d",
        0x32 to "and", 0x33 to "and.d", 0x34 to "or", 0x35 to "or.d", 0x36 to "ne", 0x37 to "ne.d",
        0x38 to "in list", 0x39 to "bitand", 0x3A to "bitor", 0x3B to "bitnot", 0x3C to "shl", 0x3D to "shr",
        0x3E to "push.b bp", 0x3F to "push.w bp", 0x40 to "push.d bp", 0x41 to "push str bp",
        0x42 to "push list bp", 0x43 to "push slist bp", 0x44 to "push elem", 0x45 to "push.n bp",
        0x4B to "push addr bp", 0x4C to "push indirect", 0x4D to "pop indirect", 0x4E to "push global",
        0x4F to "pop global", 0x50 to "ret", 0x51 to "jne", 0x52 to "jmp", 0x53 to "suspend", 0x54 to "implies",
        0x57 to "spawn", 0x58 to "spawn inline", 0x59 to "push pid", 0x5A to "init", 0x5B to "line",
        0x5D to "push ret.b", 0x5E to "push ret.w", 0x5F to "push ret.d", 0x60 to "w2d", 0x61 to "d2w",
        0x62 to "free str bp", 0x63 to "free slist bp", 0x64 to "free list bp", 0x65 to "free str sp",
        0x66 to "free list sp", 0x67 to "free slist sp", 0x69 to "push strptr bp", 0x6B to "str2ptr",
        0x6C to "param copy", 0x6D to "push result", 0x6E to "add sp", 0x6F to "push addr sp", 0x70 to "loop",
        0x73 to "loopnext", 0x74 to "loopscr", 0x75 to "foreach list", 0x76 to "foreach slist", 0x77 to "set info",
        0x78 to "exclude", 0x79 to "end", 0x7A to "end2",
    )
}
