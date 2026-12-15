// Porting di crates/u8engine/src/usecode/intrinsics/misc.rs, audio.rs e camera.rs.
package io.github.michelelopsdev.paganrebirth.engine.usecode

import io.github.michelelopsdev.paganrebirth.engine.world.World

/** Le funzioni native globali: caso, tempo, stasi e nome dell'Avatar, domande sulle shape, processi. */
object MiscIntrinsics {
    /** Il tipo di processo degli effetti (sprite). */
    private const val SPRITE = 0x20E

    /** Il tipo di processo del mirino. */
    private const val TARGET = 0x20F

    fun no(c: IntrinsicCall) = 0
    fun yes(c: IntrinsicCall) = 1

    /** Il prossimo numero a caso degli script (xorshift a 32 bit, senza segno). */
    private fun next(c: IntrinsicCall): Long {
        var s = c.vm.seed
        s = s xor (s shl 13)
        s = s xor (s ushr 17)
        s = s xor (s shl 5)
        c.vm.seed = s
        return s.toLong() and 0xFFFFFFFFL
    }

    /** random(n): da 0 a n-1. */
    fun random(c: IntrinsicCall): Int {
        val n = c.arg2(0)
        val s = next(c)
        return if (n == 0) 0 else (s % n).toInt()
    }

    /** rndRange(lo, hi): da lo a hi compresi. */
    fun rndRange(c: IntrinsicCall): Int {
        val lo = c.argS(0)
        val hi = c.argS(2)
        if (hi <= lo) return lo
        return lo + (next(c) % (hi - lo + 1)).toInt()
    }

    fun avatarName(c: IntrinsicCall) = c.vm.heap.newString(c.vm.avatarName)

    /** La stasi: una scena ha l'Avatar; il giocatore non lo comanda finché c'è. */
    fun getStasis(c: IntrinsicCall) = if (c.vm.stasis) 1 else 0

    fun setStasis(c: IntrinsicCall): Int {
        c.vm.stasis = c.arg2(0) != 0
        return 0
    }

    /** playMusic(track): la voce di MUSIC.FLX da suonare. */
    fun playMusic(c: IntrinsicCall): Int {
        c.vm.events.addLast(UiEvent.Music(c.arg1(0) and 0x7F))
        return 0
    }

    fun stopMusic(c: IntrinsicCall): Int {
        c.vm.events.addLast(UiEvent.Music(0))
        return 0
    }

    /** Le ore di gioco (gli script fanno modulo 24 per l'ora del giorno). */
    fun gameHours(c: IntrinsicCall) = c.vm.minutes / 60

    /** getCurrentTimerTick: un contatore a 60 Hz, due per ogni nostro tick. */
    fun timerTick(c: IntrinsicCall) = c.vm.ticks * 2

    fun familyOfType(c: IntrinsicCall) = (c.host.typeflag(c.arg2(0))[1].toInt() and 0xFF) shr 4

    /**
     * resetRef(item, type): ferma i processi di quel tipo della cosa. Le animazioni (tipo 0xF0) si fermano dove sono,
     * subito, o dietro un colpo sulla stessa cosa dato dallo script poco prima (il gioco lo fa arrivare dopo il turno
     * dello script).
     */
    fun resetRef(c: IntrinsicCall): Int {
        val item = c.arg2(0)
        val type = c.arg2(2)
        c.vm.killItemProcesses(item, type, c.pid)
        if ((type == UsecodeVm.GRAVITY || type == UsecodeVm.PROC_TYPE_ALL) && item != 0) c.vm.requests += Request.StopFlight(item)
        if (type == UsecodeVm.ANIM_PROC && item != 0) {
            if (c.vm.requests.any { it is Request.Hit && it.target == item }) c.vm.requests += Request.StopActing(item) else c.host.stopActing(item)
        }
        return 0
    }

    /** numToStr(n): il numero come stringa. */
    fun numToStr(c: IntrinsicCall) = c.vm.heap.newString(c.argS(0).toString())

    /** closeItemGumps: si chiudono le finestre dei contenitori e la bambola. */
    fun closeItemGumps(c: IntrinsicCall): Int {
        c.vm.events.addLast(UiEvent.CloseItemGumps)
        return 0
    }

    /** TonysBalls(type, variety, x, y, z): una palla dietro all'Avatar (LEVER; BALLS.C). */
    fun tonysBalls(c: IntrinsicCall): Int {
        c.vm.requests += Request.Fireball(c.arg2(0), c.arg2(2), Triple(c.arg2(4), c.arg2(6), c.arg2(8)))
        return 0
    }

