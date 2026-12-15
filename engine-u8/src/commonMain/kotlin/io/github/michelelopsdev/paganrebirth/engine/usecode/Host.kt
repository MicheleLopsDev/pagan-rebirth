// Porting della parte di crates/u8engine/src/usecode/host.rs che serve alla macchina degli script.
package io.github.michelelopsdev.paganrebirth.engine.usecode

import io.github.michelelopsdev.paganrebirth.engine.data.MapItem

/**
 * Quello che gli script vedono del gioco. La macchina tocca il mondo solo da qui, così si prova con un
 * mondo finto e il mondo può cambiare senza toccare l'interprete. Gli oggetti si chiamano con il loro numero
 * (i personaggi da 1 a 255). Questa è la parte che serve alla macchina; quella che serve alle funzioni
 * native arriva con il passo 2.3.
 */
interface Host {
    fun item(id: Int): MapItem?

    /** Gli 8 byte grezzi di TYPEFLAG.DAT per la shape. */
    fun typeflag(shape: Int): ByteArray

    /** Il contenitore che tiene l'oggetto (o il personaggio che lo porta). */
    fun container(id: Int): Int? = null

    /** Gli oggetti dentro un contenitore (o addosso a un personaggio). */
    fun contents(container: Int): List<Int> = emptyList()

    /** La ricerca per zona di `loop`: oggetti entro [range] da (x, y), con [recurse] anche quello che hanno dentro. */
    fun searchArea(x: Int, y: Int, range: Int, recurse: Boolean): List<Int> = emptyList()

    /** La ricerca per superficie di `loop`: quello che sta sopra [id] ([above]) o lo regge ([below]). */
    fun searchSurface(id: Int, above: Boolean, below: Boolean): List<Int> = emptyList()
}
