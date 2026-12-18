package io.github.michelelopsdev.paganrebirth.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt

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

/** Misure in dp: stick, bottoni, spazio tra i bottoni. */
private const val STICK_DP = 150
private const val BUTTON_W_DP = 76
private const val BUTTON_H_DP = 38
private const val GAP_DP = 6

/** Il dito tenuto fermo così a lungo (al centro dello stick o su un bottone) sposta il gruppo. */
private const val MOVE_HOLD_MS = 500L

/** Al centro dello stick: dentro questa parte del raggio il dito tenuto sposta lo stick invece di camminare. */
private const val STICK_CENTRE = 0.3f

/**
 * Stick virtuale e colonna di bottoni (docs/58), sopra il mondo, solo mentre il mondo si vede e si guida l'Avatar.
 * Ognuno dei due si sposta tenendo il dito fermo mezzo secondo (al centro dello stick, su un bottone) e trascinando;
 * il posto si scrive nelle opzioni. [version] fa ridisegnare quando il gioco cambia; [changed] dice che è cambiato qualcosa.
 */
@Composable
fun BoxScope.TouchControls(view: WorldView, version: Int, changed: () -> Unit) {
    // Con menu, Opzioni o mappa grande aperti: solo "Indietro" in alto a sinistra, come Esc (sul telefono non c'è).
    if (version >= 0 && (view.menu.isOpen || view.panel != null || view.worldMap != null) && !view.menu.typing) {
        val italian = view.options.language == GameOptions.ITALIAN
        Box(
            Modifier.align(Alignment.TopStart).padding(12.dp).size(width = BUTTON_W_DP.dp + 16.dp, height = BUTTON_H_DP.dp)
                .background(Color(0xCC000000), RoundedCornerShape(8.dp))
                .border(1.5.dp, Color.White, RoundedCornerShape(8.dp))
                .pointerInput(view) { detectTapGestures { view.escape(); changed() } },
            contentAlignment = Alignment.Center,
        ) {
            BasicText(if (italian) "Indietro" else "Back", style = TextStyle(color = Color.White, fontSize = 14.sp))
        }
        return
    }
    // (Quando lo stick sparisce, il suo onDispose ferma l'Avatar.)
    if (version < 0 || !view.options.touchButtons || !view.worldShown || !view.guiding) return
    BoxWithConstraints(Modifier.matchParentSize()) {
        val density = LocalDensity.current.density
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val alpha = 1f - view.options.touchClear
        val stickPx = STICK_DP * density
        val columnW = BUTTON_W_DP * density
        val columnH = (BUTTONS.size * BUTTON_H_DP + (BUTTONS.size - 1) * GAP_DP) * density
        fun save(o: GameOptions) {
            view.changeOptions(o)
            changed()
        }
        TouchStick(
            view, changed,
            Modifier.placed(view.options.stickAt, w - stickPx, h - stickPx).alpha(alpha),
            moveBy = { dx, dy -> view.options.stickAt.moved(dx, dy, w - stickPx, h - stickPx) },
            moved = { save(view.options.copy(stickAt = it)) },
        )
        val italian = view.options.language == GameOptions.ITALIAN
        var at by remember(view.options.buttonsAt) { mutableStateOf(view.options.buttonsAt) }
        Column(
            Modifier.placed(at, w - columnW, h - columnH).alpha(alpha)
                .pointerInput(view) {
                    val step = (BUTTON_H_DP + GAP_DP) * density
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        val held = holdStill(down)
                        if (held == Hold.TAPPED) {
                            BUTTONS.getOrNull((down.position.y / step).toInt())?.act?.invoke(view)
                            changed()
                        } else if (held == Hold.HELD) {
                            dragFrom(down) { dx, dy -> at = at.moved(dx, dy, w - columnW, h - columnH) }
                            save(view.options.copy(buttonsAt = at))
                        }
                    }
                },
            verticalArrangement = Arrangement.spacedBy(GAP_DP.dp),
        ) {
            for (b in BUTTONS) {
                Box(
                    Modifier.size(width = BUTTON_W_DP.dp, height = BUTTON_H_DP.dp).background(Color(0xAA000000), RoundedCornerShape(8.dp))
                        .border(1.5.dp, Color(0xCCFFFFFF), RoundedCornerShape(8.dp)), // (il bordo li stacca dal terreno)
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(if (italian) b.it else b.en, style = TextStyle(color = Color.White, fontSize = 13.sp))
                }
            }
        }
    }
}

