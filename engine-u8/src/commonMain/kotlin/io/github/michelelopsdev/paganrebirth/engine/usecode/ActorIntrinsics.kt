// Porting di crates/u8engine/src/usecode/intrinsics/actor.rs.
package io.github.michelelopsdev.paganrebirth.engine.usecode

import io.github.michelelopsdev.paganrebirth.engine.data.ActorAction
import io.github.michelelopsdev.paganrebirth.engine.data.ItemFlag
import io.github.michelelopsdev.paganrebirth.engine.world.Equip
import io.github.michelelopsdev.paganrebirth.engine.world.Npc
import io.github.michelelopsdev.paganrebirth.engine.world.World

/**
 * Le funzioni native `Actor::`: chi è un personaggio, la mappa, la direzione, le animazioni, i numeri, la vita e la
 * morte. Le animazioni e i movimenti passano dall'[Host]: finché il mondo non muove i personaggi (passo 2.4) rispondono
 * le sue riserve, come nel fork senza personaggi.
 */
object ActorIntrinsics {
    /** Fin dove si guarda per i nemici vicini. */
    private const val ENEMIES_NEAR = 0x800

    fun isNpc(c: IntrinsicCall) = if (c.thisId() in 1..255) 1 else 0

    fun getDir(c: IntrinsicCall) = c.host.dir(c.thisId())

    /**
     * doAnim(action, dir, most, stop): un processo che finisce con l'animazione (gli script lo aspettano). Con `stop`
     * quello che faceva si ferma, se no va in coda dopo, a meno che in coda ce ne siano più di `most` (doAnim di NPC.C).
     * Direzione 8: quella che ha.
     */
    fun doAnim(c: IntrinsicCall): Int {
        val id = c.thisId()
        val action = c.arg2(4)
        val most = c.arg2(8)
        val stop = c.arg2(10) != 0
        val n = c.host.queued(id)
        if (stop) {
            c.host.stopActing(id)
        } else if (n > most) {
            return 0
        } else if (n > 0) {
            val pid = c.vm.spawnExternal(id, UsecodeVm.ANIM_PROC)
            return if (c.host.queue(id, action, minOf(c.arg2(6), 8), pid)) pid else 0
        }
        val d = c.arg2(6)
        val dir = if (d in 0 until 8) d else c.host.dir(id)
        val ticks = when (val t = c.host.play(id, action, dir)) {
            0 -> return 0
            null -> 4
            else -> maxOf(t, 2)
        }
        val pid = c.vm.spawnTimer(id, ticks)
        c.host.waitOnActing(id, pid)
        return pid
    }

    /** getMap: la mappa di un personaggio (uno mandato su un'altra mappa è ancora conosciuto qui, nel vuoto). */
    fun getMap(c: IntrinsicCall): Int {
        val here = c.host.mapNum()
        return c.item()?.let { if (it.npc != 0 && it.mapnum != 0) it.mapnum else here } ?: 0
    }

    /** teleport(x, y, z, map): dritto lì; su un'altra mappa vuol dire via da questa. */
    fun teleport(c: IntrinsicCall): Int {
        val x = c.arg2(4)
        val y = c.arg2(6)
        val z = c.arg2(8)
        val map = c.arg2(10)
        val id = c.thisId()
        if (map != c.host.mapNum() && id == World.AVATAR) {
            // L'Avatar su un'altra mappa: ci va anche il gioco; lo script aspetta e continua là.
            val pid = c.vm.spawnExternal(id, 0)
            c.vm.waitOn(c.pid, pid)
            c.vm.requests += Request.AvatarTo(map, Triple(x, y, z), c.pid, pid)
            return 0
        }
        if (map != c.host.mapNum()) {
            // Via su un'altra mappa: sparisce da questa, ma si ricorda dove (salvando lo mette lì).
            c.update { it.copy(x = x, y = y, z = z, mapnum = map and 0xFF) }
            c.host.setEthereal(id, c.host.home(id) != map)
            return 0
        }
        if (!c.host.here(id) && id in 2..255) {
            // Qualcuno da un'altra mappa: lo porta il gioco, e lo script aspetta che arrivi.
            val pid = c.vm.spawnExternal(id, 0)
            c.vm.waitOn(c.pid, pid)
            c.vm.requests += Request.Fetch(id, Triple(x, y, z), pid)
            return 0
        }
        c.host.setEthereal(id, false)
        c.update { it.copy(x = x, y = y, z = z, mapnum = map and 0xFF) }
        val by = c.vm.itemOf(c.pid) ?: 0
        c.vm.requests += Request.Teleported(id, by, Triple(x, y, z))
        // Nell'area veloce: il suo evento subito, prima che lo script vada avanti (Npc::teleport dell'originale).
        if (c.host.inFastArea(x, y)) ItemIntrinsics.enterFast(c, id)
        return 0
    }

