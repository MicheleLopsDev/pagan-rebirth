// Porting della prima parte di src/lighting.rs e di outdoors/void_directions/sees_stars di src/shadows.rs di
// PaganRebuild (scareglow23, GPL-3.0-or-later, attraverso il fork PaganRebuildIItalian); docs/31.
package io.github.michelelopsdev.paganrebirth.engine.light

import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.world.World
import kotlin.math.exp
import kotlin.math.pow

/**
 * La luce generale: sotto il cielo aperto segue l'ora (come l'originale di giorno, calda all'alba e al tramonto,
 * scura e bluastra di notte), sottoterra è un po' più bassa e sempre uguale. I colori sono per canale, 1 = come
 * l'originale.
 */
object Sky {
    /** La luce sotto il cielo aperto nel giorno: (ora, rosso, verde, blu), da mezzanotte. */
    private val NIGHT = floatArrayOf(0.36f, 0.44f, 0.68f)
    private val SKY: List<Pair<Float, FloatArray>> = listOf(
        0f to NIGHT,
        5f to NIGHT,
        6.5f to floatArrayOf(0.88f, 0.78f, 0.72f),
        8f to floatArrayOf(1f, 1f, 1f),
        17f to floatArrayOf(1f, 1f, 1f),
        19f to floatArrayOf(0.92f, 0.74f, 0.62f),
        21f to NIGHT,
        24f to NIGHT,
    )

    /** Grotte, cantine e sotterranei (né sole né notte). */
    val UNDERGROUND = floatArrayOf(0.76f, 0.75f, 0.8f)

    /** Le stanze sotto un tetto, di giorno e di notte. */
    private val INDOOR_DAY = floatArrayOf(0.84f, 0.8f, 0.74f)
    private val INDOOR_NIGHT = floatArrayOf(0.6f, 0.53f, 0.46f)

    /** 27.000 tick dell'orologio sono un'ora di gioco. */
    const val TICKS_PER_HOUR = 27000

    /** L'ora (0..24, con i decimali) dell'orologio della partita. */
    fun hour(clock: Int): Float = (((clock.toLong() and 0xFFFFFFFFL) / 30 % (24 * 900)).toFloat()) / 900f

    /** La luce generale dove non brilla nessuna lampada: all'aperto ([sky]) secondo l'[hour], se no come sottoterra. */
    fun ambient(hour: Float, sky: Boolean): FloatArray {
        if (!sky) return UNDERGROUND.copyOf()
        val h = hour.mod(24f)
        val i = SKY.indexOfLast { it.first <= h }.coerceAtLeast(0).coerceAtMost(SKY.size - 2)
        val (h0, a) = SKY[i]
        val (h1, b) = SKY[i + 1]
        var t = ((h - h0) / (h1 - h0)).coerceIn(0f, 1f)
        t = t * t * (3f - 2f * t)
        return FloatArray(3) { a[it] + (b[it] - a[it]) * t }
    }

    /** La luce di una stanza sotto un tetto quando fuori c'è [outside]: tra quella di giorno e di notte. */
    fun indoor(outside: FloatArray): FloatArray {
        fun luma(c: FloatArray) = 0.3f * c[0] + 0.59f * c[1] + 0.11f * c[2]
        val day = ((luma(outside) - luma(NIGHT)) / (1f - luma(NIGHT))).coerceIn(0f, 1f)
        return FloatArray(3) { INDOOR_NIGHT[it] + (INDOOR_DAY[it] - INDOOR_NIGHT[it]) * day }
    }

    /** Le mappe sotto il cielo aperto (le altre sono grotte, sotterranei, il piano etereo). */
    private val OUTDOORS = setOf(3, 4, 5, 6, 7, 8, 12, 29, 37, 39, 40, 41, 56, 200, 223)

    fun outdoors(map: Int): Boolean = map in OUTDOORS

    private val DIRS = listOf(0 to -1, 1 to -1, 1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0, -1 to -1)

    /** Da tante direzioni vuote in su, l'Avatar è in una stanza nel vuoto (una cantina). */
    const val VOID_ROOM = 3

    /**
     * In quante delle otto direzioni intorno a un punto c'è il vuoto (niente, o solo le lastre nere che riempiono il
     * vuoto intorno alle stanze). Le cantine stanno come isole nel vuoto; all'aperto intorno c'è sempre terra o mare.
     */
    fun voidDirections(world: World, x: Int, y: Int): Int {
        fun void(px: Int, py: Int): Boolean {
            val there = world.itemsAt(px, py, 128)
            return there.isNotEmpty() && there.all(::voidPlate)
        }
        return DIRS.count { (dx, dy) -> FAR.any { far -> void(x + dx * far, y + dy * far) } }
    }

    private val FAR = intArrayOf(768, 1024, 1280, 1536, 1792, 2048)

