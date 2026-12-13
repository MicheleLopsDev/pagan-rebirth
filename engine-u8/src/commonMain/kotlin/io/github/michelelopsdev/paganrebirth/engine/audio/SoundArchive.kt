// Porting di names e phrases di crates/u8data/src/sound.rs del fork.
package io.github.michelelopsdev.paganrebirth.engine.audio

import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.data.GameText

/** I testi accanto ai suoni: i nomi degli effetti di SOUND.FLX e le frasi del parlato di E<shape>.FLX. */
object SoundArchive {
    /** I nomi degli effetti (8 lettere ciascuno, voce 0), per numero di effetto: la tabella parte dall'effetto 1. */
    fun names(flex: FlexArchive): List<String> {
        val table = flex.entry(0) ?: ByteArray(0)
        return listOf("") + (0 until table.size / 8).map { i ->
            table.decodeToString(i * 8, i * 8 + 8).trimEnd('\u0000', ' ')
        }
    }

    /** Le frasi del parlato (voce 0): la voce n + 1 dice la frase n. */
    fun phrases(flex: FlexArchive): List<String> {
        val bytes = flex.entry(0) ?: return emptyList()
        val result = mutableListOf<String>()
        var start = 0
        for (i in 0..bytes.size) {
            if (i == bytes.size || bytes[i].toInt() == 0) {
                val phrase = GameText.decode(bytes, start, i).trim()
                if (phrase.isNotEmpty()) result += phrase
                start = i + 1
            }
        }
        return result
    }
}