    /** pathfindToItem(item, steps): ci va vicino; un processo che finisce all'arrivo. */
    fun pathfindToItem(c: IntrinsicCall): Int {
        val actor = c.thisId()
        val id = c.arg2(4)
        val t = c.itemArg(4) ?: return 0
        val pid = c.vm.spawnExternal(actor, UsecodeVm.PATHFINDER)
        c.vm.requests += Request.Walk(pid, actor, Triple(t.x, t.y, t.z), id)
        return pid
    }

    /** pathfindToPoint(x, y, z, steps): ci va; un processo che finisce all'arrivo. */
    fun pathfindToPoint(c: IntrinsicCall): Int {
        val actor = c.thisId()
        val pid = c.vm.spawnExternal(actor, UsecodeVm.PATHFINDER)
        c.vm.requests += Request.Walk(pid, actor, Triple(c.arg2(4), c.arg2(6), c.arg1(8)), null)
        return pid
    }

    fun isInCombat(c: IntrinsicCall) = if (c.host.inCombat(c.thisId())) 1 else 0

    fun setInCombat(c: IntrinsicCall): Int {
        c.host.setInCombat(c.thisId(), true)
        return 0
    }

    fun clrInCombat(c: IntrinsicCall): Int {
        c.host.setInCombat(c.thisId(), false)
        return 0
    }

    fun isBusy(c: IntrinsicCall) = if (c.host.busy(c.thisId())) 1 else 0

    /** areEnemiesNear: qualcun altro che combatte lì vicino (lo chiedono solo per l'Avatar). */
    fun areEnemiesNear(c: IntrinsicCall) = if (c.host.fightingNear(c.thisId(), ENEMIES_NEAR)) 1 else 0

    fun setTarget(c: IntrinsicCall): Int {
        c.host.setTarget(c.thisId(), c.arg2(4))
        return 0
    }

    fun getTarget(c: IntrinsicCall) = c.host.target(c.thisId())

    /** Le parti come le danno gli script: alcuni come 4 bit (2, 5, 8), altri già spostati nei bit dei nemici (0x20, 0x40). */
    private fun sides(v: Int) = (if (v > 0xF) v shr 4 else v) and 0xF

    fun setAlignment(c: IntrinsicCall): Int {
        val v = sides(c.arg2(4))
        return withStats(c) { it.copy(alignment = v) }
    }

    fun getAlignment(c: IntrinsicCall) = stat(c) { it.alignment }

    fun setEnemyAlignment(c: IntrinsicCall): Int {
        val v = sides(c.arg2(4))
        return withStats(c) { it.copy(enemies = v) }
    }

    fun getEnemyAlignment(c: IntrinsicCall) = stat(c) { it.enemies }

    /** isEnemy(other): combatterebbe [other]? */
    fun isEnemy(c: IntrinsicCall): Int {
        val a = c.host.stats(c.thisId()) ?: return 0
        val b = c.host.stats(c.arg2(4)) ?: return 0
        return if (a.isEnemy(b)) 1 else 0
    }

    fun isFeignDeath(c: IntrinsicCall) = stat(c) { if (it.feigning > 0) 1 else 0 }

    /** setFeignDeath: cade come morto e si rialza; per un po' i non morti lo credono morto. */
    fun setFeignDeath(c: IntrinsicCall): Int {
        val id = c.thisId()
        if ((c.host.stats(id)?.feigning ?: 0) > 0) return 0
        val fall = c.host.play(id, ActorAction.DIE, c.host.dir(id)) ?: 0
        return withStats(c) { it.copy(feigning = Npc.FEIGN_TICKS + minOf(fall, 1000)) }
    }

    /** getLastAnimSet: l'azione di ANIM.DAT cominciata per ultima. */
    fun getLastAnimSet(c: IntrinsicCall) = c.host.lastAnim(c.thisId())

    fun clrFeignDeath(c: IntrinsicCall) = withStats(c) { it.copy(feigning = 0) }

    /** setActivity(n): 0 gironzola, 1 combatte, 2 sta fermo; prima esce dal combattimento (cSetActivity di NPC.C). */
    fun setActivity(c: IntrinsicCall): Int {
        val id = c.thisId()
        val activity = c.arg2(4)
        if (activity != 1) c.host.setInCombat(id, false)
        return when (activity) {
            1 -> {
                c.host.setInCombat(id, true)
                0
            }
            2 -> c.vm.spawnTimer(id, c.host.play(id, ActorAction.STAND, c.host.dir(id)) ?: 1)
            0 -> {
                c.vm.requests += Request.Loiter(id)
                c.vm.spawnTimer(id, 1)
            }
            else -> c.vm.spawnTimer(id, 1)
        }
    }

    /** Cambia i numeri di un personaggio (niente per le cose che non sono personaggi). */
    private fun withStats(c: IntrinsicCall, change: (Npc) -> Npc): Int {
        val id = c.thisId()
        c.host.stats(id)?.let { c.host.setStats(id, change(it)) }
        return 0
    }

    private fun stat(c: IntrinsicCall, f: (Npc) -> Int): Int = c.host.stats(c.thisId())?.let(f) ?: 0

