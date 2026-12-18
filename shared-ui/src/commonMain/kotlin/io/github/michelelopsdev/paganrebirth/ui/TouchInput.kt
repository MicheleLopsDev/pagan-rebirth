package io.github.michelelopsdev.paganrebirth.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * I tocchi sul telefono (docs/58) che il mouse non ha: il pizzico con due dita per lo zoom. Il resto dei tocchi passa
 * per il codice del mouse (un tocco è un clic sinistro); stick virtuale e bottoni sono in [TouchControls].
 */
class TouchInput(private val view: WorldView) {
    /** Due dita sullo schermo: niente clic e niente trascinamento finché non si lasciano. */
    var pinching = false
        private set
    private var span = 0f

    /** Due dita in [a] e [b]: allontanandole lo zoom cresce di un passo, avvicinandole cala. True se è cambiato. */
    fun pinch(a: Offset, b: Offset): Boolean {
        val d = (a - b).getDistance()
        if (!pinching) {
            pinching = true
            span = d
            view.leftRelease() // (il primo dito non segue più e non è un tocco)
            return false
        }
        if (span <= 0f) return false
        val ratio = d / span
        val step = when {
            ratio >= PINCH_STEP -> -1f
            ratio <= 1f / PINCH_STEP -> 1f
            else -> return false
        }
        span = d
        if (view.worldMap != null) {
            val mid = (a + b) / 2f
            view.worldMapWheel(mid.x, mid.y, step)
        } else if (step < 0) view.camera.zoomIn() else view.camera.zoomOut()
        return true
    }

    /** Le dita lasciate. */
    fun end() {
        pinching = false
    }

    companion object {
        /** Di quanto cambia la distanza tra le dita per un passo di zoom. */
        const val PINCH_STEP = 1.2f
    }
}

/** I bottoni del telefono: cosa scrivono (italiano, inglese) e cosa fanno. */
private class TouchButton(val it: String, val en: String, val act: WorldView.() -> Unit)

private val BUTTONS = listOf(
    TouchButton("Salta", "Jump") { controls.jump() },
    TouchButton("Guardia", "Combat") { combatKey('C') },
    TouchButton("Zaino", "Pack") { backpack() },
    TouchButton("Figura", "Doll") { paperdoll() },
    TouchButton("Mappa", "Map") { toggleWorldMap() },
    TouchButton("Missioni", "Quests") { openJournal() },
    TouchButton("Menu", "Menu") { escape() },
)

/**
 * Stick virtuale in basso a sinistra e colonna di bottoni a destra (docs/58), sopra il mondo, solo mentre il mondo si
 * vede e si guida l'Avatar. [version] fa ridisegnare quando il gioco cambia; [changed] dice che è cambiato qualcosa.
 */
@Composable
fun BoxScope.TouchControls(view: WorldView, version: Int, changed: () -> Unit) {
    // (Quando lo stick sparisce, il suo onDispose ferma l'Avatar.)
    if (version < 0 || !view.options.touchButtons || !view.worldShown || !view.guiding) return
    TouchStick(view, changed, Modifier.align(Alignment.BottomStart).padding(start = 24.dp, bottom = 24.dp))
    val italian = view.options.language == GameOptions.ITALIAN
    Column(
        Modifier.align(Alignment.CenterEnd).padding(end = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (b in BUTTONS) {
            Box(
                Modifier.size(width = 76.dp, height = 38.dp)
                    .background(Color(0x66000000), RoundedCornerShape(8.dp))
                    .pointerInput(b) { detectTapGestures { b.act(view); changed() } },
                contentAlignment = Alignment.Center,
            ) {
                BasicText(if (italian) b.it else b.en, style = TextStyle(color = Color(0xDDFFFFFF), fontSize = 13.sp))
            }
        }
    }
}

/** Lo stick: il dito rispetto al centro del cerchio, diviso per il raggio, è uno stick del pad. */
@Composable
private fun TouchStick(view: WorldView, changed: () -> Unit, modifier: Modifier) {
    var knob by remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(view) { onDispose { view.touchStick(Stick.STILL) } }
    Canvas(
        modifier.size(STICK_DP.dp).pointerInput(view) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val r = size.width / 2f
                val centre = Offset(r, size.height / 2f)
                fun follow(at: Offset) {
                    var v = (at - centre) / r
                    val tilt = v.getDistance()
                    if (tilt > 1f) v /= tilt
                    knob = v
                    view.touchStick(Stick(v.x, v.y))
                    changed()
                }
                follow(down.position)
                down.consume()
                while (true) {
                    val event = awaitPointerEvent()
                    val c = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!c.pressed) break
                    follow(c.position)
                    c.consume()
                }
                knob = Offset.Zero
                view.touchStick(Stick.STILL)
                changed()
            }
        },
    ) {
        val r = size.minDimension / 2f
        drawCircle(Color(0x55000000), r)
        drawCircle(Color(0x88FFFFFF), r - 2f, style = Stroke(3f))
        drawCircle(Color(0xAAFFFFFF), r * 0.35f, center + knob * (r * 0.65f))
    }
}

/** Il diametro dello stick, in dp. */
private const val STICK_DP = 150
