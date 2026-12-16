package io.github.michelelopsdev.paganrebirth.ui

import androidx.compose.ui.graphics.ImageBitmap
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer

/** I pixel ARGB di un PNG (non premoltiplicati, come li scrive l'estrattore); null se non si legge. */
expect fun decodePng(bytes: ByteArray): IntArray?

/** Il buffer della vista come immagine di Compose. */
expect fun FrameBuffer.toImageBitmap(): ImageBitmap

/** Il suono della piattaforma (sul PC Java Sound). */
expect fun platformAudio(): AudioOut
