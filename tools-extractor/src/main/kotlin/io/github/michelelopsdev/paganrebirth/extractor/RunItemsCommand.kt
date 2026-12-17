package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.content.sha256Hex
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFamily
import io.github.michelelopsdev.paganrebirth.engine.data.TypeFlags
import io.github.michelelopsdev.paganrebirth.engine.game.DropKind
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.OpeningReport
import io.github.michelelopsdev.paganrebirth.engine.game.OpeningRunner
import io.github.michelelopsdev.paganrebirth.engine.game.Place
import io.github.michelelopsdev.paganrebirth.engine.game.backpack
import io.github.michelelopsdev.paganrebirth.engine.game.canPickUp
import io.github.michelelopsdev.paganrebirth.engine.game.dropKind
import io.github.michelelopsdev.paganrebirth.engine.game.equip
import io.github.michelelopsdev.paganrebirth.engine.game.isPile
import io.github.michelelopsdev.paganrebirth.engine.game.load
import io.github.michelelopsdev.paganrebirth.engine.game.merge
import io.github.michelelopsdev.paganrebirth.engine.game.moveItem
import io.github.michelelopsdev.paganrebirth.engine.game.splitTo
import io.github.michelelopsdev.paganrebirth.engine.game.stow
import io.github.michelelopsdev.paganrebirth.engine.world.Slot
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR
import io.github.michelelopsdev.paganrebirth.engine.world.addInside
import io.github.michelelopsdev.paganrebirth.engine.world.contents
import io.github.michelelopsdev.paganrebirth.engine.world.holds
import io.github.michelelopsdev.paganrebirth.engine.world.slotOf
import io.github.michelelopsdev.paganrebirth.engine.world.weight
import java.io.File

/** Com'è andata la prova degli oggetti: il resoconto, le righe `I` (le mosse e i loro esiti), le impronte. */
data class ItemsRun(val report: OpeningReport, val moves: List<String>, val fingerprint: String, val saveFingerprint: String) {
    val sameAsFork: Boolean get() = fingerprint == FORK_ITEMS_TRACE_SHA256 && saveFingerprint == FORK_ITEMS_SAVE_SHA256

    /** Le mosse andate a buon fine (quelle che finiscono con "ok"). */
    val done: Int get() = moves.count { it.endsWith(" ok") && " pick " !in it }
}

/**
 * Le impronte SHA-256 della traccia e del salvataggio di `--run-items` (300 tick dalla mappa 3, partita salvata, le mosse
 * fisse di [ItemsScript]), fatte dal fork (open-ultima8-italian 0.8.11) con `game/items.rs` (docs/23, blocco 2g-2). Il
 * programma Rust sta solo nel container.
 */
const val FORK_ITEMS_TRACE_SHA256 = "548151f0565ebb5ec7d2de6e60f67f877d35bdfa71a8762a83ebe908e259e45d"
const val FORK_ITEMS_SAVE_SHA256 = "39966308c2cce6d81d26c6d6161fbec59f8e0bc34ca1680b858c1b0a5d51225f"

/**
 * Le mosse fisse di `--run-items`, uguali a quelle del programma di confronto: prima del primo tick sceglie le cose
 * vicino all'Avatar (una leggera, una pesante, un contenitore pieno), poi a tick fissi le sposta e scrive l'esito in
 * righe `I` con [log].
 */
class ItemsScript(private val typeFlags: TypeFlags, private val log: (String) -> Unit) {
    private var light = 0
    private var heavy = 0
    private var chest = 0
    private var inside = 0
    private var home = Triple(0, 0, 0)
    private var hats = emptyList<Int>()
    private var coin = 0
    private val made = mutableListOf<Int>()

    private fun res(why: String?) = why ?: "ok"

    private fun GameTick.nearIds(range: Int): List<Int> = world.get(AVATAR)!!.let { a -> world.area(a.x, a.y, range).filter { it >= 256 } }

    private fun plan(g: GameTick) {
        val near = g.nearIds(400)
        fun ok(id: Int) = g.canPickUp(id) == null
        light = near.first { ok(it) && !g.world.holds(it) && g.world.weight(it) <= 20 }
        heavy = near.first { ok(it) && !g.world.holds(it) && g.world.weight(it) > 20 }
        chest = near.first { ok(it) && g.world.holds(it) && g.world.contents(it).isNotEmpty() }
        inside = g.world.contents(chest).first()
        home = g.world.get(light)!!.let { Triple(it.x, it.y, it.z) }
        hats = (0 until 1024).filter { g.world.slotOf(it) == Slot.HEAD && typeFlags[it].weight in 1..5 }
        coin = (0 until 1024).first { typeFlags[it].family == ShapeFamily.QUANTITY && typeFlags[it].weight > 0 }
    }

    private fun GameTick.beside(shape: Int): Int {
        val a = world.get(AVATAR)!!
        return world.add(MapItem(a.x + 48, a.y, a.z, shape), true)
    }

