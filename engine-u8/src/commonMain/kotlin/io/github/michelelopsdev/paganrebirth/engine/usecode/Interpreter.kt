// Porting di crates/u8engine/src/usecode/vm/exec.rs.
package io.github.michelelopsdev.paganrebirth.engine.usecode

import io.github.michelelopsdev.paganrebirth.engine.data.GameText

/** Le istruzioni di un processo, finché aspetta, cede il turno o finisce. Gli errori sono [UsecodeException]. */
internal class Interpreter(private val vm: UsecodeVm) {

    /** Esegue: null se il processo si è fermato (aspetta o cede il turno), altrimenti il risultato con cui finisce. */
    fun exec(pid: Int, st: UsecodeStack): Int? {
        repeat(UsecodeVm.SLICE) {
            val code = vm.usecode.classBytes(st.classId) ?: fail("no class 0x${st.classId.toString(16)}")
            val p = st.ip
            if (p !in code.indices) fail("ip out of range")
            val op = code[p].toInt() and 0xFF
            val n = Opcodes.operandLength(code, p) ?: fail("bad opcode 0x${op.toString(16)}")
            val a = code.copyOfRange(p + 1, p + 1 + n)
            st.ip = p + 1 + n
            val outcome = step(pid, st, op, a)
            if (outcome != CONTINUE) return if (outcome == SUSPEND) null else outcome.toInt()
        }
        return null // ha girato a lungo: continua al prossimo tick
    }

