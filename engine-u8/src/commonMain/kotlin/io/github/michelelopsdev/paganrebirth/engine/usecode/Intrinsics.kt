// Porting di call di crates/u8engine/src/usecode/intrinsics/mod.rs (solo l'interfaccia: le funzioni arrivano con il passo 2.3).
package io.github.michelelopsdev.paganrebirth.engine.usecode

/** Una chiamata a una funzione nativa (istruzione `calli`): chi chiama, con quale pila, quale numero e quali argomenti. */
class IntrinsicCall(
    val vm: UsecodeVm,
    val pid: Int,
    val stack: UsecodeStack,
    val number: Int,
    /** Gli argomenti così come stanno in cima alla pila (il primo byte è quello in cima). */
    val args: ByteArray,
)

/**
 * Le funzioni native che gli script chiamano. Restituiscono il valore della chiamata, o null se la funzione non c'è:
 * allora la macchina usa 0 e la conta in [UsecodeVm.missing], come il fork.
 */
fun interface Intrinsics {
    fun call(call: IntrinsicCall): Int?

    companion object {
        /** Nessuna funzione nativa: ogni chiamata vale 0 (serve per provare la macchina da sola). */
        val NONE = Intrinsics { null }
    }
}
