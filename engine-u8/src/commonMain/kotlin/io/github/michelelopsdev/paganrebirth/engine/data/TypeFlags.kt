// Porting di crates/u8data/src/typeflag.rs.
package io.github.michelelopsdev.paganrebirth.engine.data

/** Le proprietà di una shape, da STATIC/TYPEFLAG.DAT. */
data class ShapeInfo(
    /** I flag di [ShapeFlag]. */
    val flags: Int = 0,
    /** Una delle famiglie di [ShapeFamily]. */
    val family: Int = 0,
    /** Ingombro in celle: x e y da 32 unità del mondo, z da 8. */
    val x: Int = 0,
    val y: Int = 0,
    val z: Int = 0,
    val weight: Int = 0,
    val volume: Int = 0,
    /** Dove si indossa: 1 scudo, 2 braccia, 3 testa, 4 corpo, 5 gambe, 6 arma; 0 per il resto. */
    val equip: Int = 0,
    /** Animazione dello scenario: tipo (0 e 1 = nessuna) e dati (fotogrammi per giro). */
    val animType: Int = 0,
    val animData: Int = 0,
    /** Si anima ogni tanti fotogrammi (30 al secondo). */
    val animSpeed: Int = 0,
) {
    fun has(flag: Int): Boolean = flags and flag != 0

    /** L'ingombro in unità del mondo. */
    fun dims(): Footprint = Footprint(x * 32, y * 32, z * 8)

    /** L'ingombro nel mondo di un oggetto di questa shape: se è specchiato, x e y si scambiano. */
    fun footpad(flipped: Boolean): Footprint {
        val d = dims()
        return if (flipped) Footprint(d.y, d.x, d.z) else d
    }
}

data class Footprint(val x: Int, val y: Int, val z: Int)

object ShapeFlag {
    const val FIXED = 0x0001
    const val SOLID = 0x0002
    const val SEA = 0x0004
    const val LAND = 0x0008
    const val OCCL = 0x0010
    const val BAG = 0x0020
    const val DAMAGING = 0x0040
    const val NOISY = 0x0080
    const val DRAW = 0x0100
    const val IGNORE = 0x0200
    const val ROOF = 0x0400
    const val TRANSL = 0x0800
    /** Solo per l'editor (byte 5, bit 0x10). */
    const val EDITOR = 0x1000
    /** Disegnato sopra ciò che copre, se i due non sono chiaramente separati (byte 5, bit 0x40): tappeti, pentacoli, fuoco. */
    const val OVER = 0x2000
}

object ShapeFamily {
    const val GENERIC = 0
    /** Ha una qualità che conta (chiavi, pozioni). */
    const val QUALITY = 1
    /** Si conta con la qualità (monete). */
    const val QUANTITY = 2
    const val GLOBEGG = 3
    const val UNKEGG = 4
    /** Si rompe se colpito (vasi, casse). */
    const val BREAKABLE = 5
    const val CONTAINER = 6
    const val MONSTEREGG = 7
    const val TELEPORTEGG = 8
    /** Si conta anche lui con la qualità. */
    const val REAGENT = 9

    fun isEgg(family: Int): Boolean = family == GLOBEGG || family == UNKEGG || family == MONSTEREGG || family == TELEPORTEGG
}

/** STATIC/TYPEFLAG.DAT: 8 byte per shape, senza intestazione. */
class TypeFlags(private val bytes: ByteArray) {
    val count: Int = bytes.size / RECORD_SIZE

    private val infos: List<ShapeInfo> = List(count) { parse(it * RECORD_SIZE) }

    /** Le proprietà della shape; tutte a zero se la shape non ha una riga nel file. */
    operator fun get(shape: Int): ShapeInfo = infos.getOrNull(shape) ?: EMPTY

    /** Gli 8 byte grezzi (gli script Usecode leggono anche singoli bit); zeri se la shape non c'è. */
    fun raw(shape: Int): ByteArray =
        if (shape in 0 until count) bytes.copyOfRange(shape * RECORD_SIZE, (shape + 1) * RECORD_SIZE) else ByteArray(RECORD_SIZE)

    private fun parse(at: Int): ShapeInfo {
        fun b(i: Int) = bytes.readUInt8(at + i)
        return ShapeInfo(
            flags = b(0) or ((b(1) and 0x0F) shl 8) or
                (if (b(5) and 0x10 != 0) ShapeFlag.EDITOR else 0) or
                (if (b(5) and 0x40 != 0) ShapeFlag.OVER else 0),
            family = b(1) shr 4,
            x = b(2) shr 4,
            y = b(3) and 0x0F,
            z = b(3) shr 4,
            animType = b(4) and 0x0F,
            animData = b(4) shr 4,
            animSpeed = b(5) and 0x0F,
            weight = b(6),
            volume = b(7),
            equip = b(2) and 0x0F,
        )
    }

    companion object {
        const val RECORD_SIZE = 8
        private val EMPTY = ShapeInfo()
    }
}
