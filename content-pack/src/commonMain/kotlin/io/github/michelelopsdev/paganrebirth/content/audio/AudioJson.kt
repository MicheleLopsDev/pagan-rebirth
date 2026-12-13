package io.github.michelelopsdev.paganrebirth.content.audio

import kotlinx.serialization.Serializable

/** sounds.json: gli effetti sonori, per numero. */
@Serializable
data class SoundsJson(val sounds: List<SoundJson>)

@Serializable
data class SoundJson(val number: Int, val name: String, val rate: Int, val seconds: Double)

/** speech.json: le battute del parlato, per chi parla. */
@Serializable
data class SpeechJson(val lines: List<SpeechLineJson>)

@Serializable
data class SpeechLineJson(
    val shape: Int,
    val number: Int,
    val phrase: String,
    val rate: Int,
    val seconds: Double,
    /** La frase è uguale a un testo dello script (altrimenti è un pezzo di un testo più lungo). */
    val inScript: Boolean,
)

/** music.json: i brani e le righe dei passaggi tra brani, così come sono nell'indice. */
@Serializable
data class MusicJson(val songs: List<SongJson>, val transitions: List<String>)

@Serializable
data class SongJson(val name: String, val index: Int, val seconds: Double, val events: Int)
