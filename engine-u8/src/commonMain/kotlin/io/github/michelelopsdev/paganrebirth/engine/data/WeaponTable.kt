// Porting di crates/u8data/src/weapons.rs del fork.
package io.github.michelelopsdev.paganrebirth.engine.data

/**
 * Un'arma: la shape, l'impugnatura (indice in [WeaponTable.holdShapes], tipo di WPNOVLAY.DAT),
 * il danno (base + da 0 a [modifier], più un quinto della forza), i bonus di destrezza, l'armatura, il tipo di danno.
 */
data class Weapon(
    val shape: Int,
    val hold: Int,
    val modifier: Int,
    val base: Int,
    val dexAttack: Int,
    val dexDefend: Int,
    val armour: Int,
    val damageType: Int,
)

/**
 * La tabella delle armi compilata dentro U8.EXE (modulo WPNCACHE.C). Viene dopo le shape disegnate sopra
 * l'Avatar per ogni impugnatura (mazza, spada, ascia, pugnale, poi i bagliori degli incantesimi):
 * record da 10 byte. Si trova dalla firma, così dovrebbero andare anche altre edizioni e lingue.
 */
class WeaponTable(val holdShapes: List<Int>, val weapons: List<Weapon>) {
    operator fun get(shape: Int): Weapon? = weapons.firstOrNull { it.shape == shape }

    companion object {
        /** Le shape con cui comincia la tabella: MAZZA 241, SPADA 243, ASCIA 244, PUGNALE 245. */
        private val SIGNATURE = byteArrayOf(0xF1.toByte(), 0, 0xF3.toByte(), 0, 0xF4.toByte(), 0, 0xF5.toByte(), 0)
        private const val RECORD = 10

        /** La tabella trovata nei byte di U8.EXE, o null se non c'è. */
        fun parse(exe: ByteArray): WeaponTable? {
            val at = indexOf(exe, SIGNATURE) ?: return null
            var p = at
            val holds = mutableListOf<Int>()
            while (p + 2 <= exe.size && exe.readUInt16(p) != 0) {
                holds += exe.readUInt16(p)
                p += 2
            }
            while (p + 2 <= exe.size && exe.readUInt16(p) == 0 && p < at + 64) p += 2
            val list = mutableListOf<Weapon>()
            while (p + RECORD <= exe.size) {
                val shape = exe.readUInt16(p)
                fun b(i: Int) = exe.readUInt8(p + i)
                if (shape == 0 || shape >= 2048 || b(2) >= holds.size || b(9) != 0) break
                list += Weapon(shape, b(2), b(3), b(4), b(5), b(6), b(7), b(8))
                p += RECORD
            }
            return if (list.isEmpty()) null else WeaponTable(holds, list)
        }

        private fun indexOf(bytes: ByteArray, pattern: ByteArray): Int? {
            outer@ for (i in 0..bytes.size - pattern.size) {
                for (j in pattern.indices) if (bytes[i + j] != pattern[j]) continue@outer
                return i
            }
            return null
        }
    }
}
