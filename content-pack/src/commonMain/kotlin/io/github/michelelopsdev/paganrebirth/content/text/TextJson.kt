package io.github.michelelopsdev.paganrebirth.content.text

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** usecode-strings.json: ogni testo dello script con il suo indirizzo. */
@Serializable
data class UsecodeStringsJson(val strings: List<UsecodeStringJson>)

@Serializable
data class UsecodeStringJson(
    @SerialName("class") val classId: Int,
    val name: String,
    val at: Int,
    val kind: String,
    val text: String,
)

/** usecode-globals.json: le variabili globali degli script. */
@Serializable
data class UsecodeGlobalsJson(val globals: List<UsecodeGlobalJson>)

@Serializable
data class UsecodeGlobalJson(val name: String, val offset: Int, val size: Int)
