// Porting di crates/u8engine/src/fade.rs (PaletteFaderProcess, PaletteManager e InverterProcess di ScummVM).
package io.github.michelelopsdev.paganrebirth.engine.usecode

/**
 * I colori del gioco passano da una matrice: tre righe di (rosso, verde, blu, costante), 0x800 = 1. Gli script la
 * fanno sfumare: a nero e ritorno per i cambi di scena, a una tinta per i temporali, al bianco per i lampi.
 * Chi disegna usa [matrix] (vedi [FadePainter][io.github.michelelopsdev.paganrebirth.engine.render.FadePainter]).
 */
class Fade {
    /** Quello che mostra la palette adesso. */
    var matrix: IntArray = IDENTITY.copyOf()
        private set

    /** La tinta su cui si ferma (dopo una dissolvenza dal nero si torna a questa): quella chiesta dallo script. */
    var transform = 0

    /** I colori della tempesta (docs/33, opzione di PaganRebuild): 0 come l'originale, 1 leggera, 2 nessuna. */
    var storm = 0

    private var running: Running? = null

    private class Running(val from: IntArray, val to: IntArray, var left: Int, val all: Int, val priority: Int)

    /** Comincia a sfumare da [from] a [to] in [ticks] tick, se non ne corre una più importante. False se rifiutata. */
    fun start(from: IntArray, to: IntArray, ticks: Int, priority: Int): Boolean {
        if ((running?.priority ?: Int.MIN_VALUE) > priority) return false
        running = Running(from.copyOf(), to.copyOf(), ticks, maxOf(ticks, 1), priority)
        return true
    }

    /** Tutto come all'inizio, colori normali (la lapide e il filmato finale mettono i loro colori). */
    fun reset() {
        matrix = IDENTITY.copyOf()
        transform = 0
        running = null
    }

    /** La matrice della tinta su cui si ferma. */
    fun settled(): IntArray = transform(shown(transform))

    /** La tinta da mostrare per quella che chiede lo script [t]: la pioggia (3) come dice [storm]. */
    fun shown(t: Int): Int = when {
        t != RAIN -> t
        storm == 1 -> STORM_SOFT
        storm == 2 -> 0
        else -> t
    }

    /** L'opzione della tempesta cambia: durante la pioggia, senza una sfumatura in corso, i colori nuovi subito. */
    fun restyle(storm: Int) {
        if (storm == this.storm) return
        this.storm = storm
        if (transform == RAIN && running == null) matrix = settled()
    }

    /** Un tick della dissolvenza in corso. */
    fun tick() {
        val r = running ?: return
        val l = r.left
        val a = r.all
        matrix = IntArray(12) { i -> ((r.from[i] * l + r.to[i] * (a - l)) / a).toShort().toInt() }
        if (r.left == 0) running = null else r.left--
    }

