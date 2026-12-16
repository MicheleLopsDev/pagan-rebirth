// Porting di crates/u8engine/src/stats.rs e di npc_stats/store_npc_stats di crates/u8data/src/map.rs.
package io.github.michelelopsdev.paganrebirth.engine.world

import io.github.michelelopsdev.paganrebirth.engine.data.ItemCache

/** I numeri di un personaggio (NPCDATA.DAT) come li cambia il gioco: forza, destrezza, intelligenza, vita, mana e stato. */
data class Npc(
    val str: Int = 0,
    val dex: Int = 0,
    val int: Int = 0,
    val hp: Int = 0,
    val mana: Int = 0,
    val dead: Boolean = false,
    /** Ucciso da un colpo: non recita più niente, chiunque glielo chieda (doAnim di NPC.C). */
    val animLock: Boolean = false,
    /** Ferito ma mai ucciso (i personaggi chiave; Actor::setImmortal). */
    val immortal: Boolean = false,
    /** Nemmeno ferito. */
    val invincible: Boolean = false,
    /** Cammina sull'aria (un incantesimo). */
    val airwalk: Boolean = false,
    /** In combattimento quando si è salvato. */
    val inCombat: Boolean = false,
    /** Sopravvive a un colpo mortale, guarito (Actor::setWithstandDeath). */
    val withstandDeath: Boolean = false,
    /** Si finge morto: tick che mancano ([FEIGN_TICKS] all'inizio). */
    val feigning: Int = 0,
    /** Stordito da un calcio: tick che mancano. */
    val stunned: Int = 0,
    /** Da che parte sta (4 bit) e di chi è nemico (4 bit): il byte 0x0B di NPCDATA. */
    val alignment: Int = 0,
    val enemies: Int = 0,
    /** I tre byte di flag di NPCDATA come caricati (i bit che non usiamo restano com'erano). */
    val flags: List<Int> = listOf(0, 0, 0),
    /** La direzione salvata (byte 4 di NPCDATA, 0-7): l'Avatar la usa se il suo fotogramma non la dice. */
    val dir: Int = 0,
) {
    fun maxHp() = 2 * str
    fun maxMana() = 2 * int

    /** Combatterebbe [other]? */
    fun isEnemy(other: Npc) = enemies and other.alignment != 0

    companion object {
        /** Dopo essersi finto morto e rialzato, i tick in cui è ancora creduto morto (30 secondi). */
        const val FEIGN_TICKS = 900
    }
}

/** I numeri di tutti i personaggi (1-255; lo 0 non si usa). */
class Stats private constructor(private val npcs: Array<Npc>) {
    operator fun get(id: Int): Npc? = npcs.getOrNull(id)

    operator fun set(id: Int, npc: Npc) {
        if (id in npcs.indices) npcs[id] = npc
    }

    /** Una copia da cambiare senza toccare questa (per i salvataggi). */
    fun copy(): Stats = Stats(npcs.copyOf())

    /** Riscrive numeri e flag nella voce 0 di NPCDATA.DAT. */
    fun store(npcData: ByteArray) {
        for (n in 1 until NPCS) {
            val at = n * ItemCache.NPC_RECORD
            if (at + ItemCache.NPC_RECORD > npcData.size) break
            val s = npcs[n]
            val flags = s.flags.toMutableList()
            fun put(flag: Pair<Int, Int>, on: Boolean) {
                flags[flag.first] = if (on) flags[flag.first] or flag.second else flags[flag.first] and flag.second.inv()
            }
            put(ActorFlag.DEAD, s.dead)
            put(ActorFlag.ANIM_LOCK, s.animLock)
            put(ActorFlag.IMMORTAL, s.immortal)
            put(ActorFlag.INVINCIBLE, s.invincible)
            put(ActorFlag.AIRWALK, s.airwalk)
            put(ActorFlag.IN_COMBAT, s.inCombat)
            put(ActorFlag.WITHSTAND_DEATH, s.withstandDeath)
            put(ActorFlag.FEIGN_DEATH, s.feigning > 0)
            npcData[at] = s.str.toByte()
            npcData[at + 1] = s.dex.toByte()
            npcData[at + 2] = s.int.toByte()
            npcData[at + 3] = s.hp.coerceIn(0, 255).toByte()
            npcData[at + ALIGNMENT] = ((s.alignment and 0xF) or (s.enemies shl 4)).toByte()
            FLAGS.forEachIndexed { k, o -> npcData[at + o] = flags[k].toByte() }
            val mana = s.mana.coerceIn(0, Short.MAX_VALUE.toInt())
            npcData[at + MANA] = mana.toByte()
            npcData[at + MANA + 1] = (mana shr 8).toByte()
        }
    }

    companion object {
        /** I personaggi sono numerati da 1 a 255. */
        const val NPCS = 256
        private const val MANA = 0x2D
        private const val ALIGNMENT = 0x0B
        private const val DIR = 4
        private val FLAGS = listOf(0x1B, 0x2F, 0x30)

        /** Dalla voce 0 di NPCDATA.DAT (tutti a zero senza). */
        fun load(npcData: ByteArray?): Stats = Stats(Array(NPCS) { n -> npcData?.let { read(it, n) } ?: Npc() })

        private fun read(d: ByteArray, n: Int): Npc? {
            val at = n * ItemCache.NPC_RECORD
            if (at + ItemCache.NPC_RECORD > d.size) return null
            fun b(o: Int) = d[at + o].toInt() and 0xFF
            val flags = FLAGS.map(::b)
            fun has(flag: Pair<Int, Int>) = flags[flag.first] and flag.second != 0
            return Npc(
                str = b(0), dex = b(1), int = b(2), hp = b(3), mana = b(MANA) or (b(MANA + 1) shl 8),
                dead = has(ActorFlag.DEAD), animLock = has(ActorFlag.ANIM_LOCK), immortal = has(ActorFlag.IMMORTAL),
                invincible = has(ActorFlag.INVINCIBLE), airwalk = has(ActorFlag.AIRWALK), inCombat = has(ActorFlag.IN_COMBAT),
                withstandDeath = has(ActorFlag.WITHSTAND_DEATH), feigning = if (has(ActorFlag.FEIGN_DEATH)) Npc.FEIGN_TICKS else 0,
                alignment = b(ALIGNMENT) and 0xF, enemies = b(ALIGNMENT) shr 4, flags = flags, dir = b(DIR) and 7,
            )
        }
    }
}

/** Le flag di stato di NPCDATA come (quale dei tre byte, bit), come le legge ScummVM. */
object ActorFlag {
    val INVINCIBLE = 0 to 0x01
    val ANIM_LOCK = 0 to 0x08
    val FIRST_STEP = 1 to 0x04
    val IN_COMBAT = 1 to 0x08
    val DEAD = 1 to 0x10
    val AIRWALK = 2 to 0x01
    val IMMORTAL = 2 to 0x04
    val WITHSTAND_DEATH = 2 to 0x08
    val FEIGN_DEATH = 2 to 0x10
}
