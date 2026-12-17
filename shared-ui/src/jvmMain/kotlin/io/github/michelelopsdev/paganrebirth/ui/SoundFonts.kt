package io.github.michelelopsdev.paganrebirth.ui

import java.io.File

/** Dove si cerca il SoundFont della musica (docs/41): la cartella `soundfonts` accanto a quella estratta. */
object SoundFonts {
    /** La proprietà con la cartella, messa dal programma del PC. */
    const val DIR_PROPERTY = "u8.soundfonts.dir"

    /** Il primo `.sf2` di [dir] in ordine di nome, o null. */
    fun find(dir: File?): File? =
        dir?.listFiles { f -> f.isFile && f.name.endsWith(".sf2", ignoreCase = true) }?.minByOrNull { it.name.lowercase() }
}
