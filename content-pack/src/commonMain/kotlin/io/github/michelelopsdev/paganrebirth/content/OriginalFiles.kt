package io.github.michelelopsdev.paganrebirth.content

import io.github.michelelopsdev.paganrebirth.content.graphics.ExtractOutput
import io.github.michelelopsdev.paganrebirth.engine.data.GameFiles

/**
 * Copia nella cartella estratta, identici, i file che restano nel formato originale (docs/17, punto 3.1):
 * la partita nuova, il bytecode dell'Usecode e GUMPAGE.DAT (dove ogni finestra mostra le cose). Così l'app legge una cartella sola.
 * Restituisce gli avvisi: un file mancante non ferma niente.
 */
class OriginalFiles(private val files: GameFiles, private val output: ExtractOutput) {
    fun copy(): List<String> = FILES.mapNotNull { (from, to) ->
        val bytes = files.read(from) ?: return@mapNotNull "manca $from"
        output.writeBytes(to, bytes)
        null
    }

    companion object {
        const val NEW_GAME = "original/U8SAVE.000"
        const val USECODE = "original/EUSECODE.FLX"
        const val GUMP_AREAS = "original/GUMPAGE.DAT"
        val FILES = listOf("SAVEGAME/U8SAVE.000" to NEW_GAME, "USECODE/EUSECODE.FLX" to USECODE, "STATIC/GUMPAGE.DAT" to GUMP_AREAS)
    }
}
