// Porting di crates/u8engine/src/usecode/intrinsics/item.rs.
package io.github.michelelopsdev.paganrebirth.engine.usecode

import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFamily
import io.github.michelelopsdev.paganrebirth.engine.world.Geom
import io.github.michelelopsdev.paganrebirth.engine.world.World

/** Le funzioni native `Item::`: posizione, shape, fotogramma e qualità, flag, geometria, creazione e spostamenti. */
object ItemIntrinsics {
    /** Il tipo di processo delle cose in volo. */
    private const val GRAVITY = 0x203

    private fun get(c: IntrinsicCall, f: (MapItem) -> Int): Int = c.item()?.let(f) ?: 0

    /** Le posizioni sono sulla mappa: una cosa in un contenitore dà quella del contenitore più esterno. */
    private fun at(c: IntrinsicCall, f: (MapItem) -> Int): Int = c.abs(c.thisId())?.let(f) ?: 0

    fun getX(c: IntrinsicCall) = at(c) { it.x }
    fun getY(c: IntrinsicCall) = at(c) { it.y }
    fun getZ(c: IntrinsicCall) = at(c) { it.z }

    /** Il centro della scatola (l'ancora è l'angolo in basso davanti): la sua misura, messa dove sta il contenitore più esterno. */
    private fun centre(c: IntrinsicCall): WorldPoint? {
        val it = c.item() ?: return null
        val a = c.abs(c.thisId()) ?: return null
        val d = c.dims(it)
        return Triple(a.x - d.x / 2, a.y - d.y / 2, a.z + d.z / 2)
    }

    fun getCx(c: IntrinsicCall) = centre(c)?.first ?: 0
    fun getCy(c: IntrinsicCall) = centre(c)?.second ?: 0
    fun getCz(c: IntrinsicCall) = centre(c)?.third ?: 0

    /** getPoint(&WorldPoint): x a 16 bit, y a 16 bit, z a 8 bit. */
    fun getPoint(c: IntrinsicCall): Int {
        c.abs(c.thisId())?.let { c.write(c.arg4(4), bytes16(it.x) + bytes16(it.y) + byteArrayOf(it.z.toByte())) }
        return 0
    }

    fun getShape(c: IntrinsicCall) = get(c) { it.shape }

    fun setShape(c: IntrinsicCall): Int {
        val s = c.arg2(4)
        c.update { it.copy(shape = s) }
        return 0
    }

    fun getFrame(c: IntrinsicCall) = get(c) { it.frame }

    fun setFrame(c: IntrinsicCall): Int {
        val f = c.arg2(4)
        c.update { it.copy(frame = f) }
        return 0
    }

    /**
     * La qualità vale anche come quantità, tipo di uovo e valore "Q": ogni lettura risponde solo per le sue famiglie
     * (se no 0) e ogni scrittura cambia solo quelle (ScummVM); getQ/setQ sono grezzi.
     */
    private fun qualityOf(c: IntrinsicCall, families: Set<Int>): Int = c.item()?.let { if (c.family(it) in families) it.quality else 0 } ?: 0

    private fun setQualityOf(c: IntrinsicCall, families: Set<Int>?): Int {
        val q = c.arg2(4)
        val ok = c.item()?.let { if (families != null) c.family(it) in families else c.family(it) != ShapeFamily.GENERIC } == true
        if (ok) c.update { it.copy(quality = q) }
        return 0
    }

    private val QUANTITIES = setOf(ShapeFamily.QUANTITY, ShapeFamily.REAGENT)

    fun getQuality(c: IntrinsicCall) = qualityOf(c, setOf(ShapeFamily.QUALITY))
    fun getUnkEggType(c: IntrinsicCall) = qualityOf(c, setOf(ShapeFamily.UNKEGG))
    fun getQuantity(c: IntrinsicCall) = qualityOf(c, QUANTITIES)
    fun getQ(c: IntrinsicCall) = get(c) { it.quality }

