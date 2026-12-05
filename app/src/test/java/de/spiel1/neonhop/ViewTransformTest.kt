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

    @Test fun cameraUpInCave() {
        val g = world { it.setCameraYForTest(GameWorld.CAVE_CAMERA) }
        roundTrip(g)
        val vt = ViewTransform(g, w, h)
        // Höhlendecke ist oben am Bildschirm sichtbar, Boden unten verschwunden
        val roof = vt.toScreen(PLAYER_X, GameWorld.CAVE_ROOF).y
        assertTrue(roof in 0f..0.2f * h)
        assertTrue(vt.toScreen(PLAYER_X, GameWorld.GROUND_Y).y > h)
        // Finger am oberen Rand steuert in die Kammer
        assertTrue(vt.toLogicalY(Offset(500f, 0.1f * h)) < GameWorld.CAVE_FLOOR_TOP)
    }

    @Test fun cameraWithGravityFlipRoundTrips() {
        val g = world { it.placeObstacleForTest(GameWorld.Obstacle.gate(PLAYER_X + 0.2f, GameWorld.Kind.GRAVITY)) }
        settle(g)
        g.setCameraYForTest(-0.3f)
        roundTrip(g)
    }
}
