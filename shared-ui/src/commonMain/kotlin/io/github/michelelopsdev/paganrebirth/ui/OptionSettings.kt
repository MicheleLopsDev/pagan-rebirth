// Le righe del pannello delle Opzioni (docs/52): il valore scritto di ogni riga e come cambia con un passo. Usciti da
// WorldView.kt, che li chiama da panelOut e dal disegno del pannello.
package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.render.Camera

/** I colori della tempesta (opzione tempesta 0, 1, 2: docs/33). */
val STORM_NAMES = listOf("Originale", "Leggera", "Nessuna")

/** Il ritmo delle frasi, nell'ordine del valore di `frasi`. */
val PACE_NAMES = listOf("A tasto", "Normali", "Lente")

/** Quello che si vede sotto il puntatore, nell'ordine del valore di `sotto_puntatore`. */
val HOVER_NAMES = listOf("Niente", "Contorno", "Contorno e nome")

val TAB_SCAN_MODE = listOf("Niente", "Solo contorno", "Contorno + nomi")

/** Il valore di una riga del pannello, come lo scrive il fork, con lo zoom di adesso [zoomStep] e la lingua di adesso ([italian]: il foglio tradotto è in uso). */
fun settingValue(o: GameOptions, s: OptionsPanel.Setting, zoomStep: Int, italian: Boolean): String {
    fun on(b: Boolean) = if (b) "Sì" else "No"
    fun percent(f: Float) = "${kotlin.math.round(f * 100).toInt()}%"
    return when (s) {
        OptionsPanel.Setting.ZOOM -> "x${Camera.ZOOMS[zoomStep]}" + if (o.zoom == 0f) " (auto)" else ""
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
        OptionsPanel.Setting.QUEST_JOURNAL -> on(o.questJournal)
        OptionsPanel.Setting.MAP_GUIDE -> on(o.mapGuide)
        OptionsPanel.Setting.RECALL_ABOVE -> if (o.recallAbove) "Sull'Avatar" else "Sull'oggetto"
        OptionsPanel.Setting.FANFARE -> on(o.fanfare)
        OptionsPanel.Setting.ROAD_KEYS -> on(o.roadKeys)
        OptionsPanel.Setting.AIMED_JUMP -> on(o.aimedJump)
        OptionsPanel.Setting.MODERN_CONTROLS -> if (o.pad) "Sì (pad)" else on(o.modernControls)
        OptionsPanel.Setting.CLICK_WALK -> on(o.clickWalk)
        OptionsPanel.Setting.HOLD_WALK -> on(o.holdWalk)
        OptionsPanel.Setting.PICK_THINGS -> on(o.pickThings)
        OptionsPanel.Setting.CLICK_FIGHT -> on(o.clickFight)
        OptionsPanel.Setting.TAB_SCAN_MODE -> TAB_SCAN_MODE[o.tabScanMode.coerceIn(0, TAB_SCAN_MODE.lastIndex)]
        OptionsPanel.Setting.TOUCH_BUTTONS -> on(o.touchButtons)
        OptionsPanel.Setting.TOUCH_CLEAR -> percent(o.touchClear)
        OptionsPanel.Setting.TOUCH_ROW -> on(o.touchRow)
        OptionsPanel.Setting.MUSIC -> on(o.music)
        OptionsPanel.Setting.VOLUME -> percent(o.volume)
        OptionsPanel.Setting.EFFECTS -> on(o.effects)
        OptionsPanel.Setting.FOOTSTEPS -> on(o.footsteps)
        OptionsPanel.Setting.VOICES -> on(o.voices)
        OptionsPanel.Setting.AMBIENCE -> percent(o.ambience)
        OptionsPanel.Setting.BUTTONS -> if (o.leftHanded) "Mancini" else "Destrimani"
        OptionsPanel.Setting.CLIMBING -> if (o.classicClimbing) "Classica" else "Migliorata"
        OptionsPanel.Setting.LANGUAGE -> if (italian) "Italiano" else "English"
        OptionsPanel.Setting.PAD -> on(o.pad)
        OptionsPanel.Setting.PAD_SPEED -> (kotlin.math.round(o.padSpeed * 10) / 10f).toString()
        OptionsPanel.Setting.PAD_DEADZONE -> (kotlin.math.round(o.padDeadzone * 100) / 100f).toString()
        OptionsPanel.Setting.PAD_SWAP -> if (o.padSwap) "Stick destro" else "Stick sinistro"
        OptionsPanel.Setting.PAD_RESET -> if (o.padActions == DEFAULT_ACTIONS) "Sì" else "Rimetti"
        OptionsPanel.Setting.PAD_A, OptionsPanel.Setting.PAD_B, OptionsPanel.Setting.PAD_X, OptionsPanel.Setting.PAD_Y,
        OptionsPanel.Setting.PAD_LB, OptionsPanel.Setting.PAD_RB, OptionsPanel.Setting.PAD_LT, OptionsPanel.Setting.PAD_RT ->
            OptionsPanel.PAD_BUTTONS.getValue(s).let { b -> (o.padActions[b] ?: DEFAULT_ACTIONS.getValue(b)).label }
        OptionsPanel.Setting.TOUCH_RESET -> "Ripristina"
    }
}

