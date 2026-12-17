// Porting di write e list di crates/u8data/src/save.rs.
package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.text.EngineTexts
import io.github.michelelopsdev.paganrebirth.engine.data.SaveGame
import io.github.michelelopsdev.paganrebirth.engine.data.SaveHeader
import io.github.michelelopsdev.paganrebirth.engine.game.Extra

/** La cartella dei salvataggi (games/u8/salvataggi sul PC): i file per nome ("U8SAVE.001", "SGHEADER.DAT"). */
interface SaveFolder {
    fun exists(name: String): Boolean
    fun read(name: String): ByteArray?

    /** Scrive il file intero (sul PC prima in un file a parte, poi al suo posto: un salvataggio a metà non resta). */
    fun write(name: String, bytes: ByteArray)
}

/**
 * I dodici posti del diario (docs/21, blocco 2e-5b): U8SAVE.000-011 con le descrizioni in SGHEADER.DAT, come
 * nell'originale. Il posto 0 è "The Beginning...": la partita nuova, che non si sovrascrive. In più il posto rapido
 * [QUICK] (F7, F8) come il fork, senza descrizione. Accanto a ogni salvataggio il file `.ou8` del fork (Extra.kt).
 */
class SaveSlots(private val folder: SaveFolder) {
    /** Un posto: il numero, la descrizione, se c'è il salvataggio. */
    data class Slot(val slot: Int, val description: String, val exists: Boolean)

    /** Tutti i posti, dal primo. */
    fun list(): List<Slot> {
        val header = folder.read(HEADER)
        return (0 until SaveHeader.SLOTS).map { slot ->
            if (slot == 0) Slot(0, BEGINNING, true) else Slot(slot, SaveHeader.describe(header, slot), folder.exists(fileName(slot)))
        }
    }

    /**
     * Scrive [save] nel posto [slot] (da 1 a 11, o [QUICK]) con la descrizione [description]; accanto, il testo che
     * [extra] dà per l'impronta dei byte scritti (null: niente file accanto).
     */
    fun write(slot: Int, description: String, save: SaveGame, extra: ((Long) -> String)? = null) {
        require(slot in 1 until SaveHeader.SLOTS || slot == QUICK) { "il posto $slot non si scrive" }
        val bytes = save.toBytes()
        folder.write(fileName(slot), bytes)
        extra?.let { folder.write(Extra.nameFor(fileName(slot)), it(Extra.fingerprint(bytes)).encodeToByteArray()) }
        if (slot != QUICK) folder.write(HEADER, SaveHeader.put(folder.read(HEADER), slot, description))
    }

    /** I byte del salvataggio nel posto [slot]; null se non c'è (il posto 0 si carica come partita nuova). */
    fun read(slot: Int): ByteArray? = if (slot in 1 until SaveHeader.SLOTS || slot == QUICK) folder.read(fileName(slot)) else null

    /** Il testo del file accanto al salvataggio del posto [slot]; null se non c'è. */
    fun readExtra(slot: Int): String? = folder.read(Extra.nameFor(fileName(slot)))?.decodeToString()

    companion object {
        const val HEADER = "SGHEADER.DAT"
        const val BEGINNING = EngineTexts.BEGINNING

        /** Il posto del salvataggio rapido, come il fork (U8SAVE.999). */
        const val QUICK = 999

        fun fileName(slot: Int) = "U8SAVE.${slot.toString().padStart(3, '0')}"
    }
}
