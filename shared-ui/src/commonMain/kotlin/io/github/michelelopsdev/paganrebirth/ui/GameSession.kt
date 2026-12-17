package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.text.EngineTexts
import io.github.michelelopsdev.paganrebirth.engine.data.SaveGame
import io.github.michelelopsdev.paganrebirth.engine.game.AvatarInput
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.puzzleSpot
import io.github.michelelopsdev.paganrebirth.engine.game.WorldAt
import io.github.michelelopsdev.paganrebirth.engine.game.load
import io.github.michelelopsdev.paganrebirth.engine.game.nearAvatar
import io.github.michelelopsdev.paganrebirth.engine.game.windowClosed
import io.github.michelelopsdev.paganrebirth.engine.usecode.ReadKind
import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent
import io.github.michelelopsdev.paganrebirth.engine.render.FrameBuffer
import io.github.michelelopsdev.paganrebirth.engine.render.MapScene
import io.github.michelelopsdev.paganrebirth.engine.render.ScreenRect
import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeEvent
import io.github.michelelopsdev.paganrebirth.engine.world.Monsters
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.armourClass
import io.github.michelelopsdev.paganrebirth.engine.world.contents
import io.github.michelelopsdev.paganrebirth.engine.world.inCombat
import io.github.michelelopsdev.paganrebirth.engine.world.isActing
import io.github.michelelopsdev.paganrebirth.engine.world.weight
import io.github.michelelopsdev.paganrebirth.engine.world.takeSounds

/**
 * Una partita che comincia sulla mappa [start] (docs/19, punto 12; docs/22): il mondo vivo, gli script con le
 * funzioni native vere, 30 tick al secondo come l'originale, e quello che gli script mostrano ([overlay]). Senza
 * Compose, così si prova nei test. Il tick è quello del gioco ([GameTick]): nella mappa 3 parte la scena iniziale
 * della partita nuova, e quando l'Avatar cambia mappa la sessione passa con lui ([takeMapChange]). Si può anche
 * guardare un'altra mappa com'è adesso nella partita ([show]), a gioco fermo. La scena ha un posto per ogni voce del
 * mondo e si aggiorna solo dove il mondo è cambiato. Suoni, musica e voci vanno ad [audio], se c'è.
 */
class GameSession(
    private val data: ExtractedGame,
    start: Int,
    val overlay: ScriptOverlay,
    private val audio: GameAudio? = null,
    /** Le finestre dei contenitori e la paperdoll, aperte dagli script (null: non si mostrano, come nei test senza grafica). */
    val windows: GumpWindows? = null,
    /** La traduzione dei testi fuori dagli script (la lapide), docs/26. */
    private val translate: (String) -> String = { it },
) {
    private val typeFlags = data.typeFlags
    private val frames = data::frames

    /** La partita (null senza script: allora si guarda soltanto il mondo com'è salvato). */
    val game: GameTick? = data.play(data.world(start))

    /** La domanda del teletrasporto di richiamo sopra l'Avatar (docs/34, opzione `richiamo_avatar`). */
    var recallAbove = false

    /** Dormire fino a un'ora (docs/38, opzione `dormire_fino`), e la lingua delle sue frasi. */
    var sleepUntilOn = false
    var italian = true
    private val sleep = SleepUntil()

    init {
        overlay.onAnswer = { pid, k -> sleep.answered(pid, k)?.let { game?.sleepUntil = it } }
    }

    /** La frase [e] dove si mostra: la domanda del richiamo, con l'opzione, sopra l'Avatar; le altre dove sono. */
    fun shownAt(e: UiEvent): UiEvent {
        if (sleepUntilOn && (e is UiEvent.Bark || e is UiEvent.Ask)) {
            val item = if (e is UiEvent.Bark) e.item else (e as UiEvent.Ask).item
            val shown = sleep.shown(e, world.get(item)?.shape, game?.hours ?: 0, italian)
            if (shown !== e) return shown
        }
        if (!recallAbove || e !is UiEvent.Bark || world.get(e.item)?.shape != RECALL) return e
        return if (e.text.trim().startsWith(RECALL_QUESTION)) e.copy(item = AVATAR) else e
    }
    private var clock = 0f

    /** Il mondo che si vede: quello dove gioca l'Avatar, o un'altra mappa che si sta guardando. */
    var world: World = game?.world ?: data.world(start)
        private set

    /** La mappa che si vede. */
    val map: Int get() = world.map

    /** La scena del mondo che si vede: un posto per ogni voce del mondo, aggiornata dove il mondo cambia. */
    var scene: MapScene = sceneOf(world)
        private set

    private var mapChanged = false

    /** Quanto è grande la vista (pixel del buffer): le finestre si aprono dentro. La aggiorna chi disegna. */
    var viewSize: Pair<Int, Int> = 320 to 200

    /** Si sta guardando un'altra mappa: il gioco è fermo e non si tocca niente. */
    var peeking = false
        private set

    /** La mappa dove gioca l'Avatar (o quella che si vede, senza script). */
    val playMap: Int get() = game?.world?.map ?: map

    /**
     * Mostra la mappa [map] com'è adesso nella partita (una visitata com'è stata lasciata, le altre come sono salvate,
     * senza costruirle per la partita); null o la mappa dove si gioca: si torna a giocare.
     */
    fun show(map: Int?) {
        val live = game?.world
        peeking = live != null && map != null && map != live.map
        world = when {
            map == null || map == live?.map -> live ?: data.world(map ?: this.map)
            else -> game?.elsewhere?.visited?.get(map) ?: data.world(map)
        }
        scene = sceneOf(world)
    }

    /** La mappa dove gioca l'Avatar è cambiata dall'ultima chiamata (la vista va rifatta). */
    fun takeMapChange(): Boolean = mapChanged.also { mapChanged = false }

    private fun sceneOf(w: World): MapScene {
        w.takeDirty()
        return MapScene(List(w.size) { w.entry(it).item }, typeFlags, frames) { !onMap(w, it) }
    }

    /** Gli script ci sono (EUSECODE.FLX nella cartella estratta). */
    val scripted: Boolean get() = game != null

    /** In questa mappa c'è l'Avatar da guidare. */
    val hasAvatar: Boolean get() = game?.avatar != null

    /** Il nome dell'Avatar (per il libro del menu). */
    val avatarName: String get() = game?.vm?.avatarName ?: ""

    /** Il nome dato all'Avatar (dal salvataggio, o scritto alla partita nuova); null finché non ne ha uno. */
    private var named: String? = data.save?.avatarName()?.also { n -> game?.vm?.avatarName = n }

    /** Partita nuova con l'Avatar senza nome: prima il filmato iniziale, poi "Give thy name:" (scelta 3.3.2). */
    val needsName: Boolean get() = game?.newGame == true && named == null

    /** Dà il nome all'Avatar: gli script lo dicono da adesso, e i salvataggi lo tengono (AVATAR.DAT). */
    fun nameAvatar(name: String) {
        named = name
        game?.vm?.avatarName = name
    }

    /**
     * La partita com'è adesso come salvataggio nel formato dell'originale (partendo da quello da cui si è caricata);
     * null senza script o senza l'Avatar su questa mappa.
     */
    fun snapshot(): SaveGame? {
        val game = game?.takeIf { it.avatar != null } ?: return null
        val base = data.save ?: return null
        val save = data.saveWriter.save(base, game)
        return named?.let(save::withAvatarName) ?: save
    }

    /** Dove guarda la telecamera del gioco (seguendo l'Avatar o una scena); null senza script o fuori dalla mappa. */
    fun focus(): WorldAt? = if (peeking) null else game?.camera?.focus(world)

    /** La matrice dei colori del gioco adesso (dissolvenze, temporali, lampi); null senza script. */
    fun colours(): IntArray? = game?.vm?.fade?.matrix

    /** Quanto è capovolto lo schermo (0 dritto, 0x8000 capovolto). */
    fun inverted(): Int = game?.vm?.inverter?.state ?: 0

    /**
     * Passa il tempo ([seconds] veri, al massimo un quarto di secondo per volta): un tick ogni trentesimo di secondo,
     * con l'Avatar guidato da [input] (chiesto a ogni tick). True se c'è da ridisegnare.
     */
    fun update(seconds: Float, input: () -> AvatarInput = { AvatarInput.NONE }): Boolean {
        val game = game ?: return false
        if (peeking) return false
        if (slider != null) {
            clock = 0f // (con la barra della quantità aperta il gioco è fermo, come nel fork)
            return false
        }
        clock += seconds.coerceIn(0f, MAX_CATCH_UP)
        var changed = false
        while (clock >= TICK && slider == null) {
            clock -= TICK
            game.step(if (overlay.blocking) AvatarInput.NONE else input())
            while (game.vm.events.isNotEmpty()) {
                val e = game.vm.events.removeFirst()
                audio?.on(e) { id -> world.get(id)?.shape }
                overlay.push(shownAt(e))
                window(e, game)
                when (e) {
                    is UiEvent.Slider -> slider = QuantitySlider.forScript(e.pid, e.min, e.max, e.step)
                    is UiEvent.Target -> targeting = e.pid
                    UiEvent.Endgame -> endgame = true
                    else -> Unit
                }
                changed = true
            }
            for ((sfx, who, step) in game.world.takeSounds()) audio?.frameSound(sfx, who, step)
            changed = overlay.expire(game.vm, TICK) or changed
            if (!game.avatarDead) audio?.combat(game.world.inCombat(AVATAR))
            changed = dying(game) or changed
        }
        if (world !== game.world) {
            // L'Avatar è su un'altra mappa: la sessione passa con lui.
            world = game.world
            scene = sceneOf(world)
            mapChanged = true
            windows?.newMap() // (le cose della mappa nuova hanno altri numeri)
            return true
        }
        // Le finestre delle cose sparite, o rimaste lontane, si chiudono.
        for (item in windows?.items().orEmpty()) {
            if (!game.nearAvatar(item, GumpWindows.RANGE_XY, GumpWindows.RANGE_Z)) changed = closeWindow(item) or changed
        }
        for (i in world.takeDirty()) {
            scene.update(i, world.entry(i).item, gone = !onMap(world, i))
            changed = true
        }
        return changed
    }

    /** Il numero della cosa di una voce della [scene]. */
    fun idOf(sceneIndex: Int): Int = world.id(sceneIndex)

    /** Il rettangolo dello sprite della cosa [id] sullo schermo (pixel del gioco nel mondo); null se non è sulla mappa. */
    fun rectOf(id: Int): ScreenRect? = world.index(id)?.let { i -> scene.entries[i].takeUnless { it.gone }?.rect }

    /** Gli script aprono e chiudono le finestre delle cose. */
    private fun window(e: UiEvent, game: GameTick) {
        val w = windows ?: return
        when (e) {
            is UiEvent.OpenGump -> w.open(game.world, e.item, e.gump, viewSize.first, viewSize.second)
            is UiEvent.CloseGump -> w.close(e.item)
            UiEvent.CloseItemGumps -> closeWindows()
            else -> Unit
        }
    }

    /** Uno script aspetta che il giocatore scelga qualcosa con il mirino (TargetGump::target): il suo processo. */
    var targeting: Int? = null
        private set

    /** Il giocatore ha scelto [id] con il mirino (0: ha rinunciato, con Esc o il tasto destro). */
    fun endTargeting(id: Int) {
        val pid = targeting ?: return
        targeting = null
        game?.vm?.finish(pid, id)
    }

    /** Gli script hanno detto che il gioco è finito (playEndgame): il filmato finale, poi il menu. Si legge una volta. */
    private var endgame = false

    fun takeEndgame(): Boolean = endgame.also { endgame = false }

    /** Dov'è arrivata la morte dell'Avatar (il gioco è finito finché non si carica una partita). */
    enum class Death { ALIVE, FALLING, FALLEN, TOMBSTONE, OVER }

    var death = Death.ALIVE
        private set

    /** Da quanti secondi l'Avatar è a terra, morto. */
    private var fallenFor = 0f

    /**
     * Un tick della morte dell'Avatar, come il DOS (frame.rs del fork): il lamento mentre cade; 10 secondi dopo la
     * caduta i colori tornano normali e compare la lapide, che si toglie solo con un tasto ([closeTombstone]); poi il
     * libro del menu, che resta aperto finché non si carica o comincia una partita. True se c'è da ridisegnare.
     */
    private fun dying(game: GameTick): Boolean {
        if (!game.avatarDead) return false
        when (death) {
            Death.ALIVE -> {
                audio?.death()
                death = Death.FALLING
            }
            Death.FALLING -> if (!game.world.isActing(AVATAR)) {
                death = Death.FALLEN
                fallenFor = 0f
            }
            Death.FALLEN -> {
                fallenFor += TICK
                if (fallenFor < DEATH_PAUSE) return false
                game.vm.fade.reset()
                overlay.push(UiEvent.Read(TOMBSTONE_PID, ReadKind.GRAVE, 0, TOMBSTONE_GUMP, TOMBSTONE_TEXT, translate(TOMBSTONE_TEXT)))
                death = Death.TOMBSTONE
                return true
            }
            Death.TOMBSTONE, Death.OVER -> Unit
        }
        return false
    }

    /** Un tasto con la lapide: va via, e viene il menu (che resta aperto). */
    fun closeTombstone() {
        if (death != Death.TOMBSTONE) return
        overlay.closeRead(TOMBSTONE_PID)
        death = Death.OVER
    }

    /** La barra della quantità aperta (un mucchio lasciato, o la domanda di uno script): finché c'è, il gioco è fermo. */
    var slider: QuantitySlider? = null

    /** Il giocatore ha risposto alla barra: la parte del mucchio va, o lo script riceve il numero mostrato. */
    fun answerSlider(a: QuantitySlider.Answer) {
        val s = slider ?: return
        slider = null
        val dest = s.dest
        when {
            // (Uno script riceve quello che si vede in tutti e due i casi.)
            dest is QuantitySlider.Dest.Script -> game?.vm?.finish(dest.pid, s.amount)
            a is QuantitySlider.Answer.Take -> ItemDrag.put(this, s.item, a.amount, dest)
            else -> Unit
        }
    }

    /** Chiude la finestra di [item]; il gioco lo sa (i suoi script guardano la flag "finestra aperta"). True se era aperta. */
    fun closeWindow(item: Int): Boolean {
        val closed = windows?.close(item) == true
        if (closed) game?.windowClosed(item)
        return closed
    }

    /** Chiude tutte le finestre; il gioco lo sa. True se ce n'era almeno una. */
    fun closeWindows(): Boolean {
        val closed = windows?.closeAll().orEmpty()
        for (item in closed) game?.windowClosed(item)
        return closed.isNotEmpty()
    }

    /** Cosa c'è nelle finestre nel punto ([x], [y]) del buffer (null: niente, o si guarda un'altra mappa). */
    fun windowHit(x: Int, y: Int): GumpWindows.Hit? = if (peeking) null else windows?.hit(world, x, y)

    /**
     * Un clic su una finestra (non su una cosa dentro), nel punto ([x], [y]) del buffer. Sul bottone delle statistiche
     * della paperdoll mostra l'indicatore di vita e mana. Sulla cornice la porta davanti; con [double] usa la cosa di cui
     * è (anche con l'Avatar fermo per uno script, come CONTGUMP.C), e il suo script la chiude come l'ha aperta: un baule
     * si richiude. Un doppio clic sull'indicatore lo chiude e apre la paperdoll (se non è aperta e nessuno script tiene
     * fermo l'Avatar).
     */
    fun windowClick(hit: GumpWindows.Hit, x: Int, y: Int, double: Boolean) {
        val w = windows ?: return
        val game = game ?: return
        when (hit) {
            is GumpWindows.Hit.Window -> {
                if (w.onStatsButton(hit.index, x, y)) return w.showGauge(viewSize.first, viewSize.second)
                if (w.turnPage(world, hit.index, x, y)) return // (docs/51: le frecce dello zaino a caselle)
                val item = w.itemOf(w.raise(hit.index)) ?: return
                if (double && !overlay.blocking) game.trigger(item, UsecodeEvent.USE)
            }
            GumpWindows.Hit.Gauge -> if (double) {
                w.gauge = null
                if (!game.inStasis() && AVATAR !in w.items() && !overlay.blocking) game.trigger(AVATAR, UsecodeEvent.USE)
            }
            is GumpWindows.Hit.Item -> Unit
        }
    }

    /** La finestra (o l'indicatore, [GumpWindows.GAUGE_ID]) che si prende per spostarla nel punto ([x], [y]) del buffer; null se lì non c'è. */
    fun grabWindow(x: Int, y: Int): Int? {
        val w = windows ?: return null
        return when (val hit = windowHit(x, y)) {
            is GumpWindows.Hit.Window -> if (w.onStatsButton(hit.index, x, y)) null else w.itemOf(w.raise(hit.index))
            GumpWindows.Hit.Gauge -> GumpWindows.GAUGE_ID
            else -> null
        }
    }

    /**
     * I numeri della paperdoll di [item]: i suoi, l'armatura (l'Avatar: quella che indossa; un altro: quella della sua
     * specie) e il peso che porta.
     */
    fun paperdollStats(item: Int): GumpWindows.Stats? {
        val game = game ?: return null
        val st = game.stats[item] ?: return null
        val weight = if (item == AVATAR) game.load().first else (world.contents(item).sumOf { world.weight(it) } + 9) / 10
        val armour = if (item == AVATAR) world.armourClass(AVATAR, data::weaponArmour) else world.get(item)?.let { Monsters[it.shape]?.armour } ?: 0
        return GumpWindows.Stats(st.str, st.int, st.dex, armour, st.hp, st.mana, weight)
    }

    /** L'allenamento nella paperdoll dell'Avatar (opzione `allenamento`, docs/38). */
    var showPractice = false

    /** Disegna le finestre e l'indicatore di vita e mana dell'Avatar. */
    fun drawWindows(target: FrameBuffer, pointer: Pair<Int, Int>? = null) {
        val w = windows?.takeIf { !peeking } ?: return
        // L'allenamento (docs/38): forza, intelligenza, destrezza; i punti del motore sono forza, destrezza, intelligenza.
        w.practice = game?.takeIf { showPractice }?.let { g -> intArrayOf(g.practice(0), g.practice(2), g.practice(1)) }
        w.draw(target, world, ::paperdollStats)
        if (pointer != null) paperdollStats(AVATAR)?.let { w.drawPracticeHint(target, pointer.first, pointer.second, it) }
        game?.stats?.get(AVATAR)?.let { w.drawGauge(target, it.hp, it.maxHp(), it.mana, it.maxMana(), data.colours) }
    }

    /** Il giocatore guarda [id] (un clic): parte il suo evento look; un punto di un rompicapo (docs/40) dice il suo nome. */
    fun look(id: Int) {
        val spot = game?.takeIf { !overlay.blocking && !peeking }?.puzzleSpot(id)
        if (spot != null) game?.vm?.events?.addLast(UiEvent.Bark(0, id, if (italian) spot.italian else spot.english))
        else event(id, UsecodeEvent.LOOK)
    }

    /** Il giocatore usa [id] (un doppio clic): porte, leve, cartelli, libri, dialoghi. */
    fun use(id: Int) = event(id, UsecodeEvent.USE)

    /** Un clic nel punto ([x], [y]) del buffer va prima alle frasi, domande e pagine aperte. True se l'hanno usato. */
    fun clickOverlay(x: Int, y: Int): Boolean = game?.let { overlay.click(x, y, it.vm) } == true

    /** I tasti 1-9 scelgono una risposta. */
    fun key(n: Int): Boolean = game?.let { overlay.key(n, it.vm) } == true

    private fun event(id: Int, event: Int) {
        val game = game ?: return
        if (overlay.blocking || peeking) return
        game.trigger(id, event)
    }

    /** La voce [i] del mondo [w] è sulla mappa: non distrutta, non nel vuoto, non dentro qualcosa. */
    private fun onMap(w: World, i: Int): Boolean = w.entry(i).let { it.present() && it.parent == null }

    companion object {
        /** Il teletrasporto di richiamo (shape) e l'inizio della sua domanda. */
        const val RECALL = 833
        const val RECALL_QUESTION = "What is your destination"

        /** Un tick: l'originale ne fa 30 al secondo. */
        const val TICK = 1f / 30

        private const val MAX_CATCH_UP = 0.25f

        /** La lapide viene così tanti secondi dopo la caduta (il DOS alla sua velocità: 9,8; ScummVM 5). */
        const val DEATH_PAUSE = 10f

        /** La lapide: la sua finestra (U8GUMPS 27, scritta nel carattere 11) e le parole, come AvatarDeathProcess. */
        private const val TOMBSTONE_GUMP = 27
        private const val TOMBSTONE_TEXT = EngineTexts.TOMBSTONE

        /** Il processo finto della lapide (nessuno script la aspetta). */
        private const val TOMBSTONE_PID = -1
    }
}
