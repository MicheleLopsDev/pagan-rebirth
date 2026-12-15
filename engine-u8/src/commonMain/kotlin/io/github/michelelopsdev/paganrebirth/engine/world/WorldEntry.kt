// Porting di Traits, Origin ed Entry di crates/u8engine/src/world.rs.
package io.github.michelelopsdev.paganrebirth.engine.world

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFamily
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFlag

/** Quello che il mondo deve sapere della shape di una cosa. */
data class Traits(
    val flat: Boolean,
    val land: Boolean,
    val roof: Boolean,
    val draw: Boolean,
    val solid: Boolean,
    val occl: Boolean,
    val trans: Boolean,
    /** Cambia fotogramma da sola (scenario animato). */
    val anim: Boolean,
    /** Impronta quadrata grande almeno come una mattonella. */
    val bigSquare: Boolean,
    val over: Boolean,
    /** Solo per l'editor, mai visibile nel gioco. */
    val editor: Boolean,
    /** Un personaggio (o l'Avatar). */
    val actor: Boolean,
    val family: Int,
    /** Un uovo: un innesco invisibile (script, mostri, teletrasporto). */
    val egg: Boolean,
    /** La shape ha un fotogramma non vuoto da mostrare. */
    val pixels: Boolean,
)

/** Da dove viene una cosa, che decide come si salva. */
enum class Origin {
    /** FIXED.DAT: mai salvato (non può cambiare neanche nell'originale). */
    FIXED,

    /** NONFIXED.DAT, o creato da uno script: si salva con la mappa. */
    MOVABLE,

    /** Un personaggio: si salva nella cache degli oggetti. */
    ACTOR,
}

/** Una cosa del mondo: `item.x/y/z` è l'angolo in basso davanti della scatola, [x0]/[y0] quello dietro, [z1] la cima. */
class WorldEntry(
    val item: MapItem,
    val x0: Int,
    val y0: Int,
    val z1: Int,
    val traits: Traits,
) {
    /** Distrutta: resta per tenere fermi gli indici, ma il suo numero non porta più a niente. */
    var gone = false

    /** Nel vuoto etereo degli script: si trova ancora, ma non è sulla mappa (non si vede, non ingombra). */
    var void = false

    /** Uova: già partite mentre l'Avatar è nel loro raggio. */
    var hatched = false
    var origin = if (item.npc != 0) Origin.ACTOR else Origin.MOVABLE

    /** Dentro questo contenitore (o portata da questo personaggio): allora non è sulla mappa. */
    var parent: Int? = null

    /** Il suo posto nella lista del suo blocco da 512: le ricerche degli script trovano le cose in quell'ordine. */
    var seq = 0

    /** Nell'area veloce (FLG_FASTAREA di ScummVM): ha avuto il suo enterFastArea. */
    var fast = false

    /** Viene da un uovo di glob: l'originale li espande solo intorno all'Avatar, quindi altrove le ricerche non li trovano. */
    var glob = false

    fun bounds() = Bounds(x0, y0, item.z, item.x, item.y, z1)

    /** Sulla mappa: non distrutta e non nel vuoto. */
    fun present() = !gone && !void

    /** Si vede nel gioco: presente, con pixel, e non è un uovo, un segno dell'editor o una cosa invisibile. */
    fun shown() = present() && traits.pixels && !traits.egg && !traits.editor && item.flags and ItemFlag.INVISIBLE == 0

    /** Un uovo, o un segno dell'editor non solido: mai d'intralcio (i segni solidi sono i muri invisibili dell'originale). */
    fun marker() = traits.egg || (traits.editor && !traits.solid)

    /** Qualcosa su cui si sta, se è sotto i piedi: non i personaggi, tranne le creature che l'originale segna come terra. */
    fun underfoot() = !traits.actor || traits.land

    /** Qualcosa su cui stare o contro cui sbattere. */
    fun physical() = present() && !marker() && (traits.solid || traits.land)

    /** Una copia con un'altra cosa al posto di [item] (scatola e caratteristiche ricalcolate), con lo stato di questa. */
    internal fun replaced(shapes: WorldShapes, newItem: MapItem): WorldEntry = of(shapes, newItem).also {
        it.gone = gone
        it.void = void
        it.hatched = hatched
        it.origin = origin
        it.parent = parent
        it.seq = seq
        it.fast = fast
        it.glob = glob
    }

    companion object {
        fun of(shapes: WorldShapes, item: MapItem): WorldEntry {
            val info = shapes.typeFlags[item.shape]
            val anim = shapes.animates(item.shape)
            val pad = info.footpad(item.flags and ItemFlag.FLIPPED != 0)
            val pixels = if (anim) {
                (0 until shapes.frameCount(item.shape)).any { shapes.hasPixels(item.shape, it) }
            } else {
                shapes.hasPixels(item.shape, item.frame)
            }
            return WorldEntry(
                item = item,
                x0 = item.x - pad.x,
                y0 = item.y - pad.y,
                z1 = item.z + pad.z,
                traits = Traits(
                    flat = pad.z == 0,
                    land = info.has(ShapeFlag.LAND),
                    roof = info.has(ShapeFlag.ROOF),
                    draw = info.has(ShapeFlag.DRAW),
                    solid = info.has(ShapeFlag.SOLID),
                    occl = info.has(ShapeFlag.OCCL),
                    trans = info.has(ShapeFlag.TRANSL),
                    anim = anim,
                    bigSquare = pad.x == pad.y && pad.x >= 128,
                    over = info.has(ShapeFlag.OVER),
                    editor = info.has(ShapeFlag.EDITOR),
                    actor = item.npc != 0,
                    family = info.family,
                    egg = ShapeFamily.isEgg(info.family),
                    pixels = pixels,
                ),
            )
        }
    }
}