    /** La lastra nera del vuoto (shape 564 fotogramma 2; il fotogramma 0 è la cima nera delle mura). */
    private fun voidPlate(it: MapItem) = it.shape == 564 && it.frame == 2

    /** Il cielo stellato intorno alla casa che galleggia nel vuoto (di Mythran). */
    private const val STARS = 351

    /** Il cielo stellato non lontano in qualche direzione: si è nella casa nel vuoto, dove non c'è sole. */
    fun seesStars(world: World, x: Int, y: Int): Boolean = DIRS.any { (dx, dy) ->
        STARS_FAR.any { far -> world.itemsAt(x + dx * far, y + dy * far, 128).any { it.shape == STARS } }
    }

    private val STARS_FAR = intArrayOf(512, 1024, 1536, 2048)

    /** Quanto la luce generale (di un colore) tiene di un pixel di luminosità [luma] (0..255): i colori scuri un po' di più. */
    fun dimFactor(ambient: Float, luma: Int): Float = ambient.pow(0.6f + 0.4f * luma / 255f)

    /** Quanto più chiaro dell'originale può diventare un punto illuminato. */
    const val MOST = 1.3f

    /**
     * Per i pixel che nessuna luce raggiunge: per luminosità del pixel (luma) e colore, il valore che prende ogni valore
     * dell'originale con questa luce generale; 256 x 3 x 256 valori (indice luma * 768 + colore * 256 + valore).
     */
    fun unlitTable(ambient: FloatArray): ByteArray {
        val t = ByteArray(256 * 768)
        for (luma in 0 until 256) for (c in 0 until 3) {
            val k = minOf(dimFactor(ambient[c], luma), MOST)
            for (v in 0 until 256) t[luma * 768 + c * 256 + v] = minOf((v * k).toInt(), 255).toByte()
        }
        return t
    }
}

/**
 * Come è illuminata un'immagine: la luce generale [ambient] e quanto schiariscono le lampade ([lamp]: di più quanto è
 * più buio, di giorno quasi niente).
 */
class Look(val ambient: FloatArray) {
    val lamp: Float = 0.25f + 1.4f * maxOf(0f, 1f - (0.3f * ambient[0] + 0.59f * ambient[1] + 0.11f * ambient[2]))
}

/**
 * Quello che resta da un'immagine all'altra: se l'Avatar era sotto il cielo (con un po' di isteresi, per non far
 * andare e venire la luce sul bordo di una grotta), la luce generale che scivola verso quella nuova, le ultime tabelle.
 */
class SkyWatch {
    private var skyWas: Pair<Int, Boolean>? = null
    private var now: FloatArray? = null
    private var at = 0
    private val tables = ArrayList<Pair<List<Float>, ByteArray>>()

    /** L'Avatar in (x, y) della mappa [world] è sotto il cielo aperto? */
    fun skyHere(world: World, x: Int, y: Int): Boolean {
        val was = skyWas?.takeIf { it.first == world.map }?.second
        val sky = Sky.outdoors(world.map) && !Sky.seesStars(world, x, y) &&
            Sky.voidDirections(world, x, y) < (if (was == false) Sky.VOID_ROOM - 1 else Sky.VOID_ROOM)
        skyWas = world.map to sky
        return sky
    }

    /** La luce generale verso [target]: scivola in circa mezzo secondo ([tick] a 30 al secondo), dopo 3 secondi salta. */
    fun ease(target: FloatArray, tick: Int): FloatArray {
        val was = now
        val rgb = if (was == null) target else {
            val dt = (tick - at).toFloat()
            val k = if (dt > 90f || dt < 0f) 1f else 1f - exp(-dt / 12f)
            FloatArray(3) { was[it] + (target[it] - was[it]) * k }
        }
        now = rgb
        at = tick
        return rgb
    }

    private var roomNow = 0f
    private var roomAt = 0

    /** Quanto conta la luce delle stanze (0 fuori, 1 in casa): ci va piano, in circa un quinto di secondo. */
    fun room(inHouse: Boolean, tick: Int): Float {
        val dt = (tick - roomAt).toFloat()
        val k = if (dt > 90f || dt < 0f) 1f else 1f - exp(-dt / 6f)
        roomNow += ((if (inHouse) 1f else 0f) - roomNow) * k
        roomAt = tick
        return roomNow
    }

    /** La tabella dei pixel non raggiunti per [ambient] (si tengono le ultime quattro: la luce cambia piano). */
    fun unlit(ambient: FloatArray): ByteArray {
        val key = ambient.toList()
        tables.firstOrNull { it.first == key }?.let { return it.second }
        val t = Sky.unlitTable(ambient)
        tables += key to t
        if (tables.size > 4) tables.removeAt(0)
        return t
    }
}
