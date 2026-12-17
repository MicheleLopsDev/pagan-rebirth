package io.github.michelelopsdev.paganrebirth.ui

import io.github.michelelopsdev.paganrebirth.content.ExtractedGame
import io.github.michelelopsdev.paganrebirth.content.Opening
import io.github.michelelopsdev.paganrebirth.engine.game.Aim
import io.github.michelelopsdev.paganrebirth.engine.world.Point
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Il salto mirato (docs/45): il punto sotto il puntatore va al motore solo con un salto mirato; la vista lo trova. */
class AimedJumpTest {
    private val folder = File("../games/u8/estratto")

    @Test
    fun `un salto mirato porta il punto e la direzione del puntatore, uno normale no`() {
        val c = Controls()
        c.aimAt = { x, y -> Aim(Point(x, y, 0), 7) }
        c.pointAt(300, 100, 320, 200)
        c.jump(aimed = true)
        val aimed = c.input()
        assertTrue(aimed.jump)
        assertEquals(Aim(Point(300, 100, 0), 7), aimed.aim)
        assertEquals(Controls.facing(Controls.aim(300, 100, 320, 200).first), aimed.dir)
        c.jump()
        val plain = c.input()
        assertTrue(plain.jump)
        assertNull(plain.aim)
        assertNull(c.input().aim)
    }

    @Test
    fun `sulla scena di Devon il punto sotto il puntatore e sulla cima di una cosa`() {
        if (!folder.resolve("catalog.json").isFile) return
        val opening = ExtractedGame.open { folder.resolve(it).takeIf(File::isFile)?.readBytes() }
        val view = WorldView((opening as Opening.Ready).game)
        view.render(640, 400)
        assertNotNull(view.aimPoint(320, 200))
        val tops = (0 until 400 step 20).flatMap { y -> (0 until 640 step 20).mapNotNull { x -> view.aimPoint(x, y) } }.count { it.on != 0 }
        assertTrue(tops > 50, "punti sulla cima di qualcosa: $tops")
        // (L'anello: qualche punto vicino all'Avatar è a portata di salto, quelli lontani no.)
        val game = assertNotNull(view.session.game)
        val avatar = assertNotNull(game.avatar)
        val points = (0 until 400 step 8).flatMap { y -> (0 until 640 step 8).mapNotNull { x -> view.aimPoint(x, y) } }
        val reached = points.count { avatar.leapReaches(game.world, it) }
        assertTrue(reached in 1 until points.size, "a portata $reached di ${points.size}")
    }
}
