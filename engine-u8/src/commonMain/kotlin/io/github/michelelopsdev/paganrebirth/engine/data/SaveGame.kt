// Porting della lettura di crates/u8data/src/save.rs.
package io.github.michelelopsdev.paganrebirth.engine.data

/** Un salvataggio rotto: intestazione sbagliata o file che escono dai dati. */
class SaveFormatException(message: String) : Exception(message)

/**
 * SAVEGAME/U8SAVE.nnn: una cartella GAMEDAT impacchettata. "Ultima 8 SaveGame File." e uno zero,
 * u16 numero di file, poi per ogni file u32 lunghezza del nome, nome, u32 dimensione, byte.
 * U8SAVE.000 è la partita nuova. Qui si legge soltanto: i salvataggi non si convertono.
 */
class SaveGame private constructor(private val files: Map<String, ByteArray>) {

    /** I nomi dei file, in maiuscolo ("NONFIXED.DAT"). */
    val names: Set<String> get() = files.keys

    /** I byte di un file, senza badare alle maiuscole; null se non c'è. */
    operator fun get(name: String): ByteArray? = files[name.uppercase()]

    companion object {
        private val MAGIC = "Ultima 8 SaveGame File.".encodeToByteArray() + 0

        fun parse(bytes: ByteArray): SaveGame {
            if (bytes.size < MAGIC.size || !bytes.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) {
                throw SaveFormatException("non è un salvataggio di Ultima 8")
            }
            var p = MAGIC.size
            fun take(n: Int): Int {
                if (n < 0 || p + n > bytes.size) throw SaveFormatException("salvataggio troncato")
                return p.also { p += n }
            }
            val count = bytes.readUInt16(take(2))
            val files = LinkedHashMap<String, ByteArray>()
            repeat(count) {
                val nameLength = bytes.readUInt32AsIntOrFail(take(4))
                val nameAt = take(nameLength)
                val name = bytes.decodeToString(nameAt, nameAt + nameLength).trimEnd('\u0000').uppercase()
                val size = bytes.readUInt32AsIntOrFail(take(4))
                val at = take(size)
                files[name] = bytes.copyOfRange(at, at + size)
            }
            return SaveGame(files)
        }

        private fun ByteArray.readUInt32AsIntOrFail(offset: Int): Int {
            val value = readUInt32(offset)
            if (value > Int.MAX_VALUE) throw SaveFormatException("dimensione impossibile: $value")
            return value.toInt()
        }
    }
}
