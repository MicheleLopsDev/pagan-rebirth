package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.engine.data.GameFiles
import java.io.File

/**
 * Legge una cartella del gioco del PC in un [GameFiles]: i file della cartella e quelli
 * delle sottocartelle del gioco (STATIC, USECODE, SOUND, SAVEGAME), senza badare alle maiuscole.
 * Le altre sottocartelle non si leggono: possono contenere archivi grossi che non servono.
 */
object GameFolderReader {
    val GAME_SUBFOLDERS = setOf("STATIC", "USECODE", "SOUND", "SAVEGAME")

    fun read(folder: File): GameFiles {
        require(folder.isDirectory) { "non è una cartella: $folder" }
        val files = buildMap {
            folder.listFiles().orEmpty().sortedBy { it.name }.forEach { child ->
                when {
                    child.isFile -> put(child.name, child.readBytes())
                    child.isDirectory && child.name.uppercase() in GAME_SUBFOLDERS ->
                        child.listFiles().orEmpty().filter { it.isFile }.forEach { put("${child.name}/${it.name}", it.readBytes()) }
                }
            }
        }
        return GameFiles(files)
    }

    /** Il file a [path] ("STATIC/U8SHAPES.FLX") dentro [folder], cercato senza badare alle maiuscole. */
    fun find(folder: File, path: String): File? =
        path.replace('\\', '/').split('/').filter { it.isNotEmpty() }.fold<String, File?>(folder) { parent, name ->
            parent?.listFiles()?.firstOrNull { it.name.equals(name, ignoreCase = true) }
        }?.takeIf { it.isFile }
}
