package io.github.michelelopsdev.paganrebirth.content.world

import io.github.michelelopsdev.paganrebirth.content.graphics.ExtractOutput
import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsJson
import io.github.michelelopsdev.paganrebirth.engine.data.AnimDat
import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.data.GameFiles
import io.github.michelelopsdev.paganrebirth.engine.data.Globs
import io.github.michelelopsdev.paganrebirth.engine.data.MapReader
import io.github.michelelopsdev.paganrebirth.engine.data.WeaponOverlays
import kotlinx.serialization.encodeToString

/** Le parti del mondo che si possono estrarre una alla volta (--extract-only). */
enum class WorldKind(val id: String) {
    MAPS("maps"),
    ANIM("anim"),
    OVERLAY("overlay"),
}

/** Com'è andata: file scritti, mappe, record delle mappe, glob pieni, shape con animazioni, azioni con l'arma. */
data class WorldReport(
    val filesWritten: Int,
    val maps: Int,
    val records: Int,
    val globs: Int,
    val animatedShapes: Int,
    val overlayActions: Int,
)

/** Estrae mappe, glob, animazioni e armi in mano in JSON (docs/13-sessione-3-mappe.md, punto 5). */
class WorldExtractor(private val files: GameFiles, private val output: ExtractOutput) {
    private var filesWritten = 0
    private var maps = 0
    private var records = 0
    private var globCount = 0
    private var animatedShapes = 0
    private var overlayActions = 0

    private val anims by lazy { AnimDat(require(ANIM_FILE)) }

    fun extract(kinds: Set<WorldKind> = WorldKind.entries.toSet()): WorldReport {
        if (WorldKind.MAPS in kinds) extractMaps()
        if (WorldKind.ANIM in kinds) extractAnim()
        if (WorldKind.OVERLAY in kinds) extractOverlay()
        return WorldReport(filesWritten, maps, records, globCount, animatedShapes, overlayActions)
    }

    private fun extractMaps() {
        val fixed = FlexArchive(require(FIXED_FILE))
        for (map in 0 until fixed.entryCount) {
            val bytes = fixed.entry(map) ?: continue
            val items = MapReader.records(bytes).map {
                MapItemJson(it.x, it.y, it.z, it.shape, it.frame, it.flags, it.quality, it.npcnum, it.mapnum, it.objid)
            }
            writeJson("maps/${map.toString().padStart(3, '0')}.json", MapJson(map, items))
            maps++
            records += items.size
        }
        val globs = Globs(FlexArchive(require(GLOB_FILE)))
        val list = (0 until globs.count).filter { globs[it].isNotEmpty() }.map { glob ->
            GlobJson(glob, globs[glob].map { GlobItemJson(it.x, it.y, it.z, it.shape, it.frame) })
        }
        globCount = list.size
        writeJson("globs.json", GlobsJson(list))
    }

    private fun extractAnim() {
        val shapes = (0 until anims.shapeCount).mapNotNull { shape ->
            val actions = anims.actions(shape) ?: return@mapNotNull null
            AnimShapeJson(shape, actions.mapIndexedNotNull { index, action ->
                action?.let {
                    AnimActionJson(index, it.flags, it.repeat, it.frames.map { dir -> dir.map { f -> AnimFrameJson(f.frame, f.dz, f.sfx, f.ddir, f.flags) } })
                }
            })
        }
        animatedShapes = shapes.size
        writeJson("anim.json", AnimJson(shapes))
    }

    private fun extractOverlay() {
        val overlays = WeaponOverlays(FlexArchive(require(OVERLAY_FILE)), anims)
        val actions = (0 until overlays.actionCount).filter { overlays.has(it) }.map { action ->
            val length = overlays.framesPerDirection(action)
            OverlayActionJson(action, length, List(overlays.kindCount(action)) { kind ->
                List(8) { dir ->
                    List(length) { step -> overlays.get(action, kind, dir, step)?.let { OverlayFrameJson(it.dx, it.dy, it.frame) } }
                }
            })
        }
        overlayActions = actions.size
        writeJson("weapon-overlay.json", WeaponOverlayJson(actions))
    }

    private fun require(path: String): ByteArray = files.read(path) ?: error("manca $path")

    private inline fun <reified T> writeJson(path: String, value: T) {
        output.writeText(path, GraphicsJson.json.encodeToString(value) + "\n")
        filesWritten++
    }

    companion object {
        const val FIXED_FILE = "STATIC/FIXED.DAT"
        const val GLOB_FILE = "STATIC/GLOB.FLX"
        const val ANIM_FILE = "STATIC/ANIM.DAT"
        const val OVERLAY_FILE = "STATIC/WPNOVLAY.DAT"
    }
}
