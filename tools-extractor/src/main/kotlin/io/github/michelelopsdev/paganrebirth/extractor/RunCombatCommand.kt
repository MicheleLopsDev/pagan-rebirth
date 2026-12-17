package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.content.sha256Hex
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.game.Extra
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.OpeningReport
import io.github.michelelopsdev.paganrebirth.engine.game.OpeningRunner
import io.github.michelelopsdev.paganrebirth.engine.game.Recovery
import io.github.michelelopsdev.paganrebirth.engine.game.extra
import io.github.michelelopsdev.paganrebirth.engine.game.hatchMonster
import io.github.michelelopsdev.paganrebirth.engine.game.swing
import io.github.michelelopsdev.paganrebirth.engine.usecode.Request
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.isVoid
import java.io.File

/** Com'è andata la prova del combattimento: il resoconto, le righe `I` (le mosse e i loro esiti), le impronte. */
data class CombatRun(
    val report: OpeningReport,
    val moves: List<String>,
    val fingerprint: String,
    val saveFingerprint: String,
    /** L'impronta del file accanto al salvataggio (`.ou8`). */
    val extraFingerprint: String,
) {
    val sameAsFork: Boolean
        get() = fingerprint == FORK_COMBAT_TRACE_SHA256 && saveFingerprint == FORK_COMBAT_SAVE_SHA256 &&
            extraFingerprint == FORK_COMBAT_EXTRA_SHA256
}

/**
 * Le impronte SHA-256 della traccia e del salvataggio di `--run-combat` (900 tick dalla mappa 3, partita salvata, le
 * mosse fisse di [CombatScript]), fatte dal fork (open-ultima8-italian 0.8.11) con `combat.rs`, `fight.rs`, `spawn.rs` e
 * `heal.rs` (docs/24, blocco 2h-4), più `explode`, `fireball.rs` e `peace.rs` (docs/25, blocco 2i-5). Il programma Rust sta solo nel container.
 */
const val FORK_COMBAT_TRACE_SHA256 = "5f672457888b460ed219c5fdd7a619f59b75c690f73e5f13483956bca8d8507b"
const val FORK_COMBAT_SAVE_SHA256 = "febffec20a8292b50e3016a54efe5aefaf1e0d3c2a59bdbbc69b5ba386f3d1d0"

/** L'impronta del file accanto a quel salvataggio, fatto da `extra.rs` del fork (docs/25, blocco 2i-5). */
const val FORK_COMBAT_EXTRA_SHA256 = "6ba4c170af41633ccf1b9b7efe6f1d078c4b642cbf14105961886ef48b216a20"

/**
 * Le mosse fisse di `--run-combat`, uguali a quelle del programma di confronto: l'Avatar ha fame; una persona viene messa
 * accanto a lui e colpita (risponde e chiama aiuto); esce uno scheletro che combatte da solo; l'Avatar mangia; un altro
 * colpo più tardi; poi (docs/25, blocco 2i-5) un barile esplode vicino all'Avatar, parte una palla di fuoco e
 * l'Avatar lancia Grant Peace sulla persona colpita. Gli esiti vanno in righe `I` con [log].
 */
class CombatScript(private val log: (String) -> Unit) {
    private var victim = 0

    /** Chi si sceglie quando il gioco chiede un bersaglio (Grant Peace al tick 400: la persona colpita). */
    var target = 0
        private set

    /** Prima del tick [t] (da 0). */
    fun before(g: GameTick, t: Int) {
        fun i(what: String) = log("I $t $what")
        val a = g.world.get(AVATAR) ?: return
        when (t) {
            0 -> g.recovery = Recovery(0, HUNGER)
            10 -> {
                // (La persona feribile dal numero più basso sulla mappa, portata accanto all'Avatar nell'area veloce.)
                victim = (2 until 255).firstOrNull { id ->
                    g.world.get(id) != null && !g.world.isVoid(id) &&
                        g.stats[id]?.let { !it.dead && !it.immortal && !it.invincible && it.hp > 0 } == true
                } ?: 0
                if (victim != 0) {
                    g.world.set(victim, g.world.get(victim)!!.copy(x = a.x + 64, y = a.y, z = a.z))
                    g.world.setFast(victim, true)
                }
                i("beside $victim")
            }
            12, 200 -> i("swing ${g.swing(AVATAR, EAST, 1)} ${g.stats[victim]?.hp ?: 0}")
            30 -> i("hatch ${g.hatchMonster(MapItem(x = a.x + 256, y = a.y, z = a.z, shape = 1, quality = SKELETON, mapnum = 1)) ?: 0}")
            40 -> {
                g.vm.requests += Request.Feed(FOOD)
                i("feed $FOOD")
            }
            300 -> {
                val bomb = g.world.add(MapItem(x = a.x - 128, y = a.y, z = a.z, shape = BOMB), onMap = true)
                g.vm.requests += Request.Explode(bomb, true)
                i("explode $bomb")
            }
            330 -> {
                g.vm.requests += Request.Fireball(1, 2, Triple(a.x + 256, a.y, a.z))
                i("fireball")
            }
            400 -> {
                target = victim
                g.vm.requests += Request.GrantPeace
                i("peace $victim")
            }
            TICKS - 1 -> i("end ${g.stats[AVATAR]?.hp ?: 0} ${g.stats[victim]?.hp ?: 0}")
        }
    }

