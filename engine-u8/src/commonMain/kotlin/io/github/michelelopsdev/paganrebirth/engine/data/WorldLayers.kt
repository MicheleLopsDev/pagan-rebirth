// Porting di MapLayers di crates/u8data/src/lib.rs (la versione con il contenuto, che serve al mondo vivo).
package io.github.michelelopsdev.paganrebirth.engine.data

/**
 * Tutto quello che serve per costruire il mondo di una mappa: gli oggetti fissi (glob espansi) e mobili con il loro
 * contenuto, i personaggi, quello che i personaggi portano ([carried], dalla voce 0 di ITEMCACH.DAT) e gli oggetti
 * fissi senza glob ([plainFixed]: ciò che c'è in più nei fissi viene da un uovo di glob). [lastAnims] è l'ultima azione
 * di ogni personaggio come salvata (byte 5-6 di NPCDATA.DAT: gli script chiedono "questa persona" o "quella").
 */
class WorldLayers(
    val map: Int,
    val fixed: List<ItemWithContents>,
    val movable: List<ItemWithContents>,
    val actors: List<MapItem>,
    val carried: List<Contained> = emptyList(),
    val plainFixed: List<MapItem> = emptyList(),
    val lastAnims: Map<Int, Int> = emptyMap(),
)
