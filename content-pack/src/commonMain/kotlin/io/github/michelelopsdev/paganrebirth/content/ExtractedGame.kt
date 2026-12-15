package io.github.michelelopsdev.paganrebirth.content

import io.github.michelelopsdev.paganrebirth.content.graphics.GraphicsJson
import io.github.michelelopsdev.paganrebirth.content.graphics.ShapeSheetJson
import io.github.michelelopsdev.paganrebirth.content.graphics.TypeFlagJson
import io.github.michelelopsdev.paganrebirth.content.world.AnimJson
import io.github.michelelopsdev.paganrebirth.content.world.GlobsJson
import io.github.michelelopsdev.paganrebirth.content.world.MapJson
import io.github.michelelopsdev.paganrebirth.engine.data.AnimAction
import io.github.michelelopsdev.paganrebirth.engine.data.AnimFrame
import io.github.michelelopsdev.paganrebirth.engine.data.CachedArea
import io.github.michelelopsdev.paganrebirth.engine.data.FlexArchive
import io.github.michelelopsdev.paganrebirth.engine.data.GlobItem
import io.github.michelelopsdev.paganrebirth.engine.data.Globs
import io.github.michelelopsdev.paganrebirth.engine.data.ItemCache
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.MapReader
import io.github.michelelopsdev.paganrebirth.engine.data.SaveGame
import io.github.michelelopsdev.paganrebirth.engine.data.TypeFlags
import io.github.michelelopsdev.paganrebirth.engine.data.WorldLayers
import io.github.michelelopsdev.paganrebirth.engine.render.GameFont
import io.github.michelelopsdev.paganrebirth.engine.render.MapScene
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteFrame
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteSheet
import io.github.michelelopsdev.paganrebirth.engine.usecode.Usecode
import io.github.michelelopsdev.paganrebirth.engine.world.Stats
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.WorldShapes

/** Legge un file della cartella estratta, per percorso relativo ("maps/003.json"); null se non c'è. */
fun interface ResourceSource {
    fun read(path: String): ByteArray?
}

/** Gli oggetti di una mappa, divisi come nel fork: fissi (con i glob), mobili, personaggi. */
data class MapLayers(val fixed: List<MapItem>, val movable: List<MapItem>, val actors: List<MapItem>) {
    val all: List<MapItem> get() = fixed + movable + actors
}

/** Com'è andata l'apertura della cartella estratta. */
sealed interface Opening {
    data class Ready(val game: ExtractedGame) : Opening

    /** Non c'è catalog.json: la cartella non è stata estratta (o non è quella giusta). */
    data object Missing : Opening

    /** Estratta da un estrattore con un altro formato: va estratta di nuovo. */
    data class Outdated(val version: Int) : Opening
}

/**
 * Il gioco dalla cartella estratta (docs/17-sessione-7-mondo-nella-finestra.md): proprietà delle shape,
 * oggetti delle mappe com'erano all'inizio di una partita nuova, l'Avatar, i JSON delle shape.
 * Legge i file solo quando servono.
 */
class ExtractedGame private constructor(private val source: ResourceSource, val catalog: CatalogJson) {

    /** Le mappe che hanno un file, in ordine. */
    val maps: List<Int> = catalog.files.mapNotNull { MAP_FILE.matchEntire(it.path)?.groupValues?.get(1)?.toInt() }.sorted()

    val typeFlags: TypeFlags by lazy {
        val shapes = json<TypeFlagJson>(TYPEFLAG_FILE)?.shapes.orEmpty()
        val bytes = ByteArray(shapes.size * TypeFlags.RECORD_SIZE)
        shapes.forEachIndexed { i, shape -> shape.raw.chunked(2).forEachIndexed { b, hex -> bytes[i * TypeFlags.RECORD_SIZE + b] = hex.toInt(16).toByte() } }
        TypeFlags(bytes)
    }

    private val globs: Globs by lazy {
        val list = json<GlobsJson>(GLOBS_FILE)?.globs.orEmpty()
        val byNumber = list.associate { glob -> glob.glob to glob.items.map { GlobItem(it.x, it.y, it.z, it.shape, it.frame) } }
        Globs(List((list.maxOfOrNull { it.glob } ?: -1) + 1) { byNumber[it].orEmpty() })
    }

