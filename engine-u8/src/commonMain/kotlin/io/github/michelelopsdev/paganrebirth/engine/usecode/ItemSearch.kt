// Porting di crates/u8engine/src/usecode/search.rs.
package io.github.michelelopsdev.paganrebirth.engine.usecode

import io.github.michelelopsdev.paganrebirth.engine.data.MapItem

/** Le ricerche di `loop`: gli oggetti candidati per tipo di ricerca, filtrati da un piccolo script in notazione polacca inversa. */
object ItemSearch {
    /** I byte che l'originale riserva sulla pila per lo stato di ogni tipo di ricerca (gli script poi li tolgono da soli). */
    fun frameSize(type: Int): Int = when (type) {
        4 -> 40
        5 -> 42
        6 -> 61
        else -> 52
    }

    /**
     * Gli oggetti che una ricerca di tipo [type] considera, nell'ordine in cui li incontra (UCMachine 0x70 di ScummVM):
     * 2 e 3 una zona di raggio [b] intorno all'oggetto [a] (dove sta il suo contenitore più esterno), 3 anche con quello
     * che c'è dentro; 4 il contenuto del contenitore [b] (5 fino in fondo); 6 quello che sta sopra [a] (se non è 0xFFFF)
     * e sotto [b] (se non è 0xFFFF; allora l'oggetto è [b]).
     */
    fun candidates(host: Host, type: Int, a: Int, b: Int): List<Int> = when (type) {
        2, 3 -> {
            var root = a
            for (i in 0 until 32) root = host.container(root) ?: break
            host.item(root)?.let { host.searchArea(it.x, it.y, b, type == 3) }.orEmpty()
        }
        4 -> host.contents(b)
        5 -> buildList {
            fun all(c: Int) {
                for (k in host.contents(c)) {
                    add(k)
                    all(k)
                }
            }
            all(b)
        }
        6 -> {
            val above = a != 0xFFFF
            val below = b != 0xFFFF
            host.searchSurface(if (below) b else a, above, below)
        }
        else -> emptyList()
    }

    /**
     * Applica uno script di ricerca a un oggetto (Item::checkLoopScript di ScummVM). Simboli: i byte 0 e 1 falso e vero,
     * `%` un intero a 16 bit con segno, i campi dell'oggetto (`#` numero del personaggio, `?` flag, `*` qualità,
     * `:` famiglia, `@` shape, `` ` `` fotogramma), da `A` a `Z` "la shape è uno dei prossimi 1-26 interi", da `a` a `z`
     * lo stesso per il fotogramma, `!` non, `& + = > < ] [` operazioni a due, `$` fine.
     */
    fun matches(script: ByteArray, item: MapItem, host: Host): Boolean {
        val family = (host.typeflag(item.shape).getOrElse(1) { 0 }.toInt() and 0xFF) shr 4
        fun lit(k: Int): Int = le16(script, k).toShort().toInt()
        val stack = ArrayDeque<Int>()
        fun pop() = stack.removeLastOrNull() ?: 0
        var i = 0
        while (i < script.size) {
            val t = script[i].toInt() and 0xFF
            i++
            val c = t.toChar()
            val v: Int = when {
                c == '$' -> break
                t == 0 || t == 1 -> t
                c == '%' -> lit(i).also { i += 2 }
                c == '#' -> item.npc
                c == '?' -> item.flags
                c == '*' -> item.quality
                c == ':' -> family
                c == '@' -> item.shape
                c == '`' -> item.frame
                c in 'A'..'Z' || c in 'a'..'z' -> {
                    val upper = c in 'A'..'Z'
                    val n = if (upper) t - '@'.code else t - '`'.code
                    val field = if (upper) item.shape else item.frame
                    val hit = (0 until n).any { k -> (lit(i + 2 * k) and 0xFFFF) == field }
                    i += 2 * n
                    if (hit) 1 else 0
                }
                c == '!' -> if (pop() == 0) 1 else 0
                c in "&+=><][" -> {
                    val y = pop()
                    val x = pop()
                    val r = when (c) {
                        '&' -> x != 0 && y != 0
                        '+' -> x != 0 || y != 0
                        '=' -> x == y
                        '>' -> x > y
                        '<' -> x < y
                        ']' -> x >= y
                        else -> x <= y
                    }
                    if (r) 1 else 0
                }
                else -> continue // simbolo sconosciuto: ScummVM avvisa e lo salta
            }
            stack.addLast(v)
        }
        return stack.lastOrNull()?.let { it != 0 } ?: true
    }
}