    fun setQ(c: IntrinsicCall): Int {
        val q = c.arg2(4)
        c.update { it.copy(quality = q) }
        return 0
    }

    /** setQuality: tutto tranne le cose generiche. */
    fun setQuality(c: IntrinsicCall) = setQualityOf(c, null)
    fun setQuantity(c: IntrinsicCall) = setQualityOf(c, QUANTITIES)

    /** I byte liberi del record, che gli script usano come variabili dell'oggetto (la mappa di un personaggio, il numero di un uovo). */
    fun getMapArray(c: IntrinsicCall) = get(c) { it.mapnum }
    fun getNpcArray(c: IntrinsicCall) = get(c) { it.npcnum }

    fun setMapArray(c: IntrinsicCall): Int {
        val v = c.arg2(4) and 0xFF
        c.update { it.copy(mapnum = v) }
        return 0
    }

    fun getFamily(c: IntrinsicCall) = get(c) { c.family(it) }

    /** getTypeFlag(bit): un bit dei 64 della voce di TYPEFLAG. */
    fun getTypeFlag(c: IntrinsicCall): Int {
        val bit = c.arg2(4)
        return get(c) { val tf = c.host.typeflag(it.shape); if (bit < 64 && (tf[bit / 8].toInt() shr (bit % 8)) and 1 != 0) 1 else 0 }
    }

    /** Il peso in decimi (getWeight di ScummVM): peso di TYPEFLAG per 10, quantità ogni cento (in su), reagenti ogni dieci. */
    fun getWeight(c: IntrinsicCall) = get(c) {
        val w = c.host.typeflag(it.shape)[6].toInt() and 0xFF
        when (c.family(it)) {
            ShapeFamily.QUANTITY -> (w * it.quality + 9) / 10
            ShapeFamily.REAGENT -> w * it.quality
            else -> w * 10
        }
    }

    /** getWeightIncludingContents: con tutto quello che ha dentro. */
    fun getTotalWeight(c: IntrinsicCall) = c.host.weight(c.thisId())

    fun getStatus(c: IntrinsicCall) = get(c) { it.flags }

    fun orStatus(c: IntrinsicCall): Int {
        val m = c.arg2(4)
        c.update { it.copy(flags = it.flags or m) }
        return 0
    }

    fun andStatus(c: IntrinsicCall): Int {
        val m = c.arg2(4)
        c.update { it.copy(flags = it.flags and m) }
        return 0
    }

    /** getFootpad(&x, &y, &z): l'impronta in celle di TYPEFLAG (x e y scambiate per una cosa specchiata). */
    fun getFootpad(c: IntrinsicCall): Int {
        c.item()?.let { val f = c.cells(it); listOf(4 to f.x, 8 to f.y, 12 to f.z).forEach { (o, v) -> c.write(c.arg4(o), bytes16(v)) } }
        return 0
    }

    /** Le impronte si sovrappongono; poi o le scatole si sovrappongono in z ([stacked] falso) o la prima sta sopra l'altra. */
    private fun boxes(c: IntrinsicCall, stacked: Boolean): Int {
        val a = c.item() ?: return 0
        val b = c.itemArg(4) ?: return 0
        val da = c.dims(a)
        val db = c.dims(b)
        val xy = a.x - da.x < b.x && b.x - db.x < a.x && a.y - da.y < b.y && b.y - db.y < a.y
        val z = if (stacked) a.z == b.z + db.z else a.z < b.z + db.z && b.z < a.z + da.z
        return if (xy && z) 1 else 0
    }

    fun overlaps(c: IntrinsicCall) = boxes(c, false)
    fun isOn(c: IntrinsicCall) = boxes(c, true)

