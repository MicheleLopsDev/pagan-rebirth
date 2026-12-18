package io.github.michelelopsdev.paganrebirth.content

import io.github.michelelopsdev.paganrebirth.content.audio.AudioExtractor
import io.github.michelelopsdev.paganrebirth.content.audio.AudioKind
import io.github.michelelopsdev.paganrebirth.content.film.FilmExtractor
import io.github.michelelopsdev.paganrebirth.content.film.FilmKind
import io.github.michelelopsdev.paganrebirth.content.graphics.ExtractOutput
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsExtractor
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsJson
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsKind
import io.github.michelelopsdev.paganrebirth.content.text.TextExtractor
import io.github.michelelopsdev.paganrebirth.content.world.WorldExtractor
import io.github.michelelopsdev.paganrebirth.content.world.WorldKind
import io.github.michelelopsdev.paganrebirth.engine.data.GameFiles
import kotlinx.serialization.encodeToString

/**
 * L'estrazione intera nell'app (docs/61), come `--extract` del PC ma senza scritte: controlla la copia, estrae
 * grafica, mondo, script e testi, audio, filmati e armi, copia i file originali e scrive catalog.json.
 * [read] rilegge un file già scritto (per le impronte del catalogo); [step] dice a che passo si è, da 0 a [STEPS].
 */
object GameExtraction {
    const val STEPS = 8

    sealed interface Result {
        data class Done(val catalog: CatalogJson) : Result

        /** La cartella non è una copia che si può estrarre: perché. */
        data class Refused(val why: Verification) : Result
    }

    fun run(files: GameFiles, out: ExtractOutput, read: (String) -> ByteArray, step: (Int) -> Unit = {}): Result {
        val check = GameVerifier(SupportedGame.bundled()).verify(files)
        val game = (check as? Verification.Recognized)?.game ?: return Result.Refused(check)
        val output = CatalogOutput(out)
        step(0)
        GraphicsExtractor(files, output).extract(GraphicsKind.entries.toSet())
        step(1)
        WorldExtractor(files, output).extract(WorldKind.entries.toSet())
        step(2)
        TextExtractor(files, output).extract()
        step(3)
        AudioExtractor(files, output).extract(AudioKind.entries.toSet())
        step(4)
        FilmExtractor(files, output).extract(setOf(FilmKind.FILMS))
        step(5)
        FilmExtractor(files, output).extract(setOf(FilmKind.WEAPONS))
        step(6)
        OriginalFiles(files, output).copy()
        step(7)
        val catalog = output.catalog(game.id, read)
        out.writeText(CatalogOutput.FILE, GraphicsJson.json.encodeToString(catalog))
        step(STEPS)
        return Result.Done(catalog)
    }
}