/** Le opzioni [o] con l'opzione [s] cambiata di [d] passi; [wrap]: oltre una fine si ricomincia dall'altra (se no si resta lì). Senza il foglio tradotto ([hasItalian]) la lingua resta l'inglese. */
fun changedOptions(o: GameOptions, s: OptionsPanel.Setting, d: Int, wrap: Boolean, zoomStep: Int, hasItalian: Boolean): GameOptions {
    fun by(v: Float, step: Float, lo: Float, hi: Float): Float {
        val n = kotlin.math.round((hi - lo) / step).toInt() + 1
        val i = kotlin.math.round((v - lo) / step).toInt() + d
        val k = if (wrap) i.mod(n) else i.coerceIn(0, n - 1)
        return kotlin.math.round((lo + k * step) * 100) / 100f
    }
    return when (s) {
        OptionsPanel.Setting.ZOOM -> {
            val n = Camera.ZOOMS.size
            val i = zoomStep + d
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
        OptionsPanel.Setting.QUEST_JOURNAL -> o.copy(questJournal = !o.questJournal)
        OptionsPanel.Setting.MAP_GUIDE -> o.copy(mapGuide = !o.mapGuide)
        OptionsPanel.Setting.RECALL_ABOVE -> o.copy(recallAbove = !o.recallAbove)
        OptionsPanel.Setting.ROAD_KEYS -> o.copy(roadKeys = !o.roadKeys)
        OptionsPanel.Setting.AIMED_JUMP -> o.copy(aimedJump = !o.aimedJump)
        OptionsPanel.Setting.MODERN_CONTROLS -> o.copy(modernControls = !o.modernControls)
        OptionsPanel.Setting.CLICK_WALK -> o.copy(clickWalk = !o.clickWalk)
        OptionsPanel.Setting.HOLD_WALK -> o.copy(holdWalk = !o.holdWalk)
        OptionsPanel.Setting.PICK_THINGS -> o.copy(pickThings = !o.pickThings)
        OptionsPanel.Setting.CLICK_FIGHT -> o.copy(clickFight = !o.clickFight)
        OptionsPanel.Setting.TOUCH_BUTTONS -> o.copy(touchButtons = !o.touchButtons)
        OptionsPanel.Setting.TOUCH_CLEAR -> o.copy(touchClear = by(o.touchClear, 0.1f, 0f, 0.9f))
        OptionsPanel.Setting.TOUCH_ROW -> o.copy(touchRow = !o.touchRow)
        OptionsPanel.Setting.MUSIC -> o.copy(music = !o.music)
        OptionsPanel.Setting.VOLUME -> o.copy(volume = by(o.volume, 0.05f, 0f, 1f))
        OptionsPanel.Setting.EFFECTS -> o.copy(effects = !o.effects)
        OptionsPanel.Setting.FOOTSTEPS -> o.copy(footsteps = !o.footsteps)
        OptionsPanel.Setting.VOICES -> o.copy(voices = !o.voices)
        OptionsPanel.Setting.AMBIENCE -> o.copy(ambience = by(o.ambience, 0.1f, 0f, 1f))
        OptionsPanel.Setting.BUTTONS -> o.copy(leftHanded = !o.leftHanded)
        OptionsPanel.Setting.CLIMBING -> o.copy(classicClimbing = !o.classicClimbing)
        OptionsPanel.Setting.TAB_SCAN_MODE -> o.copy(tabScanMode = (o.tabScanMode + if (d < 0) -1 else 1).mod(TAB_SCAN_MODE.size))
        // (Senza il foglio tradotto c'è solo l'inglese.)
        OptionsPanel.Setting.LANGUAGE -> if (!hasItalian) o else o.copy(language = if (o.language == GameOptions.ITALIAN) GameOptions.ENGLISH else GameOptions.ITALIAN)
        OptionsPanel.Setting.PAD -> o.copy(pad = !o.pad)
        OptionsPanel.Setting.PAD_SPEED -> o.copy(padSpeed = by(o.padSpeed, 0.1f, 0.1f, 1f))
        OptionsPanel.Setting.PAD_DEADZONE -> o.copy(padDeadzone = by(o.padDeadzone, 0.05f, 0.05f, 0.5f))
        OptionsPanel.Setting.PAD_SWAP -> o.copy(padSwap = !o.padSwap)
        OptionsPanel.Setting.PAD_RESET -> o.copy(padActions = DEFAULT_ACTIONS)
        OptionsPanel.Setting.TOUCH_RESET -> o.resetTouchLayout()
        OptionsPanel.Setting.PAD_A, OptionsPanel.Setting.PAD_B, OptionsPanel.Setting.PAD_X, OptionsPanel.Setting.PAD_Y,
        OptionsPanel.Setting.PAD_LB, OptionsPanel.Setting.PAD_RB, OptionsPanel.Setting.PAD_LT, OptionsPanel.Setting.PAD_RT ->
            OptionsPanel.PAD_BUTTONS.getValue(s).let { b ->
                val now = o.padActions[b] ?: DEFAULT_ACTIONS.getValue(b)
                val next = PadAction.entries[(now.ordinal + if (d < 0) -1 else 1).mod(PadAction.entries.size)]
                o.copy(padActions = o.padActions + (b to next))
            }
    }
}