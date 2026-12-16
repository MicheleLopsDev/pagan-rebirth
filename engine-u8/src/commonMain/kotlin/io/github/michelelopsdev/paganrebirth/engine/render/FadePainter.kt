package io.github.michelelopsdev.paganrebirth.engine.render

import io.github.michelelopsdev.paganrebirth.engine.usecode.Fade
import io.github.michelelopsdev.paganrebirth.engine.usecode.Inverter

/**
 * Applica a un buffer già disegnato i colori del gioco ([Fade]) e lo schermo capovolto ([Inverter]), come lo shader
 * del fork (u8view/src/shader.wgsl): ogni canale è la riga della matrice per (rosso, verde, blu) più la costante,
 * tenuto tra 0 e 255.
 */
object FadePainter {
    /** Ricolora [target] con la matrice [m] (12 valori, 0x800 = 1); con la matrice identità non fa niente. */
    fun apply(target: FrameBuffer, m: IntArray) {
        if (m.contentEquals(Fade.IDENTITY)) return
        val px = target.argb
        for (i in px.indices) {
            val c = px[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            fun channel(row: Int) = ((m[row] * r + m[row + 1] * g + m[row + 2] * b + m[row + 3] * 255) shr 11).coerceIn(0, 255)
            px[i] = (c and 0xFF000000.toInt()) or (channel(0) shl 16) or (channel(4) shl 8) or channel(8)
        }
    }

    /** Capovolge [target] secondo [state] (0 dritto, 0x8000 capovolto, in mezzo le righe intrecciate). */
    fun invert(target: FrameBuffer, state: Int) {
        if (state == 0) return
        val w = target.width
        val h = target.height
        val copy = target.argb.copyOf()
        for (y in 0 until h) copy.copyInto(target.argb, y * w, Inverter.row(state, y, h) * w, Inverter.row(state, y, h) * w + w)
    }
}
