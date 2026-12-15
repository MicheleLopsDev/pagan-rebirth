// Porting di crates/u8engine/src/usecode/host.rs (l'interfaccia e Pop; WorldHost sta in WorldHost.kt).
package io.github.michelelopsdev.paganrebirth.engine.usecode

import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.world.Npc

/**
 * Quello che gli script vedono del gioco. La macchina e le funzioni native toccano il mondo solo da qui, così si
 * provano con un mondo finto e il mondo può cambiare senza toccare l'interprete. Gli oggetti si chiamano con il loro
 * numero (i personaggi da 1 a 255). Ogni funzione ha la risposta di riserva del fork, così un mondo finto scrive solo
 * quello che gli serve; [WorldHost] è quello vero.
 */
interface Host {
    fun item(id: Int): MapItem?

    fun setItem(id: Int, item: MapItem) {}

    fun destroy(id: Int) {}

    /** Aggiunge una cosa nuova (sulla mappa se [onMap], se no nel vuoto); restituisce il suo numero. */
    fun create(item: MapItem, onMap: Boolean): Int = 0

    /** Gli 8 byte grezzi di TYPEFLAG.DAT per la shape. */
    fun typeflag(shape: Int): ByteArray

    fun frameCount(shape: Int): Int = 0

    /** Le cose la cui impronta sta entro [range] unità da (x, y). */
    fun area(x: Int, y: Int, range: Int): List<Int> = emptyList()

    /** La ricerca per zona di `loop`: oggetti entro [range] da (x, y), nell'ordine dei blocchi; con [recurse] anche quello che hanno dentro. */
    fun searchArea(x: Int, y: Int, range: Int, recurse: Boolean): List<Int> = area(x, y, range)

    /** La ricerca per superficie di `loop`: quello che sta sopra [id] ([above]) o lo regge ([below]). */
    fun searchSurface(id: Int, above: Boolean, below: Boolean): List<Int> = emptyList()

    /** Item::ascend: sale o scende di [dz] con quello che gli sta sopra; (fino in fondo, cosa far cadere). */
    fun ascend(id: Int, dz: Int): Pair<Boolean, List<Int>> = false to emptyList()

    /** getSurfaceWeight: quanto pesa tutto quello che sta sopra [id] (decimi). */
    fun surfaceWeight(id: Int): Int = 0

    /** Quello che sta sopra [id], fino in cima (grab lo fa cadere). */
    fun grab(id: Int): List<Int> = emptyList()

    /** Gli oggetti dentro un contenitore (o addosso a un personaggio). */
    fun contents(container: Int): List<Int> = emptyList()

    /** Il contenitore che tiene l'oggetto (o il personaggio che lo porta). */
    fun container(id: Int): Int? = null

    fun mapNum(): Int = 0

    /** [id] è nel mondo di questa mappa (sopra, o nel suo vuoto)? */
    fun here(id: Int): Boolean = true

    /** La mappa il cui mondo tiene il personaggio [id]. */
    fun home(id: Int): Int? = mapNum()

    /** Mette una cosa nel vuoto etereo (vero) o la riporta fuori (falso). */
    fun setEthereal(id: Int, on: Boolean) {}

    /** La direzione (0-7) di un personaggio. */
    fun dir(id: Int): Int = 4

    /** Fotogramma, specchiato e lunghezza di un passo di animazione, da ANIM.DAT. */
    fun animFrame(shape: Int, action: Int, dir: Int, step: Int): AnimFrame? = null

    /** Un personaggio è in posizione di combattimento? */
    fun inCombat(id: Int): Boolean = false

    fun setInCombat(id: Int, on: Boolean) {}

    /** Chi insegue chi combatte (0: ancora nessuno). */
    fun target(id: Int): Int = 0

    /** Manda qualcuno (in combattimento, se serve) contro [target]. */
    fun setTarget(id: Int, target: Int) {}

    /** C'è qualcun altro in combattimento (vivo, che non si finge morto) entro [range] da [id]? */
    fun fightingNear(id: Int, range: Int): Boolean = false

    /** Un personaggio è a metà di un'animazione? */
    fun busy(id: Int): Boolean = false

    /** Nel vuoto, in cima alla pila eterea. */
    fun pushEthereal(id: Int) = setEthereal(id, true)

    /** La cima della pila eterea. */
    fun etherealTop(): Int? = null

    /** Tira fuori dal vuoto la cima della pila eterea, verso [to]. Il suo numero, se c'era. */
    fun popEthereal(to: Pop): Int? = null

    /** Un personaggio nuovo di [shape] nel posto [id], nel vuoto in cima alla pila eterea (Actor::createActor). */
    fun createActor(id: Int, shape: Int, frame: Int): Boolean = false