    /** Prima del tick [t] (da 0). */
    fun before(g: GameTick, t: Int) {
        if (t == 0) plan(g)
        fun i(what: String) = log("I $t $what")
        fun load() = g.load().let { (a, b) -> "($a, $b)" }
        when (t) {
            10 -> {
                for (id in g.nearIds(400)) i("pick $id ${res(g.canPickUp(id))}")
                i("plan $light $heavy $chest $inside [${hats.joinToString(", ")}] $coin")
                i("load ${load()}")
            }
            20 -> {
                i("stow $light ${res(g.stow(light))}")
                i("load ${load()}")
            }
            40 -> {
                val to = Place.Map(home.first, home.second, home.third)
                i("kind ${kindName(g.dropKind(light, to))}")
                i("put $light ${res(g.moveItem(light, to))}")
            }
            60 -> i("take $inside ${res(g.moveItem(inside, Place.Avatar))}")
            80 -> {
                i("back $inside ${res(g.moveItem(inside, Place.Into(chest, 10 to 10)))}")
                i("self $inside ${res(g.moveItem(inside, Place.Into(inside, 0 to 0)))}")
            }
            100, 120 -> {
                val shape = if (t == 100) hats.first() else hats.last()
                val id = g.beside(shape)
                made += id
                i("equip $id $shape ${res(g.equip(id))}")
            }
            140 -> {
                val pack = g.backpack()!!
                val pile = g.world.addInside(MapItem(shape = coin, quality = 10), pack)
                made += pile
                i("pile $pile ${g.isPile(pile)}")
                i("split $pile ${res(g.splitTo(pile, 3, Place.Into(pack, 5 to 5)))}")
            }
            160 -> {
                val pile = made.last()
                val pack = g.backpack()!!
                g.world.contents(pack).firstOrNull { it != pile && g.world.get(it)?.shape == coin }
                    ?.let { part -> i("merge $part $pile ${res(g.merge(part, pile))}") }
            }
            180 -> {
                val a = g.world.get(AVATAR)!!
                val spots = (-6..6).flatMap { x -> (-6..6).map { y -> Place.Map(a.x + 64 * x, a.y + 64 * y, a.z) } }
                i("heavy ${spots.count { g.dropKind(heavy, it) == DropKind.THROW }}")
                spots.firstOrNull { g.dropKind(light, it) == DropKind.THROW }
                    ?.let { to -> i("throw $light ${to.x} ${to.y} ${res(g.moveItem(light, to))}") }
            }
        }
    }

    companion object {
        const val TICKS = 300

        /** Come il fork scrive DropKind. */
        fun kindName(k: DropKind) = when (k) {
            DropKind.PUT -> "Put"
            DropKind.THROW -> "Throw"
            DropKind.REFUSED -> "Refused"
        }
    }
}

/** Le mosse di [ItemsScript] sulla partita salvata di [game]: il resoconto e la traccia. */
fun itemsRun(game: ExtractedGame): Pair<ItemsRun, String> {
    val trace = StringBuilder()
    val moves = mutableListOf<String>()
    val script = ItemsScript(game.typeFlags) { line ->
        moves += line
        trace.append(line).append('\n')
    }
    var save = ByteArray(0)
    val report = OpeningRunner.run(
        game.world(OPENING_MAP), game.stats(), game.usecode!!, ItemsScript.TICKS, newGame = false,
        source = game.worldSource, before = script::before, translator = sheetTranslation(),
        finished = { g ->
            TravelScript.worldLines(g).forEach { trace.append(it).append('\n') }
            save = game.saveWriter.save(game.save!!, g).toBytes()
        },
    ) { trace.append(it).append('\n') }
    val text = trace.toString()
    return ItemsRun(report, moves, sha256Hex(text.encodeToByteArray()), sha256Hex(save)) to text
}

/** --run-items: sposta le cose intorno all'Avatar con le mosse fisse di [ItemsScript]; null se non si può aprire. */
fun runItemsCommand(extracted: File): ItemsRun? {
    val game = when (val opening = ExtractedGame.open { extracted.resolve(it).takeIf(File::isFile)?.readBytes() }) {
        is Opening.Ready -> opening.game
        is Opening.Outdated -> return null.also { println("La cartella $extracted è di un estrattore vecchio: lancia di nuovo --extract.") }
        else -> return null.also { println("Manca l'estrazione in $extracted: lancia prima --extract.") }
    }
    if (game.usecode == null) return null.also { println("Manca original/EUSECODE.FLX in $extracted: lancia di nuovo --extract.") }
    val (run, trace) = itemsRun(game)
    System.getenv("PAGAN_TRACE")?.let { File(it).writeText(trace) } // (per cercare le differenze col fork)
    val report = run.report
    val moves = run.moves
    println("Oggetti dalla mappa $OPENING_MAP: ${report.ticks} tick (${report.ticks / 30} secondi), ${run.done} mosse riuscite")
    moves.filter { " pick " !in it }.forEach { println("  $it") }
    println("Script con errori ${report.errors}")
    println("Impronta della traccia: ${run.fingerprint}")
    println(if (run.fingerprint == FORK_ITEMS_TRACE_SHA256) "Uguale a quella del fork." else "DIVERSA da quella del fork: $FORK_ITEMS_TRACE_SHA256.")
    println("Salvataggio alla fine: impronta ${run.saveFingerprint}")
    println(if (run.saveFingerprint == FORK_ITEMS_SAVE_SHA256) "  uguale a quello del fork." else "  DIVERSO da quello del fork: $FORK_ITEMS_SAVE_SHA256.")
    return run
}
