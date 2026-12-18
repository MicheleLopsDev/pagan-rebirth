package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.text.Translation
import io.github.michelelopsdev.paganrebirth.engine.game.Aim
import io.github.michelelopsdev.paganrebirth.engine.game.Extra
import io.github.michelelopsdev.paganrebirth.engine.game.mayOrder
import io.github.michelelopsdev.paganrebirth.engine.game.takeThing
import io.github.michelelopsdev.paganrebirth.engine.game.useThing
import io.github.michelelopsdev.paganrebirth.engine.game.inReach
import io.github.michelelopsdev.paganrebirth.engine.game.cancelOrder
import io.github.michelelopsdev.paganrebirth.engine.game.usable
import io.github.michelelopsdev.paganrebirth.engine.game.orderWalk
import io.github.michelelopsdev.paganrebirth.engine.game.orderUse
import io.github.michelelopsdev.paganrebirth.engine.game.orderFight
import io.github.michelelopsdev.paganrebirth.engine.game.fightRelease
import io.github.michelelopsdev.paganrebirth.engine.game.attackable
import io.github.michelelopsdev.paganrebirth.engine.game.nearestFoe
import io.github.michelelopsdev.paganrebirth.engine.world.Point
import io.github.michelelopsdev.paganrebirth.engine.game.WorldAt
import io.github.michelelopsdev.paganrebirth.engine.game.applyExtra
import io.github.michelelopsdev.paganrebirth.engine.game.backpack
import io.github.michelelopsdev.paganrebirth.engine.game.extra
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.fadeIn
import io.github.michelelopsdev.paganrebirth.engine.game.foesOfAvatar
import io.github.michelelopsdev.paganrebirth.engine.game.glowingSpots
import io.github.michelelopsdev.paganrebirth.engine.game.noteworthy
import io.github.michelelopsdev.paganrebirth.engine.game.puzzleSpot
import io.github.michelelopsdev.paganrebirth.engine.usecode.lookName
import io.github.michelelopsdev.paganrebirth.engine.game.canPickUp
import io.github.michelelopsdev.paganrebirth.engine.world.Monsters
import io.github.michelelopsdev.paganrebirth.engine.light.Sun
import io.github.michelelopsdev.paganrebirth.engine.light.FigureShadows
import io.github.michelelopsdev.paganrebirth.engine.light.LightFinder
import io.github.michelelopsdev.paganrebirth.engine.light.Lighting
import io.github.michelelopsdev.paganrebirth.engine.light.Look
import io.github.michelelopsdev.paganrebirth.engine.render.PaintMarks
import io.github.michelelopsdev.paganrebirth.engine.light.Sky
import io.github.michelelopsdev.paganrebirth.engine.light.SkyWatch
import io.github.michelelopsdev.paganrebirth.engine.light.Walls
import io.github.michelelopsdev.paganrebirth.engine.render.Camera
import io.github.michelelopsdev.paganrebirth.engine.render.FadePainter
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.GameFont
import io.github.michelelopsdev.paganrebirth.engine.render.MapScene
import io.github.michelelopsdev.paganrebirth.engine.render.Outfit
import io.github.michelelopsdev.paganrebirth.engine.render.Picker
import io.github.michelelopsdev.paganrebirth.engine.render.Projection
import io.github.michelelopsdev.paganrebirth.engine.render.ScreenRect
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteSheet
import io.github.michelelopsdev.paganrebirth.engine.render.WorldPainter
import io.github.michelelopsdev.paganrebirth.engine.render.turn.TurnPeople
import io.github.michelelopsdev.paganrebirth.engine.render.turn.TurnRenderer
import io.github.michelelopsdev.paganrebirth.engine.render.turn.TurnView
import io.github.michelelopsdev.paganrebirth.engine.render.turn.Xform
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.inCombat
import io.github.michelelopsdev.paganrebirth.engine.world.overlay
import io.github.michelelopsdev.paganrebirth.engine.world.container
import io.github.michelelopsdev.paganrebirth.engine.world.contents
import io.github.michelelopsdev.paganrebirth.engine.world.holds
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import io.github.michelelopsdev.paganrebirth.engine.world.root
import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.render.SceneItem
import io.github.michelelopsdev.paganrebirth.engine.world.facing
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.time.TimeSource

/** Un'immagine della vista: il buffer, dove va nella finestra (in pixel della finestra, anche negativo) e lo zoom. */
/** Le luci si cercano fin qui fuori dalla vista (pixel del gioco): il raggio più grande con il suo allungo. */
private const val LIGHT_MARGIN = 340

class ViewFrame(
    val buffer: FrameBuffer,
    val offsetX: Float,
    val offsetY: Float,
    val zoom: Float,
    /** Quello che si mostra: [buffer], o la sua copia levigata grande il doppio (xBR); stesso rettangolo. */
    val picture: FrameBuffer = buffer,
    val filter: GameFilter = GameFilter.PIXEL,
)

/**
 * Lo stato della vista del mondo, senza Compose (docs/17-sessione-7-mondo-nella-finestra.md): mappa, telecamera,
 * spaccato dei tetti, atlanti caricati. Parte dalla mappa dell'Avatar, centrata su di lui, e lo segue quando cambia
 * mappa (docs/22). Il mondo che si vede è vivo ([session], docs/19): un clic guarda, un doppio clic usa, e sopra
 * compaiono frasi, domande e letture. PagSu e PagGiù fanno guardare le altre mappe com'è adesso la partita, a gioco
 * fermo; Home o Esc tornano all'Avatar.
 */
