package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.engine.data.SaveGame
import io.github.michelelopsdev.paganrebirth.engine.game.AvatarInput
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.WorldAt
import io.github.michelelopsdev.paganrebirth.engine.render.MapScene
import io.github.michelelopsdev.paganrebirth.engine.render.ScreenRect
import io.github.michelelopsdev.paganrebirth.engine.usecode.UsecodeEvent
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.takeSounds

/**
 * Una partita sulla mappa [map] (docs/19, punto 12): il mondo vivo, gli script con le funzioni native vere, 30 tick
 * al secondo come l'originale, e quello che gli script mostrano ([overlay]). Senza Compose, così si prova nei test.
 * Una mappa alla volta; il tick è quello del gioco ([GameTick]): nella mappa 3 parte la scena iniziale della partita
 * nuova. La scena ha un posto per ogni voce del mondo e si aggiorna solo dove il mondo è cambiato. Suoni, musica e
 * voci vanno ad [audio], se c'è.
 */
class GameSession(private val data: ExtractedGame, val map: Int, val overlay: ScriptOverlay, private val audio: GameAudio? = null) {
    val world: World = data.world(map)
    private val typeFlags = data.typeFlags
    private val frames = data::frames
    private val game: GameTick? = data.play(world)
    private var clock = 0f

    /** La scena del mondo com'è adesso: un posto per ogni voce del mondo, aggiornata dove il mondo cambia. */
    val scene: MapScene = MapScene(List(world.size) { world.entry(it).item }, typeFlags, frames) { !onMap(it) }

    init {
        world.takeDirty()
    }

    /** Gli script ci sono (EUSECODE.FLX nella cartella estratta). */
    val scripted: Boolean get() = game != null

    /** In questa mappa c'è l'Avatar da guidare. */
    val hasAvatar: Boolean get() = game?.avatar != null

    /** Il nome dell'Avatar (per il libro del menu). */
    val avatarName: String get() = game?.vm?.avatarName ?: ""

    /**
     * La partita com'è adesso come salvataggio nel formato dell'originale (partendo da quello da cui si è caricata);
     * null senza script o senza l'Avatar su questa mappa.
     */
    fun snapshot(): SaveGame? {
        val game = game?.takeIf { it.avatar != null } ?: return null
        val base = data.save ?: return null
        return data.saveWriter.save(base, game)
    }

    /** Dove guarda la telecamera del gioco (seguendo l'Avatar o una scena); null senza script o fuori dalla mappa. */
    fun focus(): WorldAt? = game?.camera?.focus(world)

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
        clock += seconds.coerceIn(0f, MAX_CATCH_UP)
        var changed = false
        while (clock >= TICK) {
            clock -= TICK
            game.step(if (overlay.blocking) AvatarInput.NONE else input())
            while (game.vm.events.isNotEmpty()) {
                val e = game.vm.events.removeFirst()
                audio?.on(e) { id -> world.get(id)?.shape }
                overlay.push(e)
                changed = true
            }
            for ((sfx, who, step) in world.takeSounds()) audio?.frameSound(sfx, who, step)
            changed = overlay.expire(game.vm, TICK) or changed
        }
        for (i in world.takeDirty()) {
            scene.update(i, world.entry(i).item, gone = !onMap(i))
            changed = true
        }
        return changed
    }

    /** Il numero della cosa di una voce della [scene]. */
    fun idOf(sceneIndex: Int): Int = world.id(sceneIndex)

    /** Il rettangolo dello sprite della cosa [id] sullo schermo (pixel del gioco nel mondo); null se non è sulla mappa. */
    fun rectOf(id: Int): ScreenRect? = world.index(id)?.let { i -> scene.entries[i].takeUnless { it.gone }?.rect }

    /** Il giocatore guarda [id] (un clic): parte il suo evento look. */
    fun look(id: Int) = event(id, UsecodeEvent.LOOK)

    /** Il giocatore usa [id] (un doppio clic): porte, leve, cartelli, libri, dialoghi. */
    fun use(id: Int) = event(id, UsecodeEvent.USE)

    /** Un clic nel punto ([x], [y]) del buffer va prima alle frasi, domande e pagine aperte. True se l'hanno usato. */
    fun clickOverlay(x: Int, y: Int): Boolean = game?.let { overlay.click(x, y, it.vm) } == true

    /** I tasti 1-9 scelgono una risposta. */
    fun key(n: Int): Boolean = game?.let { overlay.key(n, it.vm) } == true

    private fun event(id: Int, event: Int) {
        val game = game ?: return
        if (overlay.blocking) return
        game.trigger(id, event)
    }

    /** La voce [i] del mondo è sulla mappa: non distrutta, non nel vuoto, non dentro qualcosa. */
    private fun onMap(i: Int): Boolean = world.entry(i).let { it.present() && it.parent == null }

    companion object {
        /** Un tick: l'originale ne fa 30 al secondo. */
        const val TICK = 1f / 30

        private const val MAX_CATCH_UP = 0.25f
    }
}