    /**
     * legalCreateAtCoords(&id, shape, frame, x, y, z): il primo argomento è il parametro di uscita. Niente (0) dove c'è
     * qualcosa di solido in mezzo, anche l'Avatar: le porte controllano così lo spazio in cui stanno per girare.
     */
    fun legalCreateAtCoords(c: IntrinsicCall): Int {
        val x = c.arg2(8)
        val y = c.arg2(10)
        val z = c.arg1(12)
        if (!c.host.canExistAt(c.arg2(4), x, y, z)) return 0
        val id = c.host.create(MapItem(x = x, y = y, z = z, shape = c.arg2(4), frame = c.arg2(6)), true)
        c.write(c.arg4(0), bytes16(id))
        return 1
    }

    /** create(&id, shape, frame): una cosa nuova fuori dalla mappa (nel vuoto). */
    fun create(c: IntrinsicCall): Int {
        val id = c.host.create(MapItem(shape = c.arg2(4), frame = c.arg2(6)), false)
        c.write(c.arg4(0), bytes16(id))
        return 1
    }

    /** push: nel vuoto etereo, in cima alla pila. */
    fun push(c: IntrinsicCall): Int {
        c.host.pushEthereal(c.thisId())
        return 0
    }

    /** pop: la cima della pila eterea dov'era. (Queste lavorano sulla cima, non sulla cosa nominata, come legge ScummVM.) */
    fun pop(c: IntrinsicCall): Int {
        val id = c.host.popEthereal(Pop.Back) ?: return 0
        eventOn(c, id, UsecodeEvent.JUST_MOVED) // (lo fanno Item::move e moveToContainer)
        return id
    }

    /** popToCoords(x, y, z): la cima della pila eterea sulla mappa lì. */
    fun popToCoords(c: IntrinsicCall): Int {
        val id = c.host.popEthereal(Pop.At(c.arg2(4), c.arg2(6), c.arg1(8))) ?: return 0
        eventOn(c, id, UsecodeEvent.JUST_MOVED)
        return id
    }

    /** popToContainer(container) / popToEnd(container): la cima della pila eterea dentro il contenitore. */
    fun popToContainer(c: IntrinsicCall): Int {
        val id = c.host.popEthereal(Pop.Into(c.arg2(4))) ?: return 0
        if (c.host.container(id) != null) eventOn(c, id, UsecodeEvent.JUST_MOVED) // (quello di moveToContainer)
        return id
    }

    /** legalCreateInCont(&id, shape, frame, container, _): una cosa nuova messa dritta in un contenitore (senza controlli); 1 e il numero, o 0. */
    fun legalCreateInCont(c: IntrinsicCall): Int {
        val ptr = c.arg4(0)
        val into = c.arg2(8)
        c.write(ptr, byteArrayOf(0, 0))
        val id = c.host.create(MapItem(shape = c.arg2(4), frame = c.arg2(6)), false)
        if (!c.host.moveInto(id, into, false)) {
            c.host.destroy(id)
            return 0
        }
        c.write(ptr, bytes16(id))
        eventOn(c, id, UsecodeEvent.JUST_MOVED)
        return 1
    }

    /** legalMoveToContainer(&container, _): dentro, se c'è posto e l'Avatar può portarla. */
    fun legalMoveToContainer(c: IntrinsicCall): Int {
        val id = c.thisId()
        val into = le16(c.read(c.arg4(4), 2))
        if (!c.host.moveInto(id, into, true)) return 0
        eventOn(c, id, UsecodeEvent.JUST_MOVED)
        return 1
    }

    /** getEtherealTop: cosa c'è in cima alla pila eterea (0: niente). */
    fun etherealTop(c: IntrinsicCall) = c.host.etherealTop() ?: 0

    /** legalCreateAtPoint(&id, shape, frame, &WorldPoint): una cosa nuova lì, se c'è posto. */
    fun legalCreateAtPoint(c: IntrinsicCall): Int {
        val shape = c.arg2(4)
        val frame = c.arg2(6)
        val (x, y, z) = point(c, c.arg4(8))
        if (!c.host.canExistAt(shape, x, y, z)) return 0
        val id = c.host.create(MapItem(x = x, y = y, z = z, shape = shape, frame = frame), true)
        c.write(c.arg4(0), bytes16(id))
        return 1
    }

