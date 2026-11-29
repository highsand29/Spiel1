package de.spiel1.neonhop

import androidx.compose.ui.geometry.Offset
import de.spiel1.neonhop.GameWorld.Companion.PLAYER_X
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Fingerposition ↔ Spiellogik muss in jeder Lage stimmen (sonst steuert das Fliegen falsch herum). */
class ViewTransformTest {
    private val w = 2160f
    private val h = 1000f

    private fun world(setup: (GameWorld) -> Unit = {}) =
        GameWorld(Random(1)).apply { setViewport(w, h); effects = false; start(); setup(this) }

    private fun settle(g: GameWorld) = repeat(120) { g.obstacles.removeAll { !it.isTrigger }; g.update(1 / 60f) }

    private fun roundTrip(g: GameWorld) {
        val vt = ViewTransform(g, w, h)
        for (y in listOf(0.1f, 0.3f, 0.5f, 0.75f)) {
            val screen = vt.toScreen(PLAYER_X, y)
            assertEquals("y=$y", y, vt.toLogicalY(screen), 1e-4f)
        }
    }

    @Test fun normal() {
        val g = world()
        roundTrip(g)
        val vt = ViewTransform(g, w, h)
        // ohne Transformation: Bildschirm = Logik
        assertEquals(Offset(PLAYER_X * h, 0.4f * h), vt.toScreen(PLAYER_X, 0.4f))
        assertEquals(0.4f, vt.toLogicalY(Offset(123f, 0.4f * h)), 1e-5f)
    }

    @Test fun gravityFlippedFingerHigherOnScreenMeansCloserToNewFloor() {
        val g = world { it.placeObstacleForTest(GameWorld.Obstacle.gate(PLAYER_X + 0.2f, GameWorld.Kind.GRAVITY)) }
        settle(g)
        assertTrue(g.gravityFlipped)
        roundTrip(g)
        val vt = ViewTransform(g, w, h)
        // Boden ist jetzt oben: Finger weit oben = logisch nah am Boden (großes y)
        assertTrue(vt.toLogicalY(Offset(500f, 0.25f * h)) > vt.toLogicalY(Offset(500f, 0.7f * h)))
    }

    @Test fun mirrored() {
        val g = world { it.placeObstacleForTest(GameWorld.Obstacle.reverse(PLAYER_X + 0.2f)) }
        settle(g)
        assertTrue(g.mirrored)
        roundTrip(g)
        val vt = ViewTransform(g, w, h)
        assertTrue("Spieler steht rechts", vt.toScreen(PLAYER_X, 0.5f).x > w / 2)
    }

    @Test fun shaftUpLogicalUpIsScreenLeft() {
        val g = world { it.placeObstacleForTest(GameWorld.Obstacle.gate(PLAYER_X + 0.2f, GameWorld.Kind.SHAFT_UP)) }
        settle(g)
        assertEquals(1f, g.shaftBlend, 1e-6f)
        roundTrip(g)
        val vt = ViewTransform(g, w, h)
        assertTrue(vt.toScreen(PLAYER_X, 0.3f).x < vt.toScreen(PLAYER_X, 0.7f).x)
        // Finger weiter links = höher (kleineres logisches y)
        assertTrue(vt.toLogicalY(Offset(300f, 500f)) < vt.toLogicalY(Offset(1200f, 500f)))
    }

    @Test fun shaftDownLogicalUpIsScreenRight() {
        val g = world { it.placeObstacleForTest(GameWorld.Obstacle.gate(PLAYER_X + 0.2f, GameWorld.Kind.SHAFT_DOWN)) }
        settle(g)
        roundTrip(g)
        val vt = ViewTransform(g, w, h)
        assertTrue(vt.toScreen(PLAYER_X, 0.3f).x > vt.toScreen(PLAYER_X, 0.7f).x)
    }
}
