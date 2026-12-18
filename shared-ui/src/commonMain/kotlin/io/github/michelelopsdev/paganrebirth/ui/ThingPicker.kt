package io.github.michelelopsdev.paganrebirth.ui

/**
 * La cosa scelta con i tasti "cosa prima" / "cosa dopo" (comandi moderni, docs/49; `pick_thing` e `windowpick.rs` di
 * PaganRebuild): nel mondo le cose a portata in giro intorno all'Avatar, in senso orario come stanno sullo schermo;
 * nelle finestre aperte le cose dei contenitori, una dopo l'altra.
 */
class ThingPicker {
    /** La cosa scelta, o null. */
    var picked: Int? = null
        private set

    /** È scelta in una finestra (non nel mondo). */
    var inWindow = false
        private set

    /** L'ultima scelta nel mondo: la cosa, il suo angolo e dove stava l'Avatar (per ripartire da lì). */
    private var last: Triple<Int, Float, Pair<Int, Int>>? = null

    /**
     * Un passo ([step] 1 o -1) fra le cose a portata [near] (la migliore prima), con [angle] il loro angolo intorno
     * all'Avatar (da 0 a 2 pi greco, da su in senso orario) e [stands] dove sta l'Avatar. La prima volta la migliore;
     * se l'Avatar non si è mosso dall'ultima scelta, di nuovo quella (o, sparita, la prossima nel giro).
     */
    fun pick(step: Int, near: List<Int>, angle: (Int) -> Float, stands: Pair<Int, Int>): Int? {
        inWindow = false
        if (near.isEmpty()) {
            picked = null
            return null
        }
        val ring = near.map { angle(it) to it }.sortedWith(compareBy({ it.first }, { it.second }))
        val now = picked?.let { p -> ring.indexOfFirst { it.second == p } }?.takeIf { it >= 0 }
        val l = last?.takeIf { it.third == stands }
        val chosen = when {
            now != null -> ring[(now + step).mod(ring.size)].second
            l != null && ring.any { it.second == l.first } -> l.first
            l != null && step < 0 -> (ring.lastOrNull { it.first < l.second } ?: ring.last()).second
            l != null -> (ring.firstOrNull { it.first > l.second } ?: ring.first()).second
            else -> near.first()
        }
        ring.firstOrNull { it.second == chosen }?.let { last = Triple(chosen, it.first, stands) }
        picked = chosen
        return chosen
    }

    /** Imposta la selezione da puntatore solo se l'oggetto è già stato validato come ammissibile. */
    internal fun selectPointer(id: Int, inWindow: Boolean) {
        picked = id
        this.inWindow = inWindow
    }


    /** Un passo fra le cose delle finestre aperte [items] (in ordine): dalla scelta di prima, o dalla prima. */
    fun pickInWindows(step: Int, items: List<Int>): Int? {
        if (items.isEmpty()) {
            if (inWindow) picked = null
            return null
        }
        val now = picked?.takeIf { inWindow }?.let { items.indexOf(it) }?.takeIf { it >= 0 }
        picked = if (now == null) (if (step < 0) items.last() else items.first()) else items[(now + step).mod(items.size)]
        inWindow = true
        return picked
    }

    /** La scelta resta solo se è ancora fra [candidates] (nel mondo: a portata; nelle finestre: ancora lì). */
    fun keep(candidates: Collection<Int>) {
        if (picked != null && picked !in candidates) picked = null
    }

    fun clear() {
        picked = null
        inWindow = false
    }
}