    fun getStr(c: IntrinsicCall) = stat(c) { it.str }
    fun getInt(c: IntrinsicCall) = stat(c) { it.int }
    fun getDex(c: IntrinsicCall) = stat(c) { it.dex }
    fun getHp(c: IntrinsicCall) = stat(c) { it.hp }
    fun getMana(c: IntrinsicCall) = stat(c) { it.mana }

    fun setStr(c: IntrinsicCall): Int {
        val v = minOf(c.arg2(4), 255)
        return withStats(c) { it.copy(str = v) }
    }

    fun setInt(c: IntrinsicCall): Int {
        val v = minOf(c.arg2(4), 255)
        return withStats(c) { it.copy(int = v) }
    }

    fun setDex(c: IntrinsicCall): Int {
        val v = minOf(c.arg2(4), 255)
        return withStats(c) { it.copy(dex = v) }
    }

    fun setHp(c: IntrinsicCall): Int {
        val v = c.argS(4)
        return withStats(c) { it.copy(hp = v) }
    }

    fun setMana(c: IntrinsicCall): Int {
        val v = c.argS(4)
        return withStats(c) { it.copy(mana = v) }
    }

    /** isDead: chi non c'è proprio conta come morto (ScummVM). */
    fun isDead(c: IntrinsicCall) = if (c.host.npcDead(c.thisId()) ?: true) 1 else 0

    /**
     * setDead / clrDead. Un colpo sullo stesso dato dallo script poco prima (che il gioco fa arrivare dopo il turno
     * dello script) viene prima, come vuole l'ordine dello script, e così un cambio già in attesa dietro a uno.
     */
    private fun markDead(c: IntrinsicCall, dead: Boolean): Int {
        val id = c.thisId()
        val behind = c.vm.requests.any { (it is Request.Hit && it.target == id) || (it is Request.SetDead && it.id == id) }
        if (behind) {
            c.vm.requests += Request.SetDead(id, dead)
            return 0
        }
        return withStats(c) { it.copy(dead = dead) }
    }

    fun setDead(c: IntrinsicCall) = markDead(c, true)
    fun clrDead(c: IntrinsicCall) = markDead(c, false)

    fun isImmortal(c: IntrinsicCall) = stat(c) { if (it.immortal) 1 else 0 }
    fun setImmortal(c: IntrinsicCall) = withStats(c) { it.copy(immortal = true) }
    fun clrImmortal(c: IntrinsicCall) = withStats(c) { it.copy(immortal = false) }
    fun isWithstandDeath(c: IntrinsicCall) = stat(c) { if (it.withstandDeath) 1 else 0 }
    fun setWithstandDeath(c: IntrinsicCall) = withStats(c) { it.copy(withstandDeath = true) }
    fun clrWithstandDeath(c: IntrinsicCall) = withStats(c) { it.copy(withstandDeath = false) }

    /** getEquip(type): cosa indossa nel posto type + 1 (1 scudo ... 6 arma, 7 zaino). */
    fun getEquip(c: IntrinsicCall): Int {
        val id = c.thisId()
        val slot = (c.arg2(4) + 1) and 0xFF
        return c.host.contents(id).firstOrNull { t ->
            c.host.item(t)?.let {
                val kind = c.host.typeflag(it.shape)[2].toInt() and 0x0F
                it.flags and ItemFlag.EQUIPPED != 0 && (kind == slot || (slot == 7 && it.shape == Equip.BACKPACK))
            } == true
        } ?: 0
    }

    /** createActor(&id, shape, frame): un personaggio nuovo in un posto libero, nel vuoto in cima alla pila eterea; il suo numero (0: niente posto). */
    fun createActor(c: IntrinsicCall): Int {
        val shape = c.arg2(4)
        val frame = c.arg2(6)
        var id: Int
        do {
            if (c.vm.freeNpcs.isEmpty()) return 0
            id = c.vm.freeNpcs.removeAt(0)
        } while (!c.host.createActor(id, shape, frame))
        c.vm.requests += Request.Created(id)
        c.write(c.arg4(0), bytes16(id))
        return id
    }

    /** setEquip(slot, item): la indossa (1), se si indossa e il posto è libero (0). */
    fun setEquip(c: IntrinsicCall) = if (c.host.setEquip(c.thisId(), c.arg2(6))) 1 else 0

    /** schedule(time): fa girare il gestore dell'orario del personaggio (cosa fare a quell'ora). */
    fun schedule(c: IntrinsicCall): Int {
        val id = c.thisId()
        if (c.host.stats(id)?.dead == true) return 0
        return ItemIntrinsics.eventOn(c, id, UsecodeEvent.SCHEDULE, bytes32(c.arg4(4)))
    }

    /** set/getAirWalkEnabled: camminare sull'aria (un incantesimo). */
    fun setAirWalk(c: IntrinsicCall): Int {
        val on = c.arg2(4) != 0
        return withStats(c) { it.copy(airwalk = on) }
    }

    fun getAirWalk(c: IntrinsicCall) = stat(c) { if (it.airwalk) 1 else 0 }
}
