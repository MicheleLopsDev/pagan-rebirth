// Porting di una parte di crates/u8view/src/settings.rs del fork: le voci che in Kotlin fanno già qualcosa.
package io.github.michelelopsdev.paganrebirth.ui

import kotlin.math.pow
import kotlin.math.roundToInt

data class GameOptions(
    val zoom: Float = 0f,
    val fullscreen: Boolean = true,
    val gamma: Float = 1f,
    val music: Boolean = true,
    val effects: Boolean = true,
    val footsteps: Boolean = true,
    val voices: Boolean = true,
    val volume: Float = 1f,
    val ambience: Float = 0.5f,
    val leftHanded: Boolean = false,
    val classicClimbing: Boolean = true,
    val language: String = ITALIAN,
    val pad: Boolean = true,
    val padSpeed: Float = 0.5f,
    val padDeadzone: Float = 0.2f,
    val padSwap: Boolean = false,
    val filter: GameFilter = GameFilter.PIXEL,
    val lights: Boolean = true,
    val lampShadows: Boolean = true,
    val turnView: Boolean = false,
    val roadKeys: Boolean = false,
    val fanfare: Boolean = true,
    val storm: Int = 1,
    val enemyHealth: Boolean = true,
    val noticeFar: Boolean = true,
    val talkTruce: Boolean = true,
    val mapFixes: Boolean = true,
    val barkShade: Boolean = true,
    val barkPace: Int = 2,
    val hoverMode: Int = 2,
    val tabScanMode: Int = 2,
    val textSize: Int = 1,
    val padActions: Map<Btn, PadAction> = DEFAULT_ACTIONS,
    val avatarOutline: Int = 3,
    val practice: Boolean = true,
    val sleepUntil: Boolean = true,
    val monsterFade: Boolean = true,
    val avoidFlames: Boolean = true,
    val pathReveal: Boolean = true,
    val puzzleSpots: Boolean = true,
    val pentacleReach: Boolean = true,
    val pentacleSnap: Boolean = true,
    val betterSound: Boolean = true,
    val betterMusic: Boolean = true,
    val spatialSound: Boolean = true,
    val minimap: Boolean = true,
    val shadows: Boolean = true,
    val aimedJump: Boolean = true,
    val showArmour: Boolean = true,
    val showHelm: Boolean = true,
    val magicGlow: Boolean = true,
    val smoothMoves: Boolean = true,
    val modernControls: Boolean = false,
    val clickWalk: Boolean = true,
    val holdWalk: Boolean = true,
    val pickThings: Boolean = true,
    val clickFight: Boolean = true,
    val touchButtons: Boolean = true,
    val touchClear: Float = 0.4f,
    val touchRow: Boolean = false,
    val stickAt: Pair<Float, Float> = DEFAULT_STICK_AT,
    val buttonsAt: Pair<Float, Float> = DEFAULT_BUTTONS_AT,
    val padButtonsAt: Map<String, Pair<Float, Float>> = emptyMap(),
    val touchSetup: Boolean = false,
    val hiddenKeys: Boolean = true,
    val betterInventory: Boolean = true,
    val questJournal: Boolean = true,
    val mapGuide: Boolean = true,
    val recallAbove: Boolean = true,
) {
    fun resetTouchLayout(): GameOptions = copy(
        stickAt = DEFAULT_STICK_AT,
        buttonsAt = DEFAULT_BUTTONS_AT,
        padButtonsAt = emptyMap(),
    )

    fun toText(): String = buildString {
        append("# Opzioni di Pagan Rebirth (scritte dal gioco; si possono cambiare a gioco chiuso)\n")
        append("zoom = ${fmt(zoom, 2)}\n")
        append("music = $music\neffects = $effects\nfootsteps = $footsteps\nvoices = $voices\n")
        append("volume = ${fmt(volume, 2)}\nambience = ${fmt(ambience, 1)}\n")
        append("fullscreen = $fullscreen\n$FULLSCREEN_DEFAULT_KEY = true\nleft_handed = $leftHanded\ngamma = ${fmt(gamma, 1)}\n")
        append("climbing = ${if (classicClimbing) "classic" else "enhanced"}\n")
        append("lingua = $language\n")
        append("pad = $pad\npad_velocita = ${fmt(padSpeed, 1)}\npad_zona_morta = ${fmt(padDeadzone, 2)}\npad_scambia = $padSwap\n")
        append("filtro = ${filter.key}\nluci = $lights\nombre_lampade = $lampShadows\nvista_ruotabile = $turnView\n")
        append("tasti_strade = $roadKeys\nfanfara = $fanfare\ntempesta = $storm\nsalute_nemici = $enemyHealth\n")
        append("nemici_attenti = $noticeFar\ntregua = $talkTruce\ncorrezioni_mappe = $mapFixes\n")
        append("sfondo_frasi = $barkShade\nfrasi = $barkPace\nsotto_puntatore = $hoverMode\ntesto = $textSize\nscansione_tab=$tabScanMode\n")
        append("contorno_avatar = $avatarOutline\nallenamento = $practice\ndormire_fino = $sleepUntil\n")
        for (b in REMAPPABLE) append("pad_${b.name.lowercase()} = ${(padActions[b] ?: DEFAULT_ACTIONS.getValue(b)).key}\n")
        append("chiavi_nascoste = $hiddenKeys\nrichiamo_avatar = $recallAbove\ninventario_migliore = $betterInventory\ndiario_missioni = $questJournal\nmappa_guida = $mapGuide\n")
        append("mostri_sfumati = $monsterFade\nevita_fiamme = $avoidFlames\nsentiero = $pathReveal\n")
        append("punti_rompicapi = $puzzleSpots\npentacolo_portata = $pentacleReach\npentacolo_posto = $pentacleSnap\n")
        append("suono_pulito = $betterSound\nmusica_soundfont = $betterMusic\nsuono_spazio = $spatialSound\nminimappa = $minimap\nombre = $shadows\n")
        append("salto_mirato = $aimedJump\narmatura = $showArmour\nelmo = $showHelm\nbagliore_magico = $magicGlow\nmovimento_morbido = $smoothMoves\n")
        append("comandi_moderni = $modernControls\nclic_cammina = $clickWalk\ntenere_segue = $holdWalk\nscorrere_cose = $pickThings\ncombattere_a_clic = $clickFight\n")
        append("bottoni_tocco = $touchButtons\ntocco_trasparenza = ${fmt(touchClear, 1)}\nbottoni_in_riga = $touchRow\ntocco_stick = ${place(stickAt)}\ntocco_bottoni = ${place(buttonsAt)}\ncomandi_tocco_di_serie = $touchSetup\n")
        for ((name, at) in padButtonsAt.toSortedMap()) append("tocco_$name = ${place(at)}\n")
    }

    fun gammaTable(): IntArray? {
        if (gamma == 1f) return null
        return IntArray(256) { (255.0 * (it / 255.0).pow(1.0 / gamma)).roundToInt().coerceIn(0, 255) }
    }

    companion object {
        val DEFAULT_STICK_AT: Pair<Float, Float> = 0.066f to 1.000f
        val DEFAULT_BUTTONS_AT: Pair<Float, Float> = 0.049f to 0.060f
        const val FILE = "opzioni.txt"
        private const val FULLSCREEN_DEFAULT_KEY = "schermo_intero_di_serie"
        const val ITALIAN = "it"
        const val ENGLISH = "en"
        private val PAD_KEYS: Map<String, Btn> = REMAPPABLE.associateBy { "pad_${it.name.lowercase()}" }

        fun parse(text: String): GameOptions {
            var o = GameOptions()
            for (line in text.lines()) {
                val (k, v) = line.split('=', limit = 2).takeIf { it.size == 2 }?.map { it.trim() } ?: continue
                val on = v == "true"
                o = when (k) {
                    "zoom" -> o.copy(zoom = v.toFloatOrNull()?.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: o.zoom)
                    "music" -> o.copy(music = on)
                    "effects" -> o.copy(effects = on)
                    "footsteps" -> o.copy(footsteps = on)
                    "voices" -> o.copy(voices = on)
                    "volume" -> o.copy(volume = v.toFloatOrNull()?.coerceIn(0f, 1f) ?: o.volume)
                    "ambience" -> o.copy(ambience = v.toFloatOrNull()?.coerceIn(0f, 1f) ?: o.ambience)
                    "fullscreen" -> o.copy(fullscreen = on)
                    "left_handed" -> o.copy(leftHanded = on)
                    "gamma" -> o.copy(gamma = v.toFloatOrNull()?.coerceIn(0.3f, 3f) ?: o.gamma)
                    "climbing" -> o.copy(classicClimbing = v != "enhanced")
                    "lingua" -> o.copy(language = if (v == ENGLISH) ENGLISH else ITALIAN)
                    "pad" -> o.copy(pad = on)
                    "pad_velocita" -> o.copy(padSpeed = v.toFloatOrNull()?.coerceIn(0.1f, 1f) ?: o.padSpeed)
                    "pad_zona_morta" -> o.copy(padDeadzone = v.toFloatOrNull()?.coerceIn(0.05f, 0.5f) ?: o.padDeadzone)
                    "pad_scambia" -> o.copy(padSwap = on)
                    "filtro" -> o.copy(filter = GameFilter.of(v))
                    "luci" -> o.copy(lights = on)
                    "ombre_lampade" -> o.copy(lampShadows = on)
                    "vista_ruotabile" -> o.copy(turnView = on)
                    "tasti_strade" -> o.copy(roadKeys = on)
                    "fanfara" -> o.copy(fanfare = on)
                    "salute_nemici" -> o.copy(enemyHealth = on)
                    "nemici_attenti" -> o.copy(noticeFar = on)
                    "tregua" -> o.copy(talkTruce = on)
                    "correzioni_mappe" -> o.copy(mapFixes = on)
                    "sfondo_frasi" -> o.copy(barkShade = on)
                    in PAD_KEYS -> o.copy(padActions = o.padActions + (PAD_KEYS.getValue(k) to (PadAction.of(v) ?: DEFAULT_ACTIONS.getValue(PAD_KEYS.getValue(k)))))
                    "allenamento" -> o.copy(practice = on)
                    "dormire_fino" -> o.copy(sleepUntil = on)
                    "mostri_sfumati" -> o.copy(monsterFade = on)
                    "evita_fiamme" -> o.copy(avoidFlames = on)
                    "sentiero" -> o.copy(pathReveal = on)
                    "punti_rompicapi" -> o.copy(puzzleSpots = on)
                    "pentacolo_portata" -> o.copy(pentacleReach = on)
                    "pentacolo_posto" -> o.copy(pentacleSnap = on)
                    "suono_pulito" -> o.copy(betterSound = on)
                    "musica_soundfont" -> o.copy(betterMusic = on)
                    "suono_spazio" -> o.copy(spatialSound = on)
                    "minimappa" -> o.copy(minimap = on)
                    "ombre" -> o.copy(shadows = on)
                    "salto_mirato" -> o.copy(aimedJump = on)
                    "armatura" -> o.copy(showArmour = on)
                    "elmo" -> o.copy(showHelm = on)
                    "bagliore_magico" -> o.copy(magicGlow = on)
                    "movimento_morbido" -> o.copy(smoothMoves = on)
                    "comandi_moderni" -> o.copy(modernControls = on)
                    "clic_cammina" -> o.copy(clickWalk = on)
                    "tenere_segue" -> o.copy(holdWalk = on)
                    "scorrere_cose" -> o.copy(pickThings = on)
                    "combattere_a_clic" -> o.copy(clickFight = on)
                    "bottoni_tocco" -> o.copy(touchButtons = on)
                    "bottoni_in_riga" -> o.copy(touchRow = on)
                    "tocco_stick" -> o.copy(stickAt = place(v) ?: o.stickAt)
                    "tocco_bottoni" -> o.copy(buttonsAt = place(v) ?: o.buttonsAt)
                    in TOUCH_PAD_KEYS -> place(v)?.let { o.copy(padButtonsAt = o.padButtonsAt + (k.removePrefix("tocco_") to it)) } ?: o
                    "tocco_trasparenza" -> o.copy(touchClear = v.toFloatOrNull()?.coerceIn(0f, 0.9f) ?: o.touchClear)
                    "comandi_tocco_di_serie" -> o.copy(touchSetup = on)
                    "contorno_avatar" -> o.copy(avatarOutline = v.toIntOrNull()?.coerceIn(0, AvatarOutline.SHARES.size - 1) ?: o.avatarOutline)
                    "testo" -> o.copy(textSize = v.toIntOrNull()?.coerceIn(1, 2) ?: o.textSize)
                    "sotto_puntatore" -> o.copy(hoverMode = v.toIntOrNull()?.coerceIn(0, 2) ?: o.hoverMode)
                    "scansione_tab" -> o.copy(tabScanMode = v.toIntOrNull()?.coerceIn(0, 2) ?: o.tabScanMode)
                    "frasi" -> o.copy(barkPace = v.toIntOrNull()?.coerceIn(0, 2) ?: o.barkPace)
                    "chiavi_nascoste" -> o.copy(hiddenKeys = on)
                    "inventario_migliore" -> o.copy(betterInventory = on)
                    "diario_missioni" -> o.copy(questJournal = on)
                    "mappa_guida" -> o.copy(mapGuide = on)
                    "richiamo_avatar" -> o.copy(recallAbove = on)
                    "tempesta" -> o.copy(storm = v.toIntOrNull()?.coerceIn(0, 2) ?: o.storm)
                    else -> o
                }
            }
            if (text.lines().none { it.substringBefore('=').trim() == FULLSCREEN_DEFAULT_KEY }) o = o.copy(fullscreen = true)
            return o
        }

        val TOUCH_PAD_BUTTONS = listOf(Btn.A, Btn.B, Btn.X, Btn.Y, Btn.LB, Btn.RB, Btn.LT, Btn.RT).map { it.name.lowercase() }
        private val TOUCH_PAD_KEYS = TOUCH_PAD_BUTTONS.map { "tocco_$it" }.toSet()

        private fun place(p: Pair<Float, Float>) = "${fmt(p.first, 3)},${fmt(p.second, 3)}"

        private fun place(v: String): Pair<Float, Float>? {
            val (x, y) = v.split(',').mapNotNull { it.trim().toFloatOrNull()?.takeIf(Float::isFinite) }.takeIf { it.size == 2 } ?: return null
            return x.coerceIn(0f, 1f) to y.coerceIn(0f, 1f)
        }

        private fun fmt(v: Float, decimals: Int): String {
            var k = 1
            repeat(decimals) { k *= 10 }
            val n = (v * k).roundToInt()
            val whole = n / k
            val part = (n % k).toString().padStart(decimals, '0')
            return "$whole.$part"
        }
    }
}