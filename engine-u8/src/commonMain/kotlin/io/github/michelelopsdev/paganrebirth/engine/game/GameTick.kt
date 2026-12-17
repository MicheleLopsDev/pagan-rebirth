// Porting di Game::update, Game::tick e dintorni (crates/u8engine/src/game.rs, game/events.rs, game/travel.rs, spawn.rs,
// touch.rs), per la parte che c'è fino alla sessione 11.
package io.github.michelelopsdev.paganrebirth.engine.game

import io.github.michelelopsdev.paganrebirth.engine.data.ActorAction
import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.OverlayTable
import io.github.michelelopsdev.paganrebirth.engine.data.Weapon
import io.github.michelelopsdev.paganrebirth.engine.usecode.IntrinsicTable
import io.github.michelelopsdev.paganrebirth.engine.usecode.Intrinsics
import io.github.michelelopsdev.paganrebirth.engine.usecode.Request
import io.github.michelelopsdev.paganrebirth.engine.usecode.UiEvent
import io.github.michelelopsdev.paganrebirth.engine.usecode.Usecode
import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeEvent
import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeVm
import io.github.michelelopsdev.paganrebirth.engine.usecode.WorldHost
import io.github.michelelopsdev.paganrebirth.engine.usecode.traceText
import io.github.michelelopsdev.paganrebirth.engine.world.Dmg
import io.github.michelelopsdev.paganrebirth.engine.world.Eggs
import io.github.michelelopsdev.paganrebirth.engine.world.Elsewhere
import io.github.michelelopsdev.paganrebirth.engine.world.MapFixes
import io.github.michelelopsdev.paganrebirth.engine.world.WorldSource
import io.github.michelelopsdev.paganrebirth.engine.world.Equip
import io.github.michelelopsdev.paganrebirth.engine.world.FastArea
import io.github.michelelopsdev.paganrebirth.engine.world.Hatch
import io.github.michelelopsdev.paganrebirth.engine.world.Stats
import io.github.michelelopsdev.paganrebirth.engine.world.Point
import io.github.michelelopsdev.paganrebirth.engine.world.Walk
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.acting
import io.github.michelelopsdev.paganrebirth.engine.world.animate
import io.github.michelelopsdev.paganrebirth.engine.world.contacts
import io.github.michelelopsdev.paganrebirth.engine.world.contents
import io.github.michelelopsdev.paganrebirth.engine.world.destroy
import io.github.michelelopsdev.paganrebirth.engine.world.facingBy
import io.github.michelelopsdev.paganrebirth.engine.world.holds
import io.github.michelelopsdev.paganrebirth.engine.world.inCombat
import io.github.michelelopsdev.paganrebirth.engine.world.isActing
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import io.github.michelelopsdev.paganrebirth.engine.world.lastAnim
import io.github.michelelopsdev.paganrebirth.engine.world.lastDir
import io.github.michelelopsdev.paganrebirth.engine.world.play
import io.github.michelelopsdev.paganrebirth.engine.world.setInCombat
import io.github.michelelopsdev.paganrebirth.engine.world.setLastAnim
import io.github.michelelopsdev.paganrebirth.engine.world.setVoid
import io.github.michelelopsdev.paganrebirth.engine.world.slotOf
import io.github.michelelopsdev.paganrebirth.engine.world.startSprite
import io.github.michelelopsdev.paganrebirth.engine.world.stopActing
import io.github.michelelopsdev.paganrebirth.engine.world.tickActing
import io.github.michelelopsdev.paganrebirth.engine.world.tickSprites

/**
 * Il gioco che va avanti, un tick (un trentesimo di secondo) alla volta, nell'ordine di Game::tick del fork: al primo
 * tick la partita nuova (l'uovo FIRST, con l'Avatar fermo finché Devon non ha parlato) e l'evento `cachedIn` di ogni
 * cosa; poi a ogni tick l'orologio, le azioni dei personaggi, lo scenario animato, le uova vicino all'Avatar, l'area
 * veloce (ogni [FAST_AREA_EVERY] tick), gli effetti a tempo, gli script con quello che chiedono, la telecamera e i
 * gesti di chi parla (docs/20, blocco 2d-2).
 *
 * Il combattimento (Combat.kt, Fight.kt) e la cura dell'Avatar (Heal.kt) arrivano con la sessione 14.
 *
 * Quello che gli script mostrano resta in [vm] (`events`): lo prende chi chiama, dopo [step]. [trace] riceve le righe
 * `E` (eventi partiti), `Q` (lavoro chiesto) e `H` (teletrasporti saltati), come il programma di confronto.
 */
