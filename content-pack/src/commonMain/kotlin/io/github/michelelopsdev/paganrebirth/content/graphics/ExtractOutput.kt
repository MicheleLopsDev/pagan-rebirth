package io.github.michelelopsdev.paganrebirth.content.graphics

/**
 * Dove l'estrazione scrive i file. I percorsi sono relativi alla cartella d'uscita, con "/".
 * Il PNG lo codifica la piattaforma: ImageIO sul PC, Bitmap su Android.
 */
interface ExtractOutput {
    /** Un PNG RGBA; [argb] ha [width] x [height] pixel, riga per riga, in formato 0xAARRGGBB. */
    fun writePng(path: String, width: Int, height: Int, argb: IntArray)

    /** Un file di testo in UTF-8. */
    fun writeText(path: String, text: String)

    /** Un file binario, byte per byte (per esempio il codice di una classe dello script). */
    fun writeBytes(path: String, bytes: ByteArray)
}
