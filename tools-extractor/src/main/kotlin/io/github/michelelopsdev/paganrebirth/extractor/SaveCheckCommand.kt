package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.content.sha256Hex
import io.github.michelelopsdev.paganrebirth.engine.data.CachedArea
import io.github.michelelopsdev.paganrebirth.engine.data.SaveGame
import io.github.michelelopsdev.paganrebirth.engine.game.AvatarInput
import io.github.michelelopsdev.paganrebirth.engine.game.GameTick
import io.github.michelelopsdev.paganrebirth.engine.game.OpeningRunner
import io.github.michelelopsdev.paganrebirth.engine.world.Npc
import io.github.michelelopsdev.paganrebirth.engine.world.Stats
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.container
import java.io.File

/** Un salvataggio della prova: com'è venuto, se è uguale a quello del fork e quante cose sono cambiate rileggendolo. */
data class SaveRun(val name: String, val bytes: Int, val fingerprint: String, val fork: String, val differences: List<String>) {
    val sameAsFork: Boolean get() = fingerprint == fork
    val ok: Boolean get() = sameAsFork && differences.isEmpty()
}

/**
 * Le impronte SHA-256 dei salvataggi che fa il fork (open-ultima8-italian 0.8.11, persist::snapshot come Game::snapshot)
 * alla fine di `--run-opening` (900 tick della partita nuova) e di `--run-avatar` (620 tick di comandi fissi), docs/21,
 * blocco 2e-5a. Il programma Rust sta solo nel container.
 */
const val FORK_SAVE_OPENING_SHA256 = "a01e7ecee3c7002e62049517fd73e481fc2d6ba25ed7a7e7b23271975e0835f8"
const val FORK_SAVE_AVATAR_SHA256 = "666c1087810c1692fe7558dddbafeac6fb25430acacc19e55a82472c71d79d54"

/**
 * --save-check: gioca l'inizio della partita e la prova dell'Avatar, salva alla fine nel formato dell'originale,
 * confronta i byte con il fork e rilegge il salvataggio: il mondo riletto deve avere le stesse cose al loro posto.
 * Null se la cartella non si può aprire.
 */
fun saveCheckCommand(extracted: File): List<SaveRun>? {
    val game = when (val opening = ExtractedGame.open { extracted.resolve(it).takeIf(File::isFile)?.readBytes() }) {
        is Opening.Ready -> opening.game
        is Opening.Outdated -> return null.also { println("La cartella $extracted è di un estrattore vecchio: lancia di nuovo --extract.") }
        else -> return null.also { println("Manca l'estrazione in $extracted: lancia prima --extract.") }
    }
    val usecode = game.usecode ?: return null.also { println("Manca original/EUSECODE.FLX in $extracted: lancia di nuovo --extract.") }
    val base = game.save ?: return null.also { println("Manca original/U8SAVE.000 in $extracted: lancia di nuovo --extract.") }
    fun check(name: String, fork: String, ticks: Int, newGame: Boolean): SaveRun {
        val world = game.world(OPENING_MAP)
        var save: SaveGame? = null
        var stats: Stats? = null
        val input = if (newGame) { _: Int -> AvatarInput.NONE } else OpeningRunner::scriptAt
        OpeningRunner.run(world, game.stats(), usecode, ticks, newGame, input, source = game.worldSource, translator = sheetTranslation(), finished = { g: GameTick ->
            save = game.saveWriter.save(base, g)
            stats = g.stats
        })
        val bytes = save!!.toBytes()
        System.getenv("PAGAN_SAVE")?.let { File("$it-$name.bin").writeBytes(bytes) } // (per cercare le differenze col fork)
        val reloaded = game.withSave(bytes)
        val found = differences(world, reloaded.world(OPENING_MAP), game::animates) + differences(stats!!, reloaded.stats())
        val run = SaveRun(name, bytes.size, sha256Hex(bytes), fork, found)
        println("Salvataggio dopo $name: ${bytes.size} byte, impronta ${run.fingerprint}")
        println(if (run.sameAsFork) "  uguale a quello del fork." else "  DIVERSO da quello del fork: $fork.")
        println(if (run.differences.isEmpty()) "  Riletto: stesse cose allo stesso posto." else "  Riletto: ${run.differences.size} differenze, per esempio ${run.differences.take(3)}")
        return run
    }
    return listOf(
        check("inizio partita", FORK_SAVE_OPENING_SHA256, OpeningRunner.TICKS, newGame = true),
        check("prova Avatar", FORK_SAVE_AVATAR_SHA256, OpeningRunner.AVATAR_TICKS, newGame = false),
    )
}

/**
 * Le cose del mondo vivo e di quello riletto che non tornano: tutte quelle che ci sono (anche dentro i contenitori e
 * nel vuoto), non quelle da buttare.
 * Lo scenario che si anima da solo si confronta senza fotogramma: FIXED.DAT non si salva (come nell'originale), quindi
 * fuori dalla zona in memoria riparte dal suo primo fotogramma.
 */
internal fun differences(live: World, again: World, animates: (Int) -> Boolean): List<String> {
    fun lines(w: World): List<String> = (0 until w.size).filter { !w.entry(it).gone && !w.disposable(w.id(it)) }.map { i ->
        val id = w.id(i)
        val it = w.entry(i).item
        val holder = w.container(id)?.let { p -> if (p < World.FIRST_ITEM) "in $p" else "in ${w.get(p)?.shape}" } ?: "-"
        val frame = if (animates(it.shape)) "*" else "${it.frame}"
        "${it.shape}:$frame ${it.x},${it.y},${it.z} f${it.flags and CachedArea.IN_CACHE.inv()} q${it.quality} n${it.npc} v${w.entry(i).void} $holder"
    }.sorted()
    val a = lines(live)
    val b = lines(again).toMutableList()
    val out = mutableListOf<String>()
    for (l in a) if (!b.remove(l)) out += "manca $l"
    for (l in b) out += "in più $l"
    return out
}

/** I numeri dei personaggi che non tornano (quelli che si salvano: forza, destrezza, intelligenza, vita, mana, morte). */
internal fun differences(live: Stats, again: Stats): List<String> = (1 until Stats.NPCS).mapNotNull { id ->
    fun line(n: Npc?) = n?.let { "${it.str} ${it.dex} ${it.int} ${it.hp} ${it.mana} ${it.dead}" }
    val a = line(live[id])
    val b = line(again[id])
    if (a == b) null else "personaggio $id: $a / $b"
}
