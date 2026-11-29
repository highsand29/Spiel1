package de.spiel1.neonhop

import de.spiel1.neonhop.GameWorld.Companion.GROUND_Y
import de.spiel1.neonhop.GameWorld.Companion.PLAYER_X
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameWorldTest {
    private fun newWorld() = GameWorld(Random(42)).apply { setViewport(2000f, 1000f) }

    @Test fun firstTapStartsGame() {
        val w = newWorld()
        assertEquals(GameWorld.Phase.MENU, w.phase)
        w.pressJump()
        assertEquals(GameWorld.Phase.PLAYING, w.phase)
    }

    @Test fun doubleJumpButNoTripleJump() {
        val w = newWorld(); w.pressJump(); w.releaseJump()
        assertTrue(w.pressJump()); w.releaseJump()
        assertTrue(w.pressJump()); w.releaseJump()
        assertFalse(w.pressJump())
    }

    @Test fun playerLandsAgainAfterJump() {
        val w = newWorld(); w.pressJump(); w.releaseJump()
        w.placeObstacleForTest(GameWorld.Obstacle(100f, 0.1f, 0.1f))
        w.pressJump()
        repeat(10) { w.update(1 / 60f) }
        assertTrue(w.playerY < GROUND_Y - GameWorld.PLAYER_SIZE)
        repeat(120) { w.update(1 / 60f) }
        assertEquals(GROUND_Y - GameWorld.PLAYER_SIZE, w.playerY, 1e-4f)
        assertEquals(0, w.jumpsUsed)
    }

    @Test fun runningIntoBlockEndsGame() {
        val w = newWorld(); w.pressJump(); w.releaseJump()
        w.placeObstacleForTest(GameWorld.Obstacle(PLAYER_X + 0.3f, 0.06f, 0.1f))
        var died = false
        repeat(120) { if (w.update(1 / 60f)) died = true }
        assertTrue(died)
        assertEquals(GameWorld.Phase.GAME_OVER, w.phase)
    }

    @Test fun jumpingOverBlockSurvives() {
        val w = newWorld(); w.pressJump(); w.releaseJump()
        w.placeObstacleForTest(GameWorld.Obstacle(PLAYER_X + 0.3f, 0.06f, 0.08f))
        repeat(12) { w.update(1 / 60f) } // anlaufen
        w.pressJump() // voll halten
        repeat(90) { assertFalse(w.update(1 / 60f)) }
        assertEquals(GameWorld.Phase.PLAYING, w.phase)
    }

    @Test fun walkingUnderFloatingBarSurvives() {
        val w = newWorld(); w.pressJump(); w.releaseJump()
        w.placeObstacleForTest(GameWorld.Obstacle(PLAYER_X + 0.2f, 0.4f, 0.05f, floating = true))
        repeat(120) { assertFalse(w.update(1 / 60f)) }
    }

    @Test fun scoreGrowsWithDistanceAndSpeedIsCapped() {
        val w = newWorld(); w.pressJump(); w.releaseJump()
        w.placeObstacleForTest(GameWorld.Obstacle(1000f, 0.1f, 0.1f))
        repeat(60) { w.update(1 / 60f) }
        assertTrue(w.score > 0)
        assertTrue(w.speed <= GameWorld.MAX_SPEED)
    }

    @Test fun simulationRunsLongWithoutCrashingAndSpawnsObstacles() {
        val w = newWorld(); w.pressJump(); w.releaseJump()
        var seen = 0
        repeat(60 * 120) {
            if (w.phase == GameWorld.Phase.GAME_OVER) w.start()
            w.update(1 / 60f)
            seen = maxOf(seen, w.obstacles.size)
        }
        assertTrue(seen > 0)
    }

    @Test fun gameOverOnlyAfterCollision() {
        val w = newWorld(); w.pressJump(); w.releaseJump()
        w.placeObstacleForTest(GameWorld.Obstacle(1000f, 0.1f, 0.1f))
        repeat(600) { w.update(1 / 60f); assertEquals(GameWorld.Phase.PLAYING, w.phase) }
        w.pause(); assertEquals(GameWorld.Phase.PAUSED, w.phase)
        w.pressJump(); assertEquals(GameWorld.Phase.PLAYING, w.phase)
    }

    @Test fun restartIsBlockedRightAfterDeath() {
        val w = newWorld(); w.pressJump(); w.releaseJump()
        w.placeObstacleForTest(GameWorld.Obstacle(PLAYER_X + 0.1f, 0.06f, 0.1f))
        while (w.phase == GameWorld.Phase.PLAYING) w.update(1 / 60f)
        w.pressJump()
        assertEquals(GameWorld.Phase.GAME_OVER, w.phase)
        repeat(50) { w.update(1 / 60f) } // ~0,8 s: noch gesperrt
        assertFalse(w.canRestart)
        w.pressJump()
        assertEquals(GameWorld.Phase.GAME_OVER, w.phase)
        repeat(15) { w.update(1 / 60f) }
        assertTrue(w.canRestart)
        w.pressJump()
        assertEquals(GameWorld.Phase.PLAYING, w.phase)
        assertFalse(w.canRestart)
    }
}
