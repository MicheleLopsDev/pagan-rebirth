package io.github.michelelopsdev.paganrebirth.engine.usecode

// Le righe delle tracce di confronto con il fork (--run-world, --run-opening): uguali a quelle dei programmi Rust.

private fun p(at: WorldPoint) = "${at.first},${at.second},${at.third}"

/** La riga di [Request] nelle tracce di confronto con il fork (`Q`). */
fun Request.traceText(): String = when (val r = this) {
    is Request.Teleported -> "Teleported ${r.id} ${r.by} ${p(r.at)}"
    is Request.Fetch -> "Fetch ${r.id} ${p(r.at)} ${r.pid}"
    is Request.Walk -> "Walk ${r.pid} ${r.actor} ${p(r.to)} ${r.target ?: "-"}"
    is Request.CameraFollow -> "CameraFollow ${r.id ?: "-"}"
    is Request.CameraScroll -> "CameraScroll ${r.pid} ${p(r.to)}"
    is Request.CameraMove -> "CameraMove ${p(r.to)}"
    is Request.Hit -> "Hit ${r.target} ${r.by} ${r.dir} ${r.damage} ${r.kind}"
    is Request.StopActing -> "StopActing ${r.id}"
    is Request.SetDead -> "SetDead ${r.id} ${r.dead}"
    is Request.Hurl -> "Hurl ${r.id} ${p(r.v)} ${r.gravity} ${r.pid}"
    is Request.Fall -> "Fall ${r.id}"
    is Request.StopFlight -> "StopFlight ${r.id}"
    is Request.Explode -> "Explode ${r.id} ${r.destroy}"
    is Request.Ignite -> "Ignite ${r.x} ${r.y}"
    is Request.Created -> "Created ${r.id}"
    is Request.TeleportToEgg -> "TeleportToEgg ${r.map} ${r.id}"
    is Request.AvatarTo -> "AvatarTo ${r.map} ${p(r.at)} ${r.by} ${r.pid}"
    is Request.Fireball -> "Fireball ${r.kind} ${r.variety} ${p(r.at)}"
    Request.GrantPeace -> "GrantPeace"
    is Request.Moved -> "Moved ${r.id}"
    is Request.Hatch -> "Hatch ${p(Triple(r.egg.x, r.egg.y, r.egg.z))} ${r.egg.shape}"
    is Request.Loiter -> "Loiter ${r.id}"
    is Request.Grow -> "Grow ${r.stat} ${r.amount}"
    is Request.Feed -> "Feed ${r.food}"
    is Request.SetHour -> "SetHour ${r.hours}"
    is Request.Sprite -> "Sprite ${r.pid} ${r.shape} ${r.first} ${r.last} ${r.repeats} ${r.delay} ${p(r.at)}"
}

/** La riga di [UiEvent] nelle tracce di confronto con il fork (`U`). */
fun UiEvent.traceText(): String = when (val e = this) {
    is UiEvent.OpenGump -> "OpenGump ${e.item} ${e.gump}"
    is UiEvent.CloseGump -> "CloseGump ${e.item}"
    UiEvent.CloseItemGumps -> "CloseItemGumps"
    is UiEvent.Slider -> "Slider ${e.pid} ${e.min} ${e.max} ${e.step}"
    is UiEvent.Bark -> "Bark ${e.pid} ${e.item} ${e.text}"
    is UiEvent.Ask -> "Ask ${e.pid} ${e.item} ${e.options.joinToString("|")}"
    is UiEvent.Read -> "Read ${e.pid} ${e.kind.name.lowercase().replaceFirstChar { it.uppercase() }} ${e.item} ${e.gump} ${e.text}"
    is UiEvent.Music -> "Music ${e.track}"
    is UiEvent.Sfx -> "Sfx ${e.sfx} ${e.item} ${e.looping}"
    is UiEvent.Step -> "Step ${e.sfx} ${e.item} ${e.run}"
    is UiEvent.StopSfx -> "StopSfx ${e.sfx} ${e.item ?: "-"}"
    is UiEvent.SfxVolume -> "SfxVolume ${e.sfx} ${e.volume}"
    is UiEvent.Target -> "Target ${e.pid}"
    UiEvent.Endgame -> "Endgame"
    UiEvent.Victory -> "Victory"
}