    /** guardianBark(n): la voce del Guardiano (l'evento guardianBark della cosa). */
    fun guardianBark(c: IntrinsicCall) = eventOn(c, c.thisId(), UsecodeEvent.GUARDIAN_BARK, bytes16(c.arg2(4)))

    /** move(x, y, z): z è un byte. */
    fun moveTo(c: IntrinsicCall): Int {
        val id = c.thisId()
        c.host.moveTo(id, c.arg2(4), c.arg2(6), c.arg1(8)) // (fuori dal contenitore o dal vuoto)
        eventOn(c, id, UsecodeEvent.JUST_MOVED)
        return 0
    }

    fun destroy(c: IntrinsicCall): Int {
        c.host.destroy(c.thisId())
        return 0
    }

    /** destroyContents: tutto quello che c'è dentro, fino in fondo (niente si rovescia fuori). */
    fun destroyContents(c: IntrinsicCall): Int {
        fun wipe(id: Int) {
            for (k in c.host.contents(id)) {
                wipe(k)
                c.host.destroy(k)
            }
        }
        wipe(c.thisId())
        return 0
    }

    /** gotHit(hitter, force): come se colpita, fa girare il suo evento gotHit; restituisce il processo. */
    fun gotHit(c: IntrinsicCall) = eventOn(c, c.thisId(), UsecodeEvent.GOT_HIT, bytes16(c.arg2(4)) + bytes16(c.arg2(6)))

    /** legalMoveToPoint(&WorldPoint, abort, _): spostata fin dove può; colpisce quello in cui finisce, lascia quello che lascia. */
    fun legalMoveToPoint(c: IntrinsicCall): Int {
        val (tx, ty, tz) = point(c, c.arg4(4))
        val id = c.thisId()
        val abort = c.arg2(8) != 0
        val from = c.item() ?: return 0
        val moved = c.host.collideMove(id, tx, ty, tz, abort) ?: return 0
        // Quello in cui finisce o su cui finisce è colpito (gotHit; e chi si muove ha il suo hit), quello che lascia è lasciato.
        val force = Geom.force(tx - from.x, ty - from.y, tz - from.z)
        fun args(o: Int) = bytes16(o) + bytes16(force)
        for (o in moved.now) {
            eventOn(c, o, UsecodeEvent.GOT_HIT, args(id))
            eventOn(c, id, UsecodeEvent.HIT, args(o))
        }
        val gone = moved.before.filter { it !in moved.now }
        for (o in gone) eventOn(c, o, UsecodeEvent.RELEASE)
        if (gone.isNotEmpty()) eventOn(c, id, UsecodeEvent.RELEASE)
        c.vm.requests += Request.Moved(id)
        return if (moved.clear) 1 else 0
    }

    /** shoot(&WorldPoint, speed, gravity): lanciata verso il punto (dardi, la lenza, i dischi), come mira il MissileTracker di ScummVM. */
    fun shoot(c: IntrinsicCall): Int {
        val to = point(c, c.arg4(4))
        val speed = c.arg2(8)
        val gravity = c.arg2(10)
        val it = c.item()?.takeIf { c.host.container(c.thisId()) == null } ?: return 0
        val t = Geom.missile(Triple(it.x, it.y, it.z), to, maxOf(speed, 1), gravity)
        c.vm.requests += Request.Hurl(c.thisId(), Triple(t.vx, t.vy, t.vz), gravity, 0)
        return 0
    }

    /** ascend(dz): su o giù con quello che le sta sopra (i montacarichi); 1 se è arrivata fino in fondo. */
    fun ascend(c: IntrinsicCall): Int {
        val (all, left) = c.host.ascend(c.thisId(), c.argS(4))
        for (o in left) c.vm.requests += Request.Fall(o)
        return if (all) 1 else 0
    }

