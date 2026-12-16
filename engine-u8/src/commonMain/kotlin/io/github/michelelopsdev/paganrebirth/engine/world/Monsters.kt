// Porting di crates/u8engine/src/monsters.rs (MONDATA.C dell'originale) e delle costanti dmg di combat.rs.
package io.github.michelelopsdev.paganrebirth.engine.world

/**
 * Com'è in combattimento un tipo di creatura (e certi tipi di persone), per shape: vita e destrezza di quelle nuove,
 * quanto colpisce e con che tipo di danno, l'armatura e contro cosa è protetta, da che parte sta (le parti nel nibble basso, i nemici in quello alto, come il byte di
 * NPCDATA), se si rialza dopo morta, se cambia forma, in cosa esplode, se si agita mentre combatte.
 */
data class Monster(
    val name: String,
    val shape: Int,
    val hp: Pair<Int, Int>,
    val dex: Pair<Int, Int>,
    val damage: Pair<Int, Int>,
    val armour: Int,
    val alignment: Int,
    /** Il tipo di danno dei suoi colpi ([Dmg]). */
    val damageType: Int,
    /** I tipi di danno contro cui è protetta ([Dmg]). */
    val defence: Int,
    val resurrects: Boolean,
    val shifter: Boolean,
    val burstsInto: Int?,
    val fidgets: Boolean,
) {
    /** Quanto è ricca quando muore (il primo byte del record, che è anche la sua vita minima). */
    val wealth: Int get() = hp.first
}

/** I tipi di danno (e di difesa), come li chiamano la tabella delle armi di U8.EXE e ScummVM. */
object Dmg {
    const val NORMAL = 0x01
    const val BLADE = 0x02
    const val BLUNT = 0x04

    /** Dimezza l'armatura (Flame Sting; lo scudo magico protegge). */
    const val FIRE = 0x08

    /** Danno doppio ai non morti (che si difendono con questa flag). */
    const val UNDEAD = 0x10

    /** Chi si difende con questa flag è ferito solo dalla magia. */
    const val MAGIC = 0x20

    /** Un colpo su dieci uccide (Slayer). */
    const val SLAYER = 0x40

    /** Non guarda l'armatura e non manca mai; chi se ne difende dimezza i colpi contundenti. */
    const val PIERCE = 0x80

    /** Una caduta. */
    const val FALLING = 0x100

    /** Un tipo oltre gli otto della tabella delle armi (quello del fantasma): portato, non usato. */
    const val EXTRA = 0x200
}

object Monsters {
    /** Il fantasma e il teschio che si stacca e manda contro l'Avatar (ANIMCALL.C). */
    const val GHOST = 411
    const val SKULL = 413