class WorldView(
    private val newGame: ExtractedGame,
    private val decode: (ByteArray) -> IntArray? = ::decodePng,
    private val audio: GameAudio? = null,
    /** La cartella dei salvataggi del diario (games/u8/salvataggi sul PC); null: il diario non salva. */
    saves: SaveFolder? = null,
    /** Alla partita nuova prima il filmato iniziale e il nome dell'Avatar, come l'originale (la finestra sì, i test no). */
    private val askName: Boolean = false,
    /** La cartella dove sta il file delle opzioni (games/u8 sul PC); null: le opzioni non si tengono. */
    private val optionsFolder: SaveFolder? = null,
    /** La lettura dei pad (docs/27), aperta alla prima immagine dal thread della finestra; null: niente pad. */
    pads: () -> PadReader? = { null },
) {
    /** Le opzioni del giocatore (Opzioni nel libro), lette all'apertura da games/u8/opzioni.txt. */
    var options: GameOptions = optionsFolder?.read(GameOptions.FILE)?.decodeToString()?.let(GameOptions::parse) ?: GameOptions()
        private set

    /** Il giro della vista (docs/32) e l'orologio in millisecondi che lo anima. */
    val turn = TurnView()

    /** Le barre della salute dei nemici (docs/33); prima di start(), che le azzera. */
    private val healthBars = HealthBars()

    /** Quello che c'è sotto il puntatore (docs/36), e il nome che si mostra adesso (la cosa, nascosto in guardia). */
    private val hovering = Hover()

    /** Il contorno dell'Avatar quando qualcosa lo copre (docs/38). */
    private val avatarOutline = AvatarOutline()

    /** Quanti pixel delle ombre delle figure ha scurito l'ultima immagine (docs/44; per le prove). */
    internal var shadowPixels = 0
        private set

    /** La minimappa in alto a destra (docs/43). */
    internal val minimap = Minimap()

    /** Quanti pixel del sentiero invisibile ha colorato l'ultima immagine (docs/39; per le prove). */
    internal var shadedPath = 0
        private set

    /** Quanti pixel dei punti dei rompicapi ha fatto brillare l'ultima immagine (docs/40; per le prove). */
    internal var glowingPixels = 0
        private set

    /** Quanti pixel del contorno dell'Avatar ha disegnato l'ultima immagine (per le prove). */
    var outlinedPixels = 0
        private set
    private var hoverShown: Pair<Int?, Boolean>? = null

    /** La cosa sotto il puntatore con il contorno all'ultima immagine e il suo nome (per le prove). */
    val pointedThing: Pair<Int?, String?> get() = hovering.id to hovering.name
    /** La prima partenza del programma (solo allora si propone il diario). */
    private var firstStart = true

    /** Il diario dell'avvio è aperto: chiuso senza scegliere, comincia la partita nuova. */
    private var choosing = false

    /** Le chiavi quasi nascoste (docs/34). */
    internal val hiddenKeys = HiddenKeys()
    private val clockStart = TimeSource.Monotonic.markNow()
    private fun nowMs(): Long = clockStart.elapsedNow().inWholeMilliseconds
    private var gammaTable: IntArray? = options.gammaTable()

    /** Schermo intero sì o no: chi apre la finestra lo fa (l'opzione Schermo intero). */
    var onFullscreen: (Boolean) -> Unit = {}

    /** Il gioco con la partita che si sta giocando: la nuova, o quella caricata dal diario. */
    private var game: ExtractedGame = newGame
    val maps: List<Int> = game.maps
    val camera = Camera()

    /** Mouse e tasti che guidano l'Avatar. */
    /** Le figure che scivolano da un passo all'altro (docs/47). */
    internal val glides = Glides()

    val controls = Controls().also { c -> c.aimAt = { x, y -> aimPoint(x, y) } }

    /** Il pad (docs/27): i suoi tasti e stick arrivano dove arrivano mouse e tastiera. */
    val padInput = PadInput(this, pads)
    private val sheets = HashMap<Int, SpriteSheet?>()
    private val fonts = HashMap<Int, GameFont?>()
    private val gumps = HashMap<Int, SpriteSheet?>()
    private val slots = saves?.let(::SaveSlots)

    /** Il menu del gioco (Esc), il diario (J) e la domanda per uscire (Alt-X): aperto, il gioco è fermo. */
    val menu = MenuBook(
        { gumps.getOrPut(it) { game.gump(it, decode) } },
        { fonts.getOrPut(it) { game.font(it, decode) } },
        { (slots?.list() ?: listOf(SaveSlots.Slot(0, SaveSlots.BEGINNING, true))).map { if (it.slot == 0) it.copy(description = tr(it.description)) else it } },
        { tr(it) },
    )

    /** Il foglio tradotto (games/u8/traduzione.csv), se c'è e ha traduzioni (docs/26). */
    private val sheet: Translation? by lazy {
        optionsFolder?.read(SHEET)?.decodeToString()?.let { Translation.parse(it) }?.takeIf { it.size > 0 }
    }

    /** C'è l'italiano da scegliere nelle Opzioni. */
    val hasItalian: Boolean get() = sheet != null

    /** La traduzione della lingua scelta (vuota: inglese). */
    private val translation: Translation
        get() = sheet?.takeIf { options.language == GameOptions.ITALIAN } ?: Translation.ENGLISH

    /** Un testo del gioco fuori dagli script nella lingua scelta (l'inglese dove manca). */
    fun tr(english: String): String = translation.text(english)

    /** L'ultimo avviso del diario (salvato, caricato, non riuscito), per la riga in alto. */
    var notice: String? = null
        private set


    /** La mappa che si vede. */
    val map: Int get() = session.map

    /** L'altezza sopra cui non si disegna niente (lo spaccato); null: tutto, tetti compresi. */
    var cutaway: Int? = null
        private set

    /** La partita: il mondo vivo con i suoi script. Si rifà solo caricando una partita dal diario. */
    lateinit var session: GameSession

    /** L'ultimo punto dove la telecamera del gioco ha portato la vista. */
    private var gameFocus: WorldAt? = null
        private set
    private lateinit var scene: MapScene
    private lateinit var painter: WorldPainter
    private var limits: ScreenRect? = null
    private var buffer: FrameBuffer? = null

    /** L'ultima immagine e il pezzo di mondo che mostrava: servono per capire dove cade un clic. */
    private var lastFrame: ViewFrame? = null
    private var lastView: ScreenRect? = null

    /** La mappa non ha niente da mostrare. */
    val isEmpty: Boolean get() = limits == null

    /** Cambia le opzioni: valgono subito e si scrivono nel file. */
    fun changeOptions(o: GameOptions) {
        val was = options
        options = o
        gammaTable = o.gammaTable()
        applyOptions()
        if (o.zoom > 0f && o.zoom != was.zoom) camera.zoomNear(o.zoom)
        if (o.fullscreen != was.fullscreen) onFullscreen(o.fullscreen)
        optionsFolder?.let { f -> runCatching { f.write(GameOptions.FILE, o.toText().encodeToByteArray()) } }
    }

    /** Il pannello delle Opzioni aperto (sopra il gioco fermo); null: chiuso. */
    var panel: OptionsPanel? = null
        private set

    /** Il pannello è stato aperto dal libro: chiudendolo si torna lì. */
    private var panelFromMenu = false

    /** Apre le Opzioni (dal libro, o con F1 dal gioco); con F1 già aperte le chiude. */
    fun openOptions(fromMenu: Boolean = menu.isOpen) {
        if (panel != null) return closeOptions()
        if (liveSession() == null || showing) return
        controls.release()
        menu.close()
        panelFromMenu = fromMenu
        panel = OptionsPanel(::font)
    }

    /** Chiude le Opzioni (e torna al libro, se venivano da lì). */
    fun closeOptions() {
        panel ?: return
        panel = null
        if (panelFromMenu) menu.open(MenuBook.Page.MAIN)
    }

    /** Quello che ha fatto il giocatore nel pannello. */
    fun panelOut(out: OptionsPanel.Out?) {
        when (out) {
            OptionsPanel.Out.Close -> closeOptions()
            is OptionsPanel.Out.Change -> changeSetting(out.setting, out.by, out.wrap)
            null -> Unit
        }
    }

    /** Il valore di una riga del pannello, come lo scrive il fork. */
    private fun panelValue(s: OptionsPanel.Setting): String {
        val o = options
        fun on(b: Boolean) = if (b) "Sì" else "No"
        fun percent(f: Float) = "${kotlin.math.round(f * 100).toInt()}%"
        return when (s) {
            OptionsPanel.Setting.ZOOM -> "x${Camera.ZOOMS[camera.zoomStep]}" + if (o.zoom == 0f) " (auto)" else ""
            OptionsPanel.Setting.FULLSCREEN -> on(o.fullscreen)
            OptionsPanel.Setting.BRIGHTNESS -> (kotlin.math.round(o.gamma * 10) / 10f).toString()
            OptionsPanel.Setting.FILTER -> o.filter.label
            OptionsPanel.Setting.LIGHTS -> on(o.lights)
            OptionsPanel.Setting.LAMP_SHADOWS -> on(o.lampShadows)
            OptionsPanel.Setting.TURN_VIEW -> on(o.turnView)
            OptionsPanel.Setting.STORM -> STORM_NAMES[o.storm]
            OptionsPanel.Setting.ENEMY_HEALTH -> on(o.enemyHealth)
            OptionsPanel.Setting.AVATAR_OUTLINE -> if (o.avatarOutline == 0) "Mai" else "${AvatarOutline.SHARES[o.avatarOutline]}%"
            OptionsPanel.Setting.NOTICE_FAR -> on(o.noticeFar)
            OptionsPanel.Setting.TALK_TRUCE -> on(o.talkTruce)
            OptionsPanel.Setting.MAP_FIXES -> on(o.mapFixes)
            OptionsPanel.Setting.BARK_SHADE -> on(o.barkShade)
            OptionsPanel.Setting.BARK_PACE -> PACE_NAMES[o.barkPace]
            OptionsPanel.Setting.HOVER -> HOVER_NAMES[o.hoverMode]
            OptionsPanel.Setting.PRACTICE -> on(o.practice)
            OptionsPanel.Setting.SLEEP_UNTIL -> on(o.sleepUntil)
            OptionsPanel.Setting.MONSTER_FADE -> on(o.monsterFade)
            OptionsPanel.Setting.AVOID_FLAMES -> on(o.avoidFlames)
            OptionsPanel.Setting.PATH_REVEAL -> on(o.pathReveal)
            OptionsPanel.Setting.PUZZLE_SPOTS -> on(o.puzzleSpots)
            OptionsPanel.Setting.MINIMAP -> on(o.minimap)
            OptionsPanel.Setting.SHADOWS -> on(o.shadows)
            OptionsPanel.Setting.SHOW_ARMOUR -> on(o.showArmour)
            OptionsPanel.Setting.SHOW_HELM -> on(o.showHelm)
            OptionsPanel.Setting.MAGIC_GLOW -> on(o.magicGlow)
            OptionsPanel.Setting.SMOOTH_MOVES -> on(o.smoothMoves)
            OptionsPanel.Setting.BETTER_SOUND -> on(o.betterSound)
            OptionsPanel.Setting.BETTER_MUSIC -> on(o.betterMusic)
            OptionsPanel.Setting.SPATIAL_SOUND -> on(o.spatialSound)
            OptionsPanel.Setting.PENTACLE_REACH -> on(o.pentacleReach)
            OptionsPanel.Setting.PENTACLE_SNAP -> on(o.pentacleSnap)
            OptionsPanel.Setting.TEXT_SIZE -> if (o.textSize == 2) "Grande" else "Originale"
            OptionsPanel.Setting.HIDDEN_KEYS -> on(o.hiddenKeys)
            OptionsPanel.Setting.BETTER_INVENTORY -> on(o.betterInventory)
            OptionsPanel.Setting.RECALL_ABOVE -> if (o.recallAbove) "Sull'Avatar" else "Sull'oggetto"
            OptionsPanel.Setting.FANFARE -> on(o.fanfare)
            OptionsPanel.Setting.ROAD_KEYS -> on(o.roadKeys)
            OptionsPanel.Setting.AIMED_JUMP -> on(o.aimedJump)
            OptionsPanel.Setting.MODERN_CONTROLS -> on(o.modernControls)
            OptionsPanel.Setting.CLICK_WALK -> on(o.clickWalk)
            OptionsPanel.Setting.HOLD_WALK -> on(o.holdWalk)
            OptionsPanel.Setting.PICK_THINGS -> on(o.pickThings)
            OptionsPanel.Setting.CLICK_FIGHT -> on(o.clickFight)
            OptionsPanel.Setting.MUSIC -> on(o.music)
            OptionsPanel.Setting.VOLUME -> percent(o.volume)
            OptionsPanel.Setting.EFFECTS -> on(o.effects)
            OptionsPanel.Setting.FOOTSTEPS -> on(o.footsteps)
            OptionsPanel.Setting.VOICES -> on(o.voices)
            OptionsPanel.Setting.AMBIENCE -> percent(o.ambience)
            OptionsPanel.Setting.BUTTONS -> if (o.leftHanded) "Mancini" else "Destrimani"
            OptionsPanel.Setting.CLIMBING -> if (o.classicClimbing) "Classica" else "Migliorata"
            OptionsPanel.Setting.LANGUAGE -> if (translation.size > 0) "Italiano" else "English"
            OptionsPanel.Setting.PAD -> on(o.pad)
            OptionsPanel.Setting.PAD_SPEED -> (kotlin.math.round(o.padSpeed * 10) / 10f).toString()
            OptionsPanel.Setting.PAD_DEADZONE -> (kotlin.math.round(o.padDeadzone * 100) / 100f).toString()
            OptionsPanel.Setting.PAD_SWAP -> if (o.padSwap) "Stick destro" else "Stick sinistro"
            OptionsPanel.Setting.PAD_RESET -> if (o.padActions == DEFAULT_ACTIONS) "Sì" else "Rimetti"
            OptionsPanel.Setting.PAD_A, OptionsPanel.Setting.PAD_B, OptionsPanel.Setting.PAD_X, OptionsPanel.Setting.PAD_Y,
            OptionsPanel.Setting.PAD_LB, OptionsPanel.Setting.PAD_RB, OptionsPanel.Setting.PAD_LT, OptionsPanel.Setting.PAD_RT -> OptionsPanel.PAD_BUTTONS.getValue(s).let { b -> (o.padActions[b] ?: DEFAULT_ACTIONS.getValue(b)).label }
        }
    }

    /** Cambia l'opzione [s] di [d] passi; [wrap]: oltre una fine si ricomincia dall'altra (se no si resta lì). */
    fun changeSetting(s: OptionsPanel.Setting, d: Int, wrap: Boolean) {
        fun by(v: Float, step: Float, lo: Float, hi: Float): Float {
            val n = kotlin.math.round((hi - lo) / step).toInt() + 1
            val i = kotlin.math.round((v - lo) / step).toInt() + d
            val k = if (wrap) i.mod(n) else i.coerceIn(0, n - 1)
            return kotlin.math.round((lo + k * step) * 100) / 100f
        }
        val o = options
        val next = when (s) {
            OptionsPanel.Setting.ZOOM -> {
                val n = Camera.ZOOMS.size
                val i = camera.zoomStep + d
                o.copy(zoom = Camera.ZOOMS[if (wrap) i.mod(n) else i.coerceIn(0, n - 1)])
            }
            OptionsPanel.Setting.FULLSCREEN -> o.copy(fullscreen = !o.fullscreen)
            OptionsPanel.Setting.BRIGHTNESS -> o.copy(gamma = by(o.gamma, 0.1f, 0.3f, 3f))
            OptionsPanel.Setting.FILTER -> o.copy(filter = o.filter.next(if (d < 0) -1 else 1))
            OptionsPanel.Setting.LIGHTS -> o.copy(lights = !o.lights)
            OptionsPanel.Setting.LAMP_SHADOWS -> o.copy(lampShadows = !o.lampShadows)
            OptionsPanel.Setting.TURN_VIEW -> o.copy(turnView = !o.turnView)
            OptionsPanel.Setting.STORM -> o.copy(storm = (o.storm + if (d < 0) -1 else 1).mod(STORM_NAMES.size))
            OptionsPanel.Setting.FANFARE -> o.copy(fanfare = !o.fanfare)
            OptionsPanel.Setting.ENEMY_HEALTH -> o.copy(enemyHealth = !o.enemyHealth)
            OptionsPanel.Setting.AVATAR_OUTLINE -> o.copy(avatarOutline = (o.avatarOutline + if (d < 0) -1 else 1).mod(AvatarOutline.SHARES.size))
            OptionsPanel.Setting.NOTICE_FAR -> o.copy(noticeFar = !o.noticeFar)
            OptionsPanel.Setting.TALK_TRUCE -> o.copy(talkTruce = !o.talkTruce)
            OptionsPanel.Setting.MAP_FIXES -> o.copy(mapFixes = !o.mapFixes)
            OptionsPanel.Setting.BARK_SHADE -> o.copy(barkShade = !o.barkShade)
            OptionsPanel.Setting.TEXT_SIZE -> o.copy(textSize = 3 - o.textSize)
            OptionsPanel.Setting.PRACTICE -> o.copy(practice = !o.practice)
            OptionsPanel.Setting.SLEEP_UNTIL -> o.copy(sleepUntil = !o.sleepUntil)
            OptionsPanel.Setting.MONSTER_FADE -> o.copy(monsterFade = !o.monsterFade)
            OptionsPanel.Setting.AVOID_FLAMES -> o.copy(avoidFlames = !o.avoidFlames)
            OptionsPanel.Setting.PATH_REVEAL -> o.copy(pathReveal = !o.pathReveal)
            OptionsPanel.Setting.PUZZLE_SPOTS -> o.copy(puzzleSpots = !o.puzzleSpots)
            OptionsPanel.Setting.MINIMAP -> o.copy(minimap = !o.minimap)
            OptionsPanel.Setting.SHADOWS -> o.copy(shadows = !o.shadows)
            OptionsPanel.Setting.SHOW_ARMOUR -> o.copy(showArmour = !o.showArmour)
            OptionsPanel.Setting.SHOW_HELM -> o.copy(showHelm = !o.showHelm)
            OptionsPanel.Setting.MAGIC_GLOW -> o.copy(magicGlow = !o.magicGlow)
            OptionsPanel.Setting.SMOOTH_MOVES -> o.copy(smoothMoves = !o.smoothMoves)
            OptionsPanel.Setting.BETTER_SOUND -> o.copy(betterSound = !o.betterSound)
            OptionsPanel.Setting.BETTER_MUSIC -> o.copy(betterMusic = !o.betterMusic)
            OptionsPanel.Setting.SPATIAL_SOUND -> o.copy(spatialSound = !o.spatialSound)
            OptionsPanel.Setting.PENTACLE_REACH -> o.copy(pentacleReach = !o.pentacleReach)
            OptionsPanel.Setting.PENTACLE_SNAP -> o.copy(pentacleSnap = !o.pentacleSnap)
            OptionsPanel.Setting.HOVER -> o.copy(hoverMode = (o.hoverMode + if (d < 0) -1 else 1).mod(HOVER_NAMES.size))
            OptionsPanel.Setting.BARK_PACE -> o.copy(barkPace = (o.barkPace + if (d < 0) -1 else 1).mod(PACE_NAMES.size))
            OptionsPanel.Setting.HIDDEN_KEYS -> o.copy(hiddenKeys = !o.hiddenKeys)
            OptionsPanel.Setting.BETTER_INVENTORY -> o.copy(betterInventory = !o.betterInventory)
            OptionsPanel.Setting.RECALL_ABOVE -> o.copy(recallAbove = !o.recallAbove)
            OptionsPanel.Setting.ROAD_KEYS -> o.copy(roadKeys = !o.roadKeys)
            OptionsPanel.Setting.AIMED_JUMP -> o.copy(aimedJump = !o.aimedJump)
            OptionsPanel.Setting.MODERN_CONTROLS -> o.copy(modernControls = !o.modernControls)
            OptionsPanel.Setting.CLICK_WALK -> o.copy(clickWalk = !o.clickWalk)
            OptionsPanel.Setting.HOLD_WALK -> o.copy(holdWalk = !o.holdWalk)
            OptionsPanel.Setting.PICK_THINGS -> o.copy(pickThings = !o.pickThings)
            OptionsPanel.Setting.CLICK_FIGHT -> o.copy(clickFight = !o.clickFight)
            OptionsPanel.Setting.MUSIC -> o.copy(music = !o.music)
            OptionsPanel.Setting.VOLUME -> o.copy(volume = by(o.volume, 0.05f, 0f, 1f))
            OptionsPanel.Setting.EFFECTS -> o.copy(effects = !o.effects)
            OptionsPanel.Setting.FOOTSTEPS -> o.copy(footsteps = !o.footsteps)
            OptionsPanel.Setting.VOICES -> o.copy(voices = !o.voices)
            OptionsPanel.Setting.AMBIENCE -> o.copy(ambience = by(o.ambience, 0.1f, 0f, 1f))
            OptionsPanel.Setting.BUTTONS -> o.copy(leftHanded = !o.leftHanded)
            OptionsPanel.Setting.CLIMBING -> o.copy(classicClimbing = !o.classicClimbing)
            // (Senza il foglio tradotto c'è solo l'inglese.)
            OptionsPanel.Setting.LANGUAGE -> if (!hasItalian) o else o.copy(language = if (o.language == GameOptions.ITALIAN) GameOptions.ENGLISH else GameOptions.ITALIAN)
            OptionsPanel.Setting.PAD -> o.copy(pad = !o.pad)
            OptionsPanel.Setting.PAD_SPEED -> o.copy(padSpeed = by(o.padSpeed, 0.1f, 0.1f, 1f))
            OptionsPanel.Setting.PAD_DEADZONE -> o.copy(padDeadzone = by(o.padDeadzone, 0.05f, 0.05f, 0.5f))
            OptionsPanel.Setting.PAD_SWAP -> o.copy(padSwap = !o.padSwap)
            OptionsPanel.Setting.PAD_RESET -> o.copy(padActions = DEFAULT_ACTIONS)
            OptionsPanel.Setting.PAD_A, OptionsPanel.Setting.PAD_B, OptionsPanel.Setting.PAD_X, OptionsPanel.Setting.PAD_Y,
            OptionsPanel.Setting.PAD_LB, OptionsPanel.Setting.PAD_RB, OptionsPanel.Setting.PAD_LT, OptionsPanel.Setting.PAD_RT -> OptionsPanel.PAD_BUTTONS.getValue(s).let { b ->
                val now = o.padActions[b] ?: DEFAULT_ACTIONS.getValue(b)
                val next = PadAction.entries[(now.ordinal + if (d < 0) -1 else 1).mod(PadAction.entries.size)]
                o.copy(padActions = o.padActions + (b to next))
            }
        }
        changeOptions(next)
    }

    /** Le opzioni che toccano la partita e il suono. */
    private fun applyOptions() {
        audio?.apply(options)
        session.game?.world?.classic = options.classicClimbing
        // (La lingua vale per i testi che gli script mostrano da adesso; quelli già nella loro memoria restano.)
        session.game?.vm?.translator = translation.takeIf { it.size > 0 }
        session.game?.vm?.fade?.restyle(options.storm)
        session.game?.let { it.noticeFar = options.noticeFar; it.talkTruce = options.talkTruce; it.mapFixes = options.mapFixes }
        session.game?.monsterFade = options.monsterFade
        session.game?.world?.avoidFlames = options.avoidFlames
        session.game?.pathReveal = options.pathReveal
        session.game?.let { it.puzzleSpots = options.puzzleSpots; it.pentacleReach = options.pentacleReach; it.pentacleSnap = options.pentacleSnap }
        // (Le mappe già caricate restano come sono: la correzione vale per quelle caricate da adesso.)
        game.mapFixes = options.mapFixes
        session.recallAbove = options.recallAbove
        controls.roadKeys = options.roadKeys
        session.overlay.shaded = options.barkShade
        session.overlay.pace = options.barkPace
        session.overlay.textScale = options.textSize
        session.showPractice = options.practice
        session.sleepUntilOn = options.sleepUntil
        session.italian = options.language == GameOptions.ITALIAN && translation.size > 0
        hoverShown = null // (il nome sotto il puntatore si rifà, nella misura scelta e nella partita di adesso)
        padInput.apply(options)
    }

    /** La luminosità scelta su tutta l'immagine. */
    private fun brighten(target: FrameBuffer, table: IntArray) {
        val px = target.argb
        for (i in px.indices) {
            val c = px[i]
            px[i] = (c and 0xFF000000.toInt()) or (table[c shr 16 and 0xFF] shl 16) or (table[c shr 8 and 0xFF] shl 8) or table[c and 0xFF]
        }
    }

    /** Il filmato che si vede (sopra il gioco fermo); null: nessuno. */
    var film: FilmPlayer? = null
        private set

    /** I titoli di coda che scorrono (sopra il gioco fermo); null: nessuno. */
    var roll: CreditsRoll? = null
        private set

    /** Il brano da riprendere dopo il filmato o i titoli di coda. */
    private var songBack = 0

    init {
        start()
    }

    /**
     * Guarda la mappa piena dopo (+1) o prima (-1), in giro, com'è adesso nella partita, a gioco fermo; arrivati alla
     * mappa dell'Avatar si torna a giocare.
     */
    fun nextMap(step: Int) {
        if (maps.isEmpty()) return
        val at = maps.indexOf(map).coerceAtLeast(0)
        session.show(maps[(at + step).mod(maps.size)])
        controls.release()
        refreshView()
    }

    /** Si sta guardando un'altra mappa (il gioco è fermo). */
    val peeking: Boolean get() = session.peeking

    /** Home: smette di guardare le altre mappe e torna all'Avatar. */
    fun backToAvatar() {
        if (!peeking) return
        session.show(null)
        refreshView()
    }

    /** Sposta la vista di ([dx], [dy]) pixel del gioco, senza perdersi oltre i bordi della mappa. */
    fun move(dx: Int, dy: Int) = camera.move(dx, dy, limits)

    /** Spaccato a gradini: tutto, poi sopra 40, 80, 120 unità, poi di nuovo tutto. */
    fun cycleRoofs() {
        cutaway = CUTAWAYS[(CUTAWAYS.indexOf(cutaway) + 1) % CUTAWAYS.size]
    }

    /** Disegna la vista per una finestra di [width] x [height] pixel; il buffer si riusa se le misure non cambiano. */
    fun render(width: Int, height: Int): ViewFrame {
        val view = camera.view(width, height)
        val zoom = camera.zoom(width, height)
        val target = buffer?.takeIf { it.width == view.width && it.height == view.height } ?: FrameBuffer(view.width, view.height)
        buffer = target
        val live = liveSession()
        // Un filmato o i titoli di coda coprono tutto, nei loro colori.
        film?.draw(target, ::font) ?: roll?.draw(target) ?: drawWorld(view, target, live)
        menu.draw(target)
        panel?.draw(target, ::panelValue)
        drawPadPointer(target)
        gammaTable?.let { brighten(target, it) }
        val picture = if (options.filter == GameFilter.XBR && zoom >= 2f) smooth(target) else target
        // Il rettangolo comincia a un pixel intero: lo spostamento rimette il centro nel mezzo della finestra.
        val exactLeft = camera.centreX - width / zoom / 2
        val exactTop = camera.centreY - height / zoom / 2
        return ViewFrame(target, (view.x - exactLeft) * zoom, (view.y - exactTop) * zoom, zoom, picture, options.filter).also {
            lastFrame = it
            lastView = view
        }
    }

    /** Il filtro xBR e l'immagine grande il doppio dove leviga (si creano la prima volta che servono). */
    private val xbr by lazy { platformXbr() }
    private var smoothed: FrameBuffer? = null

    /** [target] levigata con xBR, grande il doppio. */
    private fun smooth(target: FrameBuffer): FrameBuffer {
        val big = smoothed?.takeIf { it.width == 2 * target.width && it.height == 2 * target.height }
            ?: FrameBuffer(2 * target.width, 2 * target.height)
        smoothed = big
        xbr.scale2x(target.argb, target.width, target.height, big.argb)
        return big
    }

    /** F11, Alt+Invio, Back + Start: finestra o tutto schermo (e si scrive nelle opzioni). */
    fun toggleFullscreen() = changeOptions(options.copy(fullscreen = !options.fullscreen))

    /** L: luci accese o spente (e si scrive nelle opzioni). */
    fun toggleLights() = changeOptions(options.copy(lights = !options.lights))

    /** Quello che l'illuminazione tiene da un'immagine all'altra (docs/31). */
    private val skyWatch = SkyWatch()
    private val lightFinder by lazy { LightFinder(game.typeFlags) }
    private val lighting by lazy { Lighting(game.typeFlags, platformCores(), ::platformBands) }
    private val marks = PaintMarks()
    private val walls by lazy { Walls(game.typeFlags) }

    /** Illumina il mondo appena disegnato in [target] (pezzo [view]), come l'ora e il posto dell'Avatar vogliono. */
    private fun light(target: FrameBuffer, view: ScreenRect, live: GameSession, xf: Xform? = null) {
        val play = live.game ?: return
        val avatar = play.world.get(AVATAR) ?: return
        val sky = skyWatch.skyHere(play.world, avatar.x, avatar.y)
        val ambient = skyWatch.ease(Sky.ambient(Sky.hour(play.clock), sky), play.tick)
        // (Le luci appena fuori dalla vista illuminano dentro: si cercano in un rettangolo più grande.)
        val around = ScreenRect(view.x - LIGHT_MARGIN, view.y - LIGHT_MARGIN, view.width + 2 * LIGHT_MARGIN, view.height + 2 * LIGHT_MARGIN)
        // (Girata: le luci vicino alla camera, senza stanze né ombre delle pareti, come nel riferimento.)
        val lights = if (xf == null) lightFinder.lights(scene.near(around), view, play.world, play.tick) else {
            val reach = 2 * view.width + 4 * view.height + 1024
            val near = scene.entries.filter { !it.gone && abs(it.item.x - xf.camX) <= reach && abs(it.item.y - xf.camY) <= reach }
            lightFinder.lights(near, view, play.world, play.tick) { x, y, z -> xf.toScreen(x, y, z) }
        }
        // In una casa sotto il cielo: le stanze hanno la loro luce, che entra ed esce piano.
        val roomK = if (xf != null) 0f else skyWatch.room(sky && walls.underRoof(play.world, avatar), play.tick)
        val indoor = Sky.indoor(ambient)
        val inner = if (sky && roomK > 0.01f) FloatArray(3) { ambient[it] + (indoor[it] - ambient[it]) * roomK } else null
        val rooms = if (inner != null) walls.rooms(marks, play.world) else null
        // Le pareti fanno ombra alla luce delle lampade (si può spegnere per i PC lenti).
        val shadows = if (xf == null && options.lampShadows && lights.isNotEmpty()) Lighting.Shadows(
            walls, lights.map { walls.sight(play.world, it) }, -view.x, -view.y,
        ) { sx, sy, z -> toWorld(view.x + sx, view.y + sy, z) } else null
        lighting.apply(
            target, lights, Look(ambient), skyWatch.unlit(ambient), marks,
            rooms, inner?.let(::Look), inner?.let(skyWatch::unlit), shadows,
        )
    }

    /** Il punto del mondo all'altezza [z] che si vede nel pixel (sx, sy) del mondo disegnato. */
    private fun toWorld(sx: Int, sy: Int, z: Int): Pair<Int, Int> {
        val s = sy + z
        return (2 * sx + 4 * s) to (4 * s - 2 * sx)
    }

    /** Virgola e Punto: la vista gira di un quarto (-1 al contrario, +1 in senso orario), se l'opzione è accesa. */
    fun turnView(by: Int) {
        if (options.turnView && !peeking) turn.turn(by, nowMs())
    }

    /** Il quarto di giro della vista adesso (0 con l'opzione spenta). */
    fun turnQuarter(): Int = if (options.turnView) turn.quarter(nowMs()) else 0

    /** F2: il filtro dopo (e si scrive nelle opzioni). */
    fun nextFilter() = changeOptions(options.copy(filter = options.filter.next()))

    /** La vista girata dell'ultima immagine (docs/32); null se si vede dal lato originale. */
    private var turned: Xform? = null
    private val turnRenderer by lazy { TurnRenderer(::sheet, platformCores(), ::platformBands).also { it.black = game.colours[0] } }
    private val turnPeople by lazy { TurnPeople { shape, action -> game.anim(shape, action) } }

    /** La vista girata di [angle] gradi attorno al mezzo di [view], all'altezza dell'Avatar. */
    private fun turnedView(view: ScreenRect, live: GameSession, angle: Float): Xform {
        val z = live.world.get(AVATAR)?.z ?: 0
        val sx = view.x + view.width / 2
        val s = view.y + view.height / 2 + z
        return Xform(2 * sx + 4 * s, 4 * s - 2 * sx, z, angle, view.width, view.height)
    }

    /** Il fotogramma di una persona vista dal lato girato di [quarter] (null: quello di sempre). */
    private fun personFrame(e: SceneItem, quarter: Int): Pair<Int, Boolean>? {
        val w = session.world
        val dir = w.facing(w.id(e.index)) ?: return null
        return turnPeople.frame(e.item.shape, e.item.frame, e.item.flags and ItemFlag.FLIPPED != 0, dir, quarter)
    }

    /** Il mondo con finestre, frasi, domande e la cosa portata, nei colori del gioco. */
    private fun drawWorld(view: ScreenRect, target: FrameBuffer, live: GameSession?) {
        // (L'Avatar vestito, docs/46: si rifà solo quando cambia quello che indossa; la vista girata lo dimentica.)
        if (live != null && !peeking && live.game != null) {
            if (avatarDress.update(live.world, options.showArmour, options.showHelm, options.magicGlow)) turnRenderer.forget(Outfit.AVATAR_SHAPE)
        }
        // Girata (opzione accesa, non guardando un'altra mappa) il mondo lo disegna la vista girata.
        val now = nowMs()
        turn.settle(now)
        val angle = if (options.turnView && !peeking && live != null) turn.angle(now) else 0f
        val xf = if (angle != 0f && live != null) turnedView(view, live, angle) else null
        turned = xf
        // (Le luci sono della mappa dove si gioca: guardando un'altra mappa no.)
        val lit = options.lights && !peeking && live != null
        // (Le barre della salute dei nemici: non girata, come nel riferimento; servono i segni per vedere chi si vede.)
        val play = live?.game?.takeIf { options.enemyHealth && xf == null && !peeking }
        val foes = play?.foesOfAvatar()?.toSet().orEmpty()
        val pointing = live?.game?.takeIf { options.hoverMode > 0 && !peeking && worldFree && carried == null }
        // (Le chiavi nascoste, docs/34: anche loro non girata e solo dove si gioca.)
        val keysGame = live?.game?.takeIf { options.hiddenKeys && xf == null && !peeking }
        // (Il contorno dell'Avatar, docs/38: non girata, solo dove si gioca.)
        val outlineGame = live?.game?.takeIf { options.avatarOutline > 0 && xf == null && !peeking }
        // (Il sentiero invisibile mostrato, docs/39: non girata, solo dove si gioca e se ce n'è sulla mappa.)
        val pathGame = live?.game?.takeIf { g -> options.pathReveal && xf == null && !peeking && g.revealedPath[g.world.map]?.isNotEmpty() == true }
        // (I punti dei rompicapi che brillano, docs/40: non girata, solo dove si gioca.)
        val spotGame = live?.game?.takeIf { g -> options.puzzleSpots && xf == null && !peeking && g.glowingSpots().isNotEmpty() }
        // (Le ombre delle figure, docs/44: non girata, dove si gioca, sotto il cielo.)
        val shadowGame = live?.game?.takeIf { g -> options.shadows && xf == null && !peeking && g.world.get(AVATAR)?.let { a -> skyWatch.skyHere(g.world, a.x, a.y) } == true }
        val marked = lit || foes.isNotEmpty() || pointing != null || keysGame != null || outlineGame != null || pathGame != null || spotGame != null || shadowGame != null || thingPicker.picked != null
        if (xf == null) painter.paint(view, target, cutaway, if (marked) marks else null)
        else turnRenderer.render(target, xf, scene, cutaway, ::personFrame, marks)
        shadedPath = pathGame?.let { PathShade.draw(target, view, marks, it) } ?: 0
        glowingPixels = spotGame?.let { g -> SpotGlow.draw(target, view, marks, g, g.world::id) } ?: 0
        shadowPixels = shadowGame?.let { g ->
            FigureShadows.apply(target, marks, g.world, ::sheet, Sun.at(Sky.hour(g.clock)), { id -> g.stats[id]?.dead == true }) { walls.underRoof(g.world, it) }
        } ?: 0
        if (lit) live?.let { light(target, view, it, xf) }
        if (play != null && foes.isNotEmpty()) {
            val w = play.world
            healthBars.draw(target, marks, foes, w::id, { play.stats[it]?.hp ?: 0 }, { id -> w.get(id)?.let { Monsters[it.shape]?.hp?.first } ?: 0 })
        }
        if (live != null && pointing != null) pointed(target, live, pointing) else showHover(live, null, false)
        // (La cosa scelta coi tasti, docs/49: contorno giallo e nome, sopra quello del puntatore.)
        val chosen = thingPicker.picked?.takeIf { !thingPicker.inWindow && xf == null }
        if (live != null && chosen != null) {
            val entry = marks.items.indexOfFirst { live.idOf(it.index) == chosen }
            if (entry >= 0) {
                Hover.outline(target, marks, entry + 1)
                hovering.change(chosen, { true }) { id -> live.game?.vm?.lookName(id) }
                showHover(live, chosen, false)
            }
        }
        if (keysGame != null) {
            hiddenKeys.find(marks, target.width, target.height, ::sheet, keysGame.world::id) { id -> keysGame.canPickUp(id) == null }
            hiddenKeys.draw(target)
        } else {
            hiddenKeys.clear()
        }
        if (live != null && outlineGame != null) {
            val e = marks.items.indexOfFirst { live.idOf(it.index) == AVATAR }.takeIf { it >= 0 }
            outlinedPixels = avatarOutline.draw(target, marks, e, AvatarOutline.SHARES[options.avatarOutline], outlineGame.tick, ::sheet)
        } else {
            outlinedPixels = 0
            avatarOutline.reset()
        }
        // (L'anello del salto mirato, docs/45: dove atterrerebbe un salto da fermo verso il puntatore.)
        leapRing = if (live != null && options.aimedJump && guiding && !fighting) leapRingAt(live) else null
        leapRing?.let { (rx, ry) -> drawLeapRing(target, rx, ry) }
        // (La minimappa, docs/43: dove si gioca, sotto le finestre.)
        val mapGame = live?.game?.takeIf { options.minimap && !peeking }
        if (live != null && mapGame != null) {
            minimap.draw(target, live.world, ::sheet, angle, cutaway, mapGame.foesOfAvatar().toSet()) { id -> mapGame.stats[id]?.dead != true }
        } else {
            minimap.clear()
        }
        // (Finestre, frasi e domande sono della mappa dove si gioca: guardando un'altra mappa non si mostrano.)
        live?.takeIf { !peeking }?.let { s ->
            s.viewSize = view.width to view.height
            s.drawWindows(target, hovering.point)
            // (La cosa scelta in una finestra, docs/49: una cornice gialla.)
            thingPicker.picked?.takeIf { thingPicker.inWindow }?.let { id -> s.windows?.itemRect(s.world, id)?.let { r -> frame(target, r) } }
            s.overlay.draw(target) { id -> speakerRect(s, id, view) }
            carried?.let { drag -> drawCarried(target, s, drag, view) }
            s.slider?.draw(target, ::gump, ::font)
        }
        // I colori del gioco e lo schermo capovolto, su tutto come nel fork.
        live?.colours()?.let { FadePainter.apply(target, it) }
        live?.let { FadePainter.invert(target, it.inverted()) }
    }

    /** Il contorno e il nome di quello che c'è sotto il puntatore (docs/36), dai segni dell'immagine appena disegnata. */
    private fun pointed(target: FrameBuffer, s: GameSession, play: GameTick) {
        val p = hovering.point?.takeIf { (bx, by) -> s.windowHit(bx, by) == null }
        val entry = p?.let { Hover.entryAt(marks, target.width, it) } ?: 0
        val id = marks.items.getOrNull(entry - 1)?.let { s.idOf(it.index) }
        // (Un punto di un rompicapo, docs/40, si indica col suo nome.)
        hovering.change(id, { play.noteworthy(it) || play.puzzleSpot(it) != null }) {
            if (options.hoverMode < 2) null else play.puzzleSpot(it)?.let { p -> if (s.italian) p.italian else p.english } ?: play.vm.lookName(it)
        }
        val shown = hovering.id ?: return showHover(s, null, false)
        Hover.outline(target, marks, entry)
        // (In guardia niente nome su persone e creature: lampeggerebbe mentre si muovono; le barre bastano.)
        val actor = play.world.index(shown)?.let { play.world.entry(it).traits.actor } == true
        showHover(s, shown, fighting && actor)
    }

    /** Il nome sopra [id] (null: nessuno), nascosto con [hidden]; si rifà solo quando cambia. */
    private fun showHover(s: GameSession?, id: Int?, hidden: Boolean) {
        if (id == null && hovering.id != null) hovering.change(null, { false }) { null }
        val now = id to hidden
        if (now == hoverShown) return
        hoverShown = now
        s?.overlay?.hoverName(id ?: 0, hovering.name.takeIf { id != null && !hidden })
    }

    /** Si vede un filmato o scorrono i titoli: un tasto o un clic li salta. */
    val showing: Boolean get() = film != null || roll != null

    /** Fa partire il filmato [name] ("intro"); dopo, [after]. False (con l'avviso) se non è stato estratto. */
    fun playFilm(name: String, after: FilmPlayer.After): Boolean {
        val json = game.film(name)
        if (json == null) {
            notice = "Il filmato non c'è nella cartella estratta (films/$name.json)."
            return false
        }
        menu.close()
        controls.release()
        songBack = audio?.playing ?: 0
        audio?.stopAll()
        film = FilmPlayer(json, game::read, decode, after, ::tr)
        return true
    }

    /** Fa scorrere i titoli di coda (o le citazioni) con la loro musica. */
    fun rollCredits(kind: CreditsRoll.Kind = CreditsRoll.Kind.CREDITS) {
        menu.close()
        controls.release()
        songBack = audio?.playing ?: 0
        audio?.stopAll()
        audio?.playTrack(kind.song)
        roll = CreditsRoll(kind, game.rollLines(kind.file), ::font)
    }

    /** Un tasto o un clic: il filmato o i titoli finiscono subito. */
    fun skipShow() {
        film?.skip()
        if (film != null) endFilm()
        if (roll != null) endRoll()
    }

    /** Il filmato è finito (o saltato): i suoi suoni si fermano, torna la musica del gioco, poi quello che viene dopo. */
    private fun endFilm() {
        val f = film ?: return
        film = null
        audio?.stopAll()
        audio?.playTrack(songBack)
        when (f.after) {
            FilmPlayer.After.MENU -> menu.open(MenuBook.Page.MAIN)
            FilmPlayer.After.NAME -> menu.open(MenuBook.Page.NAME)
        }
    }

    /** I titoli sono passati (o saltati): torna la musica di prima, e il libro da dove erano partiti. */
    private fun endRoll() {
        roll = null
        audio?.stopAll()
        audio?.playTrack(songBack)
        menu.open(MenuBook.Page.MAIN)
    }

    /** La cosa portata dove andrebbe (o il mirino, o la croce rossa) nel punto del puntatore. */
    private fun drawCarried(target: FrameBuffer, s: GameSession, drag: ItemDrag, view: ScreenRect) {
        val bx = floor(pointer.first).toInt()
        val by = floor(pointer.second).toInt()
        when (val p = drag.preview(s, ItemDrag.Where(view, cutaway, ::sheet), bx, by)) {
            is ItemDrag.Preview.Ghost -> s.world.get(drag.id)?.let { sheet(it.shape)?.draw(it.frame, p.x, p.y, false, target) }
            is ItemDrag.Preview.Cursor -> cursors?.draw(p.frame, bx, by, false, target)
            ItemDrag.Preview.Nothing -> Unit
        }
    }

    private fun gump(n: Int): SpriteSheet? = gumps.getOrPut(n) { game.gump(n, decode) }

    private fun font(n: Int): GameFont? = fonts.getOrPut(n) { game.font(n, decode) }

    /** La barra della quantità aperta (un mucchio lasciato, o la domanda di uno script); null: nessuna. */
    val slider: QuantitySlider? get() = liveSession()?.slider?.takeIf { !peeking }

    /** Dove è il puntatore sulla barra mentre se ne trascina il cursore (x del buffer, con la parte non intera). */
    private var sliderX = 0f

    /**
     * Il tasto sinistro premuto nel punto ([x], [y]) della finestra: con la barra della quantità aperta va a lei (un
     * bottone, o il cursore da trascinare). True se era sua.
     */
    fun press(x: Float, y: Float): Boolean {
        val s = slider ?: return false
        val (bx, by) = bufferPoint(x, y) ?: return true
        sliderX = bx.toFloat()
        s.press(bx, by, ::gump)?.let(session::answerSlider)
        return true
    }

    /** Invio o OK: la barra prende il numero scelto. */
    fun sliderTake() {
        val s = slider ?: return
        session.answerSlider(QuantitySlider.Answer.Take(s.amount))
    }

    /** Esc o il tasto destro: la barra si chiude, il mucchio resta dov'era (uno script riceve il numero mostrato). */
    fun sliderCancel() {
        if (slider != null) session.answerSlider(QuantitySlider.Answer.Cancel)
    }

    private val cursors: SpriteSheet? by lazy { game.cursors(decode) }

    /**
     * Dove sta chi parla nel buffer: una cosa in una finestra aperta lì (2 pixel più su), altrimenti la cosa sulla mappa
     * (o quella in cui sta: una borsa sulla schiena di qualcuno, sopra di lui).
     */
    private fun speakerRect(s: GameSession, id: Int, view: ScreenRect): ScreenRect? {
        if (s.world.container(id) != null) {
            s.windows?.itemRect(s.world, id)?.let { return ScreenRect(it.x, it.y - 2, it.width, it.height + 2) }
        }
        val r = s.rectOf(s.world.root(id)) ?: return null
        // (Girata: lo stesso riquadro, con il piede dove la cosa cade adesso.)
        turned?.let { xf -> turnedPoint(xf, s.world.root(id))?.let { (fx, fy) -> return ScreenRect(fx - r.width / 2, fy - r.height, r.width, r.height) } }
        return ScreenRect(r.x - view.x, r.y - view.y, r.width, r.height)
    }

    /** Passa il tempo del gioco ([seconds] veri). True se c'è da ridisegnare. */
    fun update(seconds: Float): Boolean {
        film?.let { f ->
            for (cue in f.tick(seconds)) audio?.film(cue)
            if (f.done) endFilm()
            return true
        }
        roll?.let { r ->
            if (r.tick(seconds)) endRoll()
            return true
        }
        if (panel != null) return false // (con le Opzioni aperte il gioco è fermo)
        val live = liveSession() ?: return false
        // Dopo la morte e la lapide il libro del menu resta aperto: si carica una partita o si esce.
        if (live.death == GameSession.Death.OVER && !menu.isOpen) {
            controls.release()
            menu.open(MenuBook.Page.MAIN)
            return true
        }
        if (menu.isOpen || peeking) return false // (con il menu aperto, o guardando un'altra mappa, il gioco è fermo)
        // (Con la vista girata le direzioni sono dello schermo: si girano all'indietro prima di darle all'Avatar.)
        val q = turnQuarter()
        val changed = live.update(seconds) {
            live.game?.avatar.let { a ->
                val wanted = controls.input(a?.dir?.let { Xform.turnDir(it, q) }, a?.blocking() == true)
                if (q == 0) wanted else wanted.copy(dir = wanted.dir?.let { Xform.unturnDir(it, q) }, face = wanted.face?.let { Xform.unturnDir(it, q) })
            }
        }
        placeSounds(live)
        // Entrando in guardia la paperdoll si chiude (il DOS la chiude al primo colpo).
        val fighting = fighting
        if (fighting && !wasFighting) live.closeWindow(AVATAR)
        wasFighting = fighting
        if (live.takeMapChange()) refreshView() // l'Avatar è su un'altra mappa: la vista va con lui
        if (live.takeEndgame()) {
            // (Lo script della porta ha lasciato il mondo al nero: il filmato e il menu hanno i loro colori.)
            live.game?.vm?.fade?.reset()
            playFilm(ENDGAME, FilmPlayer.After.MENU)
            return true
        }
        // La vista va dove la porta il gioco quando la sua telecamera si sposta (l'Avatar, una scena); in mezzo si
        // può guardare in giro con i tasti.
        checkHold()
        keepPicked(live)
        val now = nowMs()
        // (Il movimento morbido, docs/47: non con la vista girata.)
        val smooth = options.smoothMoves && q == 0 && !turn.turning(now)
        if (smooth) glides.note(live.world, now) else glides.clear()
        val focus = live.focus()
        // (Con la vista sull'Avatar che scivola, la vista va dove si vede lui.)
        val gliding = if (smooth) live.world.get(AVATAR)?.takeIf { focus == Triple(it.x, it.y, it.z) }?.let { glides.shownScreen(AVATAR, now) } else null
        if (gliding != null) {
            camera.centreX = gliding.first
            camera.centreY = gliding.second
            gameFocus = focus
            return true
        }
        if (focus != null && focus != gameFocus) {
            camera.lookAt(focus.first, focus.second, focus.third)
            gameFocus = focus
            return true
        }
        return changed || (smooth && glides.active(now)) || turn.turning(now) // (mentre la vista gira si ridisegna a ogni immagine)
    }

    /**
     * Il suono nello spazio (docs/42): il lato di ogni cosa da dove sta nella vista (mai del tutto da un lato, al massimo
     * tre quarti) e il volume dalla distanza dall'Avatar (niente oltre [SOUND_REACH]).
     */
    private fun placeSounds(live: GameSession) {
        val view = lastView ?: return
        val w = live.world
        val av = w.get(AVATAR) ?: return
        val half = maxOf(view.width / 2, 1).toFloat()
        audio?.place { id ->
            val it = w.get(id)?.takeIf { _ -> !w.isVoid(id) && w.container(id) == null } ?: return@place null
            val sx = Projection.screenX(it.x, it.y) - view.x
            val pan = ((sx - half) / half).coerceIn(-1f, 1f) * 0.75f
            val far = maxOf(abs(it.x - av.x), abs(it.y - av.y)).toFloat()
            pan to (1f - far / SOUND_REACH).coerceIn(0f, 1f)
        }
    }

    /**
     * Un clic nel punto ([x], [y]) della finestra: prima alle frasi, domande e pagine aperte, poi alla cosa sotto il
     * mouse, che si guarda (o si usa con [double]). True se c'è da ridisegnare.
     */
    fun click(x: Float, y: Float, double: Boolean): Boolean {
        val live = liveSession() ?: return false
        if (swallowClick) {
            swallowClick = false
            return false
        }
        if (showing) {
            skipShow()
            return true
        }
        val (bx, by) = bufferPoint(x, y) ?: return false
        panel?.let {
            panelOut(it.click(bx, by))
            return true
        }
        if (slider != null) return true // (la barra ha già avuto il tasto premuto)
        if (menu.isOpen) {
            menuAction(menu.click(bx, by))
            return true
        }
        if (peeking) return false // (le altre mappe si guardano soltanto)
        if (live.death == GameSession.Death.TOMBSTONE) return false // (la lapide va via solo con un tasto)
        if (live.targeting != null) {
            pickTarget(live, bx, by)
            return true
        }
        if (live.clickOverlay(bx, by)) return true
        when (val w = live.windowHit(bx, by)) {
            is GumpWindows.Hit.Item -> {
                // (Comandi moderni, docs/48: un clic usa, il destro guarda.)
                if (modern) {
                    if (!double) live.use(w.id)
                } else if (double) live.use(w.id) else live.look(w.id)
                return true
            }
            is GumpWindows.Hit.Window, GumpWindows.Hit.Gauge -> {
                live.windowClick(w, bx, by, double)
                return true
            }
            null -> if (minimap.contains(bx, by)) return false // (la minimappa, docs/43: niente al mondo sotto)
        }
        val view = lastView ?: return false
        val hit = (if (turned != null) turnedPick(bx, by) else Picker.pick(live.scene, ::sheet, view.x + bx, view.y + by, cutaway)) ?: return false
        val id = hiddenUnder(bx, by, live.idOf(hit.index))
        if (modern) {
            if (!double) modernClick(live, bx, by, id)
        } else if (double) live.use(id) else live.look(id)
        return true
    }

    /** I comandi moderni sono accesi e si guida l'Avatar (docs/48). */
    private val modern: Boolean get() = options.modernControls && guiding

    /** Con i comandi moderni si combatte a clic (docs/50). */
    private val clickFights: Boolean get() = modern && options.clickFight

    /**
     * Un clic sul mondo con i comandi moderni: una cosa che si usa si usa (l'Avatar ci va prima se è lontana); con
     * "clic per camminare" su una cosa che non si usa, o a terra, l'Avatar cammina lì; se no si usa comunque.
     */
    private fun modernClick(live: GameSession, bx: Int, by: Int, id: Int?) {
        val game = live.game ?: return
        if (live.overlay.blocking) return
        if (id != null && clickFights && game.attackable(id)) {
            // (docs/50: un nemico si attacca. Il clic arriva a tasto già lasciato: ci va e dà un colpo; poi, in guardia,
            // tenere premuto continua a colpire.)
            if (game.orderFight(id)) game.fightRelease()
            return
        }
        if (id != null && game.usable(id)) {
            game.orderUse(id)
            return
        }
        if (options.clickWalk && worldFree && !fighting) {
            val at = aimPoint(bx, by)
            if (at != null && game.orderWalk(at.at)) return
        }
        if (id != null) game.orderUse(id)
    }

    /** La cosa scelta con i tasti (comandi moderni, docs/49). */
    internal val thingPicker = ThingPicker()
    private var pickStands: Pair<Int, Int>? = null

    /** Le cose dei contenitori aperti (non la finestra dell'Avatar), in ordine di finestra. */
    private fun windowThings(live: GameSession): List<Int> =
        live.windows?.items().orEmpty().filter { it != AVATAR }.flatMap { live.world.contents(it) }

    /** Y / X, o le azioni del pad: la cosa prima o dopo, nelle finestre aperte se ce ne sono, se no nel mondo. True se valeva. */
    fun pickThing(step: Int): Boolean {
        if (!options.modernControls || !options.pickThings) return false
        val live = liveSession()?.takeIf { guiding && (worldFree || it.targeting != null) } ?: return false
        val game = live.game ?: return false
        val inWindows = windowThings(live)
        if (inWindows.isNotEmpty() && live.targeting == null) return thingPicker.pickInWindows(step, inWindows) != null || true
        val me = live.world.get(AVATAR) ?: return false
        val ax = Projection.screenX(me.x, me.y)
        val ay = Projection.screenY(me.x, me.y, me.z)
        fun angle(id: Int): Float {
            val it = live.world.get(id) ?: return 0f
            val a = kotlin.math.atan2((Projection.screenX(it.x, it.y) - ax).toFloat(), -2f * (Projection.screenY(it.x, it.y, it.z) - ay))
            return if (a < 0) a + 2 * kotlin.math.PI.toFloat() else a
        }
        thingPicker.pick(step, game.inReach(true), ::angle, me.x to me.y)
        pickStands = me.x to me.y
        return true
    }

    /** E, o l'azione del pad: usa la cosa scelta, o la più vicina; chiedendo un bersaglio risponde con quella scelta. */
    fun useThing(): Boolean {
        if (!options.modernControls) return false
        val live = liveSession()?.takeIf { guiding } ?: return false
        val game = live.game ?: return false
        if (live.targeting != null) {
            val id = thingPicker.picked ?: return false
            thingPicker.clear()
            live.endTargeting(id)
            return true
        }
        if (!worldFree || live.overlay.blocking || !game.mayOrder()) return false
        val picked = thingPicker.picked
        val id = when {
            picked != null && thingPicker.inWindow -> picked
            picked != null && picked in game.inReach(true) -> picked.also { thingPicker.clear() }
            else -> game.inReach(false).firstOrNull()
        } ?: return false
        game.useThing(id)?.let { notice = it }
        return true
    }

    /** P, o l'azione del pad: la cosa scelta nello zaino, o dallo zaino all'altro contenitore aperto. */
    fun takeThing(): Boolean {
        if (!options.modernControls) return false
        val live = liveSession()?.takeIf { guiding && worldFree } ?: return false
        val game = live.game ?: return false
        val id = thingPicker.picked ?: return false
        val other = live.windows?.items().orEmpty().lastOrNull { it != AVATAR && live.world.root(it) != AVATAR }
        game.takeThing(id, other)?.let { notice = it }
        if (!thingPicker.inWindow) thingPicker.clear()
        return true
    }

    /**
     * I tasti 1-5 con l'inventario migliore (docs/51): beve una pozione del colore [n] (gialla, rossa, arancione, viola,
     * nera) fra quelle che porta l'Avatar. True se ce n'era una.
     */
    fun quickPotion(n: Int): Boolean {
        if (!options.betterInventory) return false
        val live = liveSession()?.takeIf { guiding && worldFree && !it.overlay.blocking } ?: return false
        val frame = BackpackGrid.QUICK_FRAMES.getOrNull(n) ?: return false
        val w = live.world
        fun find(c: Int): Int? {
            for (id in w.contents(c)) {
                val it = w.get(id) ?: continue
                if (it.shape == BackpackGrid.POTION && it.frame == frame) return id
                if (w.holds(id)) find(id)?.let { found -> return found }
            }
            return null
        }
        val id = find(AVATAR) ?: return false
        live.use(id)
        return true
    }

    /** La scelta nel mondo si perde quando l'Avatar si sposta e la cosa non è più a portata; nelle finestre, se non c'è più. */
    private fun keepPicked(live: GameSession) {
        val picked = thingPicker.picked ?: return
        if (!options.modernControls || !options.pickThings) return thingPicker.clear()
        if (thingPicker.inWindow) return thingPicker.keep(windowThings(live))
        val me = live.world.get(AVATAR) ?: return
        if (pickStands == me.x to me.y && live.world.get(picked) != null) return
        pickStands = me.x to me.y
        live.game?.let { thingPicker.keep(it.inReach(true)) }
    }

    /** Il sinistro premuto adesso (comandi moderni: tenuto a terra fa seguire il puntatore, docs/48). */
    private var leftSince: Long? = null
    private var following = false
    private var swallowClick = false

    /** Il sinistro è stato premuto sul mondo (non sulle finestre, non in guardia). */
    fun leftPress() {
        leftSince = if (modern && options.clickWalk && options.holdWalk && worldFree && !fighting) nowMs() else null
    }

    /** Tenuto abbastanza su un posto senza cose da usare: l'Avatar segue il puntatore finché si lascia. */
    private fun checkHold() {
        val since = leftSince ?: return
        if (following || nowMs() - since < HOLD_MS || carried != null || grabbed != null) return
        val live = liveSession() ?: return
        val (bx, by) = controls.pointerAt ?: return
        if (live.windowHit(bx, by) != null || minimap.contains(bx, by)) return
        val id = mapThingAt(bx, by)
        if (id != null && live.game?.usable(id) == true) return
        live.game?.cancelOrder()
        following = true
        controls.moveButton = true
    }

    /** La chiave nascosta sotto la cosa [top] nel punto ([bx], [by]), se c'è (docs/34); altrimenti [top]. Mai sotto una persona. */
    internal fun hiddenUnder(bx: Int, by: Int, top: Int): Int {
        if (hiddenKeys.keys.isEmpty()) return top
        val w = session.world
        val e = w.index(top)?.let { w.entry(it) } ?: return top
        if (e.traits.actor) return top
        val size = sheet(e.item.shape)?.framePixels(e.item.frame)?.argb?.count { it ushr 24 != 0 } ?: return top
        return hiddenKeys.pick(bx, by, top, size)
    }

    /**
     * Una scelta con il mirino nel punto ([bx], [by]) del buffer: la cosa sotto (in una finestra, o sulla mappa), se è
     * sullo schermo 320x200 dell'originale intorno all'Avatar (TARGGUMP.C: oltre il suo mirino non arrivava), o niente
     * (0) se lì non c'è niente; fuori da quello schermo non succede nulla e il mirino resta.
     */
    private fun pickTarget(live: GameSession, bx: Int, by: Int) {
        val view = lastView ?: return
        val inWindow = live.windowHit(bx, by)
        if (inWindow is GumpWindows.Hit.Item) return live.endTargeting(inWindow.id)
        if (inWindow == null && turned == null && !inDosView(live, view.x + bx, view.y + by)) return
        live.endTargeting(if (inWindow == null) mapThingAt(bx, by) ?: 0 else 0)
    }

    /** Il punto ([x], [y]) del mondo sullo schermo è dentro lo schermo 320x200 dell'originale, centrato sull'Avatar. */
    private fun inDosView(live: GameSession, x: Int, y: Int): Boolean {
        val a = live.world.get(AVATAR) ?: return false
        val ax = Projection.screenX(a.x, a.y)
        val ay = Projection.screenY(a.x, a.y, a.z)
        return x in ax - DOS_WIDTH / 2 until ax + DOS_WIDTH / 2 && y in ay - DOS_HEIGHT / 2 until ay + DOS_HEIGHT / 2
    }

    /** Un tasto con la lapide della morte: va via e viene il menu. */
    fun closeTombstone() = liveSession()?.closeTombstone()

    /** C'è la lapide della morte: i tasti servono solo a toglierla. */
    val tombstone: Boolean get() = liveSession()?.death == GameSession.Death.TOMBSTONE && worldShown

    /** Si vede il mondo (niente menu, Opzioni o filmato davanti). */
    private val worldShown: Boolean get() = !menu.isOpen && panel == null && !showing

    /**
     * Il mouse si è mosso sul punto ([x], [y]) della finestra: si illumina la risposta sotto, e il puntatore dice dove
     * andrebbe l'Avatar. True se c'è da ridisegnare.
     */
    fun hover(x: Float, y: Float): Boolean {
        val live = liveSession() ?: return false
        val (bx, by) = bufferPoint(x, y) ?: return false
        hovering.point = bx to by
        panel?.let { return it.hover(bx, by) }
        if (menu.isOpen) return menu.hover(bx, by)
        lastView?.let { controls.pointAt(bx, by, it.width, it.height) }
        return live.overlay.hover(bx, by)
    }

    /** La finestra che si sta spostando con il mouse, e la parte di pixel del gioco non ancora fatta. */
    private var grabbed: Int? = null
    private var grabRest = 0f to 0f

    /** La cosa portata dal mouse, e dove è il puntatore (pixel del buffer, con la parte non intera). */
    var carried: ItemDrag? = null
        private set
    private var pointer = 0f to 0f

    /**
     * Il tasto sinistro comincia a trascinare dal punto ([x], [y]) della finestra: la cornice di una finestra (o
     * l'indicatore) si sposta; una cosa in una finestra o sulla mappa si prende (o si dice perché no). True se il
     * trascinamento è loro; altrimenti sposta la vista, come prima.
     */
    fun grab(x: Float, y: Float): Boolean {
        grabbed = null
        carried = null
        if (following) return false // (seguendo il puntatore non si prende niente)
        leftSince = null
        if (slider != null || showing || panel != null) return true // (si trascina il cursore della barra, non la vista)
        if (combatPressed) return true // (in guardia il sinistro para: non prende niente e non sposta la vista)
        if (controls.moveButton) return false // (il tasto che guida l'Avatar non prende le cose)
        val live = liveSession()?.takeIf { !menu.isOpen && !peeking && !it.overlay.blocking && it.targeting == null } ?: return false
        val (bx, by) = bufferPoint(x, y) ?: return false
        grabbed = live.grabWindow(bx, by)
        grabRest = 0f to 0f
        if (grabbed != null) return true
        if (minimap.contains(bx, by)) return true // (la minimappa non si prende e non sposta la vista)
        val where = where() ?: return false
        val (drag, why) = ItemDrag.start(live, where, bx, by)
        why?.let(live.overlay::notice)
        carried = drag
        pointer = bx.toFloat() to by.toFloat()
        return drag != null || why != null
    }

    /** Il mouse trascina di ([dx], [dy]) pixel della finestra: la finestra presa, o la cosa portata, lo segue. True se era loro. */
    fun dragBy(dx: Float, dy: Float): Boolean {
        if (combatPressed) return true
        val zoom = lastFrame?.zoom ?: return grabbed != null || carried != null || slider != null
        slider?.let {
            sliderX += dx / zoom
            it.drag(floor(sliderX).toInt())
            return true
        }
        if (carried != null) {
            pointer = pointer.first + dx / zoom to pointer.second + dy / zoom
            return true
        }
        val item = grabbed ?: return false
        val fx = grabRest.first + dx / zoom
        val fy = grabRest.second + dy / zoom
        val mx = fx.toInt()
        val my = fy.toInt()
        grabRest = fx - mx to fy - my
        if (mx != 0 || my != 0) session.windows?.moveBy(item, mx, my)
        return true
    }

    /** Il tasto sinistro è stato lasciato: la finestra resta dov'è, la cosa portata si lascia dove è il puntatore. */
    fun release() {
        grabbed = null
        slider?.release()
        val drag = carried ?: return
        carried = null
        val where = where() ?: return
        // (Un mucchio: prima la barra chiede quanti.)
        drag.drop(session, where, floor(pointer.first).toInt(), floor(pointer.second).toInt())?.let {
            controls.release()
            session.slider = it
        }
    }

    /**
     * Il punto del mondo sotto il punto ([bx], [by]) del buffer, per il salto mirato (docs/45; aim_point e point_on del
     * fork): sulla cima della cosa disegnata lì se il punto ci cade sopra (allora [Aim.on] è lei), se no a terra davanti
     * a lei; niente con la vista girata.
     */
    internal fun aimPoint(bx: Int, by: Int): Aim? {
        val view = lastView ?: return null
        if (turned != null) return null
        val sx = view.x + bx
        val sy = view.y + by
        val w = session.world
        val on = mapThingAt(bx, by)
        val b = on?.let { w.index(it) }?.let { w.entry(it).bounds() }
            ?: return Aim(Point(2 * sx + 4 * sy, 4 * sy - 2 * sx, 0), 0)
        val x = 2 * sx + 4 * (sy + b.z1)
        val y = 4 * (sy + b.z1) - 2 * sx
        val d = maxOf(x - b.x1, y - b.y1)
        return when {
            d < 0 -> Aim(Point(x, y, b.z1), on)
            b.z1 >= d shr 2 -> Aim(Point(x - d, y - d, b.z1 - (d shr 2)), 0)
            else -> Aim(Point(x, y, b.z1), 0)
        }
    }

    /** La cosa della mappa disegnata più in alto nel punto ([bx], [by]) del buffer dell'ultima immagine (null: niente). */
    fun mapThingAt(bx: Int, by: Int): Int? {
        val view = lastView ?: return null
        val hit = if (turned != null) turnedPick(bx, by) else Picker.pick(session.scene, ::sheet, view.x + bx, view.y + by, cutaway)
        return hit?.let { session.idOf(it.index) }
    }

    /** Il pezzo di mondo dell'ultima immagine, con lo spaccato e gli atlanti (null prima della prima immagine). */
    private fun where(): ItemDrag.Where? = lastView?.takeIf { turned == null }?.let { ItemDrag.Where(it, cutaway, ::sheet, ::hiddenUnder) }

    /** Con la vista girata: la cosa della scena disegnata nel punto ([bx], [by]) dell'ultima immagine (dai segni del disegno). */
    private fun turnedPick(bx: Int, by: Int): SceneItem? {
        val w = lastView?.width ?: return null
        if (bx < 0 || by < 0 || bx >= w || by * w + bx >= marks.ids.size) return null
        return marks.items.getOrNull(marks.ids[by * w + bx] - 1)
    }

    /** Il punto del buffer dove cade la cosa [id] (sulla sua posizione, mezza cella più in là), con la vista girata [xf]. */
    private fun turnedPoint(xf: Xform, id: Int): Pair<Int, Int>? {
        val it = session.world.get(id) ?: return null
        return xf.toScreen(it.x - 16, it.y - 16, it.z)
    }

    /** L'Avatar era in guardia all'ultimo aggiornamento. */
    private var wasFighting = false

    /** L'Avatar della partita che si guida è in guardia. */
    val fighting: Boolean get() = guiding && liveSession()?.world?.inCombat(AVATAR) == true

    /** Il sinistro è stato premuto in guardia: non è un clic né un trascinamento, fino a quando si lascia. */
    private var combatPressed = false

    /** Niente davanti al mondo: menu, Opzioni, filmato, barra, domanda o pagina aperta. */
    private val worldFree: Boolean
        get() = worldShown && slider == null && liveSession()?.let { it.overlay.blocking || it.targeting != null } != true

    /**
     * Il sinistro premuto nel punto ([x], [y]) della finestra al tempo [now] (millisecondi): in guardia, fuori dalle
     * finestre, para o colpisce (doppio clic) invece di guardare o prendere (WORLD.C). True se era suo.
     */
    fun combatPress(x: Float, y: Float, now: Long): Boolean {
        val live = liveSession() ?: return false
        if (!fighting || !worldFree) return false
        val (bx, by) = bufferPoint(x, y) ?: return false
        if (live.windowHit(bx, by) != null) return false
        lastView?.let { controls.pointAt(bx, by, it.width, it.height) }
        val game = live.game
        if (clickFights && game != null && !minimap.contains(bx, by)) {
            // (docs/50: in guardia un clic su una persona viva la attacca, altrove cammina se si cammina a clic.)
            val id = mapThingAt(bx, by)
            if (id != null && game.attackable(id, anyone = true)) {
                game.orderFight(id)
                combatPressed = true
                return true
            }
            if (options.clickWalk) {
                aimPoint(bx, by)?.let { game.orderWalk(it.at) }
                combatPressed = true
                return true
            }
        }
        val a = live.game?.avatar
        controls.combatLeftPress(now, a?.dir, a?.blocking() == true)
        combatPressed = true
        return true
    }

    /** Il sinistro lasciato: smette di parare. */
    fun leftRelease() {
        liveSession()?.game?.fightRelease()
        controls.leftRelease()
        combatPressed = false
        leftSince = null
        if (following) {
            following = false
            controls.moveButton = false
            swallowClick = true // (lasciare dopo aver seguito non è un clic)
        }
    }

    /**
     * Il destro premuto al tempo [now]: un doppio clic sull'Avatar estrae o ripone l'arma, altrove in guardia calcia
     * (allora non cammina); altrimenti tenuto fa camminare, come [moveButton].
     */
    fun rightPress(now: Long) {
        liveSession()?.takeIf { it.targeting != null && worldShown && slider == null }?.let { return it.endTargeting(0) } // (rinuncia)
        if (modern && worldFree && !fighting) {
            // (Comandi moderni: il destro guarda quello che c'è sotto il puntatore.)
            val live = liveSession() ?: return
            val (bx, by) = controls.pointerAt ?: return
            when (val w = live.windowHit(bx, by)) {
                is GumpWindows.Hit.Item -> live.look(w.id)
                null -> if (!minimap.contains(bx, by)) mapThingAt(bx, by)?.let { live.look(hiddenUnder(bx, by, it)) }
                else -> Unit
            }
            return
        }
        if (guiding && worldFree && controls.rightPress(now, fighting)) return
        moveButton(true)
    }

    /** C, F, G: arma, colpo, calcio (solo guidando l'Avatar, con il mondo libero). True se valeva. */
    fun combatKey(what: Char): Boolean {
        if (!guiding || !worldFree) return false
        when (what) {
            'C' -> controls.toggleCombat()
            'F' -> {
                // (docs/50: con il combattimento a clic, il nemico più vicino; se non c'è, dritto come sempre.)
                val game = liveSession()?.game
                val foe = if (clickFights && game?.mayOrder() == true) game.nearestFoe() else null
                if (foe != null && game != null) {
                    game.orderFight(foe)
                    game.fightRelease() // (un colpo per pressione)
                } else controls.attack()
            }
            'G' -> controls.kick()
            else -> return false
        }
        return true
    }

    /**
     * Il fotogramma del puntatore del gioco (U8MOUSE.SHP) mentre si guida l'Avatar: la freccia blu verso dove andrebbe,
     * rossa in guardia; null altrimenti (il puntatore del sistema).
     */
    fun pointerFrame(): Int? {
        if (liveSession()?.targeting != null && worldShown && slider == null && !peeking) return TARGET_POINTER
        if (!guiding || !worldFree) return null
        val (sector, reach) = controls.aimNow() ?: return null
        return Controls.pointerFrame(sector, reach, fighting)
    }

    /** Quanti pixel della finestra fa un pixel del gioco nell'ultima immagine (1 prima della prima). */
    fun lastZoom(): Float = lastFrame?.zoom ?: 1f

    /** Gli atlanti dei puntatori del gioco (null se non sono stati estratti). */
    val pointers: SpriteSheet? get() = cursors

    /** Il tasto destro del mouse premuto o lasciato: tenuto, l'Avatar va verso il puntatore; nel menu torna indietro. */
    fun moveButton(pressed: Boolean) {
        if (panel != null) {
            if (pressed) closeOptions()
            return
        }
        if (showing) {
            if (pressed) skipShow()
            return
        }
        if (slider != null) {
            if (pressed) sliderCancel()
            return
        }
        if (menu.isOpen) {
            if (pressed) menuAction(if (menu.isOpen) menu.escape() else null)
            return
        }
        controls.moveButton = pressed && guiding
    }

    /** Si chiede di uscire dal gioco (Sì nella domanda): chi apre la finestra la chiude. */
    var onQuit: () -> Unit = {}

    /** Esc: apre il menu, o torna indietro di un livello. */
    fun escape() {
        if (panel != null) return closeOptions()
        if (showing) return skipShow()
        if (slider != null) return sliderCancel()
        if (peeking) return backToAvatar()
        val live = liveSession() ?: return
        if (live.targeting != null && !menu.isOpen) return live.endTargeting(0) // (il mirino: rinuncia, non apre il menu)
        controls.release() // (l'Avatar si ferma: i tasti tenuti non contano più)
        menuAction(menu.escape())
    }

    /** J: il diario per scrivere (salvare). */
    fun diary() {
        if (liveSession() == null) return
        controls.release()
        menu.open(MenuBook.Page.WRITE)
    }

    /** Alt-X: la domanda per uscire. */
    fun askQuit() {
        controls.release()
        menu.open(MenuBook.Page.QUIT)
    }

    /** Un tasto con il menu aperto: i numeri scelgono una voce, S/Y o Invio e N rispondono alla domanda. */
    fun menuNumber(n: Int) = menuAction(menu.number(n))

    fun menuYes() = menuAction(menu.yes())

    fun menuNo() = menuAction(menu.no())

    /** Una lettera scritta con il menu aperto (la descrizione di un salvataggio). */
    fun menuType(c: Char) = menu.type(c)

    fun menuBackspace() = menu.backspace()

    /** Frecce o PagSu e PagGiù con il menu aperto: le doppie pagine del diario. */
    fun menuTurn(d: Int) = menu.turn(d)

    private fun menuAction(a: MenuBook.Action?) {
        when (a) {
            MenuBook.Action.Quit -> onQuit()
            is MenuBook.Action.Save -> save(a.slot, a.description)
            is MenuBook.Action.Load -> {
                choosing = false
                load(a.slot)
            }
            MenuBook.Action.Close -> if (choosing) {
                choosing = false
                if (session.needsName) beginNewGame()
            }
            MenuBook.Action.Intro -> playFilm(INTRO, FilmPlayer.After.MENU)
            MenuBook.Action.Credits -> rollCredits()
            MenuBook.Action.Options -> openOptions(fromMenu = true)
            is MenuBook.Action.Name -> {
                session.nameAvatar(a.name)
                menu.avatar = a.name
            }
            else -> Unit
        }
    }

    /** Salva la partita nel posto [slot] del diario e chiude il menu; se non si può, il diario resta aperto. */
    private fun save(slot: Int, description: String) {
        val done = writeSave(slot, description)
        notice = if (done) "Salvato nel posto ${slot + 1}." else notice
        if (done) menu.close() else menu.open(MenuBook.Page.WRITE)
    }

    /** Scrive il salvataggio nel posto [slot], con il file accanto; se non si può, [notice] dice perché. True se fatto. */
    private fun writeSave(slot: Int, description: String): Boolean {
        val save = session.snapshot()
        val folder = slots
        notice = when {
            folder == null -> "Il diario non ha una cartella dove salvare."
            save == null -> "Si salva solo in una partita con l'Avatar."
            else -> runCatching { folder.write(slot, description, save, session.game?.let { g -> { print: Long -> g.extra(print) } }) }
                .exceptionOrNull()?.let { "Salvataggio non riuscito: ${it.message}" }
        }
        return notice == null
    }

    /**
     * F7: salva al volo nel posto rapido (U8SAVE.999, come il fork), non durante una scena o con una domanda o una
     * pagina aperta (lo stato degli script non si salva).
     */
    fun quickSave() {
        val live = liveSession() ?: return
        if (menu.isOpen || panel != null || showing || peeking) return
        if (live.game?.inStasis() == true || live.overlay.blocking || live.targeting != null || live.death != GameSession.Death.ALIVE) {
            notice = "Non adesso."
            return
        }
        if (writeSave(SaveSlots.QUICK, "Quick save")) notice = "Salvato al volo (F8 per ricaricare)."
    }

    /** F8: ricarica il salvataggio rapido (anche dopo la morte); se non c'è, un avviso. */
    fun quickLoad() {
        if (showing || panel != null) return
        if (slots?.read(SaveSlots.QUICK) == null) {
            notice = "Nessun salvataggio rapido da caricare."
            return
        }
        load(SaveSlots.QUICK)
    }

    /** La partita, se l'Avatar si può guidare adesso (mondo libero, nessuno script lo tiene fermo). */
    private fun handsFree(): GameSession? =
        liveSession()?.takeIf { guiding && worldFree && it.game?.inStasis() == false && it.death == GameSession.Death.ALIVE }

    /** I: apre lo zaino dell'Avatar (il suo script apre la finestra). */
    fun backpack(): Boolean {
        val live = handsFree() ?: return false
        val bag = live.game?.backpack()
        if (bag == null) notice = "Nessuno zaino." else live.use(bag)
        return true
    }

    /** Z: la paperdoll (lo script dell'Avatar la apre). */
    fun paperdoll(): Boolean {
        val live = handsFree() ?: return false
        live.use(AVATAR)
        return true
    }

    /**
     * K, B, R: usa la prima cosa con la shape [shape] che porta l'Avatar, guardando dentro ogni borsa quando la
     * incontra (WORLD.C, il tasto K), come con un doppio clic: il portachiavi, il sacco a pelo, l'oggetto del richiamo.
     */
    fun useCarried(shape: Int): Boolean {
        val live = handsFree() ?: return false
        val w = live.world
        val todo = ArrayDeque(w.contents(AVATAR))
        while (todo.isNotEmpty()) {
            val id = todo.removeFirst()
            if (w.get(id)?.shape == shape) {
                live.use(id)
                return true
            }
            w.contents(id).asReversed().forEach(todo::addFirst)
        }
        return true
    }

    /** Invio (o A del pad con una frase che aspetta): le frasi passano alla pagina dopo o finiscono. True se c'erano. */
    fun skipBarks(): Boolean {
        val live = liveSession()?.takeIf { worldShown && slider == null && !peeking && !it.overlay.blocking } ?: return false
        val vm = live.game?.vm ?: return false
        if (!live.overlay.barking) return false
        live.overlay.skipBarks(vm)
        return true
    }

    /** Una frase aspetta un tasto (ritmo "A tasto") e non c'è una domanda. */
    val waitingBark: Boolean get() = session.overlay.let { it.pace == 0 && it.barking && !it.blocking }

    /** Backspace: mette via pagine e frasi (non le domande) e chiude le finestre, come "chiudi tutto" dell'originale. */
    fun closeAll(): Boolean {
        val live = liveSession()?.takeIf { worldShown && slider == null && !peeking } ?: return false
        val vm = live.game?.vm ?: return false
        val closed = live.overlay.closeAll(vm)
        return live.closeWindows() || closed
    }

    /** Carica la partita del posto [slot] (il primo: la partita nuova) e la riapre sulla mappa dell'Avatar. */
    private fun load(slot: Int) {
        val loaded = if (slot == 0) {
            newGame
        } else {
            val bytes = slots?.read(slot)
            bytes?.let { runCatching { newGame.withSave(it) }.getOrNull() }
        }
        menu.close()
        if (loaded == null) {
            notice = "Il posto ${slot + 1} non si può caricare."
            return
        }
        game = loaded
        notice = if (slot == SaveSlots.QUICK) "Caricato il salvataggio rapido." else "Caricato il posto ${slot + 1}."
        start()
        // Quello che il salvataggio dell'originale non tiene, dal file accanto (se va con questo salvataggio).
        val bytes = if (slot == 0) null else slots?.read(slot)
        val text = if (slot == 0) null else slots?.readExtra(slot)
        if (bytes != null && text != null) session.game?.applyExtra(text, Extra.fingerprint(bytes))
    }

    /** In questa mappa i tasti di movimento guidano l'Avatar (se no spostano la vista). */
    val guiding: Boolean get() = liveSession()?.hasAvatar == true && !peeking

    /** Un tasto da 1 a 9 sceglie la risposta [n] (da 0). True se c'era. */
    fun answer(n: Int): Boolean = liveSession()?.key(n) == true

    /** C'è una domanda o una pagina aperta: i tasti dei numeri servono a rispondere. */
    val asking: Boolean get() = liveSession()?.overlay?.blocking == true

    private fun liveSession(): GameSession? = session.takeIf { it.scripted }

    /** Il punto della finestra nel buffer dell'ultima immagine (pixel del gioco); null se non c'è ancora un'immagine. */
    /** Il puntatore del pad (docs/27): disegnato da noi dove quello del sistema non si può mettere (che è nascosto). */
    /** Dove è disegnato l'anello del salto mirato nell'ultima immagine (pixel del buffer), o null. */
    internal var leapRing: Pair<Int, Int>? = null

    /** Il punto del buffer dell'anello: il punto sotto il puntatore, se un salto mirato ci arriva; null se no. */
    private fun leapRingAt(live: GameSession): Pair<Int, Int>? {
        val (bx, by) = controls.pointerAt ?: return null
        val view = lastView ?: return null
        if (live.windowHit(bx, by) != null || minimap.contains(bx, by)) return null
        val game = live.game ?: return null
        val avatar = game.avatar ?: return null
        val aim = aimPoint(bx, by) ?: return null
        if (!avatar.leapReaches(game.world, aim)) return null
        return Projection.screenX(aim.at.x, aim.at.y) - view.x to Projection.screenY(aim.at.x, aim.at.y, aim.at.z) - view.y
    }

    /** Una cornice gialla intorno a [r] (pixel del buffer). */
    private fun frame(target: FrameBuffer, r: ScreenRect) {
        val x0 = r.x - 1
        val y0 = r.y - 1
        val x1 = r.x + r.width
        val y1 = r.y + r.height
        fun dot(x: Int, y: Int) {
            if (x in 0 until target.width && y in 0 until target.height) target.argb[y * target.width + x] = Hover.YELLOW
        }
        for (x in x0..x1) { dot(x, y0); dot(x, y1) }
        for (y in y0..y1) { dot(x0, y); dot(x1, y) }
    }

    /** Un anello giallo schiacciato, sottile e tratteggiato, centrato in ([cx], [cy]). */
    private fun drawLeapRing(target: FrameBuffer, cx: Int, cy: Int) {
        val dashCount = 12 // Numero di trattini lungo tutto l'anello
        val sector = (2.0 * PI) / dashCount

        for (dy in -6..6) for (dx in -12..12) {
            val r = (dx * dx) / 144f + (dy * dy) / 36f
            // Fascia molto stretta attorno a 0.725f per ottenere un tratto di circa 1 pixel
            if (r !in 0.67f..0.78f) continue

            // Angolo normalizzato sull'ellisse (0..2π) per spaziatura uniforme tra lati e vertici
            var angle = atan2(dy / 6.0, dx / 12.0)
            if (angle < 0.0) angle += 2.0 * PI

            // Disegna solo la prima metà di ogni settore (50% pieno, 50% vuoto)
            if ((angle % sector) >= sector * 0.5) continue

            val x = cx + dx
            val y = cy + dy
            if (x in 0 until target.width && y in 0 until target.height) {
                target.argb[y * target.width + x] = LEAP_YELLOW
            }
        }
    }

    private fun drawPadPointer(target: FrameBuffer) {
        if (!padInput.ownsPointer) return
        val (x, y) = padInput.pointer
        val (bx, by) = bufferPoint(x.toFloat(), y.toFloat()) ?: return
        cursors?.draw(pointerFrame() ?: PAD_DOT, bx, by, false, target)
    }

    /** Il punto della finestra al centro del pixel ([bx], [by]) del buffer dell'ultima immagine. */
    private fun windowPoint(bx: Int, by: Int): Pair<Float, Float>? {
        val frame = lastFrame ?: return null
        return (bx + 0.5f) * frame.zoom + frame.offsetX to (by + 0.5f) * frame.zoom + frame.offsetY
    }

    /** Il punto della finestra sull'Avatar (null se non si vede): R3 ci porta il puntatore del pad. */
    fun avatarPoint(): Pair<Float, Float>? {
        val s = liveSession()?.takeIf { guiding } ?: return null
        val view = lastView ?: return null
        val r = s.rectOf(AVATAR) ?: return null
        turned?.let { xf -> turnedPoint(xf, AVATAR)?.let { (fx, fy) -> return windowPoint(fx, fy - r.height / 2) } }
        return windowPoint(r.x + r.width / 2 - view.x, r.y + r.height / 2 - view.y)
    }

    /** La risposta [step] più in là di quella illuminata (la croce del pad): il punto della finestra su di lei. */
    fun answerStep(step: Int): Pair<Float, Float>? =
        liveSession()?.overlay?.answerStep(step)?.let { (bx, by) -> windowPoint(bx, by) }

    private fun bufferPoint(x: Float, y: Float): Pair<Int, Int>? {
        val frame = lastFrame ?: return null
        return floor((x - frame.offsetX) / frame.zoom).toInt() to floor((y - frame.offsetY) / frame.zoom).toInt()
    }

    /** La riga in alto: mappa, posizione nel mondo al centro (a livello del suolo), zoom, tetti. */
    fun status(width: Int, height: Int): String {
        val sx = camera.centreX
        val sy = camera.centreY
        val zoom = camera.zoom(width, height)
        val zoomText = if (zoom == floor(zoom)) "${zoom.toInt()}x" else "${zoom}x"
        val roofs = cutaway?.let { "tagliati sopra ${it + 1}" } ?: "tutti"
        val empty = if (isEmpty) " · niente da mostrare" else ""
        val live = when {
            liveSession()?.death == GameSession.Death.TOMBSTONE -> " · l'Avatar è morto: un tasto qualsiasi"
            liveSession()?.death?.let { it != GameSession.Death.ALIVE } == true -> " · l'Avatar è morto"
            liveSession()?.targeting != null -> " · scegli con il mirino: clic sceglie, Esc o tasto destro rinuncia"
            peeking -> " · guardi la mappa com'è adesso, gioco fermo (Avatar nella mappa ${session.playMap}) · PagSu e PagGiù: altre mappe · Home o Esc: torna all'Avatar"
            fighting -> " · in guardia: doppio clic o F colpisce, sinistro o Ctrl para, doppio destro o G calcia · C o doppio destro sull'Avatar: riponi l'arma"
            guiding -> " · C: arma · tasto destro o frecce: cammina (Maiuscolo: corre) · Spazio o due tasti: salta · clic: guarda, doppio clic: usa · I: zaino · Z: paperdoll · Esc: menu · J: diario · F7, F8: salva e carica al volo"
            liveSession() != null -> " · clic: guarda, doppio clic: usa · Esc: menu"
            else -> ""
        }
        val said = notice?.let { " · $it" } ?: ""
        return "Mappa $map · x ${2 * sx + 4 * sy} y ${4 * sy - 2 * sx} · zoom $zoomText · tetti: $roofs$empty$live$said"
    }

    /** Comincia la partita di [game] sulla mappa dell'Avatar (o sulla prima mappa piena). */
    private fun start() {
        controls.release()
        healthBars.reset()
        audio?.stopAll()
        val overlay = ScriptOverlay({ fonts.getOrPut(it) { game.font(it, decode) } }, { gumps.getOrPut(it) { game.gump(it, decode) } }, ::tr)
        val windows = GumpWindows(game.typeFlags, { gumps.getOrPut(it) { game.gump(it, decode) } }, ::sheet, game::gumpArea) { fonts.getOrPut(it) { game.font(it, decode) } }
        // (docs/51: lo zaino dell'Avatar a caselle, con l'inventario migliore)
        windows.gridFor = { id -> options.betterInventory && liveSession()?.game?.backpack() == id }
        val first = game.avatar()?.first?.takeIf { it in maps } ?: maps.firstOrNull() ?: 0
        game.mapFixes = options.mapFixes // (prima di caricare la prima mappa)
        session = GameSession(game, first, overlay, audio, windows, ::tr)
        applyOptions()
        menu.avatar = session.avatarName
        refreshView()
        if (!askName || !session.needsName) return
        // All'apertura, con dei salvataggi nel diario, prima si sceglie: un salvataggio o "The Beginning..." (docs/35).
        if (firstStart && slots?.list()?.any { it.slot > 0 && it.exists } == true) {
            firstStart = false
            choosing = true
            menu.open(MenuBook.Page.READ)
            return
        }
        firstStart = false
        beginNewGame()
    }

    /** La partita nuova aspetta che l'Avatar abbia un nome: prima il filmato, poi "Give thy name:". */
    private fun beginNewGame() {
        if (!playFilm(INTRO, FilmPlayer.After.NAME)) menu.open(MenuBook.Page.NAME)
    }


    /** Rifà disegno e limiti per il mondo che la sessione mostra adesso, con la vista sull'Avatar se c'è. */
    private fun refreshView() {
        gameFocus = null
        turn.reset() // (cambiando mappa o caricando la vista torna al lato originale)
        scene = session.scene
        painter = WorldPainter(
            scene,
            { i -> session.world.let { w -> w.overlay(w.id(i)) } },
            { i -> session.game?.fadeIn(session.world.id(i)) ?: 256 }, // (le creature che compaiono piano, docs/39)
        ) { sheet(it) }.also { p ->
            // (Il movimento morbido, docs/47: solo le figure che scivolano.)
            p.nudge = { i -> if (glides.isEmpty) null else glides.offset(session.world.id(i), nowMs()) }
        }
        glides.clear()
        val bounds = scene.bounds()
        limits = bounds?.let { ScreenRect(it.x - MARGIN, it.y - MARGIN, it.width + 2 * MARGIN, it.height + 2 * MARGIN) }
        val focus = session.world.get(AVATAR)?.takeIf { !session.world.isVoid(AVATAR) }
        when {
            focus != null -> camera.lookAt(focus.x, focus.y, focus.z)
            bounds != null -> {
                camera.centreX = bounds.x + bounds.width / 2
                camera.centreY = bounds.y + bounds.height / 2
            }
            else -> {
                camera.centreX = 0
                camera.centreY = 0
            }
        }
    }

    private fun sheet(shape: Int): SpriteSheet? =
        (if (shape == Outfit.AVATAR_SHAPE) avatarDress.dressed else null) ?: sheets.getOrPut(shape) { game.spriteSheet(shape, decode) }

    /** L'Avatar vestito con quello che indossa (docs/46); usa gli atlanti originali. */
    private val avatarDress by lazy { AvatarDress(game.colours, game::anim) { shape -> sheets.getOrPut(shape) { game.spriteSheet(shape, decode) } } }

    /** L'atlante dell'Avatar vestito adesso, o null (per i test). */
    internal val dressedAvatar: SpriteSheet? get() = avatarDress.dressed

    companion object {
        /** I colori dell'anello del salto mirato (docs/45). */
        /** Il sinistro tenuto tanto a terra fa seguire il puntatore (comandi moderni, docs/48). */
        private const val HOLD_MS = 300L

        private const val LEAP_YELLOW = 0xFFFFD83A.toInt()
        private const val LEAP_EDGE = 0xFF3A2A00.toInt()

        /** Oltre questa distanza dall'Avatar un effetto non si sente col suono nello spazio (docs/42). */
        const val SOUND_REACH = 1600f

        /** I colori della tempesta (opzione tempesta 0, 1, 2: docs/33). */
        val STORM_NAMES = listOf("Originale", "Leggera", "Nessuna")

        /** Il ritmo delle frasi, nell'ordine del valore di `frasi`. */
        val PACE_NAMES = listOf("A tasto", "Normali", "Lente")

        /** Quello che si vede sotto il puntatore, nell'ordine del valore di `sotto_puntatore`. */
        val HOVER_NAMES = listOf("Niente", "Contorno", "Contorno e nome")

        /** Il puntatore del pad fuori dal gioco (menu, Opzioni): il puntino di U8MOUSE.SHP, come mouse::DOT del fork. */
        const val PAD_DOT = 24

        /** Quanto si può andare oltre i bordi della mappa, in pixel del gioco. */
        const val MARGIN = 200

        /** Il nome del filmato iniziale nella cartella estratta (films/intro.json). */
        const val INTRO = "intro"

        /** Le shape del portachiavi, del sacco a pelo e dell'oggetto del richiamo (classi KEYRING, BEDROLL, RECALL). */
        const val KEYRING = 79
        const val BEDROLL = 534
        const val RECALL = 833

        /** Il foglio di traduzione, accanto alla cartella estratta (games/u8/traduzione.csv). */
        const val SHEET = "traduzione.csv"

        /** Il filmato finale (films/endgame.json). */
        const val ENDGAME = "endgame"

        /** Il puntatore del mirino in U8MOUSE.SHP. */
        const val TARGET_POINTER = 34

        /** Lo schermo dell'originale, dove arrivava il suo mirino. */
        private const val DOS_WIDTH = 320
        private const val DOS_HEIGHT = 200
        private val CUTAWAYS = listOf(null, 39, 79, 119)
    }
}
