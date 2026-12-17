// Porting di crates/u8engine/src/usecode/vm.rs, vm/procs.rs e vm/memory.rs (la parte dei puntatori).
package io.github.michelelopsdev.paganrebirth.engine.usecode

import io.github.michelelopsdev.paganrebirth.engine.data.MapItem
import io.github.michelelopsdev.paganrebirth.engine.data.ShapeFamily
import io.github.michelelopsdev.paganrebirth.engine.world.World

/** Cosa fa girare un processo. */
internal sealed interface Body {
    /** Uno script, con la sua pila. */
    class Script(val stack: UsecodeStack) : Body

    /** Lo finisce l'interfaccia o il gioco (frasi, domande, letture, camminate). */
    data object Native : Body

    /** Finisce da solo dopo tanti tick (animazioni, attese). */
    class Timer(var ticks: Int) : Body
}

internal class Process(val pid: Int, var body: Body, var item: Int, var type: Int) {
    var temp = 0
    var result = 0
    var waitFor: Int? = null
    var done = false

    /** L'attesa finisce con il valore di ritorno di questa chiamata (getSliderInput). */
    var wakeTemp = false
}

/**
 * La macchina degli script: processi cooperativi, ognuno con la sua pila, che a ogni tick girano finché aspettano,
 * cedono il turno o finiscono. I puntatori sono a 32 bit: la parola alta è un segmento (il numero di un processo per
 * la sua pila, oppure [SEG_OBJ], [SEG_GLOBAL], [SEG_STRING]) e quella bassa una posizione.
 */
