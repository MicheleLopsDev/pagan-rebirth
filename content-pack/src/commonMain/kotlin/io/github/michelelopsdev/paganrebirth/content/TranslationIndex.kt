package io.github.michelelopsdev.paganrebirth.content

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

// L'elenco dei pacchetti delle lingue in translations/ (docs/61), come in zmachine-rebirth: l'app lo scarica, sceglie il
// pacchetto per la sua copia del gioco e lo scarica, controllandone l'impronta SHA-256.

/** Un pacchetto: [usecodeSha256] è l'impronta di USECODE/EUSECODE.FLX, da cui vengono i numeri delle righe. */
@Serializable
data class AvailablePack(
    val game: String,
    val usecodeSha256: String,
    val language: String,
    val languageName: String,
    val version: Int,
    val url: String,
    val sha256: String,
)

@Serializable
data class TranslationIndex(val packs: List<AvailablePack>)

@Serializable
data class TranslationSource(val indexUrl: String)

/** Il gioco dei pacchetti. */
const val PACK_GAME = "u8"

private val indexJson = Json { ignoreUnknownKeys = true; prettyPrint = true }

/** Dov'è l'indice (translation-source.json nelle risorse). */
fun loadTranslationSource(): TranslationSource =
    indexJson.decodeFromString(checkNotNull(readBundledText("translation-source.json")) { "manca translation-source.json nelle risorse" })

/** L'indice; uno rovinato vale come nessun pacchetto. */
fun parseTranslationIndex(json: String): TranslationIndex =
    try {
        indexJson.decodeFromString(json)
    } catch (e: SerializationException) {
        TranslationIndex(emptyList())
    } catch (e: IllegalArgumentException) {
        TranslationIndex(emptyList())
    }

fun translationIndexToJson(index: TranslationIndex): String = indexJson.encodeToString(index)

/** Il pacchetto più nuovo nella lingua [language] per la copia con questo `EUSECODE.FLX`, o null. */
fun TranslationIndex.packFor(usecodeSha256: String, language: String): AvailablePack? =
    packs.filter { it.game == PACK_GAME && it.language == language && it.usecodeSha256.equals(usecodeSha256, ignoreCase = true) }
        .maxByOrNull { it.version }

/** Il pacchetto scaricato vale solo se è proprio quello dell'indice. */
fun AvailablePack.matches(file: ByteArray): Boolean = sha256Hex(file).equals(sha256, ignoreCase = true)