    /** Un'istruzione. [CONTINUE] per andare avanti, [SUSPEND] per fermarsi, altrimenti il risultato con cui il processo finisce. */
    private fun step(pid: Int, st: UsecodeStack, op: Int, a: ByteArray): Long {
        fun u8(k: Int) = a[k].toInt() and 0xFF
        fun sb(k: Int) = a[k].toInt() // con segno
        fun w16(k: Int) = le16(a, k)
        val heap = vm.heap
        when (op) {
            // pop nelle variabili locali
            0x00 -> {
                val v = st.pop2()
                st.write(st.bpAt(sb(0)), byteArrayOf(v.toByte()))
            }
            0x01 -> st.write(st.bpAt(sb(0)), bytes16(st.pop2()))
            0x02 -> st.write(st.bpAt(sb(0)), bytes32(st.pop4()))
            0x03 -> st.write(st.bpAt(sb(0)), st.pop(u8(1)))
            0x08 -> vm.me(pid).result = st.pop4()
            0x09 -> {
                val index = st.pop2() - 1
                var v = st.pop(u8(1))
                val list = st.read2(st.bpAt(sb(0)))
                if (u8(2) != 0) v = bytes16(heap.dupString(le16(v)))
                heap.setElem(list, index, v)
            }
            // push
            0x0A -> st.push2(sb(0))
            0x0B -> st.push(a.copyOfRange(0, 2))
            0x0C -> st.push(a.copyOfRange(0, 4))
            0x0D -> {
                val text = GameText.decode(a, 2, a.size - 1)
                // (La traduzione, se c'è, per la classe e la posizione dell'istruzione: docs/26.)
                val shown = vm.translator?.show(st.classId, st.ip - 1 - a.size, text.trimEnd('\u0000'))
                st.push2(heap.newString(text, shown))
            }
            0x0E -> {
                val elem = u8(0)
                val count = u8(1)
                val raw = st.pop(elem * count)
                // Il primo elemento è stato messo per primo, quindi sta più in fondo (indirizzo più alto).
                val data = ByteArray(raw.size)
                for (k in 0 until count) raw.copyInto(data, (count - 1 - k) * elem, k * elem, (k + 1) * elem)
                st.push2(heap.newList(elem, data))
            }
            // chiamate
            0x0F -> {
                val number = w16(1)
                val args = st.read(st.sp, u8(0))
                val r = vm.intrinsic(pid, st, number, args)
                vm.me(pid).temp = r
                if (number == 0xD0 && st.classId == ANCIENT_ONES) {
                    // La correzione di ScummVM: il flag "iniziata" degli Antichi (bit globale 0) arriva tardi e due uova
                    // farebbero partire la scena due volte; si mette insieme alla stasi.
                    vm.globals.setBits(0, 1, 1)
                }
                if (vm.me(pid).waitFor != null) return SUSPEND // la funzione nativa ci ha fatto aspettare
            }
            0x11 -> st.call(w16(0), w16(2) + Usecode.BASE)
            0x12 -> vm.me(pid).temp = st.pop2()
            0x13 -> vm.me(pid).temp = st.pop4()
            // aritmetica e confronti a 16 bit (x = cima della pila)
            0x14, 0x1C, 0x1E, 0x20, 0x22, 0x24, 0x28, 0x2A, 0x2C, 0x2E, 0x32, 0x34, 0x36, 0x39, 0x3A, 0x3C, 0x3D -> {
                val x = st.pop2().toShort().toInt()
                val y = st.pop2().toShort().toInt()
                val r = when (op) {
                    0x14 -> y + x
                    0x1C -> y - x
                    0x1E -> y * x
                    0x20 -> if (x == 0) 0 else y / x
                    0x22 -> if (x == 0) 0 else y % x
                    0x24 -> bool(y == x)
                    0x28 -> bool(y < x)
                    0x2A -> bool(y <= x)
                    0x2C -> bool(y > x)
                    0x2E -> bool(y >= x)
                    0x32 -> bool(y != 0 && x != 0)
                    0x34 -> bool(y != 0 || x != 0)
                    0x36 -> bool(y != x)
                    0x39 -> y and x
                    0x3A -> y or x
                    // In U8 gli spostamenti hanno gli operandi al contrario (il valore in cima, il conteggio sotto;
                    // ScummVM), e quello a destra tiene il segno.
                    0x3C -> x shl y.coerceIn(0, 15)
                    else -> x shr y.coerceIn(0, 15)
                }
                st.push2(r)
            }
            // a 32 bit: l'aritmetica resta a 32 bit, i confronti mettono un booleano a 16 bit
            0x15, 0x1D, 0x1F, 0x21, 0x23, 0x25, 0x29, 0x2B, 0x2D, 0x2F, 0x33, 0x35, 0x37 -> {
                val x = st.pop4()
                val y = st.pop4()
                val badDivision = x == 0 || (y == Int.MIN_VALUE && x == -1)
                val r = when (op) {
                    0x15 -> y + x
                    0x1D -> y - x
                    0x1F -> y * x
                    0x21 -> if (badDivision) 0 else y / x
                    0x23 -> if (badDivision) 0 else y % x
                    0x25 -> bool(y == x)
                    0x29 -> bool(y < x)
                    0x2B -> bool(y <= x)
                    0x2D -> bool(y > x)
                    0x2F -> bool(y >= x)
                    0x33 -> bool(y != 0 && x != 0)
                    0x35 -> bool(y != 0 || x != 0)
                    else -> bool(y != x)
                }
                if (op in WIDE_RESULT) st.push4(r) else st.push2(r)
            }
            0x30 -> st.push2(bool(st.pop2() == 0))
            0x31 -> st.push2(bool(st.pop4() == 0))
            0x3B -> st.push2(st.pop2().inv())
            // stringhe e liste
            0x16 -> {
                val x = st.pop2()
                val y = st.pop2()
                heap.concat(y, x)
                st.push2(y)
            }
            0x17, 0x19 -> {
                val x = st.pop2()
                val y = st.pop2()
                heap.append(y, x, strings = op == 0x19)
                st.push2(y)
            }
            0x1A, 0x1B -> {
                val x = st.pop2()
                val y = st.pop2()
                heap.removeAll(y, x, strings = op == 0x1A)
                st.push2(y)
            }
            0x26 -> {
                val x = st.pop2()
                val y = st.pop2()
                st.push2(bool(heap.stringsEqual(x, y)))
            }
            0x38 -> {
                val list = st.pop2()
                val elem = st.pop(u8(0))
                st.push2(bool(heap.contains(list, elem, strings = u8(1) != 0)))
            }
            0x41 -> st.push2(heap.dupString(st.read2(st.bpAt(sb(0)))))
            0x42, 0x43 -> st.push2(heap.dupList(st.read2(st.bpAt(sb(0))), strings = op == 0x43))
            0x44 -> {
                val index = st.pop2() - 1
                val list = st.pop2()
                val v = heap.elem(list, index) ?: ByteArray(u8(0))
                if (u8(1) != 0) st.push2(heap.dupString(le16(v))) else st.push(v)
            }
            0x62 -> heap.freeString(st.read2(st.bpAt(sb(0))))
            0x63, 0x64 -> heap.freeList(st.read2(st.bpAt(sb(0))), strings = op == 0x63)
            0x65 -> heap.freeString(st.read2(st.sp + u8(0)))
            0x66, 0x67 -> heap.freeList(st.read2(st.sp + u8(0)), strings = op == 0x67)
            0x6C -> {
                val at = st.bpAt(sb(0))
                val id = st.read2(at)
                val copy = when (u8(1)) {
                    1 -> heap.dupString(id)
                    2 -> heap.dupList(id, strings = true)
                    else -> heap.dupList(id, strings = false)
                }
                st.write(at, bytes16(copy))
            }
            // variabili locali e puntatori
            0x3E -> st.push2(st.read(st.bpAt(sb(0)), 1)[0].toInt()) // (con il segno)
            0x3F -> st.push(st.read(st.bpAt(sb(0)), 2))
            0x40 -> st.push(st.read(st.bpAt(sb(0)), 4))
            0x45 -> st.push(st.read(st.bpAt(sb(0)), u8(1)))
            0x4B -> st.push4((pid shl 16) or st.bpAt(sb(0)))
            0x4C -> {
                val pointer = st.pop4()
                st.push(vm.readPointer(pid, st, pointer, u8(0)))
            }
            0x4D -> {
                val pointer = st.pop4()
                val v = st.pop(u8(0))
                vm.writePointer(pid, st, pointer, v)
            }
            0x4E -> st.push2(vm.globals.bits(w16(0), u8(2)))
            0x4F -> vm.globals.setBits(w16(0), u8(2), st.pop2())
            0x69 -> st.push4((UsecodeVm.SEG_STRING shl 16) or st.read2(st.bpAt(sb(0))))
            0x6B -> st.push4((UsecodeVm.SEG_STRING shl 16) or st.pop2())
            0x6E -> st.dropN(-sb(0))
            0x6F -> st.push4((pid shl 16) or (st.sp - sb(0)))
            // controllo del flusso
            0x50 -> if (st.ret()) return vm.me(pid).result.toLong()
            // I salti relativi girano su 16 bit: lo `use` di ORLOK (oltre 32K) arriva alla fine andando all'indietro.
            0x51 -> if (st.pop2() == 0) st.ip = (st.ip + w16(0)) and 0xFFFF
            0x52 -> st.ip = (st.ip + w16(0)) and 0xFFFF
            0x53 -> return SUSPEND
            0x54 -> {
                // "implies": chi aspetta dorme finché l'altro finisce; il numero dell'altro resta sulla pila (ScummVM).
                val target = st.pop2()
                val waiter = st.pop2()
                st.push2(target)
                // (Già finito, perché i processi nuovi girano subito: lascia il suo risultato.)
                val t = vm.find(target)
                val w = vm.find(waiter)?.takeIf { waiter != target }
                if (w != null && t != null) {
                    if (!t.done) w.waitFor = target else w.result = t.result
                }
            }
            0x57 -> {
                val nargs = u8(0)
                val thisSize = u8(1)
                val classId = w16(2)
                val offset = w16(4) + Usecode.BASE
                val thisPointer = st.pop4()
                val args = st.read(st.sp, nargs)
                // Il processo nuovo prende subito una copia di `this` (può puntare nella nostra pila).
                val thisValue = vm.readPointer(pid, st, thisPointer, thisSize)
                val child = vm.spawn(classId, offset, thisValue, args)
                vm.me(pid).temp = child
                vm.runNow(child)
            }
            0x58 -> {
                // Spawn inline: il resto della funzione gira come processo nuovo su una copia del nostro frame.
                val classId = w16(0)
                val offset = w16(2)
                val delta = w16(4)
                val copy = st.copy().also {
                    it.classId = classId
                    it.ip = offset + delta + Usecode.BASE
                }
                copy.write(st.bp + 2, bytes16(0xFFFF))
                copy.write(st.bp + 4, bytes16(0xFFFF))
                // `this` (il puntatore a bp+6, dove il nostro spawn lo ha messo, sopra il frame) punta nella copia:
                // si legge anche dopo che noi siamo finiti.
                val child = if (vm.atCapacity()) 0 else vm.newPid()
                val self = le32(copy.read(st.bp + 6, 4))
                if (self ushr 16 == pid && (self and 0xFFFF) > st.bp + 6) {
                    copy.write(st.bp + 6, bytes32((child shl 16) or (self and 0xFFFF)))
                }
                val item = vm.me(pid).item
                val np = if (child == 0) 0 else vm.addProcess(child, Body.Script(copy), item, 0)
                st.push2(np) // (il codice poi lo fa aspettare: `spawn delay; implies`)
                vm.runNow(np)
            }
            0x59 -> st.push2(pid)
            0x5A -> st.alloc((u8(0) + 1) and 1.inv()) // (allineato a 16 bit)
            0x5B -> Unit // numero di riga del sorgente
            0x5D -> st.push2(vm.me(pid).temp and 0xFF)
            0x5E -> st.push2(vm.me(pid).temp)
            0x5F -> st.push4(vm.me(pid).temp)
            0x60 -> st.push4(st.pop2().toShort().toInt())
            0x61 -> st.push2(st.pop4())
            0x6D -> st.push4(vm.me(pid).result)
            // ricerche e cicli
            0x70 -> {
                val variable = sb(0)
                val scriptSize = u8(1)
                val type = u8(2)
                val pa = st.pop2()
                val pb = st.pop2()
                val script = st.read(st.sp, scriptSize)
                val found = ItemSearch.candidates(vm.host, type, pa, pb)
                    .filter { o -> vm.host.item(o)?.let { ItemSearch.matches(script, it, vm.host) } == true }
                val data = ByteArray(found.size * 2)
                found.forEachIndexed { k, o -> bytes16(o).copyInto(data, k * 2) }
                val list = heap.newList(2, data)
                vm.loopScripts[list] = script
                // Al posto di script e parametri, il frame di dimensione fissa della ricerca; il nostro stato sta nei
                // primi byte: variabile del risultato, prossimo indice, lista.
                st.dropN(scriptSize)
                st.alloc(ItemSearch.frameSize(type))
                st.write(st.sp, bytes16(variable))
                st.write(st.sp + 4, bytes16(list))
                loopNext(st)
            }
            0x73 -> loopNext(st)
            0x74 -> st.push(byteArrayOf(a[0]))
            0x75, 0x76 -> {
                val variable = sb(0)
                val elem = u8(1)
                val jump = w16(2).toShort().toInt()
                val index = st.read2(st.sp).let { if (it == 0xFFFF) 0 else it + 1 }
                val list = st.read2(st.sp + 2)
                val v = heap.elem(list, index)
                if (v != null) {
                    st.write(st.sp, bytes16(index))
                    st.write(st.bpAt(variable), v.copyOfRange(0, minOf(elem, v.size)))
                } else {
                    heap.freeList(list, strings = op == 0x76)
                    st.dropN(4)
                    st.ip += jump
                }
            }
            // dati del processo
            0x77 -> {
                val item = st.pop2()
                val type = st.pop2()
                vm.me(pid).let {
                    it.item = item
                    it.type = type
                }
            }
            0x78 -> {
                // Esclusivo: se un altro processo ha già questo (oggetto, tipo), questo si ritira.
                val me = vm.me(pid)
                if (vm.countProcesses(me.item, me.type) > 1) return 0L
            }
            0x79, 0x7A -> return vm.me(pid).result.toLong()
            else -> fail("unhandled opcode 0x${op.toString(16)}")
        }
        return CONTINUE
    }