class UsecodeVm(
    val usecode: Usecode,
    val host: Host,
    val intrinsics: Intrinsics = Intrinsics.NONE,
    savedGlobals: ByteArray? = null,
) {
    internal val processes = mutableListOf<Process>()
    internal var nextPid = 1
    val heap = UsecodeHeap()
    val globals = GlobalFlags.of(usecode, savedGlobals)

    /** Quello che l'interfaccia deve mostrare, in ordine (frasi, domande, finestre, suoni). */
    val events = ArrayDeque<UiEvent>()

    /** Il lavoro che gli script passano al gioco, in ordine. */
    val requests = mutableListOf<Request>()

    /** Le ore di gioco in minuti (le mette il gioco; gli script leggono l'ora). */
    var minutes = 0

    /** L'orologio del gioco in tick dall'inizio della partita (lo mette il gioco; gli script leggono il tempo). */
    var clock = 0

    /** L'Avatar in stasi: gira una scena, il giocatore non lo comanda. */
    var stasis = false

    /** La matrice dei colori e la dissolvenza in corso (dissolvenze e temporali degli script). */
    val fade = Fade()

    /** La traduzione dei testi degli script (null: si mostra l'inglese). Le stringhe degli script restano inglesi (docs/26). */
    var translator: Translator? = null

    /** Lo schermo capovolto e il processo che lo aspetta. */
    val inverter = Inverter()
    internal var inverterPid: Int? = null

    /** Come gli script chiamano l'Avatar (il nome scelto dal giocatore). */
    var avatarName = "Avatar"

    /** Terremoto: la vista trema fino a tanti pixel (0: ferma). */
    var quake = 0

    /** Il pannello dei trucchi ha chiesto il menu degli sviluppatori: il prossimo avatarCanCheat dice sì, una volta. */
    var devMenu = false

    /** I posti dei personaggi liberi per createActor, il più basso per primo (li tiene il gioco). */
    val freeNpcs = mutableListOf<Int>()

    /** La lunghezza in tick di ogni effetto sonoro (così gli script chiedono se suona ancora). */
    var sfxTicks: List<Int> = emptyList()

    /** Gli effetti partiti e non fermati: effetto, cosa, tick in cui finisce ([Long.MAX_VALUE]: in loop). */
    internal val sounds = mutableListOf<Triple<Int, Int, Long>>()

    /** Il seme dei numeri a caso degli script (xorshift, come il fork). */
    internal var seed = 0x9E3779B9.toInt()

    /** Funzioni native chiamate che non ci sono (numero -> volte). */
    val missing = HashMap<Int, Int>()

    /** Script finiti con un errore, più i processi rifiutati. */
    var errors = 0

    /** L'ultimo errore, per capire cosa è successo. */
    var lastError: String? = null

    /** I tick di gioco dall'inizio (30 al secondo). */
    var ticks = 0

    private var nesting = 0
    internal val loopScripts = HashMap<Int, ByteArray>()
    private val interpreter = Interpreter(this)

    /** Stringhe e liste vive nello heap (per trovare quelle mai liberate). */
    fun heapSize(): Pair<Int, Int> = heap.counts()

    /** Fa girare tutti i processi pronti per un tick. */
    fun tick() {
        ticks++
        fade.tick()
        if (inverter.tick()) inverterPid?.let { inverterPid = null; terminate(it, 0) }
        val expired = processes.filter { p ->
            val body = p.body
            body is Body.Timer && !p.done && run {
                body.ticks = maxOf(body.ticks - 1, 0)
                body.ticks == 0
            }
        }.map { it.pid }
        expired.forEach { terminate(it, 0) }
        // Anche i processi nati durante questo tick fanno il loro turno (si aggiungono in fondo).
        var i = 0
        while (i < processes.size) {
            val p = processes[i]
            if (!p.done && p.waitFor == null && p.body is Body.Script) run(p)
            i++
        }
        // Via i processi finiti che nessuno può più aspettare.
        val waited = processes.mapNotNull { it.waitFor }.toSet()
        processes.removeAll { it.done && it.pid !in waited }
    }

    /**
     * Un processo appena nato gira subito, prima che il padre vada avanti (addProcessExec di ScummVM), finché
     * aspetta o finisce. Al massimo [MAX_NESTING] livelli: oltre, gira al suo turno.
     */
    internal fun runNow(pid: Int) {
        if (nesting >= MAX_NESTING) return
        val p = processes.firstOrNull { it.pid == pid && !it.done && it.waitFor == null && it.body is Body.Script } ?: return
        nesting++
        run(p)
        nesting--
    }

    internal fun run(p: Process) {
        // La pila esce dalla tabella mentre gira: le funzioni native possono aggiungere processi.
        val stack = (p.body as? Body.Script)?.stack ?: return
        p.body = Body.Native
        val outcome = runCatching { interpreter.exec(p.pid, stack) }
        processes.firstOrNull { it.pid == p.pid }?.body = Body.Script(stack)
        outcome.fold(
            onSuccess = { result -> if (result != null) terminate(p.pid, result) },
            onFailure = { e ->
                if (e !is UsecodeException) throw e
                lastError = "pid ${p.pid} classe 0x${stack.classId.toString(16)} ip 0x${stack.ip.toString(16)}: ${e.message}"
                errors++
                terminate(p.pid, 0)
            },
        )
    }

    // --- processi ---

    /** [waiter] dorme finché [target] finisce (una funzione nativa che blocca chi la chiama). */
    fun waitOn(waiter: Int, target: Int) {
        find(waiter)?.waitFor = target
    }

    /** Quando quello che [pid] aspetta finisce, il suo risultato è anche il valore di questa chiamata. */
    fun wakeWithValue(pid: Int) {
        find(pid)?.wakeTemp = true
    }

    /**
     * Una mappa nuova: i processi delle cose della mappa vecchia finiscono (dumpMapLevel di ITEMCACH.C distrugge le sue
     * cose, e con ognuna i suoi processi); vanno avanti quelli di una scena (senza cosa) e dell'Avatar, [keep] (lo
     * script che lo ha portato qui) e quello che aspetta. Chi aspettava un processo che non c'è più va avanti (un
     * processo morto conta come finito: PROCESS.C). Le attese dell'interfaccia finiscono, e tutto quello che era chiesto.
     */
    fun killForMapChange(keep: Int?) {
        val waits = keep?.let { find(it)?.waitFor }
        fun goesOn(p: Process) = (p.body is Body.Script || p.body is Body.Timer) && (p.item == 0 || p.item == World.AVATAR)
        processes.retainAll { it.pid == keep || it.pid == waits || goesOn(it) }
        val live = processes.map { it.pid }.toSet()
        for (p in processes) {
            val w = p.waitFor ?: continue
            if (w in live) continue
            p.waitFor = null
            p.result = 0
            if (p.wakeTemp) {
                p.wakeTemp = false
                p.temp = 0
            }
        }
        events.clear()
        requests.clear()
        sounds.clear()
        if (processes.none { it.body is Body.Script }) {
            stasis = false // (nessuno script rimasto a lasciarlo andare)
            heap.clear()
        }
    }

    /** Ferma tutti gli script e butta tutto quello che tenevano. */
    fun killAll() {
        processes.clear()
        events.clear()
        requests.clear()
        heap.clear()
        sounds.clear()
        stasis = false
        loopScripts.clear()
    }

    /** Il processo [pid] va ancora avanti? */
    fun alive(pid: Int): Boolean = processes.any { it.pid == pid && !it.done }

    /** L'oggetto per cui gira il processo (il suo `this`). */
    fun itemOf(pid: Int): Int? = find(pid)?.item

    /** I processi vivi, uno per riga, per capire cosa succede. */
    fun describe(): List<String> = processes.filter { !it.done }.map { p ->
        val at = when (val b = p.body) {
            is Body.Script -> "classe 0x${b.stack.classId.toString(16)} ip 0x${b.stack.ip.toString(16)}"
            Body.Native -> "nativo"
            is Body.Timer -> "timer ${b.ticks}"
        }
        "[${p.pid}] oggetto ${p.item} tipo 0x${p.type.toString(16)} $at aspetta ${p.waitFor}"
    }

    /** I processi non finiti (senza le attività dei personaggi, che vanno avanti per sempre). */
    fun running(): Int = processes.count { !it.done && !(it.body == Body.Native && it.type == ACTIVITY) }

    private fun allocPid(): Int {
        while (true) {
            val p = nextPid
            nextPid = if (nextPid >= 0x7FF0) 1 else nextPid + 1
            if (processes.none { it.pid == p }) return p
        }
    }

    /** Troppi processi per farne partire un altro (si conta come errore). */
    internal fun atCapacity(): Boolean {
        if (processes.size < MAX_PROCESSES) return false
        errors++
        lastError = "$MAX_PROCESSES processi vivi: non ne parte un altro"
        return true
    }

    /** Registra un processo. 0 vuol dire rifiutato. */
    internal fun addProcess(pid: Int?, body: Body, item: Int, type: Int): Int {
        if (atCapacity()) return 0
        val id = pid ?: allocPid()
        processes += Process(id, body, item, type)
        return id
    }

    internal fun newPid(): Int = allocPid()

    /** Fa partire una funzione: [thisValue] (l'oggetto, di solito il suo numero su 2 byte) e [args] su una pila nuova. */
    internal fun spawn(classId: Int, ip: Int, thisValue: ByteArray, args: ByteArray): Int {
        if (atCapacity()) return 0
        val pid = allocPid()
        val stack = UsecodeStack()
        try {
            stack.push(thisValue)
            val thisAt = stack.sp
            stack.push(args)
            if (thisValue.isNotEmpty()) stack.push4((pid shl 16) or thisAt)
            stack.call(classId, ip)
        } catch (_: UsecodeException) {
            errors++
            return 0
        }
        val item = if (thisValue.size >= 2) le16(thisValue) else 0
        return addProcess(pid, Body.Script(stack), item, 0)
    }

    /** Un processo che finisce l'interfaccia (frase, domanda, pagina). */
    fun spawnNative(item: Int): Int = addProcess(null, Body.Native, item, 0x100)

    /** Un processo che finisce il gioco (con [finish]), del tipo [type]. */
    fun spawnExternal(item: Int, type: Int): Int = addProcess(null, Body.Native, item, type)

    /** Un processo che finisce da solo dopo [ticks] tick (al posto di un'animazione). */
    fun spawnTimer(item: Int, ticks: Int): Int = addProcess(null, Body.Timer(ticks), item, ANIM_PROC)

    /** Fa partire il gestore dell'evento [event] della classe [classId] per l'oggetto [id]; null se la classe non ce l'ha. */
    fun callEvent(classId: Int, event: Int, id: Int, args: ByteArray = ByteArray(0)): Int? {
        val offset = usecode.event(classId, event) ?: return null
        return spawn(classId, offset, bytes16(id), args).takeIf { it != 0 }
    }

    /** Fa partire il gestore dell'evento di un oggetto (la classe la sceglie [eventClass]). */
    fun itemEvent(id: Int, event: Int, args: ByteArray = ByteArray(0)): Int? {
        val item = host.item(id) ?: return null
        val family = (host.typeflag(item.shape).getOrElse(1) { 0 }.toInt() and 0xFF) shr 4
        return callEvent(eventClass(usecode, id, item, family, event), event, id, args)
    }

    /** Chiama la funzione nativa [number] con questi argomenti da un processo usa e getta (per i test). */
    fun callIntrinsic(number: Int, args: ByteArray): Int {
        val pid = spawnNative(0)
        val r = intrinsic(pid, UsecodeStack(), number, args)
        terminate(pid, r)
        return r
    }

    internal fun intrinsic(pid: Int, stack: UsecodeStack, number: Int, args: ByteArray): Int {
        probe?.before(number)?.let { return it }
        val r = intrinsics.call(IntrinsicCall(this, pid, stack, number, args)) ?: run {
            missing[number] = (missing[number] ?: 0) + 1
            0
        }
        probe?.after(this, number)
        return r
    }

    /** La prova del nome in corso ([lookName]): le funzioni native passano dal suo filtro. */
    internal var probe: LookProbe? = null

    /** La classe dell'oggetto [id] ha il gestore dell'evento [event]. */
    fun hasEvent(id: Int, event: Int): Boolean {
        val item = host.item(id) ?: return false
        val family = (host.typeflag(item.shape).getOrElse(1) { 0 }.toInt() and 0xFF) shr 4
        return usecode.event(eventClass(usecode, id, item, family, event), event) != null
    }

    /** Un processo che aspettava un altro, ora finito: con cosa è finito l'altro. */
    fun woken(pid: Int): Int? = processes.firstOrNull { it.pid == pid && !it.done && it.waitFor == null }?.result

    /** L'interfaccia o il gioco hanno finito: sveglia chi aspetta [pid] con [result]. */
    fun finish(pid: Int, result: Int) = terminate(pid, result)

    /** La risposta a una domanda: [choice] è la posizione in [options]. */
    fun answer(pid: Int, options: List<String>, choice: Int, shown: List<String> = options) {
        finish(pid, heap.newString(options.getOrElse(choice) { "" }, shown.getOrNull(choice)))
    }

    internal fun terminate(pid: Int, result: Int) {
        find(pid)?.let {
            it.done = true
            it.result = result
        }
        for (p in processes) if (p.waitFor == pid) {
            p.waitFor = null
            p.result = result
            if (p.wakeTemp) {
                p.wakeTemp = false
                p.temp = result
            }
        }
    }

    /** Finisce gli altri processi dell'oggetto [item] (0: di tutti, ma non quelli del gioco) del tipo [type] (Kernel::killProcesses). */
    fun killItemProcesses(item: Int, type: Int, except: Int) {
        val victims = processes.filter {
            it.pid != except && !it.done && it.item != 0 && (item == 0 || it.item == item) && (type == PROC_TYPE_ALL || it.type == type)
        }
        // Un'attività fermata mentre aspetta una camminata ferma anche la camminata.
        val walks = victims.mapNotNull { it.waitFor }
            .filter { w -> processes.any { it.pid == w && it.type == PATHFINDER && !it.done } }
        (victims.map { it.pid } + walks).forEach { terminate(it, 0) }
    }

    /** Quanti processi girano per [item] (0: tutti) del tipo [type] ([PROC_TYPE_ALL]: tutti). */
    fun countProcesses(item: Int, type: Int): Int =
        processes.count { !it.done && (item == 0 || it.item == item) && (type == PROC_TYPE_ALL || it.type == type) }

    internal fun find(pid: Int): Process? = processes.firstOrNull { it.pid == pid }

    internal fun me(pid: Int): Process = find(pid) ?: throw UsecodeException("processo $pid sparito")

    // --- memoria ---

    /** Legge da un puntatore; [stack] è la pila del processo che chiama (fuori dalla tabella mentre gira). */
    internal fun readPointer(pid: Int, stack: UsecodeStack, pointer: Int, n: Int): ByteArray =
        if (pointer ushr 16 == pid) stack.read(pointer and 0xFFFF, n) else deref(pointer, n)

    internal fun writePointer(pid: Int, stack: UsecodeStack, pointer: Int, v: ByteArray) {
        if (pointer ushr 16 == pid) stack.write(pointer and 0xFFFF, v) else assign(pointer, v)
    }

    private fun deref(pointer: Int, n: Int): ByteArray {
        val segment = pointer ushr 16
        val offset = pointer and 0xFFFF
        return when (segment) {
            SEG_OBJ, SEG_STRING -> ByteArray(n) { i -> bytes16(offset).getOrElse(i) { 0 } }
            SEG_GLOBAL -> globals.read(offset, n)
            else -> ((find(segment)?.body as? Body.Script)?.stack?.read(offset, n)) ?: ByteArray(n)
        }
    }

    private fun assign(pointer: Int, v: ByteArray) {
        val segment = pointer ushr 16
        val offset = pointer and 0xFFFF
        when (segment) {
            SEG_GLOBAL -> globals.write(offset, v)
            SEG_OBJ, SEG_STRING -> Unit
            else -> (find(segment)?.body as? Body.Script)?.stack?.write(offset, v)
        }
    }

    companion object {
        const val SEG_OBJ = 0x8000
        const val SEG_GLOBAL = 0x8001
        const val SEG_STRING = 0x8002

        /** Istruzioni per processo per tick, poi si pensa a un giro infinito e si cede il turno. */
        const val SLICE = 20_000

        /** Più processi di così vuol dire uno script che ne fa partire troppi. */
        const val MAX_PROCESSES = 1024

        /** I processi appena nati girano subito, dentro il turno del padre, al massimo a questa profondità. */
        const val MAX_NESTING = 64

        /** Tipo di processo "tutti" (Kernel::PROC_TYPE_ALL). */
        const val PROC_TYPE_ALL = 6

        /** Le animazioni di un personaggio (AnimPrimitive dell'originale). */
        const val ANIM_PROC = 0xF0

        /** Una camminata (PathFinder dell'originale). */
        const val PATHFINDER = 0x204

        /** Il tipo di processo di una cosa in volo (GravityTracker dell'originale). */
        const val GRAVITY = 0x203

        /** Quello che un personaggio fa da solo (Loiter dell'originale). */
        const val ACTIVITY = 0x205

        /**
         * La classe che gestisce l'evento [event] dell'oggetto [id]: le uova di script usano la classe qualità + 0x47F,
         * i personaggi la loro classe (1024 + numero) se ha l'evento, tutto il resto la classe della sua shape.
         */
        fun eventClass(usecode: Usecode, id: Int, item: MapItem, family: Int, event: Int): Int = when {
            family == ShapeFamily.UNKEGG -> item.quality + 0x47F
            id in 1..255 && usecode.event(1024 + id, event) != null -> 1024 + id
            else -> item.shape
        }
    }
}
