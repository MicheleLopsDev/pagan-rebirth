package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.engine.data.ActorAction
import io.github.michelelopsdev.paganrebirth.engine.data.AnimAction
import io.github.michelelopsdev.paganrebirth.engine.render.Glow
import io.github.michelelopsdev.paganrebirth.engine.render.Helm
import io.github.michelelopsdev.paganrebirth.engine.render.IndexFrame
import io.github.michelelopsdev.paganrebirth.engine.render.Look
import io.github.michelelopsdev.paganrebirth.engine.render.Outfit
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteFrame
import io.github.michelelopsdev.paganrebirth.engine.render.SpriteSheet
import io.github.michelelopsdev.paganrebirth.engine.world.Slot
import io.github.michelelopsdev.paganrebirth.engine.world.World
import io.github.michelelopsdev.paganrebirth.engine.world.worn
import io.github.michelelopsdev.paganrebirth.engine.world.World.Companion.AVATAR

/**
 * L'Avatar vestito con quello che indossa (docs/46): l'atlante della shape 1 con la tunica dell'armatura, l'elmo e il
 * bagliore dei pezzi magici, fatto da [Outfit] sugli indici della palette ([colours]: i 256 colori). [sheet] dà gli
 * atlanti originali, [anim] le azioni delle shape. Si rifà solo quando cambia quello che indossa.
 */
class AvatarDress(
    private val colours: IntArray,
    private val anim: (Int, Int) -> AnimAction?,
    private val sheet: (Int) -> SpriteSheet?,
) {
    /** L'atlante vestito, o null: l'Avatar è quello originale. */
    var dressed: SpriteSheet? = null
        private set

    private var worn: Triple<Look, Helm, Glow> = Triple(Look.Plain, Helm.PLAIN, Glow())

    /** Dal colore ARGB all'indice della palette; le scale dell'Avatar (grigi e rossi) vincono sugli altri uguali. */
    private val index: Map<Int, Int> by lazy {
        val m = HashMap<Int, Int>()
        for (i in 0 until 256) m.getOrPut(colours[i] or (0xFF shl 24)) { i }
        for (i in 16..47) m[colours[i] or (0xFF shl 24)] = i
        m
    }

    private var fallen: Set<Int>? = null

    /**
     * Guarda cosa indossa l'Avatar in [world] e, se è cambiato, rifà l'atlante. [armour], [helm], [glow]: le tre
     * opzioni. Restituisce true se l'atlante è cambiato.
     */
    fun update(world: World, armour: Boolean, helm: Boolean, glow: Boolean): Boolean {
        fun piece(slot: Slot) = world.worn(AVATAR, slot)?.let { world.get(it) }
        val look = piece(Slot.BODY)?.takeIf { armour }?.let { Outfit.lookOf(it.shape, it.frame) } ?: Look.Plain
        val hat = piece(Slot.HEAD)?.takeIf { helm }?.let { Outfit.helmOf(it.shape, it.frame) } ?: Helm.PLAIN
        var shine = Glow()
        if (glow) for (slot in listOf(Slot.ARMS, Slot.HEAD, Slot.BODY, Slot.LEGS)) piece(slot)?.let { shine = Outfit.addGlow(shine, it.shape) }
        val now = Triple(look, hat, shine)
        if (now == worn) return false
        worn = now
        dressed = if (look == Look.Plain && hat == Helm.PLAIN && !shine.any()) null else make(look, hat, shine)
        return true
    }

    private fun make(look: Look, hat: Helm, shine: Glow): SpriteSheet? {
        val orig = sheet(Outfit.AVATAR_SHAPE) ?: return null
        val frames = frames(orig)
        val cloth = if (look is Look.Cloth) sheet(Outfit.CLOTHES_SHAPE)?.let { Outfit.clothColours(frames(it), look.n) }.orEmpty() else emptyList()
        val fallen = fallen ?: fallenFrames().also { fallen = it }
        return atlas(Outfit.dress(frames, look, hat, shine, colours, cloth, fallen))
    }

    /** I fotogrammi dell'Avatar che cade, sta a terra o si rialza (azioni DIE e STAND_UP). */
    private fun fallenFrames(): Set<Int> = buildSet {
        for (action in listOf(ActorAction.DIE, ActorAction.STAND_UP)) {
            anim(Outfit.AVATAR_SHAPE, action)?.frames?.forEach { dir -> dir.forEach { add(it.frame) } }
        }
    }

    /** I fotogrammi di un atlante in indici della palette (i pixel non opachi restano vuoti). */
    private fun frames(s: SpriteSheet): List<IndexFrame> = s.frames.indices.map { i ->
        val f = s.framePixels(i) ?: return@map IndexFrame(0, 0, 0, 0, IntArray(0))
        IndexFrame(f.width, f.height, f.xoff, f.yoff, IntArray(f.argb.size) { p ->
            val c = f.argb[p]
            if (c ushr 24 != 255) Outfit.TRANSPARENT else index[c] ?: Outfit.TRANSPARENT
        })
    }

    /** Un atlante nuovo con i fotogrammi uno sotto l'altro. */
    private fun atlas(frames: List<IndexFrame>): SpriteSheet {
        val width = frames.maxOf { it.width }.coerceAtLeast(1)
        val height = frames.sumOf { it.height }.coerceAtLeast(1)
        val argb = IntArray(width * height)
        var y = 0
        val boxes = frames.map { f ->
            for (row in 0 until f.height) for (col in 0 until f.width) {
                val p = f.px[row * f.width + col]
                if (p != Outfit.TRANSPARENT) argb[(y + row) * width + col] = colours[p] or (0xFF shl 24)
            }
            SpriteFrame(0, y, f.width, f.height, f.xoff, f.yoff).also { y += f.height }
        }
        return SpriteSheet(width, height, argb, boxes)
    }
}
