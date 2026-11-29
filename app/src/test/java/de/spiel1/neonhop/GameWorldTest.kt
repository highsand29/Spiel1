package de.spiel1.neonhop

import de.spiel1.neonhop.GameWorld.Companion.CHECKPOINT_DISTANCE
import de.spiel1.neonhop.GameWorld.Companion.COINS_PER_LIFE
import de.spiel1.neonhop.GameWorld.Companion.GROUND_Y
import de.spiel1.neonhop.GameWorld.Companion.PLAYER_SIZE
import de.spiel1.neonhop.GameWorld.Companion.PLAYER_X
import de.spiel1.neonhop.GameWorld.Companion.START_LIVES
import de.spiel1.neonhop.GameWorld.Event
import de.spiel1.neonhop.GameWorld.Obstacle
import de.spiel1.neonhop.GameWorld.Phase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameWorldTest {
    private val dt = 1 / 60f
    private fun newWorld() = GameWorld(Random(42)).apply { setViewport(2000f, 1000f) }
    private fun playing() = newWorld().apply { pressJump(); releaseJump() }

    /** Läuft ohne Hindernisse, bis die Strecke erreicht ist. */
    private fun GameWorld.runTo(distance: Float) {
        while (this.distance < distance) {
            placeObstacleForTest(Obstacle(1000f, 0.1f, 0.1f))
            update(dt)
        }
    }

    /** Lässt den Spieler direkt in einen Block laufen. */
    private fun GameWorld.crash() {
        placeObstacleForTest(Obstacle(PLAYER_X + 0.1f, 0.06f, 0.1f))
        while (phase == Phase.PLAYING) update(dt)
    }

    private fun GameWorld.waitAndTap() {
        repeat(70) { update(dt) }
        pressJump(); releaseJump()
    }

    @Test fun firstTapStartsGameWithFiveLives() {
        val w = newWorld()
        assertEquals(Phase.MENU, w.phase)
        w.pressJump()
        assertEquals(Phase.PLAYING, w.phase)
        assertEquals(START_LIVES, w.lives)
        assertEquals(5, START_LIVES)
    }

    @Test fun doubleJumpButNoTripleJump() {
        val w = playing()
        assertTrue(w.pressJump()); w.releaseJump()
        assertTrue(w.pressJump()); w.releaseJump()
        assertFalse(w.pressJump())
    }

    @Test fun playerLandsAgainAfterJump() {
        val w = playing()
        w.placeObstacleForTest(Obstacle(100f, 0.1f, 0.1f))
        w.pressJump()
        repeat(10) { w.update(dt) }
        assertTrue(w.playerY < GROUND_Y - PLAYER_SIZE)
        repeat(120) { w.update(dt) }
        assertEquals(GROUND_Y - PLAYER_SIZE, w.playerY, 1e-4f)
        assertEquals(0, w.jumpsUsed)
    }

    @Test fun jumpingOverBlockSurvives() {
        val w = playing()
        w.placeObstacleForTest(Obstacle(PLAYER_X + 0.3f, 0.06f, 0.08f))
        repeat(12) { w.update(dt) }
        w.pressJump()
        repeat(90) { assertFalse(w.update(dt)) }
        assertEquals(Phase.PLAYING, w.phase)
    }

    @Test fun walkingUnderFloatingBarSurvives() {
        val w = playing()
        w.placeObstacleForTest(Obstacle(PLAYER_X + 0.2f, 0.4f, 0.05f, floating = true))
        repeat(120) { assertFalse(w.update(dt)) }
    }

    @Test fun crashCostsOneLifeAndShowsCrashScreen() {
        val w = playing()
        w.crash()
        assertEquals(Phase.CRASHED, w.phase)
        assertEquals(START_LIVES - 1, w.lives)
        assertTrue(Event.CRASH in w.events)
    }

    @Test fun afterCrashPlayerRestartsAtLastCheckpointAndKeepsCoins() {
        val w = playing()
        w.runTo(CHECKPOINT_DISTANCE * 2 + 3f) // zwei Speicherpunkte passiert
        assertEquals(CHECKPOINT_DISTANCE * 2, w.checkpointDistance, 1e-3f)
        assertTrue(Event.CHECKPOINT in w.events)
        // Münze einsammeln
        w.coinList += GameWorld.Coin(PLAYER_X + PLAYER_SIZE / 2, GROUND_Y - PLAYER_SIZE / 2)
        w.update(dt)
        assertEquals(1, w.coins)
        val scoreBefore = w.score

        w.crash()
        w.waitAndTap()
        assertEquals(Phase.PLAYING, w.phase)
        assertEquals(CHECKPOINT_DISTANCE * 2, w.distance, 1e-3f)
        assertEquals(1, w.coins)
        assertTrue("Punkte dürfen beim Zurücksetzen nicht sinken", w.score >= scoreBefore)
        assertTrue(w.obstacles.isEmpty() || w.obstacles.all { it.x > w.viewWidth })
    }

    @Test fun tenCoinsGiveAnExtraLife() {
        val w = playing()
        repeat(COINS_PER_LIFE) {
            w.coinList += GameWorld.Coin(PLAYER_X + PLAYER_SIZE / 2, GROUND_Y - PLAYER_SIZE / 2)
            w.update(dt)
        }
        assertEquals(COINS_PER_LIFE, w.coins)
        assertEquals(START_LIVES + 1, w.lives)
        assertTrue(Event.EXTRA_LIFE in w.events)
    }

    @Test fun gameOverOnlyWhenAllLivesAreLost() {
        val w = playing()
        repeat(START_LIVES - 1) {
            w.crash()
            assertEquals(Phase.CRASHED, w.phase)
            w.waitAndTap()
        }
        w.crash()
        assertEquals(Phase.GAME_OVER, w.phase)
        assertEquals(0, w.lives)
        assertNull("Nach Game Over gibt es nichts fortzusetzen", w.savedRun())
        // Neues Spiel: wieder volle Leben, Münzen weg, ganz vorne
        w.waitAndTap()
        assertEquals(Phase.PLAYING, w.phase)
        assertEquals(START_LIVES, w.lives)
        assertEquals(0, w.coins)
        assertEquals(0f, w.distance, 1e-4f)
    }

    @Test fun restartIsBlockedRightAfterCrash() {
        val w = playing()
        w.crash()
        w.pressJump()
        assertEquals(Phase.CRASHED, w.phase)
        repeat(50) { w.update(dt) } // ~0,8 s: noch gesperrt
        assertFalse(w.canRestart)
        w.pressJump()
        assertEquals(Phase.CRASHED, w.phase)
        repeat(15) { w.update(dt) }
        assertTrue(w.canRestart)
        w.pressJump()
        assertEquals(Phase.PLAYING, w.phase)
    }

    @Test fun savedRunCanBeResumedLater() {
        val w = playing()
        w.runTo(CHECKPOINT_DISTANCE + 2f)
        w.coinList += GameWorld.Coin(PLAYER_X + PLAYER_SIZE / 2, GROUND_Y - PLAYER_SIZE / 2)
        w.update(dt)
        w.crash()
        val saved = w.savedRun()
        assertNotNull(saved)

        // "App neu gestartet"
        val w2 = newWorld()
        w2.resumeRun(saved!!)
        assertEquals(Phase.PLAYING, w2.phase)
        assertEquals(START_LIVES - 1, w2.lives)
        assertEquals(1, w2.coins)
        assertEquals(CHECKPOINT_DISTANCE, w2.distance, 1e-3f)
        assertEquals(w.score, w2.score)
    }

    @Test fun pauseAndResume() {
        val w = playing()
        w.pause(); assertEquals(Phase.PAUSED, w.phase)
        w.pressJump(); assertEquals(Phase.PLAYING, w.phase)
    }

    @Test fun scoreGrowsWithDistanceAndSpeedIsCapped() {
        val w = playing()
        w.runTo(1f)
        assertTrue(w.score > 0)
        assertTrue(w.speed <= GameWorld.MAX_SPEED)
    }

    @Test fun simulationRunsLongWithoutCrashingAndSpawnsObstacles() {
        val w = playing()
        var seen = 0
        repeat(60 * 120) {
            if (w.phase != Phase.PLAYING) w.start()
            w.update(dt)
            seen = maxOf(seen, w.obstacles.size)
        }
        assertTrue(seen > 0)
    }
}
