package io.github.michelelopsdev.paganrebirth.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.michelelopsdev.paganrebirth.engine.render.Xbr

/**
 * I filtri grafici (docs/29-sessione-18-filtri-grafici.md, da PaganRebuild): come si mostra l'immagine del gioco.
 * [key] è il valore della chiave `filtro` in opzioni.txt.
 */
enum class GameFilter(val key: String, val label: String) {
    /** I pixel del gioco netti, solo ingranditi. */
    PIXEL("pixel", "Pixel"),

    /** Levigata con xBR al doppio (sul processore, [Xbr]). */
    XBR("xbr", "xBR"),

    /** Come un monitor a tubo (shader sulla scheda video, [drawCrt]). */
    CRT("crt", "CRT");

    /** Il filtro dopo questo (F2 e la riga delle Opzioni). */
    fun next(by: Int = 1): GameFilter = entries[(ordinal + by).mod(entries.size)]

    companion object {
        fun of(key: String): GameFilter = entries.firstOrNull { it.key == key } ?: PIXEL
    }
}

/** Il filtro xBR di questa piattaforma (sul PC a bande su tutti i core). */
fun platformXbr(): Xbr = Xbr(platformCores(), ::platformBands)

/** In quante bande dividere il lavoro sui pixel (sul PC: i core). */
expect fun platformCores(): Int

/** Chiama `job(0)`..`job(n-1)`, anche insieme su più core. */
expect fun platformBands(n: Int, job: (Int) -> Unit)

/**
 * Disegna [image] nel rettangolo ([offset], [size], pixel della finestra) come un monitor a tubo; false se la
 * piattaforma non ci riesce (shader che non si compila): allora si disegna come Pixel.
 */
expect fun DrawScope.drawCrt(image: ImageBitmap, offset: IntOffset, size: IntSize): Boolean
