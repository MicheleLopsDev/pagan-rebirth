package io.github.michelelopsdev.paganrebirth.engine.usecode

import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.data.bytesOf
import io.github.michelelopsdev.paganrebirth.engine.data.flexOf
import io.github.michelelopsdev.paganrebirth.engine.data.writeUInt32
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UsecodeTest {
    /** Una classe: intestazione, l'evento "use" che punta all'inizio del codice, poi [code]. */
    private fun classOf(code: ByteArray): ByteArray {
        val head = ByteArray(Usecode.CODE_START)
        head.writeUInt32(Usecode.BASE + 1 * 4, Usecode.CODE_START - Usecode.BASE)
        return head + code
    }

    private fun pushString(text: String): ByteArray {
        val bytes = text.encodeToByteArray()
        return bytesOf(Opcodes.PUSH_STRING, bytes.size, bytes.size shr 8) + bytes + bytesOf(0)
    }

    private val globals = "flagA".encodeToByteArray() + bytesOf(0, 0x10, 0, 2, 0) + "flagB".encodeToByteArray() + bytesOf(0, 0x12, 0, 1, 0)
    private val names = ByteArray(4 + 13 * 2).also { "DOOR".encodeToByteArray().copyInto(it, 4 + 13) }

    // Classe 0 vuota; classe 1 "DOOR": push.b 5, push str "Hello", push str "è" (byte 0x8A), end.
    private val code = bytesOf(0x0A, 5) + pushString("Hello") + bytesOf(Opcodes.PUSH_STRING, 1, 0, 0x8A, 0) + bytesOf(Opcodes.END)
    private val usecode = Usecode(FlexArchive(flexOf(globals, names, null, classOf(code))))

    @Test
    fun `globali, nomi ed eventi`() {
        assertEquals(listOf(UsecodeGlobal("flagA", 0x10, 2), UsecodeGlobal("flagB", 0x12, 1)), usecode.globals)
        assertEquals(2, usecode.classCount)
        assertNull(usecode.className(0))
        assertEquals("DOOR", usecode.className(1))
        assertEquals(Usecode.CODE_START, usecode.event(1, 1))
        assertNull(usecode.event(1, 0))
        assertEquals("use", Usecode.EVENTS[1])
    }

    @Test
    fun `i testi si trovano con la loro posizione`() {
        val scan = UsecodeStrings.scan(usecode)
        assertEquals(1, scan.classes)
        assertEquals(emptyList(), scan.problems)
        assertEquals(
            listOf(
                UsecodeString(1, Usecode.CODE_START + 2, 5, "Hello"),
                UsecodeString(1, Usecode.CODE_START + 2 + 9, 1, "è"),
            ),
            scan.strings,
        )
    }

    @Test
    fun `un'istruzione sconosciuta ferma la classe e si segnala`() {
        val broken = Usecode(FlexArchive(flexOf(null, null, classOf(pushString("A") + bytesOf(0xFF) + pushString("B")))))
        val scan = UsecodeStrings.scan(broken)
        assertEquals(listOf("A"), scan.strings.map { it.text })
        assertEquals(1, scan.problems.size)
        assertTrue("ff" in scan.problems.single())
    }

    @Test
    fun `un testo che esce dalla classe non fa cadere niente`() {
        val cut = Usecode(FlexArchive(flexOf(null, null, classOf(bytesOf(Opcodes.PUSH_STRING, 50, 0, 65)))))
        val scan = UsecodeStrings.scan(cut)
        assertEquals(emptyList(), scan.strings)
        assertEquals(1, scan.problems.size)
    }

    @Test
    fun `il disassemblato ha gli eventi e i testi`() {
        val text = Disassembler.classText(usecode, 1)!!
        assertTrue(text.startsWith("classe 1 DOOR"))
        assertTrue("evento use:" in text)
        assertTrue("008c: push.b 05" in text)
        assertTrue("push str \"Hello\"" in text)
        assertTrue(text.trimEnd().endsWith("end"))
        assertNull(Disassembler.classText(usecode, 0))
    }

    @Test
    fun `byte a caso non fanno cadere la lettura`() {
        val random = Random(4)
        repeat(300) {
            val classes = Array<ByteArray?>(4) { random.nextBytes(random.nextInt(0, 400)) }
            val usecode = Usecode(FlexArchive(flexOf(random.nextBytes(40), random.nextBytes(60), *classes)))
            UsecodeStrings.scan(usecode)
            (0 until usecode.classCount).forEach { Disassembler.classText(usecode, it) }
            (0 until usecode.classCount).forEach { usecode.className(it); usecode.event(it, random.nextInt(-1, 40)) }
        }
    }
}
