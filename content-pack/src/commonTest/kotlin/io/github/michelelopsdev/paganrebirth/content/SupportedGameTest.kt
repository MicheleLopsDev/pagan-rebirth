package io.github.michelelopsdev.paganrebirth.content

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SupportedGameTest {
    private val game = SupportedGame.bundled().single { it.id == "u8-212-en-cd" }

    @Test
    fun englishCdHas22RequiredAnd9OptionalFiles() {
        assertEquals(22, game.requiredFiles.size)
        assertEquals(9, game.optionalFiles.size)
        assertTrue(game.optionalFiles.all { it.path.startsWith("SOUND/E") })
    }

    @Test
    fun everyDigestIs64LowercaseHexDigits() {
        assertTrue(game.files.all { it.sha256.matches(Regex("[0-9a-f]{64}")) })
    }

    @Test
    fun beforePatchSizesAreTheOnesOfVersion2_11() {
        assertEquals(1_209_018L, game.beforePatch["USECODE/EUSECODE.FLX"])
        assertEquals(1_403_648L, game.beforePatch["STATIC/FIXED.DAT"])
    }
}