/** Un gruppo messo in [at] (frazioni dello spazio libero [freeW]×[freeH], in pixel). */
private fun Modifier.placed(at: Pair<Float, Float>, freeW: Float, freeH: Float) =
    offset { IntOffset((at.first * freeW.coerceAtLeast(0f)).roundToInt(), (at.second * freeH.coerceAtLeast(0f)).roundToInt()) }

/** Il posto spostato di ([dx], [dy]) pixel, dentro lo spazio libero. */
private fun Pair<Float, Float>.moved(dx: Float, dy: Float, freeW: Float, freeH: Float): Pair<Float, Float> =
    (if (freeW > 0f) (first + dx / freeW).coerceIn(0f, 1f) else first) to (if (freeH > 0f) (second + dy / freeH).coerceIn(0f, 1f) else second)

private enum class Hold { TAPPED, HELD, SLID }

/**
 * Il dito [down] è appena arrivato: aspetta che si lasci (un tocco), che resti fermo [MOVE_HOLD_MS] (si sposta il
 * gruppo) o che scivoli via (niente). [still] dice se il dito è ancora "fermo" in un punto.
 */
private suspend fun AwaitPointerEventScope.holdStill(
    down: PointerInputChange,
    still: (Offset) -> Boolean = { (it - down.position).getDistance() <= viewConfiguration.touchSlop },
    each: (Offset) -> Unit = {},
): Hold = withTimeoutOrNull(MOVE_HOLD_MS) {
    while (true) {
        val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull Hold.TAPPED
        if (!c.pressed) return@withTimeoutOrNull Hold.TAPPED
        c.consume()
        each(c.position)
        if (!still(c.position)) return@withTimeoutOrNull Hold.SLID
    }
    @Suppress("UNREACHABLE_CODE") Hold.SLID // (il ciclo esce solo con i return qui sopra)
} ?: Hold.HELD

/** Segue il dito [down] finché si lascia, dicendo ogni spostamento. */
private suspend fun AwaitPointerEventScope.dragFrom(down: PointerInputChange, by: (Float, Float) -> Unit) {
    while (true) {
        val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return
        if (!c.pressed) return
        val d = c.position - c.previousPosition
        c.consume()
        by(d.x, d.y)
    }
}

/** Lo stick: il dito rispetto al centro del cerchio, diviso per il raggio, è uno stick del pad. */
@Composable
private fun TouchStick(
    view: WorldView,
    changed: () -> Unit,
    modifier: Modifier,
    moveBy: (Float, Float) -> Pair<Float, Float>,
    moved: (Pair<Float, Float>) -> Unit,
) {
    var knob by remember { mutableStateOf(Offset.Zero) }
    var shift by remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(view) { onDispose { view.touchStick(Stick.STILL) } }
    Canvas(
        modifier.offset { IntOffset(shift.x.roundToInt(), shift.y.roundToInt()) }.size(STICK_DP.dp).pointerInput(view) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val r = size.width / 2f
                val centre = Offset(r, size.height / 2f)
                fun tilt(at: Offset) = (at - centre) / r
                fun follow(at: Offset) {
                    var v = tilt(at)
                    val t = v.getDistance()
                    if (t > 1f) v /= t
                    knob = v
                    view.touchStick(Stick(v.x, v.y))
                    changed()
                }
                fun stop() {
                    knob = Offset.Zero
                    view.touchStick(Stick.STILL)
                    changed()
                }
                follow(down.position)
                down.consume()
                // Il dito tenuto fermo al centro sposta lo stick (docs/58).
                if (tilt(down.position).getDistance() < STICK_CENTRE) {
                    when (holdStill(down, still = { tilt(it).getDistance() < STICK_CENTRE }, each = ::follow)) {
                        Hold.TAPPED -> return@awaitEachGesture stop()
                        Hold.HELD -> {
                            stop()
                            var total = Offset.Zero
                            dragFrom(down) { dx, dy ->
                                total += Offset(dx, dy)
                                shift = total
                            }
                            val at = moveBy(total.x, total.y)
                            shift = Offset.Zero
                            return@awaitEachGesture moved(at)
                        }
                        Hold.SLID -> Unit
                    }
                }
                while (true) {
                    val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (!c.pressed) break
                    follow(c.position)
                    c.consume()
                }
                stop()
            }
        },
    ) {
        val r = size.minDimension / 2f
        drawCircle(Color(0x88000000), r)
        drawCircle(Color(0xCCFFFFFF), r - 2f, style = Stroke(3f))
        drawCircle(Color(0xEEFFFFFF), r * 0.35f, center + knob * (r * 0.65f))
    }
}