    companion object {
        /** I colori come sono. */
        val IDENTITY = intArrayOf(0x800, 0, 0, 0, 0, 0x800, 0, 0, 0, 0, 0x800, 0)

        /** Tutto nero. */
        val BLACK = IntArray(12)

        /** I tick di una dissolvenza a nero o a bianco, di una tinta, di un lampo (63 passi, 4 per tick). */
        const val BLACK_TICKS = 30
        const val TRANSFORM_TICKS = 45
        const val LIGHTNING_TICKS = 16

        /** Le dissolvenze a nero e a bianco vincono sulle tinte; il lampo lascia passare tutto. */
        const val PRIORITY_FADE = 0x7FFF
        const val PRIORITY_LIGHTNING = -1

        /** La pioggia dei temporali, e la sua versione leggera (STORM_SOFT di PaganRebuild). */
        const val RAIN = 3
        const val STORM_SOFT = 8

        /** Il grigio come lo pesa l'originale: 3/8 rosso, 1/2 verde, 1/8 blu. */
        private val GREY = intArrayOf(0x300, 0x400, 0x100)

        /** Le tinte che gli script chiamano per numero (fadeToPaletteTransform). */
        fun transform(n: Int): IntArray {
            val m = IntArray(12)
            when (n) {
                1 -> for (i in 0 until 3) GREY.copyInto(m, i * 4)
                2 -> return intArrayOf(0, 0, 0, 0, 0, 0x800, 0, 0, 0, 0, 0x800, 0) // niente rosso
                3 -> for (i in 0 until 3) { // temporale di pioggia: (colore + grigio) / 4 + 0,1875
                    for (k in 0 until 3) m[i * 4 + k] = GREY[k] / 4
                    m[i * 4 + i] += 0x200
                    m[i * 4 + 3] = 0x180
                }
                4 -> { // tempesta di fuoco: rosso (r + grigio) / 2 + 0,1875, verde g / 2 + grigio / 4, blu b / 2
                    intArrayOf(GREY[0] / 2 + 0x400, GREY[1] / 2, GREY[2] / 2, 0x180).copyInto(m, 0)
                    intArrayOf(GREY[0] / 4, GREY[1] / 4 + 0x400, GREY[2] / 4, 0).copyInto(m, 4)
                    intArrayOf(0, 0, 0x400, 0).copyInto(m, 8)
                }
                5 -> for (i in 0 until 3) { // saturato: 2 x colore - grigio
                    for (k in 0 until 3) m[i * 4 + k] = -GREY[k]
                    m[i * 4 + i] += 0x1000
                }
                6 -> return intArrayOf(0, 0, 0x800, 0, 0x800, 0, 0, 0, 0, 0x800, 0, 0) // rosso <- blu, verde <- rosso, blu <- verde
                7 -> return intArrayOf(0, 0x800, 0, 0, 0, 0, 0x800, 0, 0x800, 0, 0, 0) // rosso <- verde, verde <- blu, blu <- rosso
                STORM_SOFT -> { // pioggia leggera: un po' più scura e pallida, con un velo azzurro (palette.rs di PaganRebuild)
                    val dark = 0x680 // 0,8
                    val keep = 0x5C0 // 0,72 del colore resta
                    for (i in 0 until 3) {
                        for (k in 0 until 3) m[i * 4 + k] = (dark * (0x800 - keep) / 0x800) * GREY[k] / 0x800
                        m[i * 4 + i] += dark * keep / 0x800
                    }
                    for (k in 0 until 3) { // rosso un po' più debole, blu un po' più forte
                        m[k] = m[k] * 15 / 16
                        m[8 + k] = m[8 + k] * 9 / 8
                    }
                    m[11] = 0x30
                }
                else -> return IDENTITY.copyOf()
            }
            return m
        }

        /** Ogni colore diventa ([r], [g], [b]) con [keep] dell'originale (0-255 ciascuno). */
        fun solid(r: Int, g: Int, b: Int, keep: Int): IntArray {
            fun k(v: Int) = (v * 0x800 / 255).toShort().toInt()
            return intArrayOf(k(keep), 0, 0, k(r), 0, k(keep), 0, k(g), 0, 0, k(keep), k(b))
        }
    }
}

/**
 * Lo schermo che si capovolge (InverterProcess e InverterGump di ScummVM): 0 dritto, 0x8000 capovolto; gira sempre
 * dallo stesso verso (fino a 0x10000, che è di nuovo 0), un passo ogni due tick. Chi disegna usa [row].
 */
class Inverter {
    var state = 0
        private set
    private var target = 0
    private var clock = 0

    /** invertScreen: verso l'altro verso (o indietro, se ci sta andando). */
    fun toggle(turning: Boolean) {
        target = when {
            turning && target == 0 -> 0x8000
            turning -> 0
            state != 0 -> 0
            else -> 0x8000
        }
    }

    /** Sta ancora girando? */
    fun turning(): Boolean = state != target

    /** Un tick; true quando è appena arrivato dove andava. */
    fun tick(): Boolean {
        if (!turning()) return false
        clock++
        if (clock % 2 == 1) return false
        val next = STEPS.firstOrNull { it > state } ?: 65536
        state = next and 0xFFFF // (0x10000 è di nuovo dritto)
        return !turning()
    }

    companion object {
        private val STEPS = intArrayOf(
            0, 8, 63, 211, 493, 945, 1594, 2459, 3552, 4870, 6406, 8139, 10042, 12078, 14207, 16384, 18561, 20690, 22726,
            24629, 26362, 27898, 29216, 30308, 31174, 31823, 32274, 32556, 32704, 32760, 32768, 32775, 32831, 32979, 33261,
            33713, 34362, 35227, 36320, 37638, 39174, 40907, 42810, 44846, 46975, 49152, 51328, 53457, 55494, 57396, 59129,
            60665, 61984, 63076, 63942, 64591, 65042, 65324, 65472, 65528, 65536,
        )

        /** Quale riga di un'immagine alta [h] righe si vede alla riga [i] dello schermo (l'intreccio di InverterGump). */
        fun row(state: Int, i: Int, h: Int): Int {
            val n = maxOf(h / 2, 1)
            return when (state) {
                0 -> i
                0x8000 -> h - 1 - i
                else -> {
                    val t = (state.toLong() * h / 0x10000).toInt()
                    val index = if (i % 2 == 0) i / 2 else 2 * n - 1 - i / 2
                    val j = (index + t) % (2 * n)
                    if (j >= n) 2 * n - 1 - 2 * (j - n) else 2 * j
                }
            }
        }
    }
}
