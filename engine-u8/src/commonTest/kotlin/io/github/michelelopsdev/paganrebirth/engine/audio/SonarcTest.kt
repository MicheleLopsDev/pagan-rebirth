package io.github.michelelopsdev.paganrebirth.engine.audio

import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.data.flexOf
import io.github.michelelopsdev.paganrebirth.engine.data.writeUInt32
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SonarcTest {
    private fun le16(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte())

    /**
     * Un blocco di [count] campioni di silenzio: modo 15 (lo zero ha un bit solo), nessun coefficiente,
     * residui tutti a zero. Il riempimento fa tornare il controllo 0xACED.
     */
    private fun silentFrame(count: Int, checksum: Int = Sonarc.CHECKSUM): ByteArray {
        val coded = ByteArray((count + 7) / 8 + 1)
        val size = 8 + coded.size + (coded.size and 1)
        val frame = le16(size) + le16(count) + le16(0) + byteArrayOf(15, 0) + ByteArray(size - 8)
        val sum = Sonarc.checksum(frame, 0, size)
        le16(sum xor checksum).copyInto(frame, 4)
        return frame
    }

    private fun sample(length: Int, rate: Int, vararg frames: ByteArray, skipLong: Boolean = false): ByteArray {
        val head = ByteArray(Sonarc.DATA_START)
        head.writeUInt32(0, length)
        le16(rate).copyInto(head, 4)
        val dummy = if (skipLong) le16(0x20) + ByteArray(0x100 - 2) else ByteArray(0)
        return head + dummy + frames.fold(ByteArray(0)) { all, f -> all + f }
    }

    @Test
    fun `un blocco di silenzio si decodifica`() {
        val s = Sonarc.decode(sample(20, 11111, silentFrame(12), silentFrame(12)))!!
        assertEquals(11111, s.rate)
        assertEquals(20, s.pcm.size)
        assertTrue(s.pcm.all { it == 0x80.toByte() })
        assertEquals(20 to 11111, Sonarc.length(sample(20, 11111)))
    }

    @Test
    fun `un blocco con il controllo sbagliato si rifiuta`() {
        assertNull(Sonarc.decode(sample(12, 11111, silentFrame(12, checksum = 0x1234))))
        assertNull(Sonarc.decode(sample(12, 0, silentFrame(12))))
        assertNull(Sonarc.decode(ByteArray(10)))
    }

    @Test
    fun `i campioni lunghi saltano il blocco finto`() {
        val frames = Array(40) { silentFrame(1024) }
        val s = Sonarc.decode(sample(40_000, 11025, *frames, skipLong = true))!!
        assertEquals(40_000, s.pcm.size)
    }

    @Test
    fun `nomi degli effetti e frasi del parlato`() {
        val names = "ARMHIT1A".encodeToByteArray() + "TELE".encodeToByteArray() + ByteArray(4)
        assertEquals(listOf("", "ARMHIT1A", "TELE"), SoundArchive.names(FlexArchive(flexOf(names))))
        val phrases = "Greetings, Avatar. ".encodeToByteArray() + byteArrayOf(0, 0) + "Who dares?".encodeToByteArray() + byteArrayOf(0)
        assertEquals(listOf("Greetings, Avatar.", "Who dares?"), SoundArchive.phrases(FlexArchive(flexOf(phrases))))
    }

    @Test
    fun `byte a caso non fanno cadere niente`() {
        val random = Random(5)
        repeat(500) {
            val bytes = random.nextBytes(random.nextInt(0, 3000))
            if (bytes.size > 8) { bytes[4] = 0x67; bytes[5] = 0x2B }
            Sonarc.decode(bytes)
        }
        // Blocchi validi con residui a caso: il controllo torna, i dati no.
        repeat(300) {
            val frame = silentFrame(200)
            for (i in 8 until frame.size) frame[i] = random.nextInt().toByte()
            frame[7] = random.nextInt(0, 4).toByte()
            frame[6] = random.nextInt(0, 30).toByte()
            le16(0).copyInto(frame, 4)
            le16(Sonarc.checksum(frame, 0, frame.size) xor Sonarc.CHECKSUM).copyInto(frame, 4)
            Sonarc.decode(sample(200, 11111, frame))
        }
    }
}