    /** getSurfaceWeight: quanto pesa tutto quello che le sta sopra. */
    fun getSurfaceWeight(c: IntrinsicCall) = c.host.surfaceWeight(c.thisId())

    /** grab: presa da dove sta; quello che le stava sopra cade, quello su cui stava è lasciato. */
    fun grab(c: IntrinsicCall): Int {
        val id = c.thisId()
        for (o in c.host.grab(id)) c.vm.requests += Request.Fall(o)
        for (o in c.host.searchSurface(id, above = false, below = true)) eventOn(c, o, UsecodeEvent.RELEASE)
        return 0
    }

    /** canReach(other, range): abbastanza vicina (da scatola a scatola) e in vista. */
    fun canReach(c: IntrinsicCall) = if (c.host.canReach(c.thisId(), c.arg2(4), c.argS(6))) 1 else 0

    /** getRange(other): lo spazio tra le due. */
    fun getRange(c: IntrinsicCall) = c.host.rangeBetween(c.thisId(), c.arg2(4)) ?: 0

    private fun dirCoords(c: IntrinsicCall) = get(c) { Geom.dirTowards(c.arg2(4) - it.x, c.arg2(6) - it.y) }

    private fun dirItem(c: IntrinsicCall): Int {
        val a = c.item() ?: return 0
        val b = c.itemArg(4) ?: return 0
        return Geom.dirTowards(b.x - a.x, b.y - a.y)
    }

    fun dirToCoords(c: IntrinsicCall) = dirCoords(c)
    fun dirFromCoords(c: IntrinsicCall) = (dirCoords(c) + 4) % 8
    fun dirToItem(c: IntrinsicCall) = dirItem(c)
    fun dirFromItem(c: IntrinsicCall) = (dirItem(c) + 4) % 8

    fun look(c: IntrinsicCall) = trigger(c, UsecodeEvent.LOOK)

    fun useItem(c: IntrinsicCall): Int {
        // (Chi sta combattendo non si usa: Item::use di ITEM.C.)
        val id = c.thisId()
        if (id != World.AVATAR && id < 256 && c.host.inCombat(id) && c.host.npcDead(id) != true) return 0
        return trigger(c, UsecodeEvent.USE)
    }

    /** enterFastArea: la porta nell'area veloce ora e fa girare il suo evento anche se c'era già (ITEM.C: dopo un dialogo rimette in moto la gente). */
    fun enterFastArea(c: IntrinsicCall) = enterFast(c, c.thisId())

    /** [id] nell'area veloce, con il suo evento fatto girare subito (non per i morti). */
    internal fun enterFast(c: IntrinsicCall, id: Int): Int = if (c.host.enterFast(id) == true) eventOn(c, id, UsecodeEvent.ENTER_FAST_AREA) else 0

    /** getContainer: il contenitore in cui sta (0: sulla mappa). */
    fun getContainer(c: IntrinsicCall) = c.host.container(c.thisId()) ?: 0

    /** getRootContainer: il contenitore più esterno (0: sulla mappa). */
    fun getRootContainer(c: IntrinsicCall): Int {
        var id = c.thisId()
        var root = 0
        repeat(32) {
            val p = c.host.container(id) ?: return root
            root = p
            id = p
        }
        return root
    }

    /** openGump(gump): mostra la finestra della cosa (il contenuto di un contenitore, la bambola dell'Avatar). */
    fun openGump(c: IntrinsicCall): Int {
        val item = c.thisId()
        val gump = c.arg2(4)
        c.update { it.copy(flags = it.flags or ItemFlag.GUMP_OPEN) }
        c.vm.events.addLast(UiEvent.OpenGump(item, gump))
        return 0
    }

