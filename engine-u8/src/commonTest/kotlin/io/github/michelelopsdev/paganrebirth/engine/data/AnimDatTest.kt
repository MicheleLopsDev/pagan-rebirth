package io.github.michelelopsdev.paganrebirth.engine.data

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AnimDatTest {
    /**
     * In testa la tabella delle 2.048 shape, come nel file vero (più corta, i dati dopo
     * verrebbero letti anche come posizioni di altre shape). Shape 0 senza animazioni;
     * shape 1 con la sola azione 0, due fotogrammi per direzione.
     * Il primo fotogramma di ogni direzione: 517, dz -2, suono 7, ddir -1, flag FLIPPED e SPECIAL.
     */
    private fun animFile(): ByteArray {
        val table = 2048 * 4
        val bytes = ByteArray(table + 64 * 4 + 4 + 8 * 2 * 6)
        bytes.writeUInt32(4, table) // shape 1: tabella delle azioni subito dopo
        bytes.writeUInt32(table, table + 256) // azione 0
        val action = table + 256
        bytesOf(2, 0x34, 3, 0x12).copyInto(bytes, action)
        for (dir in 0 until 8) {
            bytesOf(0x05, 0x0A, 0xFE, 7, 0xFF, 0x20).copyInto(bytes, action + 4 + dir * 12)
            bytesOf(dir, 0, 0, 0, 0, 0x08).copyInto(bytes, action + 4 + dir * 12 + 6)
        }
        return bytes
    }

    @Test
    fun `fotogrammi, flag e ripetizione`() {
        val anims = AnimDat(animFile())
        assertNull(anims.actions(0))
        assertEquals(1, (0 until anims.shapeCount).count { anims.actions(it) != null })
        val action = anims[1, ActorAction.WALK]!!
        assertEquals(0x1234, action.flags)
        assertEquals(3, action.repeat)
        assertEquals(8, action.frames.size)
        val first = action.frames[3][0]
        assertEquals(AnimFrame(517, -2, 7, -1, 0x0820), first)
        assertTrue(first.has(AnimFrame.FLIPPED))
        assertTrue(first.has(AnimFrame.SPECIAL))
        assertEquals(3, action.frames[3][1].frame)
        assertEquals(2, action.frames[3][1].attackRange)
        assertNull(anims[1, ActorAction.RUN])
    }

    @Test
    fun `byte a caso non fanno cadere il lettore`() {
        val random = Random(32)
        repeat(300) { AnimDat(random.nextBytes(random.nextInt(0, 600))) }
    }

    @Test
    fun `l'arma si legge per azione, modo, direzione e fotogramma`() {
        // Azione 0 dell'Avatar: 2 fotogrammi per direzione; un modo di impugnare (8 x 2 x 4 byte).
        val entry = ByteArray(8 * 2 * 4)
        bytesOf(0xFD, 4, 9, 0).copyInto(entry, (5 * 2 + 1) * 4) // direzione 5, fotogramma 1
        val overlays = WeaponOverlays(FlexArchive(flexOf(entry, bytesOf(1, 2, 3, 4))), AnimDat(animFile()))
        assertTrue(overlays.has(0))
        assertEquals(false, overlays.has(1), "l'Avatar non ha l'azione 1")
        assertEquals(2, overlays.framesPerDirection(0))
        assertEquals(1, overlays.kindCount(0))
        assertEquals(OverlayFrame(-3, 4, 9), overlays.get(0, 0, 5, 1))
        assertEquals(OverlayFrame(-3, 4, 9), overlays.get(0, 0, 5, 3), "il fotogramma gira")
        assertNull(overlays.get(0, 0, 5, 0), "tutto a zero: l'arma non si disegna")
        assertNull(overlays.get(0, 1, 0, 0), "il modo 1 non c'è")
    }
}
