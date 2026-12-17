package io.github.michelelopsdev.paganrebirth.engine.usecode

/**
 * Il testo da mostrare al posto di un testo inglese degli script (docs/26, fase 3): quello scritto nella classe
 * [classId] alla posizione [at] (l'istruzione che lo mette sulla pila). Null: nessuna traduzione, si mostra l'inglese.
 */
fun interface Translator {
    fun show(classId: Int, at: Int, english: String): String?
}
