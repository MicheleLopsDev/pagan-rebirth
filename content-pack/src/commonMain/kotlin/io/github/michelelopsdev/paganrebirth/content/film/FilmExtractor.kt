package io.github.michelelopsdev.paganrebirth.content.film

import io.github.michelelopsdev.paganrebirth.content.audio.WavFile
import io.github.michelelopsdev.paganrebirth.content.graphics.ExtractOutput
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsJson
import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.data.GameFiles
import io.github.michelelopsdev.paganrebirth.engine.data.WeaponTable
import io.github.michelelopsdev.paganrebirth.engine.film.FilmScreen
import io.github.michelelopsdev.paganrebirth.engine.film.Skf
import io.github.michelelopsdev.paganrebirth.engine.film.SkfObject
import kotlinx.serialization.encodeToString

/** Le parti che si possono estrarre una alla volta (--extract-only). */
enum class FilmKind(val id: String) {
    FILMS("films"),
    WEAPONS("weapons"),
}

/** Com'è andata: file scritti, filmati, immagini, battute, sottotitoli, armi, e gli avvisi. */
data class FilmReport(
    val filesWritten: Int,
    val films: Int,
    val pictures: Int,
    val lines: Int,
    val subtitles: Int,
    val weapons: Int,
    val warnings: List<String>,
)

/** Estrae i filmati e la tabella delle armi (docs/16-sessione-6-filmati-armi-catalogo.md, punto 5). */
class FilmExtractor(private val files: GameFiles, private val output: ExtractOutput) {
    private var filesWritten = 0
    private var films = 0
    private var pictures = 0
    private var lines = 0
    private var subtitles = 0
    private var weapons = 0
    private val warnings = mutableListOf<String>()

    fun extract(kinds: Set<FilmKind> = FilmKind.entries.toSet()): FilmReport {
        if (FilmKind.FILMS in kinds) FILMS.forEach { (name, path) -> extractFilm(name, path) }
        if (FilmKind.WEAPONS in kinds) extractWeapons()
        return FilmReport(filesWritten, films, pictures, lines, subtitles, weapons, warnings)
    }

    private fun extractFilm(name: String, path: String) {
        val bytes = files.read(path) ?: run { warnings += "manca $path"; return }
        val skf = Skf(FlexArchive(bytes))
        val screen = FilmScreen()
        val objects = mutableListOf<FilmObjectJson>()
        var picture = 0
        for (i in 1 until skf.objectCount) {
            when (val o = skf.objectAt(i)) {
                is SkfObject.PaletteChange -> {
                    screen.palette = o.palette
                    objects += FilmObjectJson(i, "palette")
                }
                is SkfObject.Picture -> {
                    picture++
                    screen.draw(o.frame)
                    val file = "films/$name/${picture.toString().padStart(4, '0')}.png"
                    output.writePng(file, FilmScreen.WIDTH, FilmScreen.HEIGHT, screen.argb())
                    filesWritten++
                    objects += FilmObjectJson(i, "picture", picture = picture, file = file)
                }
                is SkfObject.Line -> {
                    val file = "films/$name/line-${i.toString().padStart(3, '0')}.wav"
                    output.writeBytes(file, WavFile.bytes(o.sample))
                    filesWritten++
                    lines++
                    objects += FilmObjectJson(i, "line", file = file)
                }
                is SkfObject.Subtitle -> {
                    subtitles++
                    objects += FilmObjectJson(i, "subtitle", y = o.y, text = o.text)
                }
                SkfObject.Other -> Unit
            }
        }
        val events = skf.events.map { FilmEventJson(it.frame, it.action, it.name, it.data) }
        writeJson("films/$name.json", FilmJson(name, FilmScreen.WIDTH, FilmScreen.HEIGHT, FilmScreen.FRAME_RATE, picture, events, objects))
        films++
        pictures += picture
    }

    private fun extractWeapons() {
        val exe = files.read(EXE_FILE) ?: run { warnings += "manca $EXE_FILE: niente tabella delle armi"; return }
        val table = WeaponTable.parse(exe) ?: run { warnings += "$EXE_FILE: tabella delle armi non trovata"; return }
        val list = table.weapons.map { WeaponJson(it.shape, it.hold, it.base, it.modifier, it.dexAttack, it.dexDefend, it.armour, it.damageType) }
        writeJson("weapons.json", WeaponsJson(table.holdShapes, list))
        weapons = list.size
    }

    private inline fun <reified T> writeJson(path: String, value: T) {
        output.writeText(path, GraphicsJson.json.encodeToString(value))
        filesWritten++
    }

    companion object {
        const val EXE_FILE = "U8.EXE"
        val FILMS = listOf("intro" to "STATIC/EINTRO.SKF", "endgame" to "STATIC/ENDGAME.SKF")
    }
}
