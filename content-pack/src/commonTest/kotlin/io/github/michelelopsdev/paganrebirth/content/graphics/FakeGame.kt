package io.github.michelelopsdev.paganrebirth.content.graphics

/** Mattoni per un gioco finto nei test: Flex, shape e fotogrammi come li scrive il gioco. */
internal object FakeGame {
    fun le16(value: Int) = byteArrayOf(value.toByte(), (value shr 8).toByte())
    fun le32(value: Int) = le16(value) + le16(value shr 16)

    /** Un Flex; una voce null resta vuota. */
    fun flexOf(vararg entries: ByteArray?): ByteArray {
        val header = ByteArray(0x80) { 0x1A }
        le32(entries.size).copyInto(header, 0x54)
        var offset = header.size + entries.size * 8
        val index = entries.fold(ByteArray(0)) { all, entry ->
            if (entry == null) all + ByteArray(8) else (all + le32(offset) + le32(entry.size)).also { offset += entry.size }
        }
        return header + index + entries.filterNotNull().fold(ByteArray(0)) { all, entry -> all + entry }
    }

    /** Un fotogramma pieno di un solo indice, senza compressione. */
    fun solidFrame(width: Int, height: Int, index: Int, xoff: Int = 0, yoff: Int = 0): ByteArray {
        val row = byteArrayOf(0, width.toByte()) + ByteArray(width) { index.toByte() }
        val header = ByteArray(8) + le16(0) + le16(width) + le16(height) + le16(xoff) + le16(yoff)
        val lines = (0 until height).fold(ByteArray(0)) { all, y -> all + le16(y * row.size + (height - y) * 2) }
        return header + lines + (0 until height).fold(ByteArray(0)) { all, _ -> all + row }
    }

    /** Una shape; un fotogramma null ha posizione 0 (vuoto). */
    fun shapeOf(vararg frames: ByteArray?): ByteArray {
        var offset = 6 + frames.size * 6
        val table = frames.fold(ByteArray(0)) { all, frame ->
            if (frame == null) all + ByteArray(6)
            else (all + byteArrayOf(offset.toByte(), (offset shr 8).toByte(), (offset shr 16).toByte(), 0) + le16(frame.size))
                .also { offset += frame.size }
        }
        return ByteArray(4) + le16(frames.size) + table + frames.filterNotNull().fold(ByteArray(0)) { all, f -> all + f }
    }
}

/** Un'uscita in memoria, per controllare cosa scrive l'estrattore. */
internal class MemoryOutput : ExtractOutput {
    val pngs = mutableMapOf<String, Pair<Pair<Int, Int>, IntArray>>()
    val texts = mutableMapOf<String, String>()
    val binaries = mutableMapOf<String, ByteArray>()

    override fun writePng(path: String, width: Int, height: Int, argb: IntArray) {
        check(argb.size == width * height) { "$path: ${argb.size} pixel per $width x $height" }
        pngs[path] = (width to height) to argb
    }

    override fun writeText(path: String, text: String) {
        texts[path] = text
    }

    override fun writeBytes(path: String, bytes: ByteArray) {
        binaries[path] = bytes
    }
}