class GameTick(
    world: World,
    val stats: Stats,
    usecode: Usecode,
    intrinsics: Intrinsics = IntrinsicTable,
    private val trace: (String) -> Unit = {},
    /** Al primo tick parte l'uovo FIRST della partita nuova (falso per una partita salvata o per le prove dell'Avatar). */
    val newGame: Boolean = true,
    /** Le flag globali degli script di un salvataggio (FLAG.DAT); null: tutte a zero, come nella partita nuova. */
    savedGlobals: ByteArray? = null,
    /** L'orologio da cui si riparte (quello di un salvataggio); la partita nuova comincia alle 9 del mattino. */
    startClock: Int = NEW_GAME_CLOCK,
    /** Da dove vengono le altre mappe (null: si resta su questa, come nelle prove di una mappa sola). */
    source: WorldSource? = null,
) {
    /** La mappa dove si gioca adesso (cambia con i cambi di mappa, [Travel.kt]). */
    var world: World = world
        internal set

    /** Le altre mappe, visitate o soltanto costruite (null senza [source]). */
    val elsewhere: Elsewhere? = source?.let(::Elsewhere)
    internal val host = WorldHost(world, stats, elsewhere)
    val vm = UsecodeVm(usecode, host, intrinsics, savedGlobals)
    val camera = GameCamera()
    internal val eggs = Eggs()
    private val fast = FastArea()
    private val talkers = mutableListOf<Pair<Int, Int>>()
    private val talkRest = HashMap<Int, Int>()

    /**
     * Migliorie di PaganRebuild (docs/33), spente nel motore senza finestra (le prove col fork restano uguali): chi è
     * in guardia cerca un nemico una volta e mezza più lontano; mentre l'Avatar parla, i suoi nemici si fermano.
     */
    var noticeFar = false
    var talkTruce = false

    /**
     * Le creature che compaiono piano (docs/39): con [monsterFade] una creatura nata da un uovo di mostri si segna in
     * [fadeIns] col tick in cui è nata, e [fadeIn] dice quanto si vede.
     */
    var monsterFade = false
    internal val fadeIns = HashMap<Int, Int>()

    /** Il sentiero invisibile (docs/39): con [pathReveal] le mattonelle toccate, per mappa, col tick in cui si sono mostrate. */
    var pathReveal = false
    val revealedPath = HashMap<Int, HashMap<Int, Int>>()

    /** I punti dei rompicapi (docs/40); il pentacolo a portata e al posto. */
    var puzzleSpots = false
    var pentacleReach = false
    var pentacleSnap = false

    /** Correzioni delle mappe (docs/34): la fila di pavimento che l'uovo delle catacombe lascia scoperta. */
    var mapFixes = false

    /** I processi di un dialogo: lo script `use` di una persona (il doppio clic per parlarle) e le domande aperte. */
    private val talks = mutableListOf<Int>()

    /** L'Avatar sta parlando con qualcuno (in_conversation di PaganRebuild). */
    fun talking(): Boolean {
        talks.retainAll { vm.alive(it) }
        return talks.isNotEmpty()
    }

    /** I tick fatti. */
    var tick = 0
        private set

    /** L'orologio del gioco (30 al secondo); la partita nuova comincia alle 9 del mattino. */
    var clock = startClock
        private set

    /** L'Avatar guidato dal giocatore (null se nel mondo non c'è). */
    var avatar: Avatar?
        internal set

    /** Dove era l'Avatar l'ultima volta e cosa toccava lì (per gli eventi di contatto, touch.rs del fork). */
    internal val footing = HashMap<Int, Pair<Point, List<Int>>>()

    /** Al prossimo tick ogni cosa della mappa riceve `cachedIn` (all'inizio e dopo ogni cambio di mappa). */
    internal var cacheIn = true

    /** La mappa è cambiata in questo aggiornamento: l'area veloce si ricalcola subito. */
    internal var mapChanged = false

    /**
     * L'ora dell'ultimo giro di `schedule`. Una partita salvata riparte con le persone dove le ha lasciate l'ultimo giro:
     * il prossimo arriva allo scoccare dell'ora; la partita nuova lo fa subito, al primo tick.
     */
    internal var scheduled: Int? = if (newGame) null else startClock / TICKS_PER_MINUTE / 60

    /** Chi girovaga (in ordine di numero, così i numeri a caso vanno sempre allo stesso modo). */
    val loiters = sortedMapOf<Int, Loiter>()

    /** Le cose in volo (Gravity.kt). */
    internal val flights = mutableListOf<Flight>()

    /** Chi sta camminando (una camminata per personaggio: un ordine nuovo sostituisce il vecchio). */
    val walks = mutableListOf<Walk>()

    /** Dove il giocatore ha mandato l'Avatar con un clic (comandi moderni, docs/48); null: nessun ordine. */
    var order: Order? = null
        internal set

    /** Il nemico che il giocatore ha attaccato con un clic (comandi moderni, docs/50); null: nessuno. */
    var clickFight: ClickFight? = null
        internal set

    /** L'Avatar è morto: non si guida più. */
    var avatarDead = false
        internal set

    /** La crescita accumulata di forza, destrezza e intelligenza dell'Avatar. */
    internal val growth = IntArray(3)

    /** L'ora (dall'inizio) scelta per svegliarsi (docs/38): la prossima `SetHour` la usa al posto della sua. */
    var sleepUntil: Int? = null

    /** Le ore di gioco dall'inizio, adesso. */
    val hours: Int get() = clock / TICKS_PER_MINUTE / 60

    /** I punti verso il prossimo di forza (0), destrezza (1) o intelligenza (2), su [STAT_GROWTH] (docs/38). */
    fun practice(stat: Int): Int = growth[stat]

    /** Le armi della tabella di U8.EXE (vuota: i numeri approssimati del fork, [weapon]). */
    var weapons: List<Weapon> = emptyList()

    /** Dove si disegna l'arma impugnata (weapon-overlay.json); null: non si disegna (Wield.kt). */
    var overlays: OverlayTable? = null

    /** Le shape disegnate per ogni impugnatura (weapons.json); vuota: quelle del fork (Wield.kt). */
    var holdShapes: List<Int> = emptyList()

    /** Chi combatte da solo e cosa sta facendo (Fight.kt). */
    internal val fights = HashMap<Int, Fighter>()

    /** La cura lenta e la fame dell'Avatar (Heal.kt). */
    var recovery = Recovery()

    /** I fuochi lasciati dalla Flame Sting. */
    internal val flares = mutableListOf<Flare>()

    /** I morti che si rialzeranno (Spawn.kt). */
    internal val rising = mutableListOf<Rising>()

    /** Le palle di fuoco che inseguono l'Avatar (Fireball.kt). */
    internal val fireballs = mutableListOf<Fireball>()

    /** Grant Peace mentre si lancia (Peace.kt). */
    internal var peace: GrantPeace? = null

    /** Le righe dei "contenuti restaurati" del fork lette dal file accanto al salvataggio: si riscrivono uguali (Extra.kt). */
    internal val restoredLines = mutableListOf<String>()

    init {
        world.classic = true // (arrampicarsi come il DOS, la scelta predefinita del fork)
        world.clearFlag(ItemFlag.GUMP_OPEN) // (le finestre aperte di un salvataggio non tornano)
        if (newGame) dressNewAvatar()
        resumeFights(fresh = true)
        avatar = Avatar.create(world, stats)
        avatarDead = stats[AVATAR]?.dead == true
    }

    /** Uno script tiene fermo l'Avatar (una scena): i comandi del giocatore non contano. */
    fun inStasis(): Boolean = vm.stasis

    /**
     * Un aggiornamento come Game::update del fork con il tempo di un tick: prima l'Avatar con i comandi del giocatore
     * ([input]), i suoi contatti, poi il tick del gioco, poi i suoni dei suoi passi (davanti agli altri); se gli script
     * sono finiti tutti, l'Avatar torna libero e la telecamera torna su di lui.
     */
    fun step(input: AvatarInput = AvatarInput.NONE) {
        val a = avatar
        var mine: List<Pair<Int, Boolean?>> = emptyList()
        if (a != null) {
            // (Un comando del giocatore ferma l'ordine del clic; senza comandi l'ordine guida l'Avatar.)
            if (order != null && (inStasis() || input != AvatarInput.NONE)) order = null
            if (clickFight != null && (inStasis() || avatarDead || input != AvatarInput.NONE)) clickFight = null
            val given = when {
                inStasis() -> AvatarInput.NONE
                clickFight != null -> fightInput() ?: AvatarInput.NONE
                order != null -> orderInput() ?: AvatarInput.NONE
                else -> input
            }
            // (Cadendo non si guida: conta solo il tasto tenuto, per aggrapparsi a una sporgenza.)
            val falling = flights.any { it.id == AVATAR }
            stats[AVATAR]?.let { a.strength = it.str; a.airwalk = it.airwalk }
            world.people.avatarTurned?.let { a.dir = it; world.people.avatarTurned = null }
            if (!avatarDead && falling) a.keepHolding(world, given.dir != null) else if (!avatarDead) a.update(world, given, Avatar.DT)
            a.takeBump()?.let { (sure, dir) ->
                // Ha sbattuto: fa male, di sicuro o 1 volta su 3 (ANIMPRIM.C).
                if (sure || world.roll(3) == 0) receiveHit(AVATAR, 0, dir, 1, Dmg.PIERCE)
            }
            world.setLastAnim(AVATAR, a.action())
            a.takeDrop()?.let { v ->
                // Oltre un bordo a metà mossa: cade continuando nella direzione in cui andava (checkGravity di ANIMPRIM.C).
                if (v != Point(0, 0, 0)) hurl(AVATAR, v.x, v.y, v.z, 2, null) else fall(AVATAR)
            }
            stepContacts(AVATAR)
            when (val e = a.takeEffort()) {
                // Arrampicarsi fa crescere forza e destrezza secondo l'altezza; colpi e calci un poco.
                is Effort.Climb -> {
                    grow(0, 2 + e.steps)
                    grow(1, 2 * (2 + e.steps))
                }
                Effort.Strike -> {
                    val str = 1 + world.roll(2)
                    val dex = 2 + world.roll(2)
                    grow(0, str)
                    grow(1, dex)
                }
                null -> Unit
            }
            a.takeSwing()?.let { (dir, range) -> if (swing(AVATAR, dir, range)) avatar?.struck() }
        }
        val mark = world.people.sounds.size
        advance()
        mine = avatar?.takeSounds().orEmpty() // (dopo un teletrasporto è un Avatar nuovo, senza i passi del vecchio)
        if (mine.isNotEmpty()) world.people.sounds.addAll(mark, mine.map { (s, run) -> Triple(s, AVATAR, run) })
        holdWeapon()
        if (vm.running() == 0) {
            // Mai lasciare il giocatore fermo, o la telecamera altrove, se uno script è morto a metà scena.
            vm.stasis = false
            camera.reset()
        }
        mapChanged = false
    }

    /**
     * Gli eventi di contatto dell'Avatar (collideMove di ScummVM): ogni spostamento fa partire `justMoved`; un passo
     * (non un teletrasporto) dà `gotHit` a quello che tocca di nuovo e `hit` a lui, `release` a quello che non tocca
     * più e a lui. La prima volta si annota soltanto cosa tocca.
     */
    private fun stepContacts(id: Int) {
        val p = world.get(id)?.takeIf { !world.isVoid(id) }
        if (p == null) {
            footing.remove(id)
            return
        }
        val at = Point(p.x, p.y, p.z)
        val f = footing[id]
        if (f != null && f.first != at) trigger(id, UsecodeEvent.JUST_MOVED)
        footing[id] = when {
            f != null && f.first != at && isStep(f.first, at) ->
                at to touched(id, f.second, force(at.x - f.first.x, at.y - f.first.y, at.z - f.first.z))
            f != null && f.first == at -> f
            else -> at to world.contacts(id)
        }
    }

    /** Quello che tocca [id] è già stato preso in conto (un volo): i suoi passi non rifanno quegli eventi. */
    internal fun noteFooting(id: Int, now: List<Int>) {
        footing[id]?.let { footing[id] = it.first to now }
    }

    /** [id] si è mosso da dove toccava [before]: gli eventi, ognuno con [force]. Restituisce quello che tocca adesso. */
    internal fun touched(id: Int, before: List<Int>, force: Int): List<Int> {
        val now = world.contacts(id)
        for (o in now.filter { it !in before }) {
            trigger(o, UsecodeEvent.GOT_HIT, contactArgs(id, force))
            trigger(id, UsecodeEvent.HIT, contactArgs(o, force))
        }
        val gone = before.filter { it !in now && world.get(it) != null }
        for (o in gone) trigger(o, UsecodeEvent.RELEASE)
        if (gone.isNotEmpty()) trigger(id, UsecodeEvent.RELEASE)
        return now
    }

    /** Un tick del gioco (Game::tick del fork). */
    private fun advance() {
        tick++
        if (tick == 1 && newGame) {
            vm.stasis = true
            world.objects().firstOrNull { id -> world.get(id)?.let { it.shape == FIRST_EGG_SHAPE && it.quality == FIRST_EGG_QUALITY } == true }
                ?.let { trigger(it, UsecodeEvent.HATCH) }
        }
        if (cacheIn) {
            cacheIn = false
            for (id in world.objects().filter { it >= 256 }) trigger(id, UsecodeEvent.CACHED_IN)
        }
        clock++
        val aloft = world.tickActing(flights.map { it.id })
        finishEnded()
        animCalls()
        for (id in world.people.gone.toList().also { world.people.gone.clear() }) vanish(id)
        for (id in world.animate(tick)) if (world.isFast(id)) trigger(id, UsecodeEvent.ANIM)
        for (h in eggs.check(world)) when (h) {
            is Hatch.Usecode -> trigger(h.id, UsecodeEvent.HATCH)
            is Hatch.Teleport -> {
                trace("H ${h.map} ${h.id}")
                if (teleport(h.map, h.id)) return // un posto nuovo: le sue uova si guardano al prossimo tick
            }
        }
        if (tick % FAST_AREA_EVERY == 1 || mapChanged) refreshFast()
        schedule()
        walk()
        loiter()
        rise()
        heal()
        grantPeace()
        flyFireballs()
        tickFlares()
        world.tickSprites()
        finishEnded()
        fly()
        // Chi un'azione ha lasciato senza appoggio vola dal prossimo tick (ANIMPRIM.C: un processo nuovo).
        for ((id, v) in aloft) hurl(id, v.x, v.y, v.z, 2, null)
        feign()
        fight()
        peopleContacts()
        runScripts()
        if (mapFixes && tick % WIPED_EVERY == 0) MapFixes.wiped(world)
    }

    /** Gli eventi di contatto di tutti gli altri nella zona vicina (people_contacts del fork): piastre, ragnatele. */
    private fun peopleContacts() {
        for (id in AVATAR + 1 until 256) {
            if (world.get(id) != null && world.isFast(id)) stepContacts(id) else footing.remove(id)
        }
    }

    /** Un passo di chi cammina; il suo script sa quando arriva (1) o rinuncia (0). */
    private fun walk() {
        walks.removeAll { w ->
            // Chi combatte va dove lo porta il combattimento.
            val fighting = w.actor != AVATAR && world.inCombat(w.actor)
            if (fighting) vm.finish(w.pid, 0)
            fighting
        }
        walks.removeAll { w ->
            if (!vm.alive(w.pid)) {
                w.stand(world) // (il suo script è stato fermato)
                return@removeAll true
            }
            val arrived = w.step(world) ?: return@removeAll false
            vm.finish(w.pid, if (arrived) 1 else 0)
            true
        }
    }

    /** Fa partire l'evento [event] di [id] (un clic, un doppio clic, un uovo...). */
    fun trigger(id: Int, event: Int, args: ByteArray = ByteArray(0)): Int? = vm.itemEvent(id, event, args)?.also {
        trace("E $id $event $it")
        if (event == UsecodeEvent.USE && id in 2 until 256) talks += it
    }

    /** Fa partire l'evento [event] di [id] e lo fa girare subito, finché aspetta o finisce. */
    private fun eventNow(id: Int, event: Int) {
        val it = world.get(id) ?: return
        val family = (world.shapes.typeFlags.raw(it.shape).getOrElse(1) { 0 }.toInt() and 0xFF) shr 4
        val pid = vm.callEvent(UsecodeVm.eventClass(vm.usecode, id, it, family, event), event, id) ?: return
        vm.runNow(pid)
    }

    private fun finishEnded() {
        for (pid in world.people.ended.toList().also { world.people.ended.clear() }) vm.finish(pid, 0)
    }

    private fun runScripts() {
        // I posti liberi per createActor degli script: le altre mappe cambiano solo col cambio di mappa, e lo script
        // controlla quella di adesso; una volta al secondo basta.
        if (tick % 30 == 0 || vm.freeNpcs.isEmpty()) {
            vm.freeNpcs.clear()
            vm.freeNpcs += freeNpcs()
        }
        vm.minutes = clock / TICKS_PER_MINUTE
        vm.clock = clock
        vm.tick()
        val done = mutableListOf<Int>()
        val asked = vm.requests.toList()
        vm.requests.clear()
        for (r in asked) {
            trace("Q ${r.traceText()}")
            when (r) {
                is Request.CameraFollow -> camera.setCenterOn(world, r.id)?.let(done::add)
                is Request.CameraScroll -> camera.scrollTo(world, r.pid, r.to)?.let(done::add)
                is Request.CameraMove -> camera.moveTo(r.to)?.let(done::add)
                is Request.Sprite -> world.startSprite(r.pid, r.shape, r.first, r.last, r.repeats, r.delay, r.at)
                is Request.StopActing -> world.stopActing(r.id)
                is Request.Hit -> receiveHit(r.target, r.by, r.dir, r.damage, r.kind)
                is Request.SetDead -> stats[r.id]?.let { stats[r.id] = it.copy(dead = r.dead) }
                is Request.Grow -> grow(r.stat, r.amount)
                is Request.Feed -> feed(r.food)
                is Request.Hatch -> hatchMonster(r.egg)
                is Request.Explode -> explode(r.id, r.destroy)
                is Request.Ignite -> ignite(r.x, r.y)
                is Request.Fireball -> tonysBall(r.kind, r.variety, r.at)
                Request.GrantPeace -> castGrantPeace()
                is Request.Created -> madeActor(r.id)
                is Request.Loiter -> startLoitering(r.id)
                is Request.SetHour -> {
                    clock = (sleepUntil ?: r.hours) * TICKS_PER_MINUTE * 60
                    sleepUntil = null
                    scheduled = null // tutti dove devono stare adesso
                }
                is Request.Walk -> {
                    stopLoitering(r.actor)
                    walks.removeAll { it.actor == r.actor } // (un ordine nuovo sostituisce il vecchio)
                    walks += Walk.script(world, r.pid, r.actor, Point(r.to.first, r.to.second, r.to.third), r.target)
                }
                is Request.Hurl -> hurl(r.id, r.v.first, r.v.second, r.v.third, r.gravity, r.pid)
                is Request.Fall -> fall(r.id)
                is Request.StopFlight -> stopFlight(r.id)
                is Request.Teleported -> if (r.id == AVATAR) avatarJumped(r.at) else redrawSleepers(r.id, r.by)
                // Una mappa nuova: i suoi script ripartono da capo, il resto era per la vecchia.
                is Request.TeleportToEgg -> if (teleport(r.map, r.id)) return
                is Request.AvatarTo -> {
                    moveAvatar(r.map, r.at, r.by)
                    vm.finish(r.pid, 0) // lo script va avanti, sulla mappa nuova
                    return
                }
                is Request.Fetch -> {
                    fetch(r.id, r.at)
                    // (Nell'area veloce il suo evento gira subito, prima che lo script vada avanti, come per un
                    // teletrasporto sulla mappa: Beren chiamato dalla sua mappa smette subito il suo giro.)
                    val alive = stats[r.id]?.dead != true
                    if (world.get(r.id) != null && world.inFastArea(r.at.first, r.at.second) && alive) {
                        world.setFast(r.id, true)
                        eventNow(r.id, UsecodeEvent.ENTER_FAST_AREA)
                    }
                    done += r.pid
                }
                else -> Unit
            }
        }
        camera.tick(world)?.let(done::add)
        for (pid in done) vm.finish(pid, 0)
        gesture()
    }

    /**
     * Uno script ha mandato l'Avatar in [at] su questa mappa: con la telecamera su di lui l'area veloce va lì subito
     * (l'originale sposta telecamera e cache degli oggetti nel teletrasporto stesso), anche se lo stesso script lo
     * rimanda subito indietro: il Teschio dei Terremoti fa proprio così. Con la telecamera altrove non si muove niente.
     */
    internal fun avatarJumped(at: Triple<Int, Int, Int>) {
        val now = world.get(AVATAR) ?: return
        val moved = now.x != at.first || now.y != at.second || now.z != at.third
        if (moved) world.set(AVATAR, now.copy(x = at.first, y = at.second, z = at.third))
        refreshFast()
        if (moved) world.set(AVATAR, now)
    }

    /**
     * Qualcuno teletrasportato sulla mappa: il letto dove dormiva si ridisegna (il suo enterFastArea), così non resta
     * qualcuno che dorme in un letto vuoto. Non quando è il letto stesso a spostarlo.
     */
    private fun redrawSleepers(who: Int, by: Int) {
        val beds = world.objects().filter { id ->
            world.get(id)?.let { it.shape to who } in SLEEPERS && world.isFast(id) && id != by
        }
        for (id in beds) trigger(id, UsecodeEvent.ENTER_FAST_AREA)
    }

    /** Ricalcola l'area veloce intorno a dove guarda la telecamera: chi entra e chi esce riceve il suo evento. */
    private fun refreshFast() {
        val at = if (camera.following() == AVATAR) world.get(AVATAR)?.let { WorldAt(it.x, it.y, it.z) } else camera.focus(world)
        at ?: return
        val change = fast.update(world, at.first to at.second)
        for (id in change.entered) if (stats[id]?.dead != true) trigger(id, UsecodeEvent.ENTER_FAST_AREA)
        for (id in change.left) {
            if (id < 256) endProcs(id)
            val fastOnly = id != AVATAR && world.get(id)?.let { it.flags and ItemFlag.FAST_ONLY != 0 && it.npc != 0 } == true
            val thing = id >= 256 && world.index(id)?.let { world.entry(it) }?.let { it.item.flags and ItemFlag.FAST_ONLY != 0 && !it.glob } == true
            when {
                fastOnly -> putAway(id)
                thing -> world.remove(id)
                else -> trigger(id, UsecodeEvent.LEAVE_FAST_AREA)
            }
        }
    }

    internal fun endProcs(id: Int) = vm.killItemProcesses(id, UsecodeVm.PROC_TYPE_ALL, 0)

    /** Una creatura messa via: fuori dalla mappa, il suo posto libero. */
    fun putAway(id: Int) {
        val it = world.get(id) ?: return
        endProcs(id)
        world.set(id, it.copy(flags = it.flags or ItemFlag.ETHEREAL))
        world.setVoid(id, true)
        world.setInCombat(id, false)
        fights.remove(id)
        stopLoitering(id)
        rising.removeAll { r -> r.id == id }
        stopWalking(id)
    }

    /** Chi un'azione ha fatto sparire. */
    private fun vanish(id: Int) {
        if (world.get(id) == null || world.isVoid(id)) return
        putAway(id)
        world.get(id)?.let { world.set(id, it.copy(flags = it.flags or PARKED)) }
    }

    /**
     * L'Avatar della partita nuova come l'originale: senza l'armatura magica che gli mette il primo salvataggio e con
     * lo zaino indossato.
     */
    private fun dressNewAvatar() {
        fun worn(id: Int) = world.get(id)?.let { it.flags and ItemFlag.EQUIPPED != 0 } == true
        var packed = world.contents(AVATAR).any { worn(it) && world.holds(it) }
        for (id in world.contents(AVATAR)) {
            val it = world.get(id) ?: continue
            if (it.shape == STARTING_ARMOUR) {
                world.destroy(id)
            } else if (!packed && world.holds(id)) {
                packed = true
                val z = world.slotOf(it.shape)?.let { s -> s.code - 1 } ?: 6
                world.set(id, it.copy(x = Equip.BACKPACK_SPOT.first, y = Equip.BACKPACK_SPOT.second, z = z, flags = it.flags or ItemFlag.EQUIPPED))
            }
        }
    }

    /**
     * Chi parla gesticola mentre la sua frase o domanda è aperta (l'azione 53, che negli script non c'è), e torna fermo
     * quando ha finito; solo chi sta in piedi o sta già parlando, con una pausa di 1-3 secondi tra un gesto e l'altro.
     */
    private fun gesture() {
        for (e in vm.events) {
            val (pid, item) = when (e) {
                is UiEvent.Bark -> e.pid to e.item
                is UiEvent.Ask -> e.pid to e.item
                else -> continue
            }
            if (e is UiEvent.Ask && e.pid !in talks) talks += e.pid
            if (item in 2 until 256 && vm.alive(pid) && (pid to item) !in talkers) talkers += pid to item
        }
        val (talking, done) = talkers.partition { vm.alive(it.first) }
        talkers.clear()
        talkers += talking
        for ((_, id) in done) {
            if (talkers.any { it.second == id }) continue
            val acting = world.acting(id)?.first
            if (world.lastAnim(id) == ActorAction.TALK && (acting == null || acting == ActorAction.TALK)) {
                world.play(id, ActorAction.STAND, facing(id))
                world.setLastAnim(id, ActorAction.TALK)
            }
        }
        val quiet = talkers.map { it.second }
        talkRest.keys.retainAll(quiet.toSet())
        for (id in quiet) {
            val busy = world.isActing(id) || talkRest[id]?.let { tick < it } == true
            val able = world.get(id)?.let { world.shapes.anim(it.shape, ActorAction.TALK) != null } == true &&
                world.lastAnim(id).let { it == ActorAction.STAND || it == ActorAction.TALK } &&
                !world.inCombat(id) && stats[id]?.dead != true
            if (!busy && able) {
                val ticks = world.play(id, ActorAction.TALK, facing(id)) ?: 0
                val rest = (1 + world.roll(3)) * 30
                talkRest[id] = tick + ticks + rest
            }
        }
    }

    /** Dove guarda [id] per i gesti: l'ultima azione, se no il fotogramma, se no a nord. */
    private fun facing(id: Int): Int =
        world.lastDir(id) ?: world.get(id)?.let { world.facingBy(it, true) ?: world.facingBy(it, false) } ?: 0

    companion object {
        /** Ogni quanti tick si ricalcola l'area veloce. */
        const val FAST_AREA_EVERY = 10

        /** Ogni quanti tick si guarda la fila di pavimento delle catacombe (docs/34). */
        const val WIPED_EVERY = 30

        /** L'uovo che fa partire la partita nuova (shape e qualità). */
        const val FIRST_EGG_SHAPE = 73
        const val FIRST_EGG_QUALITY = 36

        /** L'armatura magica del primo salvataggio, che l'originale toglie. */
        const val STARTING_ARMOUR = 64

        /** I tick dell'orologio in un minuto del gioco (un giorno sono 24 x 900 secondi veri). */
        const val TICKS_PER_MINUTE = 24 * 900 * 30 / (24 * 60)

        /** Le 9 del mattino del primo giorno. */
        const val NEW_GAME_CLOCK = 9 * 60 * TICKS_PER_MINUTE

        /** Il passo più lungo in un tick (una corsa, un salto, una spinta); di più è un teletrasporto. */
        private const val MOST_IN_A_TICK = 128

        private fun isStep(a: Point, b: Point) =
            maxOf(kotlin.math.abs(a.x - b.x), kotlin.math.abs(a.y - b.y), kotlin.math.abs(a.z - b.z)) <= MOST_IN_A_TICK

        /** Quanto forte colpisce quello che incontra uno spostamento di (dx, dy, dz) (makeItSo di MOTRAK.C). */
        internal fun force(dx: Int, dy: Int, dz: Int): Int {
            val x = kotlin.math.abs(dx shr 2)
            val y = kotlin.math.abs(dy shr 2)
            val z = kotlin.math.abs(dz)
            return ((x + y + z + maxOf(x, y, z)) / 2).toShort().toInt()
        }

        /** (La shape del letto, chi ci dorme.) */
        private val SLEEPERS = setOf(567 to 7)

        /** Le flag di chi è messo via dopo essere sparito. */
        private const val PARKED = ItemFlag.ETHEREAL or ItemFlag.FAST_ONLY
    }
}
