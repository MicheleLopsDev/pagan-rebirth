// I luoghi della mappa con guida (docs/54): da src/places.rs di PaganRebuild (scareglow23, GPL-3.0-or-later), nomi
// inglesi come lì e tradotti in italiano con i nomi della traduzione del gioco.
package io.github.michelelopsdev.paganrebirth.ui

/** Un luogo noto: sulla mappa [map] in ([x], [y]), col nome in italiano e in inglese. */
class GuidePlace(val map: Int, val x: Int, val y: Int, val it: String, val en: String) {
    fun name(italian: Boolean) = if (italian) it else en
}

object GuidePlaces {
    val PLACES = listOf(
        GuidePlace(3, 14527, 5887, "Molo", "Landing"),
        GuidePlace(3, 11732, 5844, "Pontile delle esecuzioni", "Execution pier"),
        GuidePlace(41, 14896, 2880, "Biblioteca", "Library"),
        GuidePlace(39, 15600, 12216, "Taverna", "Tavern"),
        GuidePlace(40, 13230, 7988, "Palazzo", "Palace"),
        GuidePlace(8, 3071, 1791, "Casa di Mythran", "Mythran's house"),
        GuidePlace(12, 10047, 15615, "Fortezza di Ossidiana", "Obsidian Fortress"),
        GuidePlace(6, 7839, 24831, "Cimitero", "Cemetery"),
        GuidePlace(5, 5040, 22784, "Porta nord", "North gate"),
        GuidePlace(50, 2948, 10612, "Catacombe superiori", "Upper catacombs"),
        GuidePlace(51, 28732, 4804, "Sala della lava", "Lava hall"),
        GuidePlace(54, 15694, 14786, "Tomba, ingresso", "Tomb, entrance"),
        GuidePlace(54, 10175, 2719, "Camera funeraria", "Burial chamber"),
        GuidePlace(62, 1695, 14655, "Tomba del sesto negromante", "Tomb of the sixth necromancer"),
        GuidePlace(49, 17631, 24735, "Grotte", "Caves"),
        GuidePlace(57, 30495, 28127, "Grotte", "Caves"),
        GuidePlace(21, 4342, 2138, "Necropoli", "Necropolis"),
        GuidePlace(31, 27850, 23350, "Catacombe inferiori", "Lower catacombs"),
        GuidePlace(31, 1768, 1776, "Lithos", "Lithos"),
        GuidePlace(37, 26776, 26912, "Plateau, ingresso della grotta", "Plateau, cave entrance"),
        GuidePlace(37, 10655, 17247, "Rocce sospese, Stratos", "Floating rocks, Stratos"),
        GuidePlace(63, 16127, 18879, "Muro nel nulla, dalla fattoria", "Wall in the void, from the farm"),
        GuidePlace(14, 15935, 2303, "Grotta di fuoco sotto la fortezza", "Fire cave below the fortress"),
        GuidePlace(12, 4095, 18687, "Grotta dei pilastri della fortezza", "Pillar cave of the fortress"),
        GuidePlace(16, 19999, 14367, "Hydros", "Hydros"),
        GuidePlace(28, 14980, 8108, "Grotta", "Cave"),
        GuidePlace(43, 16000, 16000, "Pentagramma nell'etere", "Pentagram in the ether"),
        GuidePlace(44, 27295, 30367, "Campo di lava", "Lava field"),
        GuidePlace(45, 21823, 14431, "Acque scure", "Dark water"),
        GuidePlace(46, 13951, 7455, "Altopiano roccioso", "Rock plateau"),
        GuidePlace(47, 25279, 13503, "Gola", "Gorge"),
    )

    /** I nomi delle mappe dove si arriva (italiano, inglese). */
    private val MAP_NAMES = mapOf(
        3 to ("Il porto" to "The docks"),
        4 to ("Scoglio del pescatore" to "Fisherman's Reef"),
        5 to ("Strada dell'est" to "East road"),
        6 to ("Cimitero" to "Cemetery"),
        7 to ("Fattoria e campi" to "Farm and fields"),
        8 to ("Casa di Mythran" to "Mythran's house"),
        12 to ("Fortezza di Ossidiana" to "Obsidian Fortress"),
        14 to ("Grotta di fuoco" to "Fire cave"),
        15 to ("Cripta" to "Vault"),
        16 to ("Lago Carthax" to "Carthax Lake"),
        21 to ("Necropoli" to "Necropolis"),
        24 to ("Grotte di lava" to "Lava caves"),
        25 to ("Grotte di lava" to "Lava caves"),
        26 to ("Grotte del lago Carthax" to "Carthax Lake caves"),
        28 to ("Grotte del lago Carthax" to "Carthax Lake caves"),
        31 to ("Catacombe inferiori" to "Lower catacombs"),
        37 to ("Isola di Argentrock" to "Argentrock Isle"),
        39 to ("Tenebrae, ovest" to "Tenebrae, west"),
        40 to ("Tenebrae, centro" to "Tenebrae, centre"),
        41 to ("Tenebrae, est" to "Tenebrae, east"),
        43 to ("Piano etereo" to "Ethereal plane"),
        44 to ("Campo di lava" to "Lava field"),
        45 to ("Acque scure" to "Dark water"),
        46 to ("Altopiano roccioso" to "Rock plateau"),
        47 to ("Gola" to "Gorge"),
        49 to ("Grotte" to "Caves"),
        50 to ("Catacombe superiori" to "Upper catacombs"),
        51 to ("Sala della lava" to "Lava hall"),
        54 to ("Tomba" to "Tomb"),
        57 to ("Grotte" to "Caves"),
        62 to ("Tomba del sesto negromante" to "Tomb of the sixth necromancer"),
        63 to ("Muro nel nulla" to "Wall in the void"),
    )

    /** Il nome della mappa [map], o "Mappa N" se non ne ha uno. */
    fun mapName(map: Int, italian: Boolean): String =
        MAP_NAMES[map]?.let { if (italian) it.first else it.second } ?: if (italian) "Mappa $map" else "Map $map"
}
