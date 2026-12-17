// Porting di apply di src/lighting.rs di PaganRebuild (scareglow23, GPL-3.0-or-later); docs/31.
package io.github.michelelopsdev.paganrebirth.engine.light

import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer

/**
 * L'illuminazione sull'immagine finita del mondo (docs/31). Blocco 19-1: solo la luce generale, ogni pixel preso
 * dalla tabella dei pixel non raggiunti ([Sky.unlitTable]): i colori scuri restano un po' più chiari di quelli vivi.
 */
object Lighting {
    /** Scurisce [target] alla luce generale della tabella [unlit]. */
    fun apply(target: FrameBuffer, unlit: ByteArray) {
        val px = target.argb
        for (i in px.indices) {
            val c = px[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val t = ((77 * r + 151 * g + 28 * b) shr 8) * 768
            px[i] = (c and 0xFF000000.toInt()) or
                ((unlit[t + r].toInt() and 0xFF) shl 16) or
                ((unlit[t + 256 + g].toInt() and 0xFF) shl 8) or
                (unlit[t + 512 + b].toInt() and 0xFF)
        }
    }
}
