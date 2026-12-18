package io.github.michelelopsdev.paganrebirth.android

import android.content.res.AssetManager
import io.github.michelelopsdev.paganrebirth.ui.FileSaveFolder
import io.github.michelelopsdev.paganrebirth.ui.SaveFolder
import java.io.File

/**
 * Dove sono i dati del gioco sul telefono (docs/57): prima la cartella dell'app [home] (u8/estratto, u8/traduzione.csv),
 * poi, se chi ha compilato l'APK li ha messi dentro, gli assets (u8/estratto, u8/traduzione.csv). Opzioni e salvataggi
 * si scrivono sempre nella cartella dell'app.
 */
class GameData(val home: File, private val assets: AssetManager?) {
    private val extracted = File(home, "estratto")

    /** Per il messaggio quando i dati mancano. */
    val extractedPath: String get() = extracted.path

    /** Un file della cartella estratta ([path] relativo), o null. */
    fun readExtracted(path: String): ByteArray? =
        extracted.resolve(path).takeIf(File::isFile)?.readBytes() ?: asset("$HOME/estratto/$path")

    /** Le opzioni si scrivono nella cartella dell'app; il foglio della traduzione si legge anche dall'APK. */
    val optionsFolder: SaveFolder = object : SaveFolder {
        private val files = FileSaveFolder(home)
        override fun exists(name: String) = files.exists(name) || asset("$HOME/$name") != null
        override fun read(name: String) = files.read(name) ?: asset("$HOME/$name")
        override fun write(name: String, bytes: ByteArray) = files.write(name, bytes)
    }

    private fun asset(name: String): ByteArray? =
        assets?.let { a -> runCatching { a.open(name, AssetManager.ACCESS_STREAMING).use { it.readBytes() } }.getOrNull() }

    companion object {
        const val HOME = "u8"
    }
}
