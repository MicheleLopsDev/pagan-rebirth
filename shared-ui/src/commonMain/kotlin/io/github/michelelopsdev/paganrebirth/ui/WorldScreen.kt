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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.michelelopsdev.paganrebirth.content.Opening
import kotlin.math.roundToInt

/** La finestra del gioco: il mondo se la cartella estratta va bene, altrimenti un messaggio che dice cosa fare. */
@Composable
fun PaganApp(
    opening: Opening,
    folder: String,
    onQuit: () -> Unit = {},
    saves: SaveFolder? = null,
    optionsFolder: SaveFolder? = null,
    onFullscreen: (Boolean) -> Unit = {},
    /** Come si estrae il gioco, per il messaggio quando manca: la configurazione di Android Studio, o estrai.bat. */
    extractHint: String = "la configurazione \"estrai tutto\"",
    /** Su telefoni e tablet (docs/57, docs/58): tastiera dello schermo, tasto Indietro, comandi moderni di serie. */
    touch: Boolean = false,
    /** La riga in alto con mappa, posizione e tasti: sul PC sì, su Android no (docs/57). */
    statusBar: Boolean = true,
    /** L'app è in secondo piano (Android, docs/60): il gioco si ferma, salva al volo e tace. */
    paused: Boolean = false,
    /** Sul telefono (docs/61): apre il selettore per scegliere la cartella del gioco da estrarre; null sul PC. */
    pickGameFolder: (() -> Unit)? = null,
    /** A che punto è l'estrazione nell'app, o perché non si è fatta (docs/61); null: niente in corso. */
    extractStatus: String? = null,
) {
    if (pickGameFolder != null && opening !is Opening.Ready) return GameMissing(extractStatus, pickGameFolder)
    when (opening) {
        is Opening.Ready -> {
            val audio = remember(opening) { GameAudio(opening.game, platformAudio()) }
            DisposableEffect(audio) { onDispose { audio.close() } }
            WorldScreen(touch = touch, statusBar = statusBar, paused = paused, view = remember(opening) { WorldView(opening.game, audio = audio, saves = saves, askName = true, optionsFolder = optionsFolder, pads = ::platformPads, touch = touch).also {
                    it.onQuit = onQuit
                    it.onFullscreen = onFullscreen
                } })
        }
        Opening.Missing -> Message("Nella cartella $folder non c'è un gioco estratto.\nLancia $extractHint e riapri la finestra.")
        is Opening.Outdated -> Message(
            "La cartella $folder è stata estratta con una versione vecchia dell'estrattore (${opening.version}).\n" +
                "Lancia di nuovo $extractHint e riapri la finestra.",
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
 * Il mondo: rotella o + e - per lo zoom, PagSu e PagGiù per cambiare mappa, T per i tetti, trascinare con il mouse per
 * guardare in giro. Sulla mappa dell'Avatar lo si guida con il tasto destro tenuto o con frecce e WASD (Maiuscolo per
 * correre), Spazio o tutti e due i tasti saltano, un clic guarda e un doppio clic usa; nelle altre mappe frecce e WASD
 * spostano la vista. Le risposte si scelgono con il mouse o con i tasti da 1 a 9. Esc apre il menu del gioco (e torna
 * indietro), J apre il diario per salvare (Leggi nel libro carica), Alt-X chiede se uscire; con il menu aperto il
 * gioco è fermo: frecce e PagSu/PagGiù girano le pagine del diario, i numeri scelgono un posto, si scrive la descrizione
 * e Invio salva. Si ridisegna solo quando qualcosa cambia.
 */
@OptIn(ExperimentalComposeUiApi::class) // (BackHandler)
@Composable
fun WorldScreen(view: WorldView, touch: Boolean = false, statusBar: Boolean = true, paused: Boolean = false) {
    var version by remember { mutableIntStateOf(0) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var tabHeld by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val density = LocalDensity.current.density
    val window = LocalWindowInfo.current
    LaunchedEffect(Unit) {
        // Lo zoom delle opzioni, o due pixel della finestra per pixel del gioco a ogni punto dello schermo, come il fork.
        view.camera.zoomNear(view.options.zoom.takeIf { it > 0f } ?: (2 * density))
        if (view.options.fullscreen) view.onFullscreen(true)
        version++
        focus.requestFocus()
    }
    fun changed() {
        version++
    }
    // Il tasto Indietro di Android: come Esc (sul PC no, Esc ha già il suo tasto).
    BackHandler(enabled = touch) {
        view.escape()
        changed()
    }
    // In secondo piano (docs/60): salva al volo e tace; il tempo non corre (vedi sotto).
    val pausedNow by rememberUpdatedState(paused)
    LaunchedEffect(view, paused) {
        if (paused) view.pause(true) else view.pause(false)
        changed()
    }
    val stats = remember { FrameStats() }
    LaunchedEffect(view) {
        // Il tempo del gioco: a ogni immagine dello schermo, i tick che servono (30 al secondo).
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            if (pausedNow) {
                last = now
                continue
            }
            if (touch) stats.frame(now)
            // Il pad (docs/27): letto a ogni immagine, prima del tick.
            val padChanged = view.padInput.poll(now / 1_000_000, window.isWindowFocused, size.width, size.height)
            if (view.update((now - last) / 1e9f) || padChanged) changed()
            last = now
        }
    }
    val touchInput = remember(view) { TouchInput(view) }
    Column(Modifier.fillMaxSize().background(Color.Black)) {
        if (statusBar) BasicText(
            remember(version, size) { view.status(size.width.coerceAtLeast(1), size.height.coerceAtLeast(1)) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            style = TextStyle(color = Color.White, fontSize = 13.sp),
        )
        // Il puntatore del gioco mentre si guida l'Avatar (rosso in guardia), grande come i pixel del gioco.
        val frameNow = remember(version) { view.pointerFrame() }
        val scale = remember(version, size) { view.lastZoom().roundToInt().coerceAtLeast(1) }
        val icons = remember(view) { HashMap<Pair<Int, Int>, PointerIcon?>() }
        // (Quando il puntatore è del pad, quello del sistema si nasconde: il gioco disegna il suo.)
        val hidden = remember { hiddenPointerIcon() }
        val icon = if (view.padInput.ownsPointer) hidden
        else frameNow?.let { f -> icons.getOrPut(f to scale) { view.pointers?.let { gamePointerIcon(it, f, scale) } } }
        Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize()
                .pointerHoverIcon(icon ?: PointerIcon.Default)
                .onSizeChanged { size = it }
                .focusRequester(focus)
                .focusable()
                .onKeyEvent { event ->
                    if (view.tombstone) {
                        // La lapide della morte: un tasto qualsiasi la toglie, e viene il menu.
                        if (event.type == KeyEventType.KeyDown) {
                            view.closeTombstone()
                            changed()
                        }
                        return@onKeyEvent true
                    }
                    // F11 e Alt+Invio cambiano solo finestra e schermo intero: non saltano il filmato.
                    if (event.key == Key.F11 || (event.isAltPressed && (event.key == Key.Enter || event.key == Key.NumPadEnter))) {
                        if (event.type == KeyEventType.KeyDown) {
                            view.toggleFullscreen()
                            changed()
                        }
                        return@onKeyEvent true
                    }
                    if (view.showing) {
                        // Un filmato o i titoli di coda: un tasto qualsiasi li salta.
                        if (event.type == KeyEventType.KeyDown) {
                            view.skipShow()
                            changed()
                        }
                        return@onKeyEvent true
                    }
                    if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                        view.escape()
                        changed()
                        return@onKeyEvent true
                    }
                    if (event.type == KeyEventType.KeyDown && event.key == Key.X && event.isAltPressed) {
                        view.askQuit()
                        changed()
                        return@onKeyEvent true
                    }
                    if (event.type == KeyEventType.KeyDown && event.key == Key.F1) {
                        view.openOptions()
                        changed()
                        return@onKeyEvent true
                    }
                    if (event.type == KeyEventType.KeyDown && event.key == Key.L && view.panel == null && !view.menu.isOpen) {
                        view.toggleLights()
                        changed()
                        return@onKeyEvent true
                    }
                    if (event.type == KeyEventType.KeyDown && (event.key == Key.Comma || event.key == Key.Period) &&
                        view.panel == null && !view.menu.isOpen
                    ) {
                        view.turnView(if (event.key == Key.Comma) -1 else 1)
                        changed()
                        return@onKeyEvent true
                    }
                    if (event.type == KeyEventType.KeyDown && event.key == Key.F2) {
                        view.nextFilter()
                        changed()
                        return@onKeyEvent true
                    }
                    if (event.type == KeyEventType.KeyDown && (event.key == Key.F7 || event.key == Key.F8)) {
                        // Salvataggio rapido e ricarica (F8 anche dopo la morte, con il menu aperto).
                        if (event.key == Key.F7) view.quickSave() else view.quickLoad()
                        changed()
                        return@onKeyEvent true
                    }
                    view.panel?.let { panel ->
                        // Con le Opzioni aperte i tasti vanno solo a loro.
                        if (event.type == KeyEventType.KeyDown) {
                            val number = NUMBER_KEYS.indexOf(event.key)
                            when {
                                event.key == Key.DirectionUp || event.key == Key.W -> panel.step(-1)
                                event.key == Key.DirectionDown || event.key == Key.S -> panel.step(1)
                                event.key == Key.DirectionLeft || event.key == Key.A -> view.panelOut(panel.change(-1, false))
                                event.key == Key.DirectionRight || event.key == Key.D -> view.panelOut(panel.change(1, false))
                                event.key == Key.Enter || event.key == Key.NumPadEnter || event.key == Key.Spacebar -> view.panelOut(panel.change(1, true))
                                event.key == Key.Tab -> panel.turn(if (event.isShiftPressed) -1 else 1)
                                event.key == Key.PageDown -> panel.turn(1)
                                event.key == Key.PageUp -> panel.turn(-1)
                                event.key == Key.Backspace -> view.closeOptions()
                                number in 0 until OptionsPanel.TABS.size -> panel.setTab(number)
                            }
                            changed()
                        }
                        return@onKeyEvent true
                    }
                    view.worldMap?.let { m ->
                        // Con la mappa grande aperta (docs/54) i tasti vanno solo a lei.
                        if (event.type == KeyEventType.KeyDown) {
                            when (event.key) {
                                Key.DirectionLeft, Key.A -> m.move(-1, 0)
                                Key.DirectionRight, Key.D -> m.move(1, 0)
                                Key.DirectionUp, Key.W -> m.move(0, -1)
                                Key.DirectionDown, Key.S -> m.move(0, 1)
                                Key.Plus, Key.Equals, Key.NumPadAdd -> m.zoomBy(-1)
                                Key.Minus, Key.NumPadSubtract -> m.zoomBy(1)
                                Key.O, Key.Backspace -> view.closeWorldMap()
                                else -> Unit
                            }
                            changed()
                        }
                        return@onKeyEvent true
                    }
                    view.slider?.let { slider ->
                        // Con la barra della quantità aperta i tasti vanno solo a lei.
                        if (event.type == KeyEventType.KeyDown) {
                            when (event.key) {
                                Key.DirectionLeft, Key.A -> slider.step(-1)
                                Key.DirectionRight, Key.D -> slider.step(1)
                                Key.PageDown, Key.MoveHome -> slider.toMin()
                                Key.PageUp, Key.MoveEnd -> slider.toMax()
                                Key.Enter, Key.NumPadEnter -> view.sliderTake()
                                else -> Unit
                            }
                            changed()
                        }
                        return@onKeyEvent true
                    }
                    if (view.menu.isOpen) {
                        // Con il menu aperto i tasti vanno solo a lui.
                        if (event.type == KeyEventType.KeyDown) {
                            val number = NUMBER_KEYS.indexOf(event.key)
                            when {
                                view.menu.typing -> when (event.key) {
                                    Key.Enter, Key.NumPadEnter -> view.menuYes()
                                    Key.Backspace -> view.menuBackspace()
                                    else -> event.utf16CodePoint.takeIf { it > 0 }?.let { view.menuType(it.toChar()) }
                                }
                                event.key == Key.DirectionLeft || event.key == Key.PageUp -> view.menuTurn(-1)
                                event.key == Key.DirectionRight || event.key == Key.PageDown -> view.menuTurn(1)
                                number >= 0 -> view.menuNumber(number + 1)
                                event.key == Key.Y || event.key == Key.S || event.key == Key.Enter -> view.menuYes()
                                event.key == Key.N -> view.menuNo()
                            }
                            changed()
                        }
                        return@onKeyEvent true
                    }
                    if (event.key == Key.Tab && view.panel == null) {
                        when (event.type) {
                            KeyEventType.KeyDown -> {
                                if (!tabHeld) {
                                    tabHeld = true
                                    view.triggerScan()
                                    changed()
                                }
                            }
                            KeyEventType.KeyUp -> tabHeld = false
                            else -> Unit
                        }
                        return@onKeyEvent true
                    }
                    // Ctrl tenuto para (in guardia).
                    if ((event.key == Key.CtrlLeft || event.key == Key.CtrlRight) && view.guiding) {
                        view.controls.blockKey = event.type == KeyEventType.KeyDown
                        return@onKeyEvent true
                    }
                    val move = MOVE_KEYS[event.key]
                    if (move != null && view.guiding && event.type != KeyEventType.Unknown) {
                        return@onKeyEvent view.controls.key(move, event.type == KeyEventType.KeyDown)
                    }
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    if (event.key == Key.Spacebar && view.guiding) {
                        view.controls.jump()
                        return@onKeyEvent true
                    }
                    val combatKey = when (event.key) {
                        Key.C -> 'C'
                        Key.F -> 'F'
                        Key.G -> 'G'
                        else -> null
                    }
                    if (combatKey != null && view.combatKey(combatKey)) return@onKeyEvent true
                    val used = when (event.key) {
                        Key.I -> view.backpack()
                        Key.Z -> view.paperdoll()
                        Key.K -> view.useCarried(WorldView.KEYRING)
                        Key.B -> view.useCarried(WorldView.BEDROLL)
                        Key.R -> view.useCarried(WorldView.RECALL)
                        Key.Backspace -> view.closeAll()
                        Key.Enter, Key.NumPadEnter -> view.skipBarks()
                        // (Comandi moderni, docs/49: usa la cosa vicina, scorre le cose, prende.)
                        Key.E -> view.useThing()
                        Key.V -> view.equipPicked()
                        Key.U -> view.pickThing(-1)
                        Key.H -> view.pickThing(1)
                        Key.P -> view.takeThing()
                        Key.Q -> view.openJournal() // (docs/53)
                        Key.O -> view.toggleWorldMap() // (docs/54)
                        else -> false
                    }
                    if (used) {
                        changed()
                        return@onKeyEvent true
                    }
                    val number = NUMBER_KEYS.indexOf(event.key)
                    if (number >= 0 && view.asking) {
                        if (view.answer(number)) changed()
                        return@onKeyEvent true
                    }
                    if (number in 0 until 5 && view.quickPotion(number)) { // (docs/51: le pozioni con il tasto)
                        changed()
                        return@onKeyEvent true
                    }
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
                        Key.MoveHome -> view.backToAvatar()
                        Key.T -> view.cycleRoofs()
                        Key.J -> view.diary()
                        else -> return@onKeyEvent false
                    }
                    changed()
                    true
                }
                .pointerInput(view) {
                    detectDragGestures(
                        onDragStart = { p -> view.grab(p.x, p.y) },
                        onDragEnd = { view.release() },
                        onDragCancel = { view.release() },
                    ) { change, drag ->
                        if (view.controls.moveButton || touchInput.pinching) return@detectDragGestures // (il tasto destro guida l'Avatar; due dita fanno lo zoom)
                        change.consume()
                        // (Sulla cornice di una finestra si sposta la finestra, altrove la vista.)
                        if (view.dragBy(drag.x, drag.y)) {
                            changed()
                            return@detectDragGestures
                        }
                        val zoom = view.camera.zoom(size.width.coerceAtLeast(1), size.height.coerceAtLeast(1))
                        view.move((-drag.x / zoom).roundToInt(), (-drag.y / zoom).roundToInt())
                        changed()
                    }
                }
                .pointerInput(view) {
                    // Il clic si riconosce qui (premuto e lasciato quasi nello stesso punto): guarda subito, e se è il
                    // secondo entro poco tempo nello stesso punto è un doppio clic e usa.
                    var pressed: Offset? = null
                    var lastClick: Offset? = null
                    var lastClickTime = 0L
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            // Due dita (docs/58): il pizzico fa lo zoom, e non è un tocco.
                            val fingers = event.changes.filter { it.pressed }
                            if (fingers.size >= 2) {
                                pressed = null
                                if (touchInput.pinch(fingers[0].position, fingers[1].position)) changed()
                                continue
                            }
                            if (touchInput.pinching) {
                                if (fingers.isEmpty()) touchInput.end()
                                pressed = null
                                continue
                            }
                            val pointer = event.changes.firstOrNull() ?: continue
                            // Mancini (Opzioni): i due tasti scambiati.
                            val swap = view.options.leftHanded
                            val leftDown = if (swap) event.buttons.isSecondaryPressed else event.buttons.isPrimaryPressed
                            val rightDown = if (swap) event.buttons.isPrimaryPressed else event.buttons.isSecondaryPressed
                            when (event.type) {
                                PointerEventType.Press -> {
                                    // (Un dito non passa sopra le cose prima di toccarle: il puntatore va lì adesso.)
                                    if (pointer.type == PointerType.Touch && view.hover(pointer.position.x, pointer.position.y)) changed()
                                    if (leftDown && rightDown && view.guiding && !view.menu.isOpen) {
                                        // Tutti e due i tasti: salta (e non è un clic).
                                        pressed = null
                                        view.moveButton(true)
                                        view.controls.jump(view.options.aimedJump)
                                    } else if (rightDown) {
                                        if (view.hover(pointer.position.x, pointer.position.y)) changed()
                                        view.rightPress(pointer.uptimeMillis)
                                        changed()
                                    } else if (view.combatPress(pointer.position.x, pointer.position.y, pointer.uptimeMillis)) {
                                        pressed = null // (in guardia: para o colpisce, non è un clic)
                                        changed()
                                    } else if (view.press(pointer.position.x, pointer.position.y)) {
                                        pressed = null // (la barra della quantità: non è un clic)
                                        changed()
                                    } else {
                                        pressed = pointer.position
                                        view.leftPress() // (comandi moderni: tenuto a terra segue il puntatore)
                                    }
                                }
                                PointerEventType.Release -> {
                                    if (!rightDown) view.moveButton(false)
                                    if (!leftDown) view.leftRelease()
                                    if (view.slider != null) {
                                        view.release() // (il bottone della barra torna su, il cursore si lascia)
                                        changed()
                                    }
                                    val down = pressed ?: continue
                                    pressed = null
                                    if ((pointer.position - down).getDistance() > CLICK_SLOP) continue
                                    val previous = lastClick
                                    val double = previous != null && pointer.uptimeMillis - lastClickTime <= DOUBLE_CLICK_MS &&
                                        (pointer.position - previous).getDistance() <= CLICK_SLOP
                                    lastClick = if (double) null else pointer.position
                                    lastClickTime = pointer.uptimeMillis
                                    if (view.click(pointer.position.x, pointer.position.y, double)) changed()
                                }
                                PointerEventType.Move -> {
                                    // (Solo un movimento vero del mouse gli ridà il puntatore, non un evento rifatto da Compose.)
                                    if (pointer.position != pointer.previousPosition || !view.padInput.ownsPointer) {
                                        view.padInput.mouseMoved(pointer.position.x, pointer.position.y)
                                    }
                                    if (view.hover(pointer.position.x, pointer.position.y)) changed()
                                }
                                PointerEventType.Scroll -> {
                                    val delta = pointer.scrollDelta.y
                                    val panel = view.panel
                                    if (panel != null) {
                                        if (delta != 0f) {
                                            panel.step(if (delta < 0f) -1 else 1)
                                            changed()
                                        }
                                    } else if (view.worldMap != null) {
                                        view.worldMapWheel(pointer.position.x, pointer.position.y, delta)
                                        changed()
                                    } else if (delta < 0f) {
                                        view.camera.zoomIn()
                                        changed()
                                    } else if (delta > 0f) {
                                        view.camera.zoomOut()
                                        changed()
                                    }
                                }
                                else -> Unit
                            }
                        }
                    }
                },
        ) {
            val frame = remember(version, size) {
                if (size.width > 0 && size.height > 0) stats.timed { view.render(size.width, size.height) } else null
            }
            val image = remember(frame) { frame?.picture?.toImageBitmap() }
            Canvas(Modifier.fillMaxSize()) {
                if (frame == null || image == null) return@Canvas
                val offset = IntOffset(frame.offsetX.roundToInt(), frame.offsetY.roundToInt())
                // (Con xBR l'immagine è grande il doppio ma va nello stesso rettangolo.)
                val dst = IntSize((frame.buffer.width * frame.zoom).roundToInt(), (frame.buffer.height * frame.zoom).roundToInt())
                if (frame.filter != GameFilter.CRT || !drawCrt(image, offset, dst)) {
                    drawImage(image, dstOffset = offset, dstSize = dst, filterQuality = FilterQuality.None)
                }
            }
            // (Sul telefono, mentre si scrive un nome o una riga del diario: la tastiera dello schermo, docs/57.)
            if (touch && view.menu.typing) {
                TouchTyping(view) { changed() }
                DisposableEffect(Unit) { onDispose { focus.requestFocus() } }
            }
        }
            // (Sul telefono: stick virtuale e bottoni, docs/58; fratelli del mondo, così i loro tocchi restano loro.)
            if (touch) TouchControls(view, version) { changed() }
        }
    }
}