    private val newGame: SaveGame? by lazy { source.read(OriginalFiles.NEW_GAME)?.let(SaveGame::parse) }
    private val nonFixed: FlexArchive? by lazy { newGame?.get(NONFIXED)?.let(::FlexArchive) }
    private val itemCacheFlex: FlexArchive? by lazy { newGame?.get(ITEMCACH)?.let(::FlexArchive) }
    private val itemCache: ItemCache? by lazy {
        val entry0 = itemCacheFlex?.entry(0) ?: return@lazy null
        ItemCache(entry0, newGame?.get(NPCDATA)?.let(::FlexArchive)?.entry(0))
    }
    private val cachedArea: CachedArea? by lazy {
        val flex = itemCacheFlex ?: return@lazy null
        CachedArea.parse(flex.entry(0) ?: return@lazy null, flex.entry(1) ?: return@lazy null)
    }
    private val spriteFrames = HashMap<Int, List<SpriteFrame>>()

    /** Le animazioni di anim.json, per shape e azione. */
    private val anims: Map<Int, Map<Int, AnimAction>> by lazy {
        json<AnimJson>(ANIM_FILE)?.shapes.orEmpty().associate { s ->
            s.shape to s.actions.associate { a ->
                a.action to AnimAction(a.flags, a.repeat, a.directions.map { d -> d.map { AnimFrame(it.frame, it.dz, it.sfx, it.ddir, it.flags) } })
            }
        }
    }

    /** Gli oggetti della mappa [map]; vuoti se la mappa non c'è. */
    fun map(map: Int): MapLayers {
        val layers = worldLayers(map)
        return MapLayers(layers.fixed.map { it.item }, layers.movable.map { it.item }, layers.actors)
    }

    /** Gli oggetti della mappa [map] con il loro contenuto, come map_layers del fork: servono al mondo vivo. */
    fun worldLayers(map: Int): WorldLayers {
        val records = json<MapJson>(mapFile(map))?.items.orEmpty().map {
            MapItem(it.x, it.y, it.z, it.shape, it.frame, it.flags, it.quality, it.npcnum, it.mapnum, it.objid)
        }
        val fixed = MapReader.fixedWithContents(records, globs, typeFlags)
        val movable = nonFixed?.entry(map)?.let { MapReader.withContents(MapReader.records(it), typeFlags) }.orEmpty()
        val actors = itemCache?.actors(map).orEmpty()
        val carried = itemCache?.contents().orEmpty()
        val plain = MapReader.fixed(records, Globs(emptyList()), typeFlags)
        val area = cachedArea?.takeIf { it.map == map } ?: return WorldLayers(map, fixed, movable, actors, carried, plain)
        // Intorno all'Avatar valgono gli oggetti che il gioco aveva in memoria (vedi CachedArea).
        val (heldFixed, heldMovable) = area.mergeWithContents(plain, fixed, movable, carried, ::animates)
        return WorldLayers(map, heldFixed, heldMovable, actors, carried, plain)
    }

    /** Le shape come le vuole il mondo vivo: TYPEFLAG e fotogrammi dagli atlanti estratti. */
    val worldShapes: WorldShapes = object : WorldShapes {
        override val typeFlags: TypeFlags get() = this@ExtractedGame.typeFlags
        override fun frameCount(shape: Int) = frames(shape).size
        override fun hasPixels(shape: Int, frame: Int) = (frames(shape).getOrNull(frame)?.width ?: 0) > 0
        override fun anim(shape: Int, action: Int) = anims[shape]?.get(action)
    }

    /** Il mondo vivo della mappa [map] nella partita nuova. */
    fun world(map: Int): World = World.build(worldLayers(map), worldShapes)

    /** Se la shape si anima, come MapScene.animates (servono i fotogrammi, dal suo JSON). */
    fun animates(shape: Int): Boolean {
        return MapScene.animates(typeFlags[shape], frames(shape).size)
    }

    /** La mappa e la posizione dell'Avatar nella partita nuova; null se manca la partita. */
    fun avatar(): Pair<Int, MapItem>? = itemCache?.actor(ItemCache.AVATAR)

    /** Lo script del gioco (original/EUSECODE.FLX); null se manca. */
    val usecode: Usecode? by lazy { source.read(OriginalFiles.USECODE)?.let { Usecode(FlexArchive(it)) } }

