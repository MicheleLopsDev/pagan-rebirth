package io.github.michelelopsdev.paganrebirth.content

import io.github.michelelopsdev.paganrebirth.content.graphics.ExtractOutput
import kotlinx.serialization.Serializable

/**
 * catalog.json: l'elenco di ogni file estratto, con byte e impronta (docs/16-sessione-6-filmati-armi-catalogo.md).
 * [game] è l'id della copia riconosciuta, null se non è stata riconosciuta.
 */
@Serializable
data class CatalogJson(
    val game: String?,
    val extractorVersion: Int,
    val fileCount: Int,
    val totalBytes: Long,
    val files: List<CatalogFileJson>,
)

@Serializable
data class CatalogFileJson(val path: String, val bytes: Int, val sha256: String)

/** Un'uscita che passa ogni file a [output] e intanto si segna il percorso. */
class CatalogOutput(private val output: ExtractOutput) : ExtractOutput {
    private val written = linkedSetOf<String>()

    /** I percorsi scritti, in ordine alfabetico. */
    val paths: List<String> get() = written.sorted()

    override fun writePng(path: String, width: Int, height: Int, argb: IntArray) {
        output.writePng(path, width, height, argb)
        written += path
    }

    override fun writeText(path: String, text: String) {
        output.writeText(path, text)
        written += path
    }

    override fun writeBytes(path: String, bytes: ByteArray) {
        output.writeBytes(path, bytes)
        written += path
    }

    /** Il catalogo dei file scritti; [read] rilegge un file già scritto (così i PNG hanno l'impronta del file vero). */
    fun catalog(game: String?, read: (String) -> ByteArray): CatalogJson {
        val files = paths.map { path -> read(path).let { CatalogFileJson(path, it.size, sha256Hex(it)) } }
        return CatalogJson(game, EXTRACTOR_VERSION, files.size, files.sumOf { it.bytes.toLong() }, files)
    }

    companion object {
        /** Si alza quando cambia il formato di uscita: l'app capisce che deve estrarre di nuovo. */
        const val EXTRACTOR_VERSION = 1
        const val FILE = "catalog.json"
    }
}
