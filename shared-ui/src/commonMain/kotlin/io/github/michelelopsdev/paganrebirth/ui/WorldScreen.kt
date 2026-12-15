package io.github.michelelopsdev.paganrebirth.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.michelelopsdev.paganrebirth.content.Opening
import kotlin.math.roundToInt

/** La finestra del gioco: il mondo se la cartella estratta va bene, altrimenti un messaggio che dice cosa fare. */
@Composable
fun PaganApp(opening: Opening, folder: String) {
    when (opening) {
        is Opening.Ready -> WorldScreen(remember(opening) { WorldView(opening.game) })
        Opening.Missing -> Message("Nella cartella $folder non c'è un gioco estratto.\nLancia la configurazione \"estrai tutto\" e riapri la finestra.")
        is Opening.Outdated -> Message(
            "La cartella $folder è stata estratta con una versione vecchia dell'estrattore (${opening.version}).\n" +
                "Lancia di nuovo la configurazione \"estrai tutto\" e riapri la finestra.",
        )
    }
}

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxSize().background(Color.Black).padding(24.dp)) {
        BasicText(text, style = TextStyle(color = Color.White, fontSize = 16.sp))
    }
}

/**
 * Il mondo: frecce o WASD (o trascinare con il mouse) per spostarsi, rotella o + e - per lo zoom,
 * PagSu e PagGiù per cambiare mappa, T per i tetti. Si ridisegna solo quando qualcosa cambia.
 */
@Composable
fun WorldScreen(view: WorldView) {
    var version by remember { mutableIntStateOf(0) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val focus = remember { FocusRequester() }
    val density = LocalDensity.current.density
    LaunchedEffect(Unit) {
        // Due pixel della finestra per pixel del gioco a ogni punto dello schermo, come il fork.
        view.camera.zoomNear(2 * density)
        version++
        focus.requestFocus()
    }
    fun changed() {
        version++
    }
    Column(Modifier.fillMaxSize().background(Color.Black)) {
        BasicText(
            remember(version, size) { view.status(size.width.coerceAtLeast(1), size.height.coerceAtLeast(1)) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            style = TextStyle(color = Color.White, fontSize = 13.sp),
        )
        Box(
            Modifier.fillMaxSize()
                .onSizeChanged { size = it }
                .focusRequester(focus)
                .focusable()
                .onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    val step = STEP
                    when (event.key) {
                        Key.DirectionLeft, Key.A -> view.move(-step, 0)
                        Key.DirectionRight, Key.D -> view.move(step, 0)
                        Key.DirectionUp, Key.W -> view.move(0, -step)
                        Key.DirectionDown, Key.S -> view.move(0, step)
                        Key.Plus, Key.Equals, Key.NumPadAdd -> view.camera.zoomIn()
                        Key.Minus, Key.NumPadSubtract -> view.camera.zoomOut()
                        Key.PageUp -> view.nextMap(-1)
                        Key.PageDown -> view.nextMap(1)
                        Key.T -> view.cycleRoofs()
                        else -> return@onKeyEvent false
                    }
                    changed()
                    true
                }
                .pointerInput(view) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        val zoom = view.camera.zoom(size.width.coerceAtLeast(1), size.height.coerceAtLeast(1))
                        view.move((-drag.x / zoom).roundToInt(), (-drag.y / zoom).roundToInt())
                        changed()
                    }
                }
                .pointerInput(view) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type != PointerEventType.Scroll) continue
                            val delta = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                            if (delta < 0) view.camera.zoomIn() else if (delta > 0) view.camera.zoomOut()
                            changed()
                        }
                    }
                },
        ) {
            val frame = remember(version, size) { if (size.width > 0 && size.height > 0) view.render(size.width, size.height) else null }
            val image = remember(frame) { frame?.buffer?.toImageBitmap() }
            Canvas(Modifier.fillMaxSize()) {
                if (frame == null || image == null) return@Canvas
                drawImage(
                    image,
                    dstOffset = IntOffset(frame.offsetX.roundToInt(), frame.offsetY.roundToInt()),
                    dstSize = IntSize((image.width * frame.zoom).roundToInt(), (image.height * frame.zoom).roundToInt()),
                    filterQuality = FilterQuality.None,
                )
            }
        }
    }
}

/** Di quanti pixel del gioco si sposta la vista a ogni pressione di un tasto. */
private const val STEP = 32