    /** castGrantPeace (ERTHSPEL): lo lancia il gioco. */
    fun castGrantPeace(c: IntrinsicCall): Int {
        c.vm.requests += Request.GrantPeace
        return 0
    }

    /** L'Avatar può barare? Solo quando il pannello dei trucchi ha chiesto il menu degli sviluppatori, e una volta. */
    fun canCheat(c: IntrinsicCall): Int {
        val v = c.vm.devMenu
        c.vm.devMenu = false
        return if (v) 1 else 0
    }

    /** getNumProcesses(item, type): quanti processi girano per lei (0: qualunque cosa; tipo 6: qualunque). */
    fun numProcesses(c: IntrinsicCall) = c.vm.countProcesses(c.arg2(0), c.arg2(2))

    /** Minuti e secondi di gioco dall'inizio, come ScummVM: l'orologio conta 27000 all'ora. */
    fun timeInMinutes(c: IntrinsicCall) = c.vm.clock / (30 * 60)
    fun timeInSeconds(c: IntrinsicCall) = c.vm.clock / 30

    /** setTimeInGameHours(h): l'orologio salta (dormire, scene). */
    fun setTimeInGameHours(c: IntrinsicCall): Int {
        c.vm.requests += Request.SetHour(c.arg2(0))
        return 0
    }

    /** startQuake(forza) / stopQuake: la vista trema. */
    fun startQuake(c: IntrinsicCall): Int {
        c.vm.quake = c.arg2(0)
        return 0
    }

    fun stopQuake(c: IntrinsicCall): Int {
        c.vm.quake = 0
        return 0
    }

    /** accumulateStrength/Intelligence/Dexterity(n): verso il prossimo punto dell'Avatar. */
    private fun grow(c: IntrinsicCall, stat: Int): Int {
        val n = c.argS(0)
        if (n > 0) c.vm.requests += Request.Grow(stat, n)
        return 0
    }

    fun growStr(c: IntrinsicCall) = grow(c, 0)
    fun growDex(c: IntrinsicCall) = grow(c, 1)
    fun growInt(c: IntrinsicCall) = grow(c, 2)

    /** feedAvatar(food): mangiare toglie la fame (e così guarisce). */
    fun feedAvatar(c: IntrinsicCall): Int {
        c.vm.requests += Request.Feed(c.arg2(0))
        return 0
    }

    /** L'Avatar dentro o fuori dal combattimento (i dialoghi mettono via l'arma). */
    fun setAvatarInCombat(c: IntrinsicCall): Int {
        c.host.setInCombat(World.AVATAR, true)
        return 0
    }

    fun clrAvatarInCombat(c: IntrinsicCall): Int {
        c.host.setInCombat(World.AVATAR, false)
        return 0
    }

    fun isAvatarInCombat(c: IntrinsicCall) = if (c.host.inCombat(World.AVATAR)) 1 else 0

    /**
     * canExistAt(shape, x, y, z, flags, mover, volume): posto lì, chi si muove escluso, e se le flag non dicono che
     * galleggia, qualcosa su cui stare (MOTRAK.C). Il volume, sempre 0, non si usa.
     */
    fun canExistAt(c: IntrinsicCall): Int {
        val mover = c.arg2(10).takeIf { it != 0 }
        return if (c.host.existsAt(c.arg2(0), c.arg2(2), c.arg2(4), c.arg1(6), c.arg1(8), mover)) 1 else 0
    }

    /** createSprite(shape, first, last, [?, repeats,] delay, x, y, z): un effetto in un punto; un processo che finisce con lui. */
    fun createSprite(c: IntrinsicCall): Int {
        fun a(k: Int) = c.argS(k * 2)
        val (repeats, rest) = if (c.args.size >= 18) maxOf(a(4), 1) to 5 else 1 to 3
        val delay = maxOf(a(rest), 1)
        val at = Triple(c.arg2(rest * 2 + 2), c.arg2(rest * 2 + 4), c.arg1(rest * 2 + 6))
        val pid = c.vm.spawnExternal(0, SPRITE)
        c.vm.requests += Request.Sprite(pid, a(0), a(1), a(2), repeats, delay, at)
        return pid
    }

    /** teleportToEgg(map, id, stasis): l'Avatar a un uovo di teletrasporto (un processo che lo fa). */
    fun teleportToEgg(c: IntrinsicCall): Int {
        val (map, id) = if (c.args.size >= 6) c.arg2(0) to (c.arg2(2) and 0xFF) else c.host.mapNum() to (c.arg2(0) and 0xFF)
        c.vm.requests += Request.TeleportToEgg(map, id)
        return c.vm.spawnTimer(0, 1)
    }

