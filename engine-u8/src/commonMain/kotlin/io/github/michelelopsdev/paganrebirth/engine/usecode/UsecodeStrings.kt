package io.github.michelelopsdev.paganrebirth.engine.usecode

import io.github.michelelopsdev.paganrebirth.engine.data.GameText
import io.github.michelelopsdev.paganrebirth.engine.data.readUInt16

/**
 * Un testo dello script: la classe, la posizione dell'istruzione push string nella classe,
 * il numero di byte del testo e il testo in Unicode. L'indirizzo (classe, posizione) è quello
 * che il motore userà per mettere al suo posto la traduzione.
 */
data class UsecodeString(val classId: Int, val at: Int, val length: Int, val text: String)

/** Il risultato della lettura: i testi e le classi che non si sono lette fino in fondo. */
data class UsecodeScan(val strings: List<UsecodeString>, val classes: Int, val problems: List<String>)

/**
 * Trova tutti i testi dello script scorrendo ogni classe dall'inizio del codice alla fine,
 * istruzione per istruzione, con la tabella delle lunghezze del fork. Non esegue niente.
 */
object UsecodeStrings {
    fun scan(usecode: Usecode): UsecodeScan {
        val strings = mutableListOf<UsecodeString>()
        val problems = mutableListOf<String>()
        var classes = 0
        for (c in 0 until usecode.classCount) {
            val code = usecode.classBytes(c) ?: continue
            classes++
            var at = Usecode.CODE_START
            while (at < code.size) {
                val length = Opcodes.operandLength(code, at)
                if (length == null) {
                    val op = code[at].toInt() and 0xFF
                    problems += "classe $c: istruzione ${op.toString(16).padStart(2, '0')} sconosciuta o tagliata alla posizione $at"
                    break
                }
                if (code[at].toInt() and 0xFF == Opcodes.PUSH_STRING) {
                    val size = code.readUInt16(at + 1)
                    strings += UsecodeString(c, at, size, GameText.decode(code, at + 3, at + 3 + size).trimEnd('\u0000'))
                }
                at += 1 + length
            }
        }
        return UsecodeScan(strings, classes, problems)
    }
}