    companion object {
        const val TICKS = 900
        private const val HUNGER = 60
        private const val FOOD = 30
        private const val EAST = 2
        private const val SKELETON = 119
        private const val BOMB = 579
    }
}

/** Le mosse di [CombatScript] sulla partita salvata di [game]: il resoconto e la traccia. */
fun combatRun(game: ExtractedGame): Pair<CombatRun, String> {
    val trace = StringBuilder()
    val moves = mutableListOf<String>()
    val script = CombatScript { line ->
        moves += line
        trace.append(line).append('\n')
    }
    var save = ByteArray(0)
    var extra = ""
    val report = OpeningRunner.run(
        game.world(OPENING_MAP), game.stats(), game.usecode!!, CombatScript.TICKS, newGame = false,
        source = game.worldSource, before = script::before, weapons = game.weapons, target = { script.target }, translator = sheetTranslation(),
        finished = { g ->
            TravelScript.worldLines(g).forEach { trace.append(it).append('\n') }
            save = game.saveWriter.save(game.save!!, g).toBytes()
            extra = g.extra(Extra.fingerprint(save))
        },
    ) { trace.append(it).append('\n') }
    val text = trace.toString()
    return CombatRun(report, moves, sha256Hex(text.encodeToByteArray()), sha256Hex(save), sha256Hex(extra.encodeToByteArray())) to text
}

/** --run-combat: colpi, un mostro dall'uovo, fame e cibo con le mosse fisse di [CombatScript]; null se non si può aprire. */
fun runCombatCommand(extracted: File): CombatRun? {
    val game = when (val opening = ExtractedGame.open { extracted.resolve(it).takeIf(File::isFile)?.readBytes() }) {
        is Opening.Ready -> opening.game
        is Opening.Outdated -> return null.also { println("La cartella $extracted è di un estrattore vecchio: lancia di nuovo --extract.") }
        else -> return null.also { println("Manca l'estrazione in $extracted: lancia prima --extract.") }
    }
    if (game.usecode == null) return null.also { println("Manca original/EUSECODE.FLX in $extracted: lancia di nuovo --extract.") }
    val (run, trace) = combatRun(game)
    System.getenv("PAGAN_TRACE")?.let { File(it).writeText(trace) } // (per cercare le differenze col fork)
    val report = run.report
    println("Combattimento dalla mappa $OPENING_MAP: ${report.ticks} tick (${report.ticks / 30} secondi)")
    run.moves.forEach { println("  $it") }
    println("Script con errori ${report.errors}")
    println("Impronta della traccia: ${run.fingerprint}")
    println(if (run.fingerprint == FORK_COMBAT_TRACE_SHA256) "Uguale a quella del fork." else "DIVERSA da quella del fork: $FORK_COMBAT_TRACE_SHA256.")
    println("Salvataggio alla fine: impronta ${run.saveFingerprint}")
    println(if (run.saveFingerprint == FORK_COMBAT_SAVE_SHA256) "  uguale a quello del fork." else "  DIVERSO da quello del fork: $FORK_COMBAT_SAVE_SHA256.")
    println("File accanto al salvataggio: impronta ${run.extraFingerprint}")
    println(if (run.extraFingerprint == FORK_COMBAT_EXTRA_SHA256) "  uguale a quello del fork." else "  DIVERSO da quello del fork: $FORK_COMBAT_EXTRA_SHA256.")
    return run
}
