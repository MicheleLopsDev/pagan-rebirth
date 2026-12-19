// Porting di crates/u8engine/src/extra.rs del fork (il file accanto al salvataggio, U8SAVE.nnn.ou8).
package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.world.Target
import io.github.michelelopsdev.paganrebirth.engine.world.fighters
import io.github.michelelopsdev.paganrebirth.engine.world.inCombat
import io.github.michelelopsdev.paganrebirth.engine.world.restoreTarget
import io.github.michelelopsdev.paganrebirth.engine.world.setInCombat
import io.github.michelelopsdev.paganrebirth.engine.world.target

/**
 * Quello che i salvataggi dell'originale non hanno posto per tenere, in un file di testo accanto al salvataggio come
 * nel fork: la crescita verso il prossimo punto di forza, destrezza e intelligenza, la cura e la fame, chi combatte con
 * chi, i mutaforma, l'Avatar appeso o a terra. Porta l'impronta del salvataggio con cui va, così un salvataggio
 * riscritto dal gioco originale non prende numeri vecchi. Le righe dei "contenuti restaurati" del fork si tengono e si
 * riscrivono uguali.
 */
object Extra {
    const val HEADER = "open-ultima8 1"

    /** Il nome del file accanto al salvataggio [save]. */
    fun nameFor(save: String): String = "$save.ou8"

    /** L'impronta dei byte di un salvataggio (FNV-1a a 64 bit, come il fork). */
    fun fingerprint(bytes: ByteArray): Long =
        bytes.fold(-0x340d631b7bdddcdbL) { h, b -> (h xor (b.toLong() and 0xFF)) * 0x100000001b3L }

    /** L'impronta come la scrive il fork: 16 cifre esadecimali. */
    fun hex(print: Long): String = print.toULong().toString(16).padStart(16, '0')

    private const val ROOFS_KEY = "roofs"

    /** Aggiunge `roofs <mode>` al testo `.ou8` se [roofs] è valorizzato e non già presente. */
    fun withRoofs(text: String, roofs: Int?): String {
        if (roofs == null) return text
        val hasRoofs = text.lineSequence().any { it.trim().startsWith("$ROOFS_KEY ") }
        if (hasRoofs) return text
        val sep = if (text.isEmpty() || text.endsWith('\n')) "" else "\n"
        return "$text$sep$ROOFS_KEY $roofs\n"
    }

    /** Legge `roofs` dal testo `.ou8` solo se header e impronta [print] corrispondono; null altrimenti. */
    fun parseRoofs(text: String, print: Long): Int? {
        val lines = text.lines()
        if (lines.firstOrNull()?.trim() != HEADER) return null
        if (lines.getOrNull(1)?.trim() != "save ${hex(print)}") return null
        return lines.drop(2)
            .map { it.trim().split(Regex("\\s+")) }
            .firstOrNull { it.size == 2 && it[0] == ROOFS_KEY }
            ?.getOrNull(1)
            ?.toIntOrNull()
    }
}

/** Il testo del file accanto a un salvataggio con impronta [print]. */
fun GameTick.extra(print: Long): String {
    val sb = StringBuilder()
    sb.append("${Extra.HEADER}\nsave ${Extra.hex(print)}\n")
    sb.append("growth ${growth[0]} ${growth[1]} ${growth[2]}\n")
    sb.append("recovery ${recovery.ticks} ${recovery.hunger}\n")
    avatar?.let { a ->
        when {
            a.hanging -> sb.append("avatar ${a.dir} hanging\n")
            a.down -> sb.append("avatar ${a.dir} down\n")
        }
    }
    for (id in world.fighters()) {
        val t = world.target(id)
        sb.append("target $id ${t.now} ${t.fixed}\n")
    }
    for ((id, f) in fights.entries.filter { it.value.changeling }.sortedBy { it.key }) {
        sb.append("changeling $id ${f.morph.ordinal} ${f.cloneWait} ${f.treeWait}\n")
    }
    for (line in pathLines()) sb.append(line).append('\n')
    for (line in restoredLines) sb.append(line).append('\n')
    return sb.toString()
}

/**
 * Prende i numeri del file accanto al salvataggio, se va con un salvataggio di impronta [print]; false se no. Le righe
 * dei contenuti restaurati si tengono comunque (come il fork).
 */
fun GameTick.applyExtra(text: String, print: Long): Boolean {
    val lines = text.lines().iterator()
    if (!lines.hasNext() || lines.next() != Extra.HEADER) return false
    val ours = lines.hasNext() && lines.next() == "save ${Extra.hex(print)}"
    restoredLines.clear()
    if (ours) revealedPath.clear()
    for (line in lines) {
        val w = line.trim().split(Regex("\\s+"))
        val key = w.firstOrNull().orEmpty()
        if (key == "restored") {
            restoredLines += line.trim()
            continue
        }
        if (!ours) continue
        if (key == "avatar") {
            val dir = w.getOrNull(1)?.toIntOrNull()
            val a = avatar
            if (dir != null && a != null) when (w.getOrNull(2)) {
                "hanging" -> a.restoreHanging(world, dir)
                "down" -> a.restoreDown(dir)
            }
            continue
        }
        val n = w.drop(1).mapNotNull { it.toIntOrNull() }
        when {
            key == "growth" && n.size == 3 -> for (k in 0..2) growth[k] = n[k]
            key == "recovery" && n.size == 2 -> recovery = Recovery(n[0], n[1])
            // (Già mostrate: il conto dei tick ricomincia caricando, quindi "da prima di adesso".)
            key == "path" && n.size == 3 -> revealedPath.getOrPut(n[0]) { HashMap() }[n[1]] = tick - PathReveal.FADE_TICKS
            key == "target" && n.size == 3 && world.get(n[0]) != null -> world.restoreTarget(n[0], Target(n[1], n[2]))
            key == "changeling" && n.size == 4 && world.get(n[0]) != null -> {
                val id = n[0]
                val morph = Morph.entries.getOrElse(n[1]) { Morph.ITSELF }
                if (stats[id]?.dead == true && !morph.tree) continue // (ucciso nel frattempo)
                if (!world.inCombat(id)) world.setInCombat(id, true)
                val f = fights[id]?.takeIf { it.changeling } ?: Fighter(changeling = true)
                f.morph = morph
                f.cloneWait = n[2]
                f.treeWait = n[3]
                fights[id] = f
            }
        }
    }
    return ours
}
