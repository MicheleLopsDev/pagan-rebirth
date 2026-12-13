package io.github.michelelopsdev.paganrebirth.content

import io.github.michelelopsdev.paganrebirth.engine.data.GameFiles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** Una copia finta con file piccoli, per provare il verificatore senza i file del gioco. */
class GameVerifierTest {
    private val shapes = "forme".encodeToByteArray()
    private val usecode = "usecode 2.12".encodeToByteArray()
    private val speech = "parlato".encodeToByteArray()

    private val fakeGame = SupportedGame(
        id = "finto",
        title = "Finto",
        version = "2.12",
        language = "en",
        files = listOf(
            expected("STATIC/U8SHAPES.FLX", shapes),
            expected("USECODE/EUSECODE.FLX", usecode),
            expected("SOUND/E44.FLX", speech, optional = true),
        ),
        beforePatch = mapOf("USECODE/EUSECODE.FLX" to 3L),
    )
    private val verifier = GameVerifier(listOf(fakeGame))

    private fun expected(path: String, bytes: ByteArray, optional: Boolean = false) =
        ExpectedFile(path, bytes.size.toLong(), sha256Hex(bytes), optional)

    @Test
    fun completeCopyIsRecognized() {
        val result = verifier.verify(
            GameFiles(mapOf("static/u8shapes.flx" to shapes, "USECODE/EUSECODE.FLX" to usecode, "SOUND/E44.FLX" to speech)),
        )
        assertEquals(Verification.Recognized(fakeGame, emptyList()), result)
    }

    @Test
    fun missingSpeechIsOnlyAWarning() {
        val result = verifier.verify(GameFiles(mapOf("STATIC/U8SHAPES.FLX" to shapes, "USECODE/EUSECODE.FLX" to usecode)))
        assertEquals(Verification.Recognized(fakeGame, listOf("SOUND/E44.FLX")), result)
    }

    @Test
    fun missingRequiredFileIsReported() {
        val result = verifier.verify(GameFiles(mapOf("STATIC/U8SHAPES.FLX" to shapes)))
        assertEquals(Verification.MissingFiles(fakeGame, listOf("USECODE/EUSECODE.FLX")), result)
    }

    @Test
    fun changedFileIsReported() {
        val changed = "usecode 2.13".encodeToByteArray()
        val result = verifier.verify(GameFiles(mapOf("STATIC/U8SHAPES.FLX" to shapes, "USECODE/EUSECODE.FLX" to changed)))
        assertEquals(Verification.DifferentFiles(fakeGame, listOf("USECODE/EUSECODE.FLX")), result)
    }

    @Test
    fun beforePatchSizeAsksForThePatch() {
        val oldUsecode = "old".encodeToByteArray()
        val result = verifier.verify(GameFiles(mapOf("STATIC/U8SHAPES.FLX" to shapes, "USECODE/EUSECODE.FLX" to oldUsecode)))
        assertEquals(Verification.NeedsPatch(fakeGame, listOf("USECODE/EUSECODE.FLX")), result)
    }

    @Test
    fun folderWithoutShapesIsNotUltima8() {
        val result = verifier.verify(GameFiles(mapOf("ENGLISH/STATIC/U8SHAPES.FLX" to shapes)))
        assertIs<Verification.NotUltima8>(result)
    }
}
