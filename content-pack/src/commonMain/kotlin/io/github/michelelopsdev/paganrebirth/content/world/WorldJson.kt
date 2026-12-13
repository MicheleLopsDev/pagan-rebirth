package io.github.michelelopsdev.paganrebirth.content.world

import kotlinx.serialization.Serializable

/** maps/NNN.json: gli oggetti fissi della mappa, record per record come nel file (uova dei glob e contenuto dei contenitori compresi). */
@Serializable
data class MapJson(val map: Int, val items: List<MapItemJson>)

@Serializable
data class MapItemJson(
    val x: Int = 0,
    val y: Int = 0,
    val z: Int = 0,
    val shape: Int = 0,
    val frame: Int = 0,
    val flags: Int = 0,
    val quality: Int = 0,
    val npcnum: Int = 0,
    val mapnum: Int = 0,
    val objid: Int = 0,
)

/** globs.json: gli oggetti di ogni glob pieno. */
@Serializable
data class GlobsJson(val globs: List<GlobJson>)

@Serializable
data class GlobJson(val glob: Int, val items: List<GlobItemJson>)

@Serializable
data class GlobItemJson(val x: Int = 0, val y: Int = 0, val z: Int = 0, val shape: Int = 0, val frame: Int = 0)

/** anim.json: le animazioni di ogni shape che ne ha. */
@Serializable
data class AnimJson(val shapes: List<AnimShapeJson>)

@Serializable
data class AnimShapeJson(val shape: Int, val actions: List<AnimActionJson>)

@Serializable
data class AnimActionJson(
    val action: Int,
    val flags: Int = 0,
    val repeat: Int = 0,
    /** Otto direzioni, ognuna con i suoi fotogrammi. */
    val directions: List<List<AnimFrameJson>>,
)

@Serializable
data class AnimFrameJson(val frame: Int = 0, val dz: Int = 0, val sfx: Int = 0, val ddir: Int = 0, val flags: Int = 0)

/** weapon-overlay.json: dove si disegna l'arma nelle azioni dell'Avatar che la mostrano. */
@Serializable
data class WeaponOverlayJson(val actions: List<OverlayActionJson>)

@Serializable
data class OverlayActionJson(
    val action: Int,
    val framesPerDirection: Int,
    /** Per ogni modo di impugnare, 8 direzioni, ognuna con un elemento per fotogramma; null dove l'arma non si disegna. */
    val kinds: List<List<List<OverlayFrameJson?>>>,
)

@Serializable
data class OverlayFrameJson(val dx: Int = 0, val dy: Int = 0, val frame: Int = 0)