    /** I numeri dei personaggi all'inizio della partita nuova (NPCDATA.DAT di U8SAVE.000), nuovi a ogni chiamata. */
    fun stats(): Stats = Stats.load(newGame?.get(NPCDATA)?.let(::FlexArchive)?.entry(0))

    /** Il JSON dei fotogrammi della shape; null se la shape non è stata estratta. */
    fun shapeSheet(shape: Int): ShapeSheetJson? = json(shapeFile(shape, "json"))

    /** I fotogrammi della shape nel suo atlante (vuoti se la shape non è stata estratta), tenuti in memoria. */
    fun frames(shape: Int): List<SpriteFrame> = spriteFrames.getOrPut(shape) {
        shapeSheet(shape)?.frames.orEmpty().map { SpriteFrame(it.x, it.y, it.width, it.height, it.xoff, it.yoff) }
    }

    /** La scena della mappa [map], pronta per l'ordine di disegno. */
    fun scene(map: Int): MapScene = MapScene(map(map).all, typeFlags, ::frames)

    /**
     * L'atlante della shape; [decodePng] trasforma i byte del PNG in pixel ARGB (lo fa la piattaforma).
     * Null se la shape non è stata estratta o se il PNG non ha le misure del suo JSON.
     */
    fun spriteSheet(shape: Int, decodePng: (ByteArray) -> IntArray?): SpriteSheet? =
        sheet(shapeFile(shape, "json"), shapeFile(shape, "png"), decodePng)

    /** Il carattere [font] di U8FONTS (`fonts/NN`); null se non è stato estratto. */
    fun font(font: Int, decodePng: (ByteArray) -> IntArray?): GameFont? {
        val name = "fonts/${font.toString().padStart(2, '0')}"
        return sheet("$name.json", "$name.png", decodePng)?.let { GameFont(font, it) }
    }

    /** La finestra [gump] di U8GUMPS (`gumps/NNN`: libri, pergamene, lapidi, targhe); null se non è stata estratta. */
    fun gump(gump: Int, decodePng: (ByteArray) -> IntArray?): SpriteSheet? {
        val name = "gumps/${gump.toString().padStart(3, '0')}"
        return sheet("$name.json", "$name.png", decodePng)
    }

    private fun sheet(jsonPath: String, pngPath: String, decodePng: (ByteArray) -> IntArray?): SpriteSheet? {
        val sheet = json<ShapeSheetJson>(jsonPath) ?: return null
        val argb = source.read(pngPath)?.let(decodePng) ?: return null
        if (argb.size != sheet.atlasWidth * sheet.atlasHeight) return null
        val frames = sheet.frames.map { SpriteFrame(it.x, it.y, it.width, it.height, it.xoff, it.yoff) }
        return SpriteSheet(sheet.atlasWidth, sheet.atlasHeight, argb, frames)
    }

    /** I byte di un file della cartella (per esempio il PNG di una shape). */
    fun read(path: String): ByteArray? = source.read(path)

    private inline fun <reified T> json(path: String): T? =
        source.read(path)?.decodeToString()?.let { GraphicsJson.json.decodeFromString<T>(it) }

    companion object {
        const val TYPEFLAG_FILE = "typeflag.json"
        const val GLOBS_FILE = "globs.json"
        const val ANIM_FILE = "anim.json"
        private const val NONFIXED = "NONFIXED.DAT"
        private const val ITEMCACH = "ITEMCACH.DAT"
        private const val NPCDATA = "NPCDATA.DAT"
        private val MAP_FILE = Regex("""maps/(\d{3})\.json""")

        fun mapFile(map: Int) = "maps/${map.toString().padStart(3, '0')}.json"

        fun shapeFile(shape: Int, extension: String) = "shapes/${shape.toString().padStart(4, '0')}.$extension"

        /** Apre la cartella: controlla che ci sia il catalogo e che sia del formato di questo estrattore. */
        fun open(source: ResourceSource): Opening {
            val catalog = source.read(CatalogOutput.FILE)?.decodeToString()?.let { GraphicsJson.json.decodeFromString<CatalogJson>(it) }
                ?: return Opening.Missing
            if (catalog.extractorVersion != CatalogOutput.EXTRACTOR_VERSION) return Opening.Outdated(catalog.extractorVersion)
            return Opening.Ready(ExtractedGame(source, catalog))
        }
    }
}
