package io.github.michelelopsdev.paganrebirth.extractor

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.data.XForm
import io.github.michelelopsdev.paganrebirth.engine.render.turn.Model
import io.github.michelelopsdev.paganrebirth.engine.render.turn.TurnModels
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * I modelli della vista girata (docs/32, blocco 20-2) di tutte le shape e tutti i fotogrammi, diritti e specchiati,
 * uguali a quelli di turnview.rs di PaganRebuild (programma di prova nel container, sugli stessi dati): tipo, numero
 * di cubetti, posti e colori, la cosa in otto direzioni, il pavimento accostato. Usa la cartella estratta
 * games/u8/estratto; senza, il test non fa nulla.
 */
class RealTurnModelsTest {
    private val folder = File("../games/u8/estratto")

    private fun game(): ExtractedGame? {
        if (!folder.resolve("catalog.json").isFile) return null
        return assertIs<Opening.Ready>(ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() }).game
    }

    private fun decode(png: ByteArray): IntArray? {
        val image = ImageIO.read(ByteArrayInputStream(png)) ?: return null
        return image.getRGB(0, 0, image.width, image.height, null, 0, image.width)
    }

    /** Le righe del programma di prova: "shape fotogramma specchiato ottodirezioni modello". */
    private fun lines(game: ExtractedGame): String = buildString {
        val black = game.colours[0]
        // (Nelle shape traslucide gli indici 8-14 sono colori semitrasparenti; il Rust tiene l'indice: si confronta
        // col colore della palette di quell'indice.)
        val blends = (8 until 15).associateBy { XForm.DEFAULT.blendColor(it)!! }
        fun rgb(c: Int): Long = ((blends[c]?.let { game.colours[it] } ?: c) and 0xFFFFFF).toLong()
        for (n in 0 until 2048) {
            val sheet = game.spriteSheet(n, ::decode) ?: continue
            if (n >= game.typeFlags.count) continue
            val info = game.typeFlags[n]
            val frames = sheet.frames.indices.map { sheet.framePixels(it) }
            val eight = TurnModels.turnsWithView(frames)
            for (fr in frames.indices) for (flipped in listOf(false, true)) {
                val line = when (val m = TurnModels.build(frames, info, fr, flipped, black)) {
                    null -> "none"
                    is Model.Upright -> "up ${m.offsetX} ${m.offsetY} ${"%08x".format(m.middle.toRawBits())}"
                    is Model.Cubes -> {
                        var h = 1469598103934665603L // (FNV-1a a 64 bit)
                        for (i in 0 until m.size) for (v in longArrayOf(m.dx[i].toLong(), m.dy[i].toLong(), m.dz[i].toLong(), rgb(m.colour[i]))) {
                            h = (h xor v) * 1099511628211L
                        }
                        val pad = info.footpad(flipped)
                        val inner = if (pad.x >= 8 && pad.y >= 8) TurnModels.inner(m, 5, pad.x, pad.y).size else 0
                        "cubes ${m.size} ${"%016x".format(h)} $inner"
                    }
                }
                append("$n $fr ${if (flipped) 1 else 0} ${if (eight) 1 else 0} $line\n")
            }
        }
    }

    @Test
    fun `modelli uguali al rust`() {
        val game = game() ?: return
        val text = lines(game)
        System.getenv("PAGAN_TURN_MODELS")?.let { File(it).writeText(text) }
        val sha = MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
        assertTrue(text.lines().size > 40000)
        assertEquals(RUST_SHA256, sha)
    }

    private companion object {
        /** L'impronta delle 42.900 righe del programma di prova Rust (con turnview.rs di PaganRebuild 0.7.0). */
        const val RUST_SHA256 = "174808b69eb5af9a8c847ae764bb91e196da567e72bdd4bbf1f8147eb2303c79"
    }
}