    /** Una cosa di [shape] potrebbe stare a (x, y, z) (niente di solido in mezzo)? */
    fun canExistAt(shape: Int, x: Int, y: Int, z: Int): Boolean = true

    /** canExistAt dell'originale: posto per [shape] a (x, y, z), [mover] escluso, e (secondo [flags]) qualcosa sotto. */
    fun existsAt(shape: Int, x: Int, y: Int, z: Int, flags: Int, mover: Int?): Boolean = canExistAt(shape, x, y, z)

    /** L'azione di ANIM.DAT che un personaggio ha cominciato per ultima. */
    fun lastAnim(id: Int): Int = 2

    /** I numeri di un personaggio (NPCDATA), se [id] è un personaggio. */
    fun stats(id: Int): Npc? = null

    fun setStats(id: Int, npc: Npc) {}

    /** Il peso in decimi con tutto quello che ha dentro. */
    fun weight(id: Int): Int = 0

    /** Il personaggio [id] è morto, ovunque sia (null: non esiste)? */
    fun npcDead(id: Int): Boolean? = null

    /**
     * Lo spostamento di legalMoveToPoint (collideMove di ScummVM): verso (x, y, z), fermandosi prima di qualcosa di
     * solido. Null se era bloccato e [abort] l'ha lasciato dov'era.
     */
    fun collideMove(id: Int, x: Int, y: Int, z: Int, abort: Boolean): Collide? {
        moveTo(id, x, y, z)
        return Collide(true, emptyList(), emptyList())
    }

    /** Dentro il contenitore (o personaggio) [into]; con [check] solo se ci sta e l'Avatar può portarlo. Se è andato. */
    fun moveInto(id: Int, into: Int, check: Boolean): Boolean = false

    /** canReach di ScummVM: entro [range] (da scatola a scatola) e in vista. */
    fun canReach(id: Int, other: Int, range: Int): Boolean {
        val a = item(id) ?: return false
        val b = item(other) ?: return false
        return maxOf(kotlin.math.abs(a.x - b.x), kotlin.math.abs(a.y - b.y)) <= range
    }

    /** getRange di ScummVM: lo spazio tra le due scatole. */
    fun rangeBetween(id: Int, other: Int): Int? {
        val a = item(id) ?: return null
        val b = item(other) ?: return null
        return maxOf(kotlin.math.abs(a.x - b.x), kotlin.math.abs(a.y - b.y))
    }

    /** Item::enterFastArea: ora è nell'area veloce (null se non c'è proprio), e se il suo evento gira (sempre, tranne i morti). */
    fun enterFast(id: Int): Boolean? = true

    /** Un punto è nell'area veloce? */
    fun inFastArea(x: Int, y: Int): Boolean = false

    /** Actor::setEquip: [who] indossa [id] (se si indossa e il posto è libero). */
    fun setEquip(who: Int, id: Int): Boolean = false

    /** Sulla mappa a (x, y, z), fuori da contenitori e vuoto (Item::move). */
    fun moveTo(id: Int, x: Int, y: Int, z: Int) {
        item(id)?.let { setItem(id, it.copy(x = x, y = y, z = z)) }
    }

    /** Ferma quello che un personaggio sta recitando, dov'è. */
    fun stopActing(id: Int) {}

    /** Recita un'animazione; quanti tick ci mette (0: è fallita subito). */
    fun play(id: Int, action: Int, dir: Int): Int? = null

    /** Il processo [pid] aspetta quello che il personaggio sta recitando, e finisce se fallisce. */
    fun waitOnActing(id: Int, pid: Int) {}

    /** Quante azioni un personaggio sta recitando o ha in coda. */
    fun queued(id: Int): Int = 0

    /** Mette in coda un'azione (direzione 8: quella che avrà); [pid] finisce con lei. Falso: bloccato. */
    fun queue(id: Int, action: Int, dir: Int, pid: Int): Boolean = false
}

/** Dove va la cima della pila eterea. */
sealed interface Pop {
    /** Dov'era. */
    data object Back : Pop

    data class At(val x: Int, val y: Int, val z: Int) : Pop

    /** Dentro questo contenitore (in un punto a caso della sua finestra). */
    data class Into(val container: Int) : Pop
}

/** Com'è andato un [Host.collideMove]: arrivato senza ostacoli, cosa toccava prima, cosa tocca ora. */
data class Collide(val clear: Boolean, val before: List<Int>, val now: List<Int>)

/** Un passo di animazione: fotogramma, specchiato, quanti passi ha l'azione in quella direzione. */
data class AnimFrame(val frame: Int, val flipped: Boolean, val length: Int)