/** Di quanti pixel del gioco si sposta la vista a ogni pressione di un tasto. */
private const val STEP = 32

/** Un doppio clic: il secondo entro questo tempo (millisecondi), come DOUBLE_CLICK del fork. */
private const val DOUBLE_CLICK_MS = 450L

/** Di quanto (pixel della finestra) si può muovere il mouse in un clic: di più è un trascinamento. */
private const val CLICK_SLOP = 8f

/** I tasti che guidano l'Avatar: frecce o WASD, Maiuscolo per correre. */
private val MOVE_KEYS = mapOf(
    Key.DirectionUp to MoveKey.UP, Key.W to MoveKey.UP,
    Key.DirectionDown to MoveKey.DOWN, Key.S to MoveKey.DOWN,
    Key.DirectionLeft to MoveKey.LEFT, Key.A to MoveKey.LEFT,
    Key.DirectionRight to MoveKey.RIGHT, Key.D to MoveKey.RIGHT,
    Key.ShiftLeft to MoveKey.SHIFT, Key.ShiftRight to MoveKey.SHIFT,
)

/** I tasti da 1 a 9 per le risposte. */
private val NUMBER_KEYS = listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine)

/**
 * Un campo di testo in alto, che apre la tastiera dello schermo: quello che si scrive va al libro del menu lettera per
 * lettera (come dalla tastiera del PC), Invio della tastiera conferma.
 */
@Composable
private fun TouchTyping(view: WorldView, changed: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val field = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        field.requestFocus()
        keyboard?.show()
    }
    BasicTextField(
        value = text,
        onValueChange = { new ->
            val common = text.commonPrefixWith(new).length
            repeat(text.length - common) { view.menuBackspace() }
            new.drop(common).forEach { view.menuType(it) }
            text = new
            changed()
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = {
            view.menuYes()
            text = ""
            changed()
        }),
        textStyle = TextStyle(color = Color.White, fontSize = 18.sp),
        cursorBrush = SolidColor(Color.White),
        modifier = Modifier.fillMaxWidth().background(Color(0xC0000000)).padding(12.dp).focusRequester(field),
    )
}
