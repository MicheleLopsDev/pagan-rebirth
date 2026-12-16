// Porting di crates/u8data/src/save.rs.
package io.github.michelelopsdev.paganrebirth.engine.data

/** Un salvataggio rotto: intestazione sbagliata o file che escono dai dati. */
class SaveFormatException(message: String) : Exception(message)

/**
 * SAVEGAME/U8SAVE.nnn: una cartella GAMEDAT impacchettata. "Ultima 8 SaveGame File." e uno zero,
 * u16 numero di file, poi per ogni file u32 lunghezza del nome, nome, u32 dimensione, byte.
 * U8SAVE.000 è la partita nuova. Si legge e si riscrive nello stesso formato (docs/21, blocco 2e-5a);
 * le modifiche danno un salvataggio nuovo ([with]), quello di partenza non cambia.
 */
class SaveGame private constructor(private val files: Map<String, ByteArray>) {

    /** I nomi dei file, in maiuscolo ("NONFIXED.DAT"). */
    val names: Set<String> get() = files.keys

    /** I byte di un file, senza badare alle maiuscole; null se non c'è. */
    operator fun get(name: String): ByteArray? = files[name.uppercase()]

    /** Lo stesso salvataggio con il file [name] al posto di quello di prima (o in più). */
    fun with(name: String, bytes: ByteArray): SaveGame = SaveGame(files + (name.uppercase() to bytes))

    /** Il nome dell'Avatar in AVATAR.DAT (dal byte 6, al massimo 32, chiuso da uno zero); null se non c'è o è vuoto. */
    fun avatarName(): String? {
        val a = get(AVATAR_DAT) ?: return null
        if (a.size <= NAME_AT) return null
        val end = minOf(a.size, NAME_AT + NAME_ROOM)
        val zero = (NAME_AT until end).firstOrNull { a[it].toInt() == 0 } ?: end
        return GameText.decode(a, NAME_AT, zero).takeIf { it.isNotEmpty() }
    }

    /** Lo stesso salvataggio con il nome [name] dell'Avatar in AVATAR.DAT (al massimo 31 lettere); com'è se il file manca. */
    fun withAvatarName(name: String): SaveGame {
        val a = get(AVATAR_DAT)?.copyOf() ?: return this
        if (a.size < NAME_AT + NAME_ROOM) return this
        a.fill(0, NAME_AT, NAME_AT + NAME_ROOM)
        val bytes = GameText.encode(name)
        bytes.copyInto(a, NAME_AT, 0, minOf(bytes.size, NAME_ROOM - 1))
        return with(AVATAR_DAT, a)
    }

    /** Un valore del nostro file [EXTRA] ("clock", "map", "version"); null se non c'è. */
    fun extra(key: String): String? = get(EXTRA)?.decodeToString()?.lines()?.firstNotNullOfOrNull { line ->
        line.split('=', limit = 2).takeIf { it.size == 2 && it[0].trim() == key }?.get(1)?.trim()
    }

    /** Lo stesso salvataggio con il nostro file [EXTRA] riscritto: righe `chiave=valore`. */
    fun withExtra(values: List<Pair<String, String>>): SaveGame =
        with(EXTRA, values.joinToString("") { (k, v) -> "$k=$v\n" }.encodeToByteArray())

    /**
     * L'orologio del gioco quando si è salvato (30 al secondo): in KERNEL.DAT (voce 20, u32 a 64) per i salvataggi
     * dell'originale, nel nostro [EXTRA] per quelli fatti qui; null nella partita nuova, che non ha né l'uno né l'altro.
     */
    fun clock(): Int? {
        val kernel = get("KERNEL.DAT")?.let { runCatching { FlexArchive(it) }.getOrNull() to it }
        val at = kernel?.first?.entrySpan(20)?.takeIf { it.last + 1 - it.first >= 72 }?.first?.plus(64)
        if (kernel != null && at != null) return kernel.second.readUInt32(at).toInt()
        return extra("clock")?.toIntOrNull()
    }

    /** I byte di U8SAVE.nnn: file in ordine di nome, nomi chiusi da uno zero, come li scrive l'originale. */
    fun toBytes(): ByteArray {
        val names = files.keys.sorted()
        val size = MAGIC.size + 2 + names.sumOf { 4 + it.length + 1 + 4 + files.getValue(it).size }
        val out = ByteArray(size)
        MAGIC.copyInto(out)
        var p = MAGIC.size
        out.writeUInt16(p, names.size)
        p += 2
        for (name in names) {
            val data = files.getValue(name)
            out.writeUInt32(p, name.length + 1L)
            name.encodeToByteArray().copyInto(out, p + 4)
            p += 4 + name.length + 1
            out.writeUInt32(p, data.size.toLong())
            data.copyInto(out, p + 4)
            p += 4 + data.size
        }
        return out
    }

    companion object {
        private val MAGIC = "Ultima 8 SaveGame File.".encodeToByteArray() + 0

        /** Il nostro file in più nei salvataggi (l'originale ignora i file che non conosce): righe `chiave=valore`. */
        const val EXTRA = "OPENU8.DAT"

        /** Il file con il nome dell'Avatar, dove sta e quanto è lungo il posto. */
        const val AVATAR_DAT = "AVATAR.DAT"
        private const val NAME_AT = 6
        private const val NAME_ROOM = 32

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

/**
 * SAVEGAME/SGHEADER.DAT: le descrizioni dei salvataggi del diario, 104 byte per posto, il testo per primo
 * (nei caratteri del gioco, chiuso da uno zero). Posti da 0 a 11; il posto 0 è la partita nuova.
 */
object SaveHeader {
    const val SLOT_SIZE = 104
    const val SLOTS = 12

    /** La descrizione del posto [slot]; vuota se non c'è. */
    fun describe(header: ByteArray?, slot: Int): String {
        if (header == null || slot !in 0 until SLOTS || (slot + 1) * SLOT_SIZE > header.size) return ""
        val from = slot * SLOT_SIZE
        var to = from
        while (to < from + SLOT_SIZE && header[to] != 0.toByte()) to++
        return GameText.decode(header, from, to)
    }

    /** Il file con [text] nel posto [slot] (gli altri posti restano com'erano; un file corto si allunga). */
    fun put(header: ByteArray?, slot: Int, text: String): ByteArray {
        require(slot in 0 until SLOTS) { "posto $slot fuori dal diario" }
        val out = (header ?: ByteArray(0)).copyOf(maxOf(header?.size ?: 0, SLOT_SIZE * SLOTS))
        out.fill(0, slot * SLOT_SIZE, (slot + 1) * SLOT_SIZE)
        val bytes = GameText.encode(text)
        bytes.copyInto(out, slot * SLOT_SIZE, 0, minOf(bytes.size, SLOT_SIZE - 1))
        return out
    }
}
