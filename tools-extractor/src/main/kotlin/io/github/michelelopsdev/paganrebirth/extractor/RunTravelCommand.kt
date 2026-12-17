package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.content.sha256Hex
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFamily
import io.github.michelelopsdev.paganrebirth.engine.data.TypeFlags
import io.github.michelelopsdev.paganrebirth.engine.game.AvatarInput
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.OpeningReport
import io.github.michelelopsdev.paganrebirth.engine.game.OpeningRunner
import io.github.michelelopsdev.paganrebirth.engine.usecode.Request
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import java.io.File

/** Com'è andata la prova dei viaggi: il resoconto, le mappe visitate, le impronte della traccia e del salvataggio. */
data class TravelRun(val report: OpeningReport, val maps: List<Int>, val fingerprint: String, val saveFingerprint: String) {
    val sameAsFork: Boolean get() = fingerprint == FORK_TRAVEL_TRACE_SHA256 && saveFingerprint == FORK_TRAVEL_SAVE_SHA256
}

/**
 * Le impronte SHA-256 della traccia e del salvataggio di `--run-travel` (450 tick dalla mappa 3, partita salvata a 30
 * tick dalle 10, teletrasporti chiesti ai tick 60 e 300 come farebbe uno script, comandi fissi di [TravelScript]), fatte
 * dal fork (open-ultima8-italian 0.8.11) con `travel.rs`, `clock.rs` e il girovagare di `spawn.rs` (docs/22, blocco
 * 2f-4). Il programma Rust sta solo nel container.
 */
const val FORK_TRAVEL_TRACE_SHA256 = "4681546f3297150028b46c46f68c19aba33cde43897cf5714f39f997a9128d76"
const val FORK_TRAVEL_SAVE_SHA256 = "6b7f63be65847d1c7a85b273dcfed9a5ead55927b8d16210e74f035ea76ff089"

/** I comandi e i teletrasporti fissi di `--run-travel`, uguali a quelli del programma di confronto. */
object TravelScript {
    const val TICKS = 450

    /** 30 tick (un secondo) prima delle 10 del mattino: allo scoccare dell'ora parte `schedule` per tutti. */
    const val START_CLOCK = 10 * 60 * GameTick.TICKS_PER_MINUTE - 30

    /** (dal tick, direzione o -1), ognuno fino al successivo. */
    private val MOVES = listOf(0 to -1, 90 to 4, 150 to -1, 200 to 2, 240 to -1, 330 to 4)

    fun inputAt(t: Int): AvatarInput = AvatarInput(dir = MOVES.last { it.first <= t }.second.takeIf { it >= 0 })

    /** Al tick 60 il primo teletrasporto della mappa verso un'altra, al 300 uno verso la mappa 3 (o il primo). */
    fun before(typeFlags: TypeFlags): (GameTick, Int) -> Unit = { g, t ->
        if (t == 60 || t == 300) gate(typeFlags, g.world, if (t == 60) null else OPENING_MAP)?.let { (map, id) -> g.vm.requests += Request.TeleportToEgg(map, id) }
    }

    /** Il primo teletrasporto (fotogramma diverso da 1) nell'ordine del mondo verso [to] (o, senza, verso un'altra mappa). */
    fun gate(typeFlags: TypeFlags, w: World, to: Int?): Pair<Int, Int>? {
        val gates = w.objects().mapNotNull { w.get(it) }.filter {
            typeFlags[it.shape].family == ShapeFamily.TELEPORTEGG && it.frame != 1 && it.mapnum != w.map
        }
        val pick = to?.let { m -> gates.firstOrNull { it.mapnum == m } } ?: gates.firstOrNull()
        return pick?.let { it.mapnum to (it.quality and 0xFF) }
    }

    /** Le righe `W` alla fine: chi c'è su ogni mappa (l'attuale per prima, poi le altre in ordine) e dove. */
    fun worldLines(g: GameTick): List<String> {
        val maps = listOf(g.world) + g.elsewhere?.visited?.values.orEmpty()
        return maps.flatMap { w ->
            (1 until World.FIRST_ITEM).mapNotNull { id -> w.get(id)?.let { "W ${w.map} $id ${it.x} ${it.y} ${it.z} ${w.isVoid(id)}" } }
        }
    }
}

/** --run-travel: viaggia tra la mappa 3 e le altre con orari e teletrasporti; null se non si può aprire. */
fun runTravelCommand(extracted: File): TravelRun? {
    val game = when (val opening = ExtractedGame.open { extracted.resolve(it).takeIf(File::isFile)?.readBytes() }) {
        is Opening.Ready -> opening.game
        is Opening.Outdated -> return null.also { println("La cartella $extracted è di un estrattore vecchio: lancia di nuovo --extract.") }
        else -> return null.also { println("Manca l'estrazione in $extracted: lancia prima --extract.") }
    }
    val usecode = game.usecode ?: return null.also { println("Manca original/EUSECODE.FLX in $extracted: lancia di nuovo --extract.") }
    val trace = StringBuilder()
    var maps = emptyList<Int>()
    var save = ByteArray(0)
    val report = OpeningRunner.run(
        game.world(OPENING_MAP), game.stats(), usecode, TravelScript.TICKS, newGame = false, input = TravelScript::inputAt,
        source = game.worldSource, startClock = TravelScript.START_CLOCK, translator = sheetTranslation(), before = TravelScript.before(game.typeFlags),
        finished = { g ->
            TravelScript.worldLines(g).forEach { trace.append(it).append('\n') }
            maps = listOf(g.world.map) + g.elsewhere?.visited?.keys.orEmpty()
            save = game.saveWriter.save(game.save!!, g).toBytes()
        },
    ) { trace.append(it).append('\n') }
    System.getenv("PAGAN_TRACE")?.let { File(it).writeText(trace.toString()) } // (per cercare le differenze col fork)
    val run = TravelRun(report, maps, sha256Hex(trace.toString().encodeToByteArray()), sha256Hex(save))
    println("Viaggi dalla mappa $OPENING_MAP: ${report.ticks} tick (${report.ticks / 30} secondi), finiti sulla mappa ${maps.firstOrNull()}")
    println("Mappe toccate: ${maps.joinToString(", ")}")
    println("Script con errori ${report.errors}")
    println("Impronta della traccia: ${run.fingerprint}")
    println(if (run.fingerprint == FORK_TRAVEL_TRACE_SHA256) "Uguale a quella del fork." else "DIVERSA da quella del fork: $FORK_TRAVEL_TRACE_SHA256.")
    println("Salvataggio alla fine: ${save.size} byte, impronta ${run.saveFingerprint}")
    println(if (run.saveFingerprint == FORK_TRAVEL_SAVE_SHA256) "  uguale a quello del fork." else "  DIVERSO da quello del fork: $FORK_TRAVEL_SAVE_SHA256.")
    return run
}
