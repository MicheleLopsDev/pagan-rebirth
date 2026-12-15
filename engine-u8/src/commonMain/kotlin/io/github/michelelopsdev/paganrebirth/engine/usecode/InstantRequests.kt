package io.github.michelelopsdev.paganrebirth.engine.usecode

/**
 * Il lavoro degli script che per ora si dà per fatto subito (telecamera, camminate, effetti, voli): il gioco lo farà
 * davvero dal passo 2.4. Così gli script vanno avanti e i dialoghi arrivano alle domande.
 */
object InstantRequests {
    /** Finisce subito il processo che aspetta [request], se è uno di questi lavori. */
    fun settle(vm: UsecodeVm, request: Request) {
        when (request) {
            is Request.CameraScroll -> vm.finish(request.pid, 0)
            is Request.Walk -> vm.finish(request.pid, 0)
            is Request.Sprite -> vm.finish(request.pid, 0)
            is Request.Hurl -> if (request.pid != 0) vm.finish(request.pid, 0)
            else -> Unit
        }
    }
}