    /**
     * closeGump: chiude la finestra della cosa e, per un contenitore, quelle di quello che ha dentro (le usa, così i
     * loro script le chiudono a loro volta: Item::closeGump di ITEM.C).
     */
    fun closeGump(c: IntrinsicCall): Int {
        val item = c.thisId()
        val it = c.host.item(item) ?: return 0
        c.update { i -> i.copy(flags = i.flags and ItemFlag.GUMP_OPEN.inv()) }
        c.vm.events.addLast(UiEvent.CloseGump(item))
        if (it.flags and ItemFlag.GUMP_OPEN != 0 && item != World.AVATAR && c.family(it) == ShapeFamily.CONTAINER) {
            for (inner in c.host.contents(item)) {
                if (c.host.item(inner)?.let { i -> i.flags and ItemFlag.GUMP_OPEN != 0 } == true) eventNow(c, c.vm.itemEvent(inner, UsecodeEvent.USE))
            }
        }
        return 0
    }

    /** receiveHit(other, dir, damage, type): colpita da [other] (il gioco calcola il danno se è 0, la ferita o la morte, e il gotHit). */
    fun receiveHit(c: IntrinsicCall): Int {
        c.vm.requests += Request.Hit(c.thisId(), c.arg2(4), c.arg2(6) and 7, c.argS(8), c.arg2(10))
        return 0
    }

    /** hurl(xs, ys, zs, gravity): la manda in volo; un processo che finisce quando si ferma. */
    fun hurl(c: IntrinsicCall): Int {
        val id = c.thisId()
        val pid = c.vm.spawnExternal(id, GRAVITY)
        c.vm.requests += Request.Hurl(id, Triple(c.argS(4), c.argS(6), c.argS(8)), c.argS(10), pid)
        return pid
    }

    /** fall: cade se niente la regge. */
    fun fall(c: IntrinsicCall): Int {
        c.vm.requests += Request.Fall(c.thisId())
        return 0
    }

    /** explode([type, destroy]): scoppia. */
    fun explode(c: IntrinsicCall): Int {
        c.vm.requests += Request.Explode(c.thisId(), c.args.size <= 4 || c.arg2(6) != 0)
        return 0
    }

    /** isExplosive: scoppia quando è colpita (TYPEFLAG)? */
    fun isExplosive(c: IntrinsicCall) = get(c) { if (c.host.typeflag(it.shape)[5].toInt() and 0x20 != 0) 1 else 0 }

    /** igniteChaos(x, y, z): accende le fiasche d'olio intorno al punto. */
    fun igniteChaos(c: IntrinsicCall): Int {
        c.vm.requests += Request.Ignite(c.arg2(0), c.arg2(2))
        return 0
    }

    /** Un WorldPoint dello script: x a 16 bit, y a 16 bit, z a 8 bit. */
    private fun point(c: IntrinsicCall, pointer: Int): WorldPoint {
        val wp = c.read(pointer, 5)
        return Triple(le16(wp, 0), le16(wp, 2), wp[4].toInt() and 0xFF)
    }

    /** Fa girare il gestore di `this` per [event]; restituisce il processo nuovo. */
    private fun trigger(c: IntrinsicCall, event: Int): Int = eventNow(c, c.vm.itemEvent(c.thisId(), event))

    /** Fa partire il gestore di [id] per [event] con [args]; il suo processo (0: nessuno). */
    internal fun eventOn(c: IntrinsicCall, id: Int, event: Int, args: ByteArray = ByteArray(0)): Int {
        val it = c.host.item(id) ?: return 0
        val classId = UsecodeVm.eventClass(c.usecode, id, it, c.family(it), event)
        return eventNow(c, c.vm.callEvent(classId, event, id, args))
    }

    /** Un gestore appena partito gira subito, finché non aspetta la prima volta (UnkProcess dell'originale). */
    private fun eventNow(c: IntrinsicCall, pid: Int?): Int {
        pid ?: return 0
        c.vm.runNow(pid)
        return pid
    }
}
