// Porting di una parte di crates/u8view/src/settings.rs del fork: le voci che in Kotlin fanno già qualcosa.
package io.github.michelelopsdev.paganrebirth.ui

import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Le opzioni del giocatore (docs/23, scelta 3.3.1 B: come il fork), tenute tra una partita e l'altra in
 * `games/u8/opzioni.txt` come righe `chiave = valore` con le chiavi del fork; le chiavi sconosciute si ignorano e quelle
 * mancanti prendono il valore normale. Ci sono le voci che fanno già qualcosa; le altre del fork arrivano con le parti
 * che toccano.
 */
data class GameOptions(
    /** Lo zoom del mondo; 0: scelto per lo schermo (due pixel della finestra per pixel del gioco). */
    val zoom: Float = 0f,
    val fullscreen: Boolean = true,
    /** La luminosità (gamma), da 0,3 a 3. */
    val gamma: Float = 1f,
    val music: Boolean = true,
    val effects: Boolean = true,
    /** I passi si sentono. */
    val footsteps: Boolean = true,
    /** Le frasi registrate delle persone si sentono. */
    val voices: Boolean = true,
    /** Il volume, da 0 a 1 (a passi del 5%). */
    val volume: Float = 1f,
    /** I suoni di sottofondo (fuochi, gocce, fontane), da 0 a 1. */
    val ambience: Float = 0.5f,
    /** Tasti del mouse scambiati (mancini). */
    val leftHanded: Boolean = false,
    /** Arrampicarsi classico, come il DOS (solo quello che è solido e terra regge l'Avatar); se no migliorato. */
    val classicClimbing: Boolean = true,
    /** La lingua del gioco: "it" (con il foglio tradotto) o "en"; dove manca la traduzione si legge l'inglese. */
    val language: String = ITALIAN,
    /** Il pad (docs/27): in uso, velocità del puntatore (0,1-1), zona morta degli stick (0,05-0,5), cammina lo stick destro. */
    val pad: Boolean = true,
    val padSpeed: Float = 0.5f,
    val padDeadzone: Float = 0.2f,
    val padSwap: Boolean = false,
    /** Il filtro grafico (docs/29): pixel, xBR o CRT. */
    val filter: GameFilter = GameFilter.PIXEL,
    /** L'illuminazione (docs/31): luce del giorno e della notte, lampade, fuochi, lava; le pareti fanno ombra. */
    val lights: Boolean = true,
    val lampShadows: Boolean = true,
    /** La vista ruotabile (docs/32): Virgola e Punto girano il mondo di un quarto; spenta come nel riferimento. */
    val turnView: Boolean = false,
    /** Migliorie piccole (docs/33): frecce girate di un ottavo per le strade, fanfara della vittoria, tempesta 0-2. */
    val roadKeys: Boolean = false,
    val fanfare: Boolean = true,
    val storm: Int = 1,
    /** La barra della salute sopra chi combatte contro l'Avatar (docs/33). */
    val enemyHealth: Boolean = true,
    /** Nemici attenti (cercano una volta e mezza più lontano) e tregua mentre l'Avatar parla (docs/33). */
    val noticeFar: Boolean = true,
    val talkTruce: Boolean = true,
    /** Gli errori dei dati delle mappe dell'originale corretti al caricamento (docs/34). */
    val mapFixes: Boolean = true,
    /** Le frasi (docs/35): riquadro scuro dietro e ritmo (0 a tasto, 1 i tempi dell'originale, 2 il doppio). */
    val barkShade: Boolean = true,
    val barkPace: Int = 2,
    /** Sotto il puntatore (docs/36): 0 niente, 1 il contorno, 2 il contorno e il nome. */
    val hoverMode: Int = 2,
    val tabScanMode: Int = 2,
    /** La grandezza del testo di frasi, nomi, risposte e avvisi (docs/36): 1 come l'originale, 2 il doppio. */
    val textSize: Int = 1,
    /** Quello che fanno gli otto tasti del pad che si cambiano (docs/37). */
    val padActions: Map<Btn, PadAction> = DEFAULT_ACTIONS,
    /** Il contorno dell'Avatar coperto (docs/38): posto in [AvatarOutline.SHARES] (0 mai; di serie 3, l'80%). */
    val avatarOutline: Int = 3,
    /** L'allenamento nella paperdoll (docs/38). */
    val practice: Boolean = true,
    /** Dormire fino a un'ora (docs/38). */
    val sleepUntil: Boolean = true,
    /** Le creature che compaiono piano, le fiamme evitate, il sentiero invisibile (docs/39). */
    val monsterFade: Boolean = true,
    val avoidFlames: Boolean = true,
    val pathReveal: Boolean = true,
    /** I punti dei rompicapi, il pentacolo a portata e al posto (docs/40). */
    val puzzleSpots: Boolean = true,
    val pentacleReach: Boolean = true,
    val pentacleSnap: Boolean = true,
    /** Effetti e voci rifatti a 44,1 kHz e 16 bit (docs/41). */
    val betterSound: Boolean = true,
    /** La musica con un SoundFont della cartella games/u8/soundfonts, se c'è (docs/41). */
    val betterMusic: Boolean = true,
    /** Gli effetti delle cose dal loro lato, più bassi lontano (docs/42). */
    val spatialSound: Boolean = true,
    /** La minimappa in alto a destra (docs/43). */
    val minimap: Boolean = true,
    /** Le ombre delle figure sotto il cielo, come vuole l'ora (docs/44). */
    val shadows: Boolean = true,
    /** Il salto da fermo col mouse (due tasti) o col pad atterra sul punto sotto il puntatore (docs/45). */
    val aimedJump: Boolean = true,
    /** La tunica e l'elmo dell'Avatar come quello che indossa; i pezzi magici brillano (docs/46). */
    val showArmour: Boolean = true,
    val showHelm: Boolean = true,
    val magicGlow: Boolean = true,
    /** Le figure scivolano da un passo all'altro e la vista le segue (docs/47). */
    val smoothMoves: Boolean = true,
    /** I comandi moderni (docs/48): un clic usa, il destro guarda; con [clickWalk] un clic a terra cammina, con [holdWalk] il sinistro tenuto segue. */
    val modernControls: Boolean = false,
    val clickWalk: Boolean = true,
    val holdWalk: Boolean = true,
    /** Con i comandi moderni: tasti per scorrere le cose a portata e quelle delle finestre (docs/49). */
    val pickThings: Boolean = true,
    /** Con i comandi moderni: un clic su un nemico lo attacca, F attacca il più vicino (docs/50). */
    val clickFight: Boolean = true,
    /** Su telefoni e tablet (docs/58): i bottoni sullo schermo; e se i comandi moderni sono già stati accesi da soli una volta. */
    val touchButtons: Boolean = true,
    /** La trasparenza di stick e bottoni, da 0 (pieni) a 0,9 (quasi invisibili). */
    val touchClear: Float = 0.4f,
    /** I bottoni del menu sullo schermo in riga invece che in colonna. */
    val touchRow: Boolean = false,
    /** Dove stanno stick e colonna dei bottoni: frazioni (0-1) dello spazio libero da sinistra e dall'alto; si spostano col dito tenuto. */
    val stickAt: Pair<Float, Float> = 0.03f to 0.92f,
    val buttonsAt: Pair<Float, Float> = 0.01f to 0.02f, // (in alto a sinistra: a destra c'è la minimappa)
    /** I tasti del pad sullo schermo (A, B, X, Y, LB, RB, LT, RT), ognuno al suo posto: chiave tocco_<tasto>; mancanti, di serie. */
    val padButtonsAt: Map<String, Pair<Float, Float>> = emptyMap(),
    val touchSetup: Boolean = false,
    /** Chiavi quasi nascoste che si vedono e si prendono; la domanda del richiamo sopra l'Avatar (docs/34). */
    val hiddenKeys: Boolean = true,
    /** Lo zaino dell'Avatar a caselle e pagine, con le pile a vista e i tasti delle pozioni (docs/51). */
    val betterInventory: Boolean = true,
    /** Il diario delle missioni (tasto Q) e l'annuncio delle voci nuove (docs/53). */
    val questJournal: Boolean = true,
    /** La mappa grande (tasto O) e la guida a terra verso il posto scelto (docs/54). */
    val mapGuide: Boolean = true,
    val recallAbove: Boolean = true,
) {
    /** Le righe del file, nell'ordine del fork. */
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

    /** I 256 valori di ogni canale con la luminosità scelta (null con gamma 1: niente da fare). */
    fun gammaTable(): IntArray? {
        if (gamma == 1f) return null
        return IntArray(256) { (255.0 * (it / 255.0).pow(1.0 / gamma)).roundToInt().coerceIn(0, 255) }
    }

    companion object {
        /** Il file delle opzioni, accanto alla cartella estratta (games/u8/opzioni.txt). */
        const val FILE = "opzioni.txt"

        /** Scritta nel file da quando lo schermo intero è di serie (18 dicembre 2026). */
        private const val FULLSCREEN_DEFAULT_KEY = "schermo_intero_di_serie"

        /** Le lingue: italiano (il foglio di traduzione) e inglese (il gioco com'è). */
        const val ITALIAN = "it"
        const val ENGLISH = "en"

        /** Le chiavi dei tasti del pad che si cambiano: pad_a, pad_b, ... */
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
            // (Un file scritto prima che lo schermo intero fosse di serie, docs/44: aveva sempre fullscreen = false,
            // anche senza che il giocatore l'avesse scelto. Letto la prima volta, lo schermo intero si accende.)
            if (text.lines().none { it.substringBefore('=').trim() == FULLSCREEN_DEFAULT_KEY }) o = o.copy(fullscreen = true)
            return o
        }

        /** I tasti del pad sullo schermo (docs/60), coi nomi delle chiavi. */
        val TOUCH_PAD_BUTTONS = listOf(Btn.A, Btn.B, Btn.X, Btn.Y, Btn.LB, Btn.RB, Btn.LT, Btn.RT).map { it.name.lowercase() }
        private val TOUCH_PAD_KEYS = TOUCH_PAD_BUTTONS.map { "tocco_$it" }.toSet()

        /** Un posto sullo schermo come "x,y" (frazioni da 0 a 1). */
        private fun place(p: Pair<Float, Float>) = "${fmt(p.first, 3)},${fmt(p.second, 3)}"

        private fun place(v: String): Pair<Float, Float>? {
            val (x, y) = v.split(',').mapNotNull { it.trim().toFloatOrNull()?.takeIf(Float::isFinite) }.takeIf { it.size == 2 } ?: return null
            return x.coerceIn(0f, 1f) to y.coerceIn(0f, 1f)
        }

        /** [v] con [decimals] cifre dopo il punto (sempre il punto, come il file del fork). */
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