    /** I record dell'originale, nel suo ordine. */
    val ALL: List<Monster> = listOf(
        Monster("ghoul", 142, 35 to 50, 14 to 16, 6 to 12, 15, 0x68, damageType = Dmg.NORMAL, defence = Dmg.UNDEAD or Dmg.SLAYER, resurrects = false, shifter = false, burstsInto = null, fidgets = true),
        Monster("ghost", 411, 80 to 95, 15 to 21, 0 to 0, 16, 0x68, damageType = Dmg.NORMAL or Dmg.EXTRA, defence = Dmg.UNDEAD or Dmg.MAGIC or Dmg.SLAYER, resurrects = false, shifter = false, burstsInto = null, fidgets = true),
        Monster("skeleton", 119, 35 to 45, 15 to 20, 7 to 13, 17, 0x68, damageType = Dmg.BLADE, defence = Dmg.UNDEAD or Dmg.SLAYER, resurrects = true, shifter = false, burstsInto = null, fidgets = true),
        Monster("torax", 120, 40 to 55, 8 to 12, 7 to 14, 28, 0x24, damageType = Dmg.NORMAL, defence = Dmg.BLADE or Dmg.PIERCE, resurrects = false, shifter = false, burstsInto = null, fidgets = true),
        Monster("troll", 83, 150 to 225, 7 to 10, 10 to 28, 18, 0xE8, damageType = Dmg.BLUNT, defence = Dmg.PIERCE, resurrects = false, shifter = false, burstsInto = null, fidgets = true),
        Monster("demon", 96, 80 to 100, 14 to 21, 12 to 18, 19, 0xA4, damageType = Dmg.NORMAL or Dmg.FIRE or Dmg.MAGIC, defence = Dmg.FIRE or Dmg.PIERCE, resurrects = false, shifter = false, burstsInto = null, fidgets = true),
        Monster("golem", 214, 150 to 175, 7 to 8, 15 to 25, 18, 0x24, damageType = Dmg.BLUNT, defence = Dmg.BLADE or Dmg.FIRE or Dmg.PIERCE, resurrects = false, shifter = false, burstsInto = null, fidgets = true),
        Monster("seeker", 509, 75 to 100, 17 to 25, 12 to 16, 14, 0x68, damageType = Dmg.NORMAL, defence = 0, resurrects = false, shifter = false, burstsInto = 458, fidgets = true),
        Monster("fireskull", 413, 2 to 5, 12 to 15, 1 to 3, 0, 0xA4, damageType = Dmg.NORMAL or Dmg.PIERCE, defence = Dmg.UNDEAD, resurrects = false, shifter = false, burstsInto = null, fidgets = false),
        Monster("changeling", 357, 30 to 45, 12 to 16, 7 to 10, 11, 0x24, damageType = Dmg.NORMAL, defence = 0, resurrects = false, shifter = true, burstsInto = null, fidgets = true),
        Monster("guard", 574, 35 to 65, 15 to 25, 8 to 15, 25, 0xE1, damageType = Dmg.BLADE, defence = 0, resurrects = false, shifter = false, burstsInto = null, fidgets = false),
        Monster("smallspider", 807, 2 to 6, 8 to 12, 1 to 1, 0, 0x24, damageType = Dmg.BLADE, defence = 0, resurrects = false, shifter = false, burstsInto = null, fidgets = true),
        Monster("smalllizard", 806, 2 to 7, 8 to 12, 1 to 2, 0, 0x24, damageType = Dmg.BLADE, defence = 0, resurrects = false, shifter = false, burstsInto = null, fidgets = true),
        Monster("peasant1", 707, 10 to 20, 10 to 15, 2 to 5, 10, 0x21, damageType = Dmg.NORMAL, defence = 0, resurrects = false, shifter = false, burstsInto = null, fidgets = false),
        Monster("kith", 76, 85 to 105, 14 to 18, 12 to 16, 17, 0x28, damageType = Dmg.BLUNT, defence = Dmg.PIERCE, resurrects = false, shifter = false, burstsInto = null, fidgets = true),
        Monster("unused861", 861, 90 to 130, 14 to 18, 8 to 15, 25, 0x24, damageType = Dmg.BLADE, defence = 0, resurrects = false, shifter = false, burstsInto = null, fidgets = false),
        Monster("invisible", 808, 15 to 25, 8 to 12, 4 to 6, 5, 0x24, damageType = Dmg.NORMAL, defence = 0, resurrects = false, shifter = false, burstsInto = null, fidgets = true),
        Monster("smallinsect", 824, 18 to 22, 15 to 23, 3 to 5, 3, 0x24, damageType = Dmg.BLADE, defence = 0, resurrects = false, shifter = false, burstsInto = null, fidgets = true),
        Monster("peasant2", 835, 15 to 25, 10 to 15, 2 to 5, 10, 0x21, damageType = Dmg.NORMAL, defence = 0, resurrects = false, shifter = false, burstsInto = null, fidgets = false),
        Monster("peasant3", 836, 15 to 25, 10 to 15, 2 to 5, 10, 0x21, damageType = Dmg.NORMAL, defence = 0, resurrects = false, shifter = false, burstsInto = null, fidgets = false),
        Monster("child", 708, 7 to 14, 10 to 15, 1 to 1, 5, 0x21, damageType = Dmg.NORMAL, defence = 0, resurrects = false, shifter = false, burstsInto = null, fidgets = false),
        Monster("sorcerer", 200, 17 to 24, 12 to 16, 5 to 10, 12, 0x24, damageType = Dmg.NORMAL, defence = 0, resurrects = false, shifter = false, burstsInto = null, fidgets = false),
        Monster("theurgist", 269, 17 to 24, 12 to 16, 5 to 10, 12, 0x24, damageType = Dmg.NORMAL, defence = 0, resurrects = false, shifter = false, burstsInto = null, fidgets = false),
        Monster("airservant", 377, 40 to 60, 15 to 22, 6 to 12, 5, 0x24, damageType = Dmg.NORMAL, defence = Dmg.MAGIC, resurrects = false, shifter = false, burstsInto = null, fidgets = false),
        Monster("unused860", 860, 40 to 60, 18 to 18, 6 to 12, 17, 0x24, damageType = Dmg.NORMAL, defence = 0, resurrects = false, shifter = false, burstsInto = null, fidgets = false),
        Monster("avatar", 1, 1 to 1, 5 to 10, 7 to 15, 15, 0x24, damageType = Dmg.NORMAL, defence = 0, resurrects = false, shifter = false, burstsInto = null, fidgets = false),
        Monster("darion", 401, 1 to 1, 5 to 10, 6 to 10, 13, 0x21, damageType = Dmg.BLADE, defence = 0, resurrects = false, shifter = false, burstsInto = null, fidgets = false),
        Monster("shaana", 144, 1 to 1, 5 to 10, 9 to 15, 10, 0x21, damageType = Dmg.BLADE, defence = 0, resurrects = false, shifter = false, burstsInto = null, fidgets = false),
        Monster("tarna", 405, 1 to 1, 5 to 10, 6 to 10, 13, 0x21, damageType = Dmg.BLADE, defence = 0, resurrects = false, shifter = false, burstsInto = null, fidgets = false),
    )

    /** I numeri di combattimento dei personaggi della shape [shape], se ne ha. */
    operator fun get(shape: Int): Monster? = ALL.firstOrNull { it.shape == shape }
}
