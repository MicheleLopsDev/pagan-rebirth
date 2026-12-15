package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.render.MapScene
import io.github.michelelopsdev.paganrebirth.engine.render.ScreenRect
import io.github.michelelopsdev.paganrebirth.engine.usecode.InstantRequests
import io.github.michelelopsdev.paganrebirth.engine.usecode.IntrinsicTable
import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeEvent
import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeVm
import io.github.michelelopsdev.paganrebirth.engine.usecode.WorldHost
import io.github.michelelopsdev.paganrebirth.engine.world.World

/**
 * Una partita sulla mappa [map] (docs/19, punto 12): il mondo vivo, gli script con le funzioni native vere, 30 tick
 * al secondo come l'originale, e quello che gli script mostrano ([overlay]). Senza Compose, così si prova nei test.
 * Una mappa alla volta e niente personaggi che camminano (sessione 10): il lavoro degli script per il gioco si dà
 * per fatto subito ([InstantRequests]).
 */
class GameSession(game: ExtractedGame, val map: Int, val overlay: ScriptOverlay) {
    val world: World = game.world(map)
    private val typeFlags = game.typeFlags
    private val frames = game::frames
    private val vm: UsecodeVm? = game.usecode?.let { UsecodeVm(it, WorldHost(world, game.stats()), IntrinsicTable) }
    private var clock = 0f

    private var ids: List<Int> = emptyList()
    private var where: Map<Int, Int> = emptyMap()

    /** La scena del mondo com'è adesso: si rifà quando il mondo cambia. */
    var scene: MapScene = buildScene()
        private set

    init {
        world.takeDirty()
    }

    /** Gli script ci sono (EUSECODE.FLX nella cartella estratta). */
    val scripted: Boolean get() = vm != null

    /**
     * Passa il tempo ([seconds] veri, al massimo un quarto di secondo per volta): un tick ogni trentesimo di secondo.
     * True se c'è da ridisegnare.
     */
    fun update(seconds: Float): Boolean {
        val vm = vm ?: return false
        clock += seconds.coerceIn(0f, MAX_CATCH_UP)
        var changed = false
        while (clock >= TICK) {
            clock -= TICK
            vm.tick()
            changed = drain(vm) or changed
            changed = overlay.expire(vm, TICK) or changed
        }
        if (world.takeDirty().isNotEmpty()) {
            scene = buildScene()
            changed = true
        }
        return changed
    }

    /** Il numero della cosa di una voce della [scene]. */
    fun idOf(sceneIndex: Int): Int = ids[sceneIndex]

    /** Il rettangolo dello sprite della cosa [id] sullo schermo (pixel del gioco nel mondo); null se non è sulla mappa. */
    fun rectOf(id: Int): ScreenRect? = where[id]?.let { scene.entries[it].rect }

    /** Il giocatore guarda [id] (un clic): parte il suo evento look. */
    fun look(id: Int) = event(id, UsecodeEvent.LOOK)

    /** Il giocatore usa [id] (un doppio clic): porte, leve, cartelli, libri, dialoghi. */
    fun use(id: Int) = event(id, UsecodeEvent.USE)

    /** Un clic nel punto ([x], [y]) del buffer va prima alle frasi, domande e pagine aperte. True se l'hanno usato. */
    fun clickOverlay(x: Int, y: Int): Boolean = vm?.let { overlay.click(x, y, it) } == true

    /** I tasti 1-9 scelgono una risposta. */
    fun key(n: Int): Boolean = vm?.let { overlay.key(n, it) } == true

    private fun event(id: Int, event: Int) {
        val vm = vm ?: return
        if (overlay.blocking) return
        vm.itemEvent(id, event)
    }

    /** Le frasi, domande e letture vanno all'interfaccia, il lavoro per il gioco si dà per fatto. */
    private fun drain(vm: UsecodeVm): Boolean {
        var changed = false
        while (vm.events.isNotEmpty()) {
            overlay.push(vm.events.removeFirst())
            changed = true
        }
        val work = vm.requests.toList()
        vm.requests.clear()
        for (r in work) InstantRequests.settle(vm, r)
        return changed
    }

    /** Le cose sulla mappa (non distrutte, non nel vuoto, non dentro qualcosa), nell'ordine del mondo. */
    private fun buildScene(): MapScene {
        val items = mutableListOf<MapItem>()
        val numbers = mutableListOf<Int>()
        for (i in 0 until world.size) {
            val e = world.entry(i)
            if (!e.present() || e.parent != null) continue
            items += e.item
            numbers += world.id(i)
        }
        ids = numbers
        where = numbers.withIndex().associate { (k, id) -> id to k }
        return MapScene(items, typeFlags, frames)
    }

    companion object {
        /** Un tick: l'originale ne fa 30 al secondo. */
        const val TICK = 1f / 30

        private const val MAX_CATCH_UP = 0.25f
    }
}
