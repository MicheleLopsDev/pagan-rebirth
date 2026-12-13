package io.github.michelelopsdev.paganrebirth.content

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Una copia del gioco che sappiamo leggere, come scritta in supported-games.json. */
@Serializable
data class SupportedGame(
    val id: String,
    val title: String,
    val version: String,
    val language: String,
    val files: List<ExpectedFile>,
    /** Percorso e dimensione dei file che la patch 2.12 cambia, com'erano prima della patch. */
    val beforePatch: Map<String, Long> = emptyMap(),
) {
    val requiredFiles: List<ExpectedFile> get() = files.filterNot { it.optional }
    val optionalFiles: List<ExpectedFile> get() = files.filter { it.optional }

    /** Nome da mostrare: "Ultima VIII: Pagan 2.12 (en)". */
    val displayName: String get() = "$title $version ($language)"

    companion object {
        const val FILE_NAME = "supported-games.json"

        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): List<SupportedGame> = json.decodeFromString(text)

        /** Le copie scritte nel supported-games.json che viaggia con il modulo. */
        fun bundled(): List<SupportedGame> =
            parse(checkNotNull(readBundledText(FILE_NAME)) { "manca $FILE_NAME nelle risorse" })
    }
}

/** Un file della copia: percorso relativo alla cartella del gioco, dimensione e impronta. */
@Serializable
data class ExpectedFile(
    val path: String,
    val bytes: Long,
    val sha256: String,
    /** Il parlato: se manca, la copia è riconosciuta lo stesso, con un avviso. */
    val optional: Boolean = false,
)
