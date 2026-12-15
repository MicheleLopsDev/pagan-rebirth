// Porting di crates/u8data/src/skf.rs del fork.
package io.github.michelelopsdev.paganrebirth.engine.film

import io.github.michelelopsdev.paganrebirth.engine.audio.Sample
import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.data.GameText
import io.github.michelelopsdev.paganrebirth.engine.data.Palette
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFormatException
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFrame
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeReader
import io.github.michelelopsdev.paganrebirth.engine.data.readUInt16

/** Un evento del filmato: all'immagine [frame] fa [action] con [data]. */
data class SkfEvent(val frame: Int, val action: Int, val data: Int) {
    val name: String get() = ACTIONS[action] ?: "action$action"

    companion object {
        const val PLAY_MUSIC = 3
        const val SLOW_STOP_MUSIC = 4
        const val PLAY_SFX = 5
        const val STOP_SFX = 6
        const val SET_SPEED = 7
        const val FADE_OUT = 8
        const val FADE_IN = 9
        const val WAIT = 12
        const val PLAY_SOUND = 14
        const val FADE_WHITE = 15
        const val CLEAR_SUBS = 18

        val ACTIONS: Map<Int, String> = mapOf(
            PLAY_MUSIC to "playMusic", SLOW_STOP_MUSIC to "slowStopMusic", PLAY_SFX to "playSfx", STOP_SFX to "stopSfx",
            SET_SPEED to "setSpeed", FADE_OUT to "fadeOut", FADE_IN to "fadeIn", WAIT to "wait", PLAY_SOUND to "playSound",
            FADE_WHITE to "fadeWhite", CLEAR_SUBS to "clearSubs",
        )
    }
}

/** Una voce del filmato, secondo il suo tipo (u16 all'inizio). */
sealed interface SkfObject {
    class PaletteChange(val palette: Palette) : SkfObject
    class Picture(val frame: ShapeFrame) : SkfObject
    class Line(val sample: Sample) : SkfObject
    data class Subtitle(val y: Int, val text: String) : SkfObject
    data object Other : SkfObject
}

/**
 * STATIC/EINTRO.SKF ed ENDGAME.SKF: un Flex. La voce 0 sono gli eventi (6 byte: u16 immagine, u16 azione,
 * u16 dato; finiscono con 0xFFFF), le altre voci hanno un u16 di tipo: 1 palette (768 byte a 6 bit),
 * 2 immagine (un fotogramma di shape), 13 battuta (u16 frequenza a 6, canali a 8, PCM a 8 bit con segno da 34),
 * 17 sottotitolo (u16 posizione verticale a 4, testo da 6).
 */
class Skf(private val flex: FlexArchive) {
    val events: List<SkfEvent> = readEvents(flex.entry(0) ?: ByteArray(0))

    /** Il numero di voci, compresa la 0. */
    val objectCount: Int get() = flex.entryCount

    fun objectAt(index: Int): SkfObject {
        val d = flex.entry(index)?.takeIf { it.size > 2 && index > 0 } ?: return SkfObject.Other
        return when (d.readUInt16(0)) {
            1 -> if (d.size >= 2 + 768) {
                SkfObject.PaletteChange(Palette.parse(ByteArray(PALETTE_HEADER) + d.copyOfRange(2, 2 + 768)))
            } else SkfObject.Other
            2 -> try {
                SkfObject.Picture(ShapeReader.frameAt(d, 2))
            } catch (_: ShapeFormatException) {
                SkfObject.Other
            }
            13 -> if (d.size > 34) SkfObject.Line(line(d)) else SkfObject.Other
            17 -> if (d.size > 6) {
                val end = (6 until d.size).firstOrNull { d[it].toInt() == 0 } ?: d.size
                SkfObject.Subtitle(d.readUInt16(4), GameText.decode(d, 6, end))
            } else SkfObject.Other
            else -> SkfObject.Other
        }
    }

    /** La battuta: PCM con segno diventa senza segno; in stereo i due canali si mescolano. */
    private fun line(d: ByteArray): Sample {
        val rate = maxOf(d.readUInt16(6), 1)
        val stereo = d[8].toInt() == 2
        val pcm = if (stereo) {
            ByteArray((d.size - 34) / 2) { ((d[34 + it * 2] + d[35 + it * 2]) / 2 + 128).toByte() }
        } else {
            ByteArray(d.size - 34) { (d[34 + it] + 128).toByte() }
        }
        return Sample(rate, pcm)
    }

    companion object {
        private const val PALETTE_HEADER = 4

        private fun readEvents(bytes: ByteArray): List<SkfEvent> {
            val list = mutableListOf<SkfEvent>()
            var at = 0
            while (at + 6 <= bytes.size) {
                val frame = bytes.readUInt16(at)
                if (frame == 0xFFFF) break
                list += SkfEvent(frame, bytes.readUInt16(at + 2), bytes.readUInt16(at + 4))
                at += 6
            }
            return list
        }
    }
}
