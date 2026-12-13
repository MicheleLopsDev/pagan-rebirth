// Porting di find_file di crates/u8data/src/lib.rs.
package io.github.michelelopsdev.paganrebirth.engine.data

/**
 * I file del gioco, per percorso relativo alla cartella del gioco: "STATIC/U8PAL.PAL".
 * I nomi del DOS possono arrivare in maiuscolo o in minuscolo (CD, GOG, copie a mano):
 * si confrontano sempre senza badare alle maiuscole, anche nelle cartelle.
 * Non legge dal disco: riceve i byte, così resta uguale su PC e Android.
 */
class GameFiles(files: Map<String, ByteArray>) {
    private val filesByKey: Map<String, ByteArray> = files.mapKeys { (path, _) -> keyOf(path) }
    private val originalPaths: Map<String, String> = files.keys.associateBy { keyOf(it) }

    fun has(path: String): Boolean = keyOf(path) in filesByKey

    fun read(path: String): ByteArray? = filesByKey[keyOf(path)]

    /** I percorsi così come sono arrivati, in ordine alfabetico. */
    fun paths(): List<String> = originalPaths.values.sorted()

    private fun keyOf(path: String): String = path.replace('\\', '/').trim('/').uppercase()
}
