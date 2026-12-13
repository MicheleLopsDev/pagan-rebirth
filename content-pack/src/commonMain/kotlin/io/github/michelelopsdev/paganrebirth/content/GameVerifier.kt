package io.github.michelelopsdev.paganrebirth.content

import io.github.michelelopsdev.paganrebirth.engine.data.GameFiles

/** L'esito del controllo di una cartella del gioco. */
sealed interface Verification {
    /** La copia è una di quelle supportate. [missingOptional]: i file facoltativi (il parlato) che mancano. */
    data class Recognized(val game: SupportedGame, val missingOptional: List<String>) : Verification

    /** La copia è Ultima VIII ma senza la patch 2.12: [patchedFiles] sono i file con la dimensione di prima. */
    data class NeedsPatch(val game: SupportedGame, val patchedFiles: List<String>) : Verification

    data class MissingFiles(val game: SupportedGame, val paths: List<String>) : Verification

    data class DifferentFiles(val game: SupportedGame, val paths: List<String>) : Verification

    /** Manca STATIC/U8SHAPES.FLX: non è la cartella di Ultima VIII (forse quella sopra). */
    data object NotUltima8 : Verification
}

/** Confronta i file di una cartella con le copie supportate. */
class GameVerifier(private val supportedGames: List<SupportedGame>) {

    fun verify(files: GameFiles): Verification {
        if (!files.has(SHAPES_FILE)) return Verification.NotUltima8
        val results = supportedGames.map { verifyAgainst(files, it) }
        return results.firstOrNull { it is Verification.Recognized }
            ?: results.firstOrNull { it is Verification.NeedsPatch }
            ?: results.minByOrNull(::problemCount)
            ?: Verification.NotUltima8
    }

    private fun verifyAgainst(files: GameFiles, game: SupportedGame): Verification {
        val beforePatch = game.beforePatch.filter { (path, size) -> files.read(path)?.size?.toLong() == size }.keys
        if (beforePatch.isNotEmpty()) return Verification.NeedsPatch(game, beforePatch.toList())

        val missing = game.requiredFiles.filterNot { files.has(it.path) }.map { it.path }
        if (missing.isNotEmpty()) return Verification.MissingFiles(game, missing)

        val different = game.files.filter { expected ->
            val bytes = files.read(expected.path)
            bytes != null && !matches(bytes, expected)
        }.map { it.path }
        if (different.isNotEmpty()) return Verification.DifferentFiles(game, different)

        val missingOptional = game.optionalFiles.filterNot { files.has(it.path) }.map { it.path }
        return Verification.Recognized(game, missingOptional)
    }

    // La dimensione si guarda prima: l'impronta si calcola solo se serve.
    private fun matches(bytes: ByteArray, expected: ExpectedFile): Boolean =
        bytes.size.toLong() == expected.bytes && sha256Hex(bytes) == expected.sha256

    private fun problemCount(result: Verification): Int = when (result) {
        is Verification.MissingFiles -> result.paths.size
        is Verification.DifferentFiles -> result.paths.size
        else -> 0
    }

    companion object {
        const val SHAPES_FILE = "STATIC/U8SHAPES.FLX"
    }
}
