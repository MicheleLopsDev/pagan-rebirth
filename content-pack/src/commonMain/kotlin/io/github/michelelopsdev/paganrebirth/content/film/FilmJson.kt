package io.github.michelelopsdev.paganrebirth.content.film

import kotlinx.serialization.Serializable

/** films/<nome>.json: misure, immagini al secondo, eventi e voci del filmato. */
@Serializable
data class FilmJson(
    val name: String,
    val width: Int,
    val height: Int,
    val frameRate: Int,
    val pictures: Int,
    val events: List<FilmEventJson>,
    val objects: List<FilmObjectJson>,
)

@Serializable
data class FilmEventJson(val frame: Int, val action: Int, val name: String, val data: Int)

/**
 * Una voce del filmato. [type]: palette, picture, line, subtitle. Per un'immagine [picture] è il suo numero
 * e [file] il PNG; per una battuta [file] è il WAV; per un sottotitolo [y] e [text].
 */
@Serializable
data class FilmObjectJson(
    val index: Int,
    val type: String,
    val picture: Int? = null,
    val file: String? = null,
    val y: Int? = null,
    val text: String? = null,
)

/** weapons.json: le shape delle impugnature e le armi della tabella in U8.EXE. */
@Serializable
data class WeaponsJson(val holdShapes: List<Int>, val weapons: List<WeaponJson>)

@Serializable
data class WeaponJson(
    val shape: Int,
    val hold: Int,
    val base: Int,
    val modifier: Int,
    val dexAttack: Int,
    val dexDefend: Int,
    val armour: Int,
    val damageType: Int,
)
