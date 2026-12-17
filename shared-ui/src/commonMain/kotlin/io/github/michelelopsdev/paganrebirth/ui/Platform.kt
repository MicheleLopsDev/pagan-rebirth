package io.github.michelelopsdev.paganrebirth.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.PointerIcon
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteSheet

/** I pixel ARGB di un PNG (non premoltiplicati, come li scrive l'estrattore); null se non si legge. */
expect fun decodePng(bytes: ByteArray): IntArray?

/** Il buffer della vista come immagine di Compose. */
expect fun FrameBuffer.toImageBitmap(): ImageBitmap

/** Il suono della piattaforma (sul PC Java Sound). */
expect fun platformAudio(): AudioOut

/** Il fotogramma [frame] dei puntatori del gioco come puntatore del sistema, grande [scale] volte; null se non si può. */
expect fun gamePointerIcon(sheet: SpriteSheet, frame: Int, scale: Int): PointerIcon?

/** La lettura dei pad della piattaforma (sul PC GLFW di LWJGL); null se non c'è. Si chiama dal thread della finestra. */
expect fun platformPads(): PadReader?

/** Un puntatore del sistema invisibile (quando il puntatore è del pad, che si disegna da sé); null se non si può. */
expect fun hiddenPointerIcon(): PointerIcon?
