package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** L'allenamento nella paperdoll dell'Avatar (docs/38, blocco 26-2), sul gioco vero. */
class PracticeTest {
    private val folder = File("../games/u8/estratto")

    private fun view(): WorldView? {
        if (!folder.resolve("catalog.json").isFile) return null
        val opening = ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() }
        return WorldView((opening as Opening.Ready).game).also { it.render(640, 400) }
    }

    private fun WorldView.run(seconds: Float) = repeat((seconds * 30).toInt()) { update(GameSession.TICK) }

    @Test
    fun `nella paperdoll le righe dell'allenamento e il suggerimento sotto`() {
        val view = view() ?: return
        repeat(60) { if (!view.asking) view.run(1f) }
        view.answer(1)
        repeat(120) { if (view.session.game?.inStasis() != false || !view.session.overlay.isEmpty) view.run(1f) }
        assertTrue(view.paperdoll())
        view.run(0.2f)
        val frame = view.render(640, 400)
        val windows = view.session.windows!!
        val (w, h) = frame.buffer.width to frame.buffer.height
        // Le tre righe (forza, intelligenza, destrezza) si trovano tutte sulla paperdoll.
        val rows = HashMap<Int, Pair<Int, Int>>()
        for (y in 0 until h) for (x in 0 until w) windows.practiceRow(x, y)?.let { rows.putIfAbsent(it, x to y) }
        assertEquals(setOf(0, 1, 2), rows.keys)
        // Col puntatore su una riga il suggerimento cambia l'immagine sotto la finestra.
        val (px, py) = rows.getValue(0)
        val plain = view.render(640, 400).buffer.argb.copyOf()
        view.hover(px * frame.zoom + frame.offsetX + 1, py * frame.zoom + frame.offsetY + 1)
        val hint = view.render(640, 400).buffer.argb
        assertTrue(plain.indices.count { plain[it] != hint[it] } > 100, "il suggerimento si vede")
        // Spenta niente righe.
        view.changeOptions(view.options.copy(practice = false))
        view.render(640, 400)
        assertTrue((0 until h).none { y -> (0 until w).any { x -> windows.practiceRow(x, y) != null } })
    }
}
