package io.github.michelelopsdev.paganrebirth.engine.world

import io.github.michelelopsdev.paganrebirth.engine.data.AnimAction
import io.github.michelelopsdev.paganrebirth.engine.data.TypeFlags
import io.github.michelelopsdev.paganrebirth.engine.render.MapScene

/** Quello che il mondo deve sapere delle shape: TYPEFLAG, quanti fotogrammi hanno e quali non sono vuoti. */
interface WorldShapes {
    val typeFlags: TypeFlags

    fun frameCount(shape: Int): Int

    /** Il fotogramma esiste e ha almeno un pixel di larghezza. */
    fun hasPixels(shape: Int, frame: Int): Boolean

    /** La shape cambia fotogramma da sola (come animates del fork). */
    fun animates(shape: Int): Boolean = MapScene.animates(typeFlags[shape], frameCount(shape))

    /** L'azione [action] della shape da ANIM.DAT (null se non c'è). */
    fun anim(shape: Int, action: Int): AnimAction? = null

    /** La larghezza del fotogramma in pixel (0 se non c'è); senza le immagini, 2 per quelli con pixel. */
    fun frameWidth(shape: Int, frame: Int): Int = if (hasPixels(shape, frame)) 2 else 0
}
