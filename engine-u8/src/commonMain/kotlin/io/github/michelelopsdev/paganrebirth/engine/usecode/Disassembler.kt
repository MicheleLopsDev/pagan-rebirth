// Porting di disasm di crates/u8data/src/usecode/mod.rs del fork.
package io.github.michelelopsdev.paganrebirth.engine.usecode

import io.github.michelelopsdev.paganrebirth.engine.data.GameText
import io.github.michelelopsdev.paganrebirth.engine.data.readUInt16

/**
 * Il disassemblato di una classe, da leggere: tutto il codice dall'inizio alla fine, un'istruzione
 * per riga, con un'etichetta dove comincia un evento. A differenza del fork non si ferma al primo
 * "end", così compaiono anche le funzioni chiamate da altre classi.
 */
object Disassembler {
    fun classText(usecode: Usecode, c: Int): String? {
        val code = usecode.classBytes(c) ?: return null
        val events = (0 until Usecode.EVENT_COUNT).mapNotNull { e -> usecode.event(c, e)?.let { it to Usecode.EVENTS[e] } }
            .groupBy({ it.first }, { it.second })
        return buildString {
            appendLine("classe $c ${usecode.className(c).orEmpty()}")
            var at = Usecode.CODE_START
            while (at < code.size) {
                events[at]?.let { appendLine(); appendLine("evento ${it.joinToString()}:") }
                val length = Opcodes.operandLength(code, at)
                val op = code[at].toInt() and 0xFF
                if (length == null) {
                    appendLine("${hex4(at)}: ?? ${hex2(op)} (sconosciuta o tagliata)")
                    break
                }
                appendLine("${hex4(at)}: ${Opcodes.name(op)}${operands(code, at, op, length)}")
                at += 1 + length
            }
        }
    }

    private fun operands(code: ByteArray, at: Int, op: Int, length: Int): String {
        val a = at + 1
        fun b(i: Int) = code[a + i].toInt() and 0xFF
        fun w(i: Int) = code.readUInt16(a + i)
        return when (op) {
            Opcodes.PUSH_STRING -> " \"" + GameText.decode(code, a + 2, a + length - 1).replace("\"", "\\\"") + "\""
            0x0F -> " intrinseca ${hex(w(1))} (${b(0)} byte di argomenti)"
            0x11 -> " classe ${hex(w(0))} @${hex(w(2) + Usecode.BASE)}"
            0x51, 0x52 -> " -> ${hex4((at + 3 + w(0)) and 0xFFFF)}"
            0x57 -> " classe ${hex(w(2))} @${hex(w(4) + Usecode.BASE)} (argomenti ${b(0)}, this ${b(1)})"
            0x74 -> " '${b(0).toChar()}'"
            in 0x00..0x03, in 0x3E..0x45, 0x4B, in 0x62..0x64, 0x69, 0x6C -> {
                val offset = code[a].toInt()
                " ${if (offset >= 0) "+" else ""}$offset" + (if (length > 1) " ${b(1)}" else "")
            }
            else -> (0 until length).joinToString("") { " ${hex2(b(it))}" }
        }
    }

    private fun hex(v: Int) = "0x" + v.toString(16)
    private fun hex2(v: Int) = v.toString(16).padStart(2, '0')
    private fun hex4(v: Int) = v.toString(16).padStart(4, '0')
}