    /** Un passo di una ricerca `loop`: la variabile diventa il prossimo oggetto valido e si mette 1, oppure 0 alla fine. */
    private fun loopNext(st: UsecodeStack) {
        val variable = st.read2(st.sp).toShort().toInt()
        var index = st.read2(st.sp + 2)
        val list = st.read2(st.sp + 4)
        val items = vm.heap.list(list)?.handles().orEmpty()
        // L'originale cerca mentre va avanti: quello che non c'è più, o non va più bene, si salta.
        val script = vm.loopScripts[list]
        fun fits(o: Int) = vm.host.item(o)?.let { script == null || ItemSearch.matches(script, it, vm.host) } == true
        while (index < items.size && !fits(items[index])) index++
        if (index < items.size) {
            st.write(st.bpAt(variable), bytes16(items[index]))
            st.write(st.sp + 2, bytes16(index + 1))
            st.push2(1)
        } else {
            // Finito: la variabile resta 0 ("trovato niente"), come nell'originale (ScummVM lascia l'ultimo oggetto visto).
            st.write(st.bpAt(variable), bytes16(0))
            vm.heap.freeList(list, strings = false)
            vm.loopScripts.remove(list)
            st.write(st.sp + 4, bytes16(0))
            st.push2(0)
        }
    }

    private fun fail(message: String): Nothing = throw UsecodeException(message)

    private fun bool(b: Boolean) = if (b) 1 else 0

    private companion object {
        /** ANCTONES, la cui scena può partire da due uova insieme. */
        const val ANCIENT_ONES = 0x48B

        // Fuori dall'intervallo degli Int: non si confondono con un risultato.
        const val CONTINUE = Long.MIN_VALUE
        const val SUSPEND = Long.MIN_VALUE + 1

        val WIDE_RESULT = setOf(0x15, 0x1D, 0x1F, 0x21, 0x23, 0x33, 0x35)
    }
}
