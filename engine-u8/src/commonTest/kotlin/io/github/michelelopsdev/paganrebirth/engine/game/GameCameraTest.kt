package io.github.michelelopsdev.paganrebirth.engine.game

import kotlin.test.Test
import kotlin.test.assertEquals

/** La scivolata della telecamera arrotonda come il fork (Rust: le metà lontano da zero). */
class GameCameraTest {
    @Test
    fun `le meta si arrotondano lontano da zero`() {
        assertEquals(listOf(1, 3, -1, -3, 0, 0), listOf(0.5f, 2.5f, -0.5f, -2.5f, 0.49999997f, -0.49999997f).map(GameCamera::roundHalfAway))
    }
}
