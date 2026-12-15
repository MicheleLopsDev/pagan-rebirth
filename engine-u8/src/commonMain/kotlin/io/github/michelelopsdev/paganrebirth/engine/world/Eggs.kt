// Porting di crates/u8engine/src/eggs.rs.
package io.github.michelelopsdev.paganrebirth.engine.world

import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFamily

/** Qualcosa che un uovo vuole fare. */
sealed interface Hatch {
    /** Far girare l'evento `hatch` dello script dell'uovo. */
    data class Usecode(val id: Int) : Hatch

    /** Portare l'Avatar all'uovo di arrivo con questo numero sulla mappa [map]. */
    data class Teleport(val map: Int, val id: Int) : Hatch
}

/**
 * Le uova: inneschi invisibili che partono quando l'Avatar entra nel loro raggio. Le uova di script fanno girare
 * l'evento `hatch` della loro classe, quelle di teletrasporto spostano l'Avatar. Quelle dei mostri le fanno partire
 * gli script, non la vicinanza.
 */
class Eggs {
    /** Appena arrivato da un teletrasporto: non si rimbalza subito indietro da uno vicino. */
    private var justTeleported = false

    fun arrivedByTeleport() {
        justTeleported = true
    }

    /** Controlla l'Avatar contro ogni uovo della mappa. Ogni uovo parte una volta per ogni visita nel suo raggio. */
    fun check(world: World): List<Hatch> {
        val av = world.index(World.AVATAR)?.let { world.entry(it) } ?: return emptyList()
        val fired = mutableListOf<Hatch>()
        var nearTeleporter = false
        for (idx in world.eggs().toList()) {
            val e = world.entry(idx)
            if (!e.present() || !inRange(e.item, av.x0, av.y0, av.item.x, av.item.y, av.item.z)) {
                e.hatched = false
                continue
            }
            val teleporter = e.traits.family == ShapeFamily.TELEPORTEGG && isTeleporter(e.item)
            nearTeleporter = nearTeleporter || teleporter
            if (e.hatched || (teleporter && justTeleported)) continue
            e.hatched = true
            when {
                e.traits.family == ShapeFamily.TELEPORTEGG && teleporter -> fired += Hatch.Teleport(e.item.mapnum, e.item.quality and 0xFF)
                e.traits.family == ShapeFamily.UNKEGG -> fired += Hatch.Usecode(world.id(idx))
                else -> Unit // gli arrivi non fanno niente; le uova dei mostri aspettano gli script
            }
        }
        if (!nearTeleporter) justTeleported = false
        return fired
    }

    companion object {
        /** Lo spazio in altezza intorno a un uovo che conta come dentro. */
        const val Z_RANGE = 48

        /** I teletrasporti vanno a coppie: quelli di partenza (fotogramma diverso da 1) portano all'arrivo (fotogramma 1) con lo stesso numero. */
        fun isTeleporter(egg: MapItem) = egg.frame != 1

        /**
         * L'Avatar, con l'impronta da (x0, y0) (escluso) al suo angolo (x, y) all'altezza z, è nel raggio dell'uovo? Il
         * raggio è in celle da 32 per lato dall'angolo dell'uovo (x nel nibble alto del byte npc, y in quello basso);
         * basta che l'impronta ci entri, bordi compresi, con i piedi entro 48 sopra o sotto (EggHatcher::process di EGG.C).
         * Un raggio 0 è la linea dell'uovo stesso: chi ci passa sopra lo fa partire.
         */
        fun inRange(egg: MapItem, x0: Int, y0: Int, x: Int, y: Int, z: Int): Boolean {
            val rx = (egg.npcnum shr 4) * 32
            val ry = (egg.npcnum and 0xF) * 32
            return x >= egg.x - rx && x0 < egg.x + rx && y >= egg.y - ry && y0 < egg.y + ry && kotlin.math.abs(z - egg.z) <= Z_RANGE
        }
    }
}