    /** target: il giocatore sceglie qualcosa con il mirino; un processo che finisce con il suo numero (0: niente). */
    fun target(c: IntrinsicCall): Int {
        val pid = c.vm.spawnExternal(0, TARGET)
        c.vm.events.addLast(UiEvent.Target(pid))
        return pid
    }

    /** playEndgame: il filmato finale, poi il menu (li fa il gioco). */
    fun playEndgame(c: IntrinsicCall): Int {
        c.vm.events.addLast(UiEvent.Endgame)
        return 0
    }
}

/** Le funzioni native dei suoni: la macchina mette in coda gli [UiEvent] e ricorda cosa suona, così gli script aspettano che finisca. */
object AudioIntrinsics {
    private fun start(c: IntrinsicCall, sfx: Int, item: Int, looping: Boolean): Int {
        val length = c.vm.sfxTicks.getOrElse(sfx) { 0 }
        val until = if (looping) Long.MAX_VALUE else minOf(c.vm.ticks.toLong() + length, 0xFFFFFFFFL)
        c.vm.sounds.removeAll { it.first == sfx && it.second == item }
        c.vm.sounds += Triple(sfx, item, until)
        c.vm.events.addLast(UiEvent.Sfx(sfx, item, looping))
        return 0
    }

    /** playSFX(sfx[, priority]) */
    fun play(c: IntrinsicCall) = start(c, c.arg2(0), 0, false)

    /** playSFX(sfx, priority, item): dove sta la cosa. */
    fun playAt(c: IntrinsicCall) = start(c, c.arg2(0), c.arg2(4), false)

    /** playAmbientSFX(sfx, priority, item): in loop dove sta la cosa, finché non si ferma. */
    fun playAmbient(c: IntrinsicCall) = start(c, c.arg2(0), c.arg2(4), true)

    /** isSFXPlaying(sfx) */
    fun isPlaying(c: IntrinsicCall): Int {
        val sfx = c.arg2(0)
        val now = c.vm.ticks.toLong()
        c.vm.sounds.removeAll { it.third <= now }
        return if (c.vm.sounds.any { it.first == sfx }) 1 else 0
    }

    /** setVolumeSFX(sfx, volume) */
    fun setVolume(c: IntrinsicCall): Int {
        c.vm.events.addLast(UiEvent.SfxVolume(c.arg2(0), c.arg1(2)))
        return 0
    }

    /** stopSFX(sfx): quello suonato senza una cosa (ScummVM: oggetto 0). */
    fun stop(c: IntrinsicCall): Int {
        val sfx = c.arg2(0)
        c.vm.sounds.removeAll { it.first == sfx && it.second == 0 }
        c.vm.events.addLast(UiEvent.StopSfx(sfx, 0))
        return 0
    }

    /** stopSFX(sfx, item) */
    fun stopAt(c: IntrinsicCall): Int {
        val sfx = c.arg2(0)
        val item = c.arg2(2)
        c.vm.sounds.removeAll { it.first == sfx && it.second == item }
        c.vm.events.addLast(UiEvent.StopSfx(sfx, item))
        return 0
    }
}

/** La vista nelle scene (dagli script: l'inizio tiene ferma la telecamera, scivola al fuoco, segue Devon, torna all'Avatar). */
object CameraIntrinsics {
    /** Il tipo di processo di una scivolata della telecamera. */
    private const val CAMERA = 0x208

    /** Camera::scrollTo(x, y, z, speed): scivola lì; un processo che finisce all'arrivo. */
    fun scrollTo(c: IntrinsicCall): Int {
        val pid = c.vm.spawnExternal(0, CAMERA)
        c.vm.requests += Request.CameraScroll(pid, Triple(c.arg2(0), c.arg2(2), c.arg1(4)))
        return pid
    }

    /** Camera::moveTo(x, y, z, map): guarda lì subito. */
    fun moveTo(c: IntrinsicCall): Int {
        c.vm.requests += Request.CameraMove(Triple(c.arg2(0), c.arg2(2), c.arg1(4)))
        return 0
    }

    /** Camera::setCenterOn(item): la segue; 0 = resta dov'è. */
    fun setCenterOn(c: IntrinsicCall): Int {
        val id = c.arg2(0)
        c.vm.requests += Request.CameraFollow(id.takeIf { it != 0 })
        return 0
    }
}
