// Porting di crates/u8engine/src/usecode/intrinsics/ui.rs e egg.rs.
package io.github.michelelopsdev.paganrebirth.engine.usecode

import io.github.michelelopsdev.paganrebirth.engine.data.GameText

/**
 * Le funzioni native che mostrano qualcosa al giocatore. Ognuna mette in coda un [UiEvent] e restituisce un processo
 * che l'interfaccia finisce quando il giocatore ha finito, così lo script può aspettarlo.
 */
object UiIntrinsics {
    private fun show(c: IntrinsicCall, event: (Int) -> UiEvent): Int {
        val pid = c.vm.spawnNative(c.thisId())
        c.vm.events.addLast(event(pid))
        return pid
    }

    /** bark(text): una frase sopra la cosa. */
    fun bark(c: IntrinsicCall): Int {
        val item = c.thisId()
        val text = c.string(c.arg2(4))
        val shown = c.vm.heap.shownString(c.arg2(4))
        return show(c) { UiEvent.Bark(it, item, text, shown) }
    }

    /** ask(options): un menu di risposte; la risposta è la stringa scelta. */
    fun ask(c: IntrinsicCall): Int {
        val item = c.thisId()
        val options = c.vm.heap.stringList(c.arg2(4))
        val shown = c.vm.heap.shownList(c.arg2(4))
        return show(c) { UiEvent.Ask(it, item, options, shown) }
    }

    /** getSliderInput(min, max, step): il giocatore sceglie un numero; lo script si ferma qui e lo riceve come valore della chiamata. */
    fun slider(c: IntrinsicCall): Int {
        val pid = c.vm.spawnNative(0)
        c.vm.events.addLast(UiEvent.Slider(pid, c.argS(4), c.argS(6), c.argS(8)))
        c.vm.waitOn(c.pid, pid)
        c.vm.wakeWithValue(c.pid)
        return c.arg2(4)
    }

    private fun read(c: IntrinsicCall, kind: ReadKind, gump: Int, text: String, shown: String = text): Int {
        val item = c.thisId()
        return show(c) { UiEvent.Read(it, kind, item, gump, text, shown) }
    }

    /**
     * Book::read(text). L'incantesimo della Resurrezione del Grimorio (qualità 0x66) in alcune versioni mostra il testo
     * di un altro libro (il suo script controlla 0x66 due volte); come ScummVM (bug #12503) ha il suo.
     */
    fun readBook(c: IntrinsicCall): Int {
        var text = c.string(c.arg2(4))
        var shown = c.vm.heap.shownString(c.arg2(4))
        if (c.item()?.let { it.shape == 0x120 && it.quality == 0x66 } == true) {
            usecodeText(c, "The Spell of Resurrection~".encodeToByteArray())?.let { (t, s) ->
                text = t
                shown = s
            }
        }
        return read(c, ReadKind.BOOK, 0, text, shown)
    }

    fun readScroll(c: IntrinsicCall) = read(c, ReadKind.SCROLL, 0, c.string(c.arg2(4)), c.vm.heap.shownString(c.arg2(4)))

    /** Grave::read(gump, text) e Plaque::read(gump, text). */
    fun readGrave(c: IntrinsicCall) = read(c, ReadKind.GRAVE, c.arg2(4), c.string(c.arg2(6)), c.vm.heap.shownString(c.arg2(6)))
    fun readPlaque(c: IntrinsicCall) = read(c, ReadKind.PLAQUE, c.arg2(4), c.string(c.arg2(6)), c.vm.heap.shownString(c.arg2(6)))

    /** La stringa costante dello script che comincia con [start], e il suo testo da mostrare. */
    private fun usecodeText(c: IntrinsicCall, start: ByteArray): Pair<String, String>? {
        for (k in 0 until c.usecode.classCount) {
            val d = c.usecode.classBytes(k) ?: continue
            val at = (0..d.size - start.size).firstOrNull { i -> start.indices.all { d[i + it] == start[it] } } ?: continue
            val end = (at until d.size).firstOrNull { d[it].toInt() == 0 } ?: continue
            val text = GameText.decode(d, at, end)
            // (Il testo comincia dopo l'istruzione che lo mette sulla pila: un byte e la lunghezza.)
            return text to (c.vm.translator?.show(k, at - 3, text) ?: text)
        }
        return null
    }
}

/** Le funzioni native `Egg::`. Le uova tengono il raggio nel byte npc del record (x shl 4 or y, in celle da 32) e il numero nel byte della mappa. */
object EggIntrinsics {
    fun xRange(c: IntrinsicCall) = c.item()?.let { it.npcnum shr 4 } ?: 0
    fun yRange(c: IntrinsicCall) = c.item()?.let { it.npcnum and 0xF } ?: 0

    fun setXRange(c: IntrinsicCall): Int {
        val r = c.arg2(4) and 0xF
        c.update { it.copy(npcnum = (it.npcnum and 0x0F) or (r shl 4)) }
        return 0
    }

    fun setYRange(c: IntrinsicCall): Int {
        val r = c.arg2(4) and 0xF
        c.update { it.copy(npcnum = (it.npcnum and 0xF0) or r) }
        return 0
    }

    fun id(c: IntrinsicCall) = c.item()?.mapnum ?: 0

    fun setId(c: IntrinsicCall): Int {
        val v = c.arg2(4) and 0xFF
        c.update { it.copy(mapnum = v) }
        return 0
    }

    /** hatch: compare il mostro dell'uovo (se c'è posto). Gli script non usano la risposta. */
    fun monsterHatch(c: IntrinsicCall): Int {
        c.item()?.let { c.vm.requests += Request.Hatch(it) }
        return 0
    }

    /** Uova dei mostri: i 3 bit bassi del byte della mappa sono l'attività del mostro, il resto un numero. */
    fun monsterId(c: IntrinsicCall) = c.item()?.let { it.mapnum shr 3 } ?: 0
}
