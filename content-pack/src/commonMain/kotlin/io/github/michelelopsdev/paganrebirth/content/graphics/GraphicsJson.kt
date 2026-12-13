package io.github.michelelopsdev.paganrebirth.content.graphics

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Il formato dei JSON della grafica estratta (docs/12-sessione-2-palette-e-shape.md, punto 5). */
object GraphicsJson {
    /** Leggibile a occhio; i campi a zero o vuoti non si scrivono. */
    val json = Json {
        prettyPrint = true
        encodeDefaults = false
        ignoreUnknownKeys = true
    }

    /** "#RRGGBB" da un colore ARGB. */
    fun rgbHex(argb: Int): String = "#" + (argb and 0xFFFFFF).toString(16).padStart(6, '0').uppercase()

    /** "#RRGGBBAA" da un colore ARGB. */
    fun rgbaHex(argb: Int): String = rgbHex(argb) + ((argb ushr 24) and 0xFF).toString(16).padStart(2, '0').uppercase()
}

/** palette.json: i 256 colori "#RRGGBB". */
@Serializable
data class PaletteJson(val colors: List<String>)

/** xform.json: i colori degli indici 8-14 delle shape traslucide ("#RRGGBBAA") e la tabella dell'Avatar non visto. */
@Serializable
data class XFormJson(val firstIndex: Int, val blendColors: List<String>, val unseen: List<Int>)

/** typeflag.json: le proprietà di ogni shape. */
@Serializable
data class TypeFlagJson(val shapes: List<ShapeInfoJson>)

@Serializable
data class ShapeInfoJson(
    val shape: Int,
    /** Gli 8 byte originali in esadecimale: gli script Usecode leggono anche singoli bit. */
    val raw: String,
    val flags: List<String> = emptyList(),
    val family: Int = 0,
    val x: Int = 0,
    val y: Int = 0,
    val z: Int = 0,
    val weight: Int = 0,
    val volume: Int = 0,
    val equip: Int = 0,
    val animType: Int = 0,
    val animData: Int = 0,
    val animSpeed: Int = 0,
)

/** shapes/NNNN.json, gumps/NNN.json, cursors.json, fonts/NN.json: l'atlante e i suoi fotogrammi. */
@Serializable
data class ShapeSheetJson(
    val shape: Int,
    val atlasWidth: Int,
    val atlasHeight: Int,
    val translucent: Boolean = false,
    /** Uno per fotogramma, nell'ordine originale; un fotogramma vuoto ha larghezza 0. */
    val frames: List<FrameJson>,
)

@Serializable
data class FrameJson(
    val x: Int = 0,
    val y: Int = 0,
    val width: Int = 0,
    val height: Int = 0,
    val xoff: Int = 0,
    val yoff: Int = 0,
)

/** fonts/fonts.json: per ogni carattere l'altezza, la linea di base e le lettere accentate italiane che mancano. */
@Serializable
data class FontsJson(val fonts: List<FontInfoJson>)

@Serializable
data class FontInfoJson(
    val font: Int,
    /** Il simbolo più alto. */
    val height: Int,
    /** Il punto di aggancio più basso: dove sta la linea di base. */
    val baseline: Int,
    val missingItalian: String = "",
)
