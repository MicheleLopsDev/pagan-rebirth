package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.sha256Hex
import io.github.michelelopsdev.paganrebirth.engine.usecode.WorldRunner
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * "Guarda" e "usa" su tutte le cose intorno all'Avatar nella mappa 3, con le funzioni native vere: stessa traccia del
 * fork, riga per riga (docs/19, punto 3.2). Senza u8.game.dir il test non fa nulla.
 */
class RealWorldRunTest {
    @Test
    fun `guarda e usa fanno nel mondo le stesse cose del fork`() {
        val game = ExtractedForTests.game ?: return
        val trace = StringBuilder()
        val report = WorldRunner.run(game.world(RUN_WORLD_MAP), game.stats(), game.usecode!!) { trace.append(it).append('\n') }
        assertEquals(listOf(192, 0, 1), listOf(report.items, report.errors, report.asks), "192 cose, nessun errore, la domanda di Devon")
        assertEquals(FORK_WORLD_TRACE_SHA256, sha256Hex(trace.toString().encodeToByteArray()), "la traccia del fork")
    }
}
