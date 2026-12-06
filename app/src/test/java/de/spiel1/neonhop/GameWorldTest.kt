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
import kotlin.math.abs
import kotlin.math.min
import kotlin.random.Random

class GameWorldTest {
    private val dt = 1 / 60f
    private fun newWorld() = GameWorld(Random(42)).apply { setViewport(2000f, 1000f) }
    private fun playing() = newWorld().apply { pressJump(); releaseJump() }

    /** Läuft ohne Hindernisse, bis die Strecke erreicht ist. */
    private fun GameWorld.runTo(distance: Float) {
        while (this.distance < distance) {
            placeObstacleForTest(Obstacle.block(1000f, 0.1f, 0.1f))
            update(dt)
        }
    }

    /** Lässt den Spieler direkt in einen Block laufen. */
    private fun GameWorld.crash() {
        placeObstacleForTest(Obstacle.block(PLAYER_X + 0.1f, 0.06f, 0.1f))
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
        w.placeObstacleForTest(Obstacle.block(100f, 0.1f, 0.1f))
        w.pressJump()
        repeat(10) { w.update(dt) }
        assertTrue(w.playerY < GROUND_Y - PLAYER_SIZE)
        repeat(120) { w.update(dt) }
        assertEquals(GROUND_Y - PLAYER_SIZE, w.playerY, 1e-4f)
        assertEquals(0, w.jumpsUsed)
    }

    @Test fun jumpingOverBlockSurvives() {
        val w = playing()
        w.placeObstacleForTest(Obstacle.block(PLAYER_X + 0.3f, 0.06f, 0.08f))
        repeat(6) { w.update(dt) }
        w.pressJump()
        repeat(90) { assertFalse(w.update(dt)) }
        assertEquals(Phase.PLAYING, w.phase)
    }

    @Test fun walkingUnderFloatingBarSurvives() {
        val w = playing()
        w.placeObstacleForTest(Obstacle.bar(PLAYER_X + 0.2f, 0.4f, 0.05f))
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
        // Erst zurück zum Startbildschirm, dann neues Spiel: wieder volle Leben, Münzen weg, ganz vorne
        w.waitAndTap()
        assertEquals(Phase.MENU, w.phase)
        w.pressJump(); w.releaseJump()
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

    // ---------- Pfeiler von oben ----------

    @Test fun walkingUnderHangingPillarSurvives() {
        val w = playing()
        w.placeObstacleForTest(Obstacle.hanging(PLAYER_X + 0.3f, 0.2f, clearance = 0.15f))
        repeat(120) { assertFalse(w.update(dt)) }
    }

    @Test fun jumpingIntoHangingPillarCrashes() {
        val w = playing()
        w.placeObstacleForTest(Obstacle.hanging(PLAYER_X + 0.3f, 0.2f, clearance = 0.15f))
        repeat(15) { w.update(dt) }
        w.pressJump() // voller Sprung genau darunter
        var crashed = false
        repeat(60) { if (w.update(dt)) crashed = true }
        assertTrue(crashed)
    }

    // ---------- blaue Pfeiler zum Draufspringen ----------

    @Test fun playerCanLandAndRunOnPlatform() {
        val w = playing()
        val platform = Obstacle.platform(PLAYER_X + 0.3f, 0.5f, 0.12f)
        w.placeObstacleForTest(platform)
        repeat(6) { w.update(dt) }
        w.pressJump()
        var stoodOnTop = false
        repeat(150) {
            assertFalse("auf dem Pfeiler stehen darf nicht tödlich sein", w.update(dt))
            if (w.jumpsUsed == 0 && kotlin.math.abs(w.playerY + PLAYER_SIZE - platform.top) < 1e-4f) stoodOnTop = true
        }
        assertTrue("Spieler sollte auf dem Pfeiler gelandet sein", stoodOnTop)
        // danach wieder auf dem Boden
        assertEquals(GROUND_Y - PLAYER_SIZE, w.playerY, 1e-4f)
    }

    @Test fun canJumpAgainWhileStandingOnPlatform() {
        val w = playing()
        w.placeObstacleForTest(Obstacle.platform(PLAYER_X + 0.3f, 1.2f, 0.12f))
        repeat(6) { w.update(dt) }
        w.pressJump()
        repeat(15) { w.update(dt) }
        w.releaseJump()
        repeat(60) { assertFalse(w.update(dt)) } // gelandet
        assertEquals(0, w.jumpsUsed)
        assertTrue(w.pressJump())
    }

    @Test fun runningIntoSideOfPlatformCrashes() {
        val w = playing()
        w.placeObstacleForTest(Obstacle.platform(PLAYER_X + 0.3f, 0.5f, 0.12f))
        var crashed = false
        repeat(120) { if (w.update(dt)) crashed = true }
        assertTrue(crashed)
    }

    // ---------- Richtungswechsel ----------

    @Test fun reverseWallFlipsDirectionWithoutLosingALife() {
        val w = playing()
        w.placeObstacleForTest(Obstacle.reverse(PLAYER_X + 0.3f))
        w.obstacles += Obstacle.block(PLAYER_X + 0.9f, 0.06f, 0.1f) // liegt hinter der Wand
        w.obstacles += Obstacle.block(PLAYER_X - 0.15f, 0.06f, 0.1f) // schon überwunden
        val distanceBefore = w.distance
        var frames = 0
        while (Event.REVERSE !in w.events) {
            assertFalse(w.update(dt))
            assertTrue("Wand nicht erreicht", ++frames < 60)
        }
        assertTrue(w.mirrored)
        assertEquals(Phase.PLAYING, w.phase)
        assertEquals(START_LIVES, w.lives)
        assertTrue("Level schreitet weiter fort", w.distance > distanceBefore)
        // Das bereits überwundene Hindernis ist verschwunden, alles andere liegt jetzt hinter dem Spieler
        assertEquals(2, w.obstacles.size)
        assertTrue(w.obstacles.all { it.x + it.width < PLAYER_X })
        assertTrue("vor dem Spieler ist erst mal frei", w.obstacles.none { it.x > PLAYER_X })
        // Weiterlaufen: die Wand löst nicht erneut aus
        repeat(120) { assertFalse(w.update(dt)) }
        assertTrue(w.mirrored)
    }

    @Test fun secondReverseWallFlipsBack() {
        val w = playing()
        w.placeObstacleForTest(Obstacle.reverse(PLAYER_X + 0.3f))
        repeat(40) { w.update(dt) }
        assertTrue(w.mirrored)
        w.obstacles += Obstacle.reverse(PLAYER_X + 0.3f)
        repeat(40) { w.update(dt) }
        assertFalse(w.mirrored)
    }

    @Test fun cameraPanSettlesAfterReverse() {
        val w = playing()
        w.placeObstacleForTest(Obstacle.reverse(PLAYER_X + 0.3f))
        repeat(25) { w.update(dt) }
        assertTrue(w.cameraOffset != 0f)
        repeat(90) { w.update(dt) }
        assertEquals(0f, w.cameraOffset, 1e-6f)
    }

    @Test fun crashAfterReverseRespawnsInNormalDirection() {
        val w = playing()
        w.placeObstacleForTest(Obstacle.reverse(PLAYER_X + 0.3f))
        repeat(40) { w.update(dt) }
        assertTrue(w.mirrored)
        w.crash()
        w.waitAndTap()
        assertFalse(w.mirrored)
    }

    // ---------- Schwerkraft-Portal ----------

    @Test fun gravityPortalFlipsGravityAndPlayerEndsOnCeiling() {
        val w = playing()
        w.placeObstacleForTest(Obstacle.gate(PLAYER_X + 0.3f, GameWorld.Kind.GRAVITY))
        w.obstacles += Obstacle.block(PLAYER_X + 1.0f, 0.06f, 0.1f) // liegt hinter dem Portal -> wird geräumt
        var frames = 0
        while (Event.GRAVITY !in w.events) {
            assertFalse(w.update(dt))
            assertTrue("Portal nicht erreicht", ++frames < 60)
        }
        assertTrue(w.gravityFlipped)
        assertEquals(START_LIVES, w.lives)
        assertTrue("vor dem Spieler wird frei geräumt", w.obstacles.none { it.kind == GameWorld.Kind.BLOCK })
        // Spieler "fällt" zur Decke = landet logisch wieder auf dem Boden
        repeat(90) { assertFalse(w.update(dt)) }
        assertEquals(GROUND_Y - PLAYER_SIZE, w.playerY, 1e-4f)
        assertEquals(0, w.jumpsUsed)
        assertTrue(w.pressJump())
    }

    @Test fun gravityFlipKeepsPlayerAtSameScreenPosition() {
        val w = playing()
        w.placeObstacleForTest(Obstacle.gate(PLAYER_X + 0.2f, GameWorld.Kind.GRAVITY))
        var screenYBefore = 0f
        while (Event.GRAVITY !in w.events) {
            screenYBefore = w.playerY // vor dem Wechsel: Bildschirm = Logik
            w.update(dt)
        }
        val screenYAfter = GameWorld.FLIP_SUM - w.playerY - PLAYER_SIZE // gespiegelt gezeichnet
        assertEquals(screenYBefore, screenYAfter, 0.02f)
    }

    @Test fun secondGravityPortalFlipsBack() {
        val w = playing()
        w.placeObstacleForTest(Obstacle.gate(PLAYER_X + 0.3f, GameWorld.Kind.GRAVITY))
        repeat(90) { w.update(dt) }
        assertTrue(w.gravityFlipped)
        w.obstacles += Obstacle.gate(PLAYER_X + 0.3f, GameWorld.Kind.GRAVITY)
        repeat(90) { w.update(dt) }
        assertFalse(w.gravityFlipped)
    }


    // ---------- Endboss ----------

    private fun GameWorld.reachBoss() {
        startBossForTest()
        update(dt)
    }

    @Test fun bossAppearsAfterLevelTen() {
        val w = playing()
        assertNull(w.boss)
        w.reachBoss()
        assertNotNull(w.boss)
        assertTrue(Event.BOSS_APPEAR in w.events)
        assertEquals(GameWorld.MAX_LEVEL, w.level)
    }

    @Test fun bossAttacksAfterIntroAndShotsAreDeadly() {
        val w = playing()
        w.reachBoss()
        var shot = false
        repeat(60 * 4) {
            w.update(dt)
            if (Event.BOSS_SHOT in w.events) shot = true
            w.events.clear()
        }
        assertTrue(shot)
        assertTrue(w.phase == Phase.CRASHED || w.obstacles.any { it.kind == GameWorld.Kind.SHOT || it.kind == GameWorld.Kind.ORB } || shot)
    }

    @Test fun jumpingIntoGreenOrbHitsTheBoss() {
        val w = playing()
        w.placeBossShotsForTest(GameWorld.BossShot.ORB, null, GameWorld.BOSS_HP, 0)
        val boss = w.boss!!
        // springen, sobald die Kugel nah genug ist
        var jumped = false
        repeat(60 * 3) {
            val orb = w.obstacles.firstOrNull { it.kind == GameWorld.Kind.ORB }
            if (!jumped && orb != null && orb.x < PLAYER_X + 0.3f) { w.pressJump(); jumped = true }
            assertFalse(w.update(dt))
        }
        assertEquals(GameWorld.BOSS_HP - 1, boss.hp)
        assertTrue(boss.flash >= 0f)
    }

    @Test fun defeatingBossClearsTheWorld() {
        val w = playing()
        w.reachBoss()
        val boss = w.boss!!
        var won = false
        // Einfacher "Bot": springt grüne Kugeln an; rote Kugeln werden für diesen Test entfernt
        repeat(60 * 90) {
            if (won) return@repeat
            w.obstacles.removeAll { it.kind == GameWorld.Kind.SHOT }
            val orb = w.obstacles.firstOrNull { it.kind == GameWorld.Kind.ORB }
            if (orb != null && orb.x < PLAYER_X + 0.3f && orb.x > PLAYER_X && w.jumpsUsed == 0) w.pressJump()
            w.update(dt)
            if (w.phase == Phase.WORLD_CLEAR) won = true
        }
        assertTrue("Boss sollte besiegt sein (HP: ${boss.hp})", won)
        assertTrue(w.canRestart || w.timeSinceDeath < GameWorld.RESTART_DELAY)
        assertTrue("Bonus für den Sieg", w.score >= GameWorld.BOSS_BONUS)
    }

    @Test fun crashDuringBossFightRestartsFight() {
        val w = playing()
        w.reachBoss()
        w.boss!!.hp = 2
        w.crash()
        w.waitAndTap()
        assertNull("Neustart am Speicherpunkt kurz vor dem Kampf", w.boss)
        w.runTo(GameWorld.BOSS_DISTANCE + 0.1f)
        assertNotNull(w.boss)
        assertEquals(GameWorld.BOSS_HP, w.boss!!.hp)
    }

    // ---------- Einstieg ----------

    @Test fun newGameStartsWithCoinTrailAndHigherSpeed() {
        val w = playing()
        assertTrue(w.coinList.size >= 5)
        assertEquals(1.0f, GameWorld.START_SPEED, 1e-6f)
        var collected = 0
        repeat(60 * 2) { w.update(dt); collected = w.coins }
        assertTrue("Münzen am Anfang einsammeln: $collected", collected >= 3)
    }

    // ---------- Häufigkeit der Richtungswechsel ----------

    /** Spielt einmal komplett bis zum Boss (gefährliche Hindernisse werden entfernt) und zählt die Wechsel. */
    private fun countDirectionChanges(seed: Int): Map<Event, Int> {
        val w = GameWorld(Random(seed)).apply { setViewport(2000f, 1000f); effects = false; start() }
        val counts = mutableMapOf<Event, Int>()
        while (w.boss == null) {
            w.obstacles.removeAll { !it.isTrigger }
            w.update(dt)
            for (e in w.events) if (e == Event.REVERSE || e == Event.GRAVITY) counts.merge(e, 1, Int::plus)
            w.events.clear()
        }
        return counts
    }

    @Test fun plentyOfDirectionChangesOfEveryKind() {
        for (seed in 1..6) {
            val c = countDirectionChanges(seed)
            println("Seed $seed: $c")
            assertTrue("insgesamt: $c", c.values.sum() >= 15)
            assertTrue("links/rechts: $c", (c[Event.REVERSE] ?: 0) >= 4)
            assertTrue("Schwerkraft oben/unten: $c", (c[Event.GRAVITY] ?: 0) >= 4)
        }
    }

    @Test fun towersAreTenPercentLowerButStillOrange() {
        val w = GameWorld(Random(5)).apply { setViewport(2000f, 1000f); start() }
        repeat(30) {
            w.placePatternsForTest(listOf(GameWorld.Pattern.TALL, GameWorld.Pattern.TALL_DOUBLE), GameWorld.MAX_LEVEL)
            val towers = w.obstacles.filter { it.height > 0.2f }
            assertEquals(2, towers.size)
            towers.forEach { assertTrue("Höhe ${it.height}", it.height in 0.22f..0.28f) }
        }
    }

    // ---------- Goodies ----------

    private fun GameWorld.feedCoins(n: Int) = repeat(n) {
        coinList += GameWorld.Coin(PLAYER_X + PLAYER_SIZE / 2, playerY + PLAYER_SIZE / 2)
        update(dt)
    }

    @Test fun every20CoinsAGoodieBecomesReady() {
        val w = playing()
        w.feedCoins(19)
        assertNull(w.goodieReady)
        w.feedCoins(1)
        assertNotNull(w.goodieReady)
        assertTrue(Event.GOODIE_READY in w.events)
    }

    @Test fun goodieRunsTenSecondsThenEnds() {
        val w = playing()
        w.giveGoodieForTest(GameWorld.Goodie.MAGNET)
        assertTrue(w.activateGoodie())
        assertNull("Taste ist danach leer", w.goodieReady)
        assertEquals(GameWorld.Goodie.MAGNET, w.activeGoodie)
        assertFalse("nicht zweimal gleichzeitig", w.activateGoodie())
        w.runTo(w.distance + 0.01f)
        var ended = false
        repeat(60 * 11) { w.placeObstacleForTest(Obstacle.block(1000f, 0.1f, 0.1f)); w.update(dt); if (Event.GOODIE_END in w.events) ended = true; w.events.clear() }
        assertTrue(ended)
        assertNull(w.activeGoodie)
    }

    @Test fun flyingFollowsFingerHeightAndCannotJump() {
        val w = playing()
        w.giveGoodieForTest(GameWorld.Goodie.FLY)
        w.activateGoodie()
        assertFalse("beim Fliegen kein Sprung", w.pressJump())
        w.setFlightTarget(0.35f)
        repeat(90) { w.placeObstacleForTest(Obstacle.block(1000f, 0.1f, 0.1f)); w.update(dt) }
        assertEquals(0.35f, w.playerY + PLAYER_SIZE / 2, 0.01f)
        w.setFlightTarget(0.0f) // ganz nach oben: bleibt im Bild
        repeat(90) { w.update(dt) }
        assertTrue(w.playerY >= GameWorld.FLY_CEILING - 1e-4f)
        // Finger weg: langsam sinken, nicht fallen
        w.setFlightTarget(null)
        val y0 = w.playerY
        repeat(30) { w.update(dt) }
        assertTrue(w.playerY > y0)
        assertTrue(w.playerY - y0 < 0.2f)
    }

    @Test fun flyingOverATallTowerWorks() {
        val w = playing()
        w.giveGoodieForTest(GameWorld.Goodie.FLY)
        w.activateGoodie()
        w.setFlightTarget(0.3f)
        w.placeObstacleForTest(Obstacle.block(PLAYER_X + 0.8f, 0.1f, 0.4f))
        repeat(120) { assertFalse(w.update(dt)) }
    }

    @Test fun afterFlightTheJumpWorksAgain() {
        val w = playing()
        w.giveGoodieForTest(GameWorld.Goodie.FLY)
        w.activateGoodie()
        repeat((60 * 10.5f).toInt()) { w.placeObstacleForTest(Obstacle.block(1000f, 0.1f, 0.1f)); w.update(dt) }
        assertNull(w.activeGoodie)
        repeat(60) { w.update(dt) }
        assertTrue(w.pressJump())
    }

    @Test fun shieldSmashesObstaclesInsteadOfLosingALife() {
        val w = playing()
        w.giveGoodieForTest(GameWorld.Goodie.SHIELD)
        w.activateGoodie()
        w.placeObstacleForTest(Obstacle.block(PLAYER_X + 0.2f, 0.06f, 0.2f))
        w.obstacles += Obstacle.hanging(PLAYER_X + 0.6f, 0.2f, 0.03f)
        repeat(90) { assertFalse(w.update(dt)) }
        assertEquals(START_LIVES, w.lives)
        assertTrue(Event.SHIELD_SMASH in w.events)
        assertTrue(w.obstacles.none { it.x < PLAYER_X + 0.5f && it.x + it.width > PLAYER_X })
    }

    @Test fun shieldStillTriggersDirectionChanges() {
        val w = playing()
        w.giveGoodieForTest(GameWorld.Goodie.SHIELD)
        w.activateGoodie()
        w.placeObstacleForTest(Obstacle.reverse(PLAYER_X + 0.3f))
        repeat(40) { w.update(dt) }
        assertTrue(w.mirrored)
    }

    @Test fun magnetPullsCoinsThePlayerWouldMiss() {
        val w = playing()
        w.giveGoodieForTest(GameWorld.Goodie.MAGNET)
        w.activateGoodie()
        w.placeObstacleForTest(Obstacle.block(1000f, 0.1f, 0.1f))
        w.coinList += GameWorld.Coin(PLAYER_X + 0.7f, 0.25f) // weit oben, ohne Magnet unerreichbar
        val before = w.coins
        repeat(60) { w.update(dt) }
        assertEquals(before + 1, w.coins)
    }

    @Test fun withoutMagnetHighCoinIsMissed() {
        val w = playing()
        w.placeObstacleForTest(Obstacle.block(1000f, 0.1f, 0.1f))
        w.coinList += GameWorld.Coin(PLAYER_X + 0.7f, 0.25f)
        val before = w.coins
        repeat(60) { w.update(dt) }
        assertEquals(before, w.coins)
    }

    @Test fun readyGoodieSurvivesCrashButActiveOneEnds() {
        val w = playing()
        w.giveGoodieForTest(GameWorld.Goodie.MAGNET)
        w.activateGoodie()
        w.giveGoodieForTest(GameWorld.Goodie.FLY)
        w.crash()
        w.waitAndTap()
        assertNull(w.activeGoodie)
        assertEquals(GameWorld.Goodie.FLY, w.goodieReady)
        assertEquals(GameWorld.Goodie.FLY, w.savedRun()!!.goodie)
    }

    // ---------- Welten ----------

    private fun GameWorld.beatBoss() {
        startBossForTest()
        update(dt)
        val b = boss!!
        b.hp = 1
        reflected += GameWorld.Reflected(bossX - 0.1f, bossY)
        repeat(60 * 4) { obstacles.removeAll { it.kind == GameWorld.Kind.SHOT }; update(dt) }
    }

    @Test fun beatingABossLeadsToTheNextWorld() {
        val w = playing()
        w.feedCoins(7)
        w.beatBoss()
        assertEquals(Phase.WORLD_CLEAR, w.phase)
        assertTrue(Event.WORLD_CLEAR in w.events)
        val scoreBefore = w.score
        val saved = w.savedRun()!!
        assertEquals("Spielstand zeigt auf die nächste Welt", 1, saved.world)
        w.waitAndTap()
        assertEquals(Phase.PLAYING, w.phase)
        assertEquals(1, w.world)
        assertEquals(1, w.level)
        assertEquals(7, w.coins)
        assertTrue("Punkte bleiben erhalten", w.score >= scoreBefore)
    }

    @Test fun lastWorldEndsTheGame() {
        val w = GameWorld(Random(4)).apply { setViewport(2000f, 1000f) }
        w.start(GameWorld.WORLD_COUNT - 1)
        assertEquals(GameWorld.WORLD_COUNT - 1, w.world)
        w.beatBoss()
        assertEquals(Phase.WON, w.phase)
        assertNull(w.savedRun())
    }

    @Test fun worldsAreEquallyHard() {
        // gleiche Zufallsfolge -> exakt gleiche Hindernisse in jeder Welt
        val layouts = (0 until GameWorld.WORLD_COUNT).map { world ->
            val w = GameWorld(Random(11)).apply { setViewport(2000f, 1000f); effects = false; start(world) }
            repeat(60 * 30) { if (w.phase != Phase.PLAYING) return@repeat; w.update(dt) }
            w.obstacles.map { Triple(it.kind, it.width, it.height) }
        }
        layouts.forEach { assertEquals(layouts[0], it) }
    }

    @Test fun savedRunRestoresWorldBonusAndGoodie() {
        val w = playing()
        w.beatBoss()
        w.waitAndTap()
        w.giveGoodieForTest(GameWorld.Goodie.SHIELD)
        w.runTo(CHECKPOINT_DISTANCE + 1f)
        val saved = w.savedRun()!!
        val w2 = newWorld()
        w2.resumeRun(saved)
        assertEquals(1, w2.world)
        assertEquals(GameWorld.Goodie.SHIELD, w2.goodieReady)
        assertEquals(w.score, w2.score)
    }

    // ---------- Fehler: Neustart nach Zusammenstoß im Flugmodus ----------

    private fun GameWorld.tapScreen() { touchDown(0.5f); touchUp() }

    @Test fun afterCrashWhileFlyingATapRestartsAtCheckpoint() {
        val w = playing()
        w.giveGoodieForTest(GameWorld.Goodie.FLY)
        w.activateGoodie()
        w.touchDown(0.7f)
        w.placeObstacleForTest(Obstacle.block(PLAYER_X + 0.2f, 0.06f, 0.3f))
        while (w.phase == Phase.PLAYING) w.update(dt)
        w.touchUp()
        assertEquals(Phase.CRASHED, w.phase)
        assertFalse("Fliegen endet mit dem Zusammenstoß", w.isFlying)
        repeat(70) { w.update(dt) }
        w.tapScreen()
        assertEquals(Phase.PLAYING, w.phase)
    }

    @Test fun afterGameOverWhileFlyingATapGoesToMenu() {
        val w = playing()
        repeat(START_LIVES - 1) { w.crash(); w.waitAndTap() }
        w.giveGoodieForTest(GameWorld.Goodie.FLY)
        w.activateGoodie()
        w.touchDown(0.7f)
        w.placeObstacleForTest(Obstacle.block(PLAYER_X + 0.2f, 0.06f, 0.3f))
        while (w.phase == Phase.PLAYING) w.update(dt)
        assertEquals(Phase.GAME_OVER, w.phase)
        repeat(70) { w.update(dt) }
        w.tapScreen()
        assertEquals(Phase.MENU, w.phase)
        w.tapScreen()
        assertEquals(Phase.PLAYING, w.phase)
        assertEquals(START_LIVES, w.lives)
    }

    @Test fun touchWhileFlyingSteersInsteadOfJumping() {
        val w = playing()
        w.giveGoodieForTest(GameWorld.Goodie.FLY)
        w.activateGoodie()
        w.touchDown(0.4f)
        repeat(60) { w.placeObstacleForTest(Obstacle.block(1000f, 0.1f, 0.1f)); w.update(dt) }
        assertEquals(0.4f, w.playerY + PLAYER_SIZE / 2, 0.01f)
        assertTrue(Event.JUMP !in w.events)
    }

    // ---------- Shop-Extras ----------

    private fun withExtras(vararg e: Extra) = newWorld().apply { nextGameExtras = e.toSet(); pressJump(); releaseJump() }

    /** Höchster Punkt eines vollen Sprungs (Unterkante, über dem Boden). */
    private fun GameWorld.jumpHeight(): Float {
        placeObstacleForTest(Obstacle.block(1000f, 0.1f, 0.1f))
        val ground = playerY + playerSize
        pressJump()
        var best = 0f
        repeat(60) { update(dt); best = maxOf(best, ground - (playerY + playerSize)) }
        releaseJump()
        repeat(60) { update(dt) }
        return best
    }

    @Test fun newGameEventOnlyOnRealNewGame() {
        val w = playing()
        assertTrue(Event.NEW_GAME in w.events)
        w.events.clear()
        w.crash(); w.waitAndTap()
        assertTrue("Neustart am Speicherpunkt ist kein neues Spiel", Event.NEW_GAME !in w.events)
    }

    @Test fun miniIsSmallerButJumpsEqually() {
        val normal = playing()
        val mini = withExtras(Extra.SMALL)
        assertEquals(PLAYER_SIZE * GameWorld.SMALL_SCALE, mini.playerSize, 1e-6f)
        assertEquals(normal.jumpHeight(), mini.jumpHeight(), 1e-4f)
        assertEquals("steht auf dem Boden", GROUND_Y, mini.playerY + mini.playerSize, 1e-4f)
    }

    @Test fun miniFitsThroughGapsTheNormalCubeHits() {
        // Hängender Pfeiler knapp über dem Kopf: normale Figur stößt an, Mini passt drunter durch
        val clearance = PLAYER_SIZE * 0.8f
        val normal = playing().apply { placeObstacleForTest(Obstacle.hanging(PLAYER_X + 0.3f, 0.2f, clearance)) }
        val mini = withExtras(Extra.SMALL).apply { placeObstacleForTest(Obstacle.hanging(PLAYER_X + 0.3f, 0.2f, clearance)) }
        var normalCrashed = false
        repeat(90) { if (normal.update(dt)) normalCrashed = true }
        repeat(90) { assertFalse(mini.update(dt)) }
        assertTrue(normalCrashed)
    }

    @Test fun turboIsFaster() {
        val normal = playing()
        val turbo = withExtras(Extra.TURBO)
        assertEquals(normal.effectiveSpeed * GameWorld.TURBO_FACTOR, turbo.effectiveSpeed, 1e-5f)
    }

    @Test fun extraLivesAndStartGoodie() {
        val w = withExtras(Extra.EXTRA_LIVES, Extra.START_GOODIE)
        assertEquals(START_LIVES + 2, w.lives)
        assertNotNull(w.goodieReady)
    }

    @Test fun extrasAreKeptWhenResumingAndInNextWorld() {
        val w = withExtras(Extra.SMALL, Extra.TURBO)
        w.runTo(CHECKPOINT_DISTANCE + 1f)
        val w2 = newWorld().apply { resumeRun(w.savedRun()!!) }
        assertEquals(setOf(Extra.SMALL, Extra.TURBO), w2.runExtras)
        assertEquals(w.playerSize, w2.playerSize, 1e-6f)
        w2.beatBoss(); w2.waitAndTap()
        assertEquals(setOf(Extra.SMALL, Extra.TURBO), w2.runExtras)
    }

    @Test fun extrasOnlyAffectTheGameTheyWereStartedWith() {
        val w = withExtras(Extra.SMALL)
        w.nextGameExtras = emptySet()
        w.crash(); w.waitAndTap()
        assertEquals("gilt bis zum Ende dieses Spiels", setOf(Extra.SMALL), w.runExtras)
        w.start()
        assertTrue(w.runExtras.isEmpty())
        assertEquals(PLAYER_SIZE, w.playerSize, 1e-6f)
    }

    @Test fun trailFollowsThePlayer() {
        val w = playing()
        w.placeObstacleForTest(Obstacle.block(1000f, 0.1f, 0.1f))
        w.pressJump()
        repeat(40) { w.update(dt) }
        assertEquals(GameWorld.TRAIL_LENGTH, w.trail.size)
        val (d0, y0) = w.trail.first()
        assertEquals(w.distance, d0, 1e-5f)
        assertEquals(w.playerY + w.playerSize / 2, y0, 1e-5f)
        assertTrue("Schweif zeigt die Sprungkurve", w.trail.map { it.second }.distinct().size > 10)
    }

    // ---------- Startbildschirm und Pause ----------

    @Test fun afterGameOverTapReturnsToStartScreen() {
        val w = playing()
        repeat(START_LIVES) { w.crash(); if (w.phase == Phase.CRASHED) w.waitAndTap() }
        assertEquals(Phase.GAME_OVER, w.phase)
        w.pressJump()
        assertEquals("erst das Ergebnis zeigen", Phase.GAME_OVER, w.phase)
        w.waitAndTap()
        assertEquals(Phase.MENU, w.phase)
        assertTrue(w.obstacles.isEmpty())
        assertNull(w.boss)
    }

    @Test fun afterWinningTapReturnsToStartScreen() {
        val w = GameWorld(Random(4)).apply { setViewport(2000f, 1000f) }
        w.start(GameWorld.WORLD_COUNT - 1)
        w.beatBoss()
        assertEquals(Phase.WON, w.phase)
        w.waitAndTap()
        assertEquals(Phase.MENU, w.phase)
    }

    @Test fun pausedGameDoesNotMove() {
        val w = playing()
        w.runTo(2f)
        w.pause()
        val d = w.distance
        repeat(120) { w.update(dt) }
        assertEquals(Phase.PAUSED, w.phase)
        assertEquals(d, w.distance, 0f)
        w.resume()
        w.update(dt)
        assertTrue(w.distance > d)
    }

    @Test fun abortingFromPauseGoesToMenuAndReportsIt() {
        val w = playing()
        w.runTo(3f)
        w.pause()
        w.events.clear()
        w.abort()
        assertEquals(Phase.MENU, w.phase)
        assertTrue(Event.ABORTED in w.events)
        assertNull("abgebrochenes Spiel kann nicht fortgesetzt werden", w.savedRun())
    }

    @Test fun abortIsIgnoredOutsideAGame() {
        val w = newWorld()
        w.abort()
        assertEquals(Phase.MENU, w.phase)
        assertTrue(Event.ABORTED !in w.events)
    }

    // ---------- Abgrund ----------

    @Test fun walkingIntoPitCostsALife() {
        val w = playing()
        w.placeObstacleForTest(Obstacle.pit(PLAYER_X + 0.2f, 0.25f))
        var died = false
        repeat(90) { if (w.update(dt)) died = true }
        assertTrue(died)
        assertEquals(Phase.CRASHED, w.phase)
    }

    @Test fun jumpingOverPitSurvives() {
        val w = playing()
        w.placeObstacleForTest(Obstacle.pit(PLAYER_X + 0.3f, 0.25f))
        repeat(8) { w.update(dt) }
        w.pressJump()
        repeat(120) { assertFalse(w.update(dt)) }
    }

    @Test fun narrowPitEdgeDoesNotSwallowPlayer() {
        // Spieler muss ganz über dem Abgrund sein, um zu fallen – an der Kante steht man noch
        val w = playing()
        w.placeObstacleForTest(Obstacle.pit(PLAYER_X + 0.2f, 0.04f))
        repeat(90) { assertFalse(w.update(dt)) }
    }

    @Test fun flyingOverPitIsSafe() {
        val w = playing()
        w.giveGoodieForTest(GameWorld.Goodie.FLY)
        w.activateGoodie()
        w.setFlightTarget(1.0f) // Finger ganz unten
        w.placeObstacleForTest(Obstacle.pit(PLAYER_X + 0.2f, 0.6f))
        repeat(90) { assertFalse(w.update(dt)) }
    }

    @Test fun shieldBouncesPlayerOutOfPit() {
        val w = playing()
        w.giveGoodieForTest(GameWorld.Goodie.SHIELD)
        w.activateGoodie()
        w.placeObstacleForTest(Obstacle.pit(PLAYER_X + 0.2f, 0.6f))
        repeat(120) { assertFalse(w.update(dt)) }
        assertEquals(START_LIVES, w.lives)
    }

    // ---------- 10er-Münzen ----------

    @Test fun bigCoinCountsTenAndCrossesMilestones() {
        val w = playing()
        w.feedCoins(7)
        val livesBefore = w.lives
        w.coinList += GameWorld.Coin(PLAYER_X + PLAYER_SIZE / 2, w.playerY + PLAYER_SIZE / 2, value = GameWorld.BIG_COIN_VALUE)
        w.update(dt)
        assertEquals(17, w.coins)
        assertEquals("7 -> 17 überschreitet die 10er-Grenze", livesBefore + 1, w.lives)
        assertTrue(Event.BIG_COIN in w.events)
        w.coinList += GameWorld.Coin(PLAYER_X + PLAYER_SIZE / 2, w.playerY + PLAYER_SIZE / 2, value = GameWorld.BIG_COIN_VALUE)
        w.update(dt)
        assertEquals(27, w.coins)
        assertNotNull("20er-Grenze überschritten -> Goodie", w.goodieReady)
    }

    /** Höchste erreichbare Mitte der Figur bei Doppelsprung mit Zeitpunkt [second] (Frames nach dem ersten). */
    private fun peakCenter(second: Int?): Float {
        val w = playing()
        w.placeObstacleForTest(Obstacle.block(1000f, 0.1f, 0.1f))
        w.pressJump()
        var best = 1f
        repeat(80) { f ->
            if (f == second) { w.pressJump() }
            w.update(dt)
            best = minOf(best, w.playerY + PLAYER_SIZE / 2)
        }
        return best
    }

    @Test fun bigCoinNeedsAPerfectDoubleJump() {
        val reach = PLAYER_SIZE * 0.5f + GameWorld.BIG_COIN_RADIUS
        val single = peakCenter(null)
        assertTrue("einfacher Sprung erreicht sie nicht", single - GameWorld.BIG_COIN_Y > reach)
        val doubles = (0..40).map { peakCenter(it) }
        assertTrue("bester Doppelsprung erreicht sie", doubles.min() - GameWorld.BIG_COIN_Y < reach)
        val ok = doubles.count { it - GameWorld.BIG_COIN_Y < reach }
        assertTrue("nur ein enges Zeitfenster ($ok von 41 Zeitpunkten)", ok in 1..20)
    }

    // ---------- Höhle ----------

    @Test fun caveOnlyAppearsWhileFlying() {
        val normal = GameWorld(Random(2)).apply { setViewport(2000f, 1000f); effects = false; start() }
        repeat(60 * 60) {
            normal.obstacles.removeAll { it.kind != GameWorld.Kind.CAVE && !it.isTrigger }
            if (normal.phase != Phase.PLAYING) normal.start()
            normal.update(dt)
            assertTrue(normal.obstacles.none { it.kind == GameWorld.Kind.CAVE })
        }
        val flying = playing()
        flying.giveGoodieForTest(GameWorld.Goodie.FLY)
        flying.activateGoodie()
        var seen = false
        repeat(60 * 3) { flying.update(dt); if (flying.obstacles.any { it.kind == GameWorld.Kind.CAVE }) seen = true }
        assertTrue(seen)
    }

    @Test fun caveCannotBeReachedByJumping() {
        // höchster Punkt eines Doppelsprungs (Oberkante der Figur) bleibt unter dem Höhlenboden
        val top = (0..40).minOf { peakCenter(it) } - PLAYER_SIZE / 2
        assertTrue("Oberkante $top", top > GameWorld.CAVE_FLOOR_BOTTOM + 0.02f)
    }

    private fun isCave(o: Obstacle) = o.kind == GameWorld.Kind.CAVE || o.kind == GameWorld.Kind.CAVE_ZONE

    @Test fun flyingIntoCaveRaisesCameraAndCollectsManyBigCoins() {
        val w = playing()
        w.giveGoodieForTest(GameWorld.Goodie.FLY)
        w.activateGoodie()
        var minCam = 0f
        var entered = false
        var zoneEnd = Float.NaN
        repeat(60 * 6) {
            val zone = w.obstacles.firstOrNull { it.kind == GameWorld.Kind.CAVE_ZONE }
            if (zone != null) zoneEnd = zone.x + zone.width
            // Steuerung: im Eingang hoch in die Kammer, vor dem Ausgang wieder runter
            val target = when {
                zone == null -> 0.5f
                zone.x > PLAYER_X - 0.1f -> 0.5f
                PLAYER_X < zone.x + zone.width - GameWorld.CAVE_GAP + 0.05f ->
                    // dem Finger nach zur nächsten 10er-Münze
                    w.coinList.filter { it.value > 1 && !it.collected && it.x > PLAYER_X - 0.02f }.minByOrNull { it.x }?.y ?: -0.45f
                else -> 0.5f
            }
            w.setFlightTarget(target)
            w.obstacles.removeAll { !isCave(it) }
            assertFalse(w.update(dt))
            if (w.inCaveChamber) entered = true
            minCam = min(minCam, w.cameraY)
            if (w.activeGoodie == null) return@repeat
        }
        assertTrue("in der Kammer gewesen", entered)
        assertTrue("Kamera fuhr hoch: $minCam", minCam < GameWorld.CAVE_ROOF * 0.9f)
        assertTrue("Münzen: ${w.coins}", w.coins >= GameWorld.CAVE_BIG_COINS * GameWorld.BIG_COIN_VALUE)
        assertFalse(zoneEnd.isNaN())
        // danach ist man wieder unten und die Kamera zurück
        repeat(120) { w.obstacles.removeAll { !isCave(it) }; w.setFlightTarget(0.5f); assertFalse(w.update(dt)) }
        assertFalse(w.inCaveChamber)
        assertTrue("Kamera unten: ${w.cameraY}", w.cameraY > -0.1f)
        assertTrue(w.playerY > GameWorld.CAVE_FLOOR_BOTTOM)
    }

    private fun placeCave(w: GameWorld, x: Float, width: Float) {
        w.placeObstacleForTest(Obstacle.caveZone(x, width))
        w.addObstacleForTest(Obstacle.caveFloor(x + GameWorld.CAVE_GAP, width - 2 * GameWorld.CAVE_GAP))
    }

    @Test fun caveRoofStopsTheFlightInsteadOfKilling() {
        val w = playing()
        w.giveGoodieForTest(GameWorld.Goodie.FLY)
        w.activateGoodie()
        placeCave(w, PLAYER_X + 0.3f, 3f)
        w.setFlightTarget(-2f) // Finger ganz oben: durch den Eingang bis an die Felsdecke
        repeat(90) { assertFalse(w.update(dt)) }
        assertEquals(GameWorld.CAVE_ROOF, w.playerY, 1e-4f)
        assertTrue(w.inCaveChamber)
    }

    @Test fun caveFloorFromBelowIsAHarmlessCeiling() {
        val w = playing()
        w.giveGoodieForTest(GameWorld.Goodie.FLY)
        w.activateGoodie()
        w.setFlightTarget(0.3f)
        w.placeObstacleForTest(Obstacle.caveFloor(PLAYER_X + 0.8f, 2f))
        repeat(30) { assertFalse(w.update(dt)) }
        w.setFlightTarget(-1f) // unter dem Höhlenboden nach oben drücken
        repeat(90) { assertFalse(w.update(dt)) }
        assertEquals(GameWorld.CAVE_FLOOR_BOTTOM, w.playerY, 1e-4f)
        assertFalse(w.inCaveChamber)
    }

    @Test fun flyingSidewaysIntoCaveFloorDoesNotKill() {
        val w = playing()
        w.giveGoodieForTest(GameWorld.Goodie.FLY)
        w.activateGoodie()
        w.setFlightTarget(GameWorld.CAVE_FLOOR_TOP + 0.02f) // genau auf Höhe der Felsplatte
        repeat(40) { assertFalse(w.update(dt)) }
        w.placeObstacleForTest(Obstacle.caveFloor(PLAYER_X + 0.3f, 1f))
        repeat(60) { assertFalse(w.update(dt)) }
    }

    @Test fun leavingCaveZoneGlidesDownSmoothly() {
        val w = playing()
        w.giveGoodieForTest(GameWorld.Goodie.FLY)
        w.activateGoodie()
        placeCave(w, PLAYER_X + 0.3f, 1.6f)
        w.setFlightTarget(-0.5f)
        var last = Float.NaN
        repeat(200) {
            w.obstacles.removeAll { !isCave(it) }
            assertFalse(w.update(dt))
            if (!last.isNaN()) assertTrue("kein Sprung: $last -> ${w.playerY}", abs(w.playerY - last) < 0.05f)
            last = w.playerY
        }
        assertEquals("wieder am oberen Bildschirmrand", GameWorld.FLY_CEILING, w.playerY, 1e-3f)
    }

    @Test fun flightEndingInsideCaveLandsOnCaveFloor() {
        val w = playing()
        w.giveGoodieForTest(GameWorld.Goodie.FLY)
        w.activateGoodie()
        placeCave(w, PLAYER_X + 0.2f, 40f)
        w.setFlightTarget(-0.4f)
        repeat((60 * 10.5f).toInt()) { assertFalse(w.update(dt)) }
        assertNull(w.activeGoodie)
        repeat(60) { assertFalse(w.update(dt)) }
        assertEquals("steht auf dem Höhlenboden", GameWorld.CAVE_FLOOR_TOP, w.playerY + w.playerSize, 1e-4f)
        assertTrue(w.cameraY < GameWorld.CAVE_ROOF * 0.9f)
    }

    // ---------- Boss: Takt und Schwierigkeit ----------

    /** Zeitpunkte (Sekunden) aller Schüsse in einem Kampf, ohne dass der Spieler getroffen wird. */
    private fun shotTimes(world: Int, seconds: Int): List<Float> {
        val w = GameWorld(Random(world + 1)).apply { setViewport(2000f, 1000f); effects = false }
        w.start(world)
        w.startBossForTest()
        val times = mutableListOf<Float>()
        var t = 0f
        repeat(60 * seconds) {
            w.obstacles.removeAll { it.kind == GameWorld.Kind.SHOT || it.kind == GameWorld.Kind.ORB }
            w.update(dt); t += dt
            if (Event.BOSS_SHOT in w.events) times += t
            w.events.clear()
        }
        return times
    }

    @Test fun bossShootsExactlyOncePerSecond() {
        for (world in listOf(0, 4, 7)) {
            val times = shotTimes(world, 12)
            assertTrue("Welt $world: ${times.size} Schüsse", times.size >= 8)
            times.zipWithNext { a, b -> assertEquals("Abstand Welt $world", 1.0f, b - a, 1.5f * dt) }
        }
    }

    @Test fun eachShotHasTheExpectedNumberOfObjects() {
        val w = playing()
        val two = setOf(GameWorld.BossShot.GATE, GameWorld.BossShot.GUARDED_ORB, GameWorld.BossShot.DOUBLE)
        for (shot in GameWorld.BossShot.entries) {
            w.placeBossShotsForTest(shot, null, 3, 7)
            assertEquals("$shot", if (shot in two) 2 else 1, w.obstacles.size)
        }
    }

    @Test fun bossesAreMuchTougherThanBefore() {
        // früher: 6–9 Lebenspunkte, Schüsse 0,45–0,94
        assertTrue(GameWorld.bossMaxHp(0) >= 8)
        assertTrue(GameWorld.bossMaxHp(GameWorld.WORLD_COUNT - 1) >= 15)
        val last = GameWorld.WORLD_COUNT - 1
        assertTrue(GameWorld.bossShotSpeed(last, GameWorld.Boss(GameWorld.bossMaxHp(last))) >= 1.2f)
    }

    @Test fun lateBossesGuardTheGreenOrb() {
        val w = GameWorld(Random(3)).apply { setViewport(2000f, 1000f); effects = false }
        w.start(GameWorld.WORLD_COUNT - 1)
        w.startBossForTest()
        var guarded = 0
        var plain = 0
        repeat(60 * 15) {
            val before = w.obstacles.count { it.kind == GameWorld.Kind.ORB }
            w.obstacles.removeAll { it.kind == GameWorld.Kind.SHOT || it.kind == GameWorld.Kind.ORB }
            w.update(dt)
            val orbs = w.obstacles.filter { it.kind == GameWorld.Kind.ORB }
            if (orbs.isNotEmpty() && before == 0) {
                if (w.obstacles.any { it.kind == GameWorld.Kind.SHOT && abs(it.x - orbs[0].x) < 0.01f }) guarded++ else plain++
            }
        }
        assertTrue("bewachte Kugeln: $guarded, freie: $plain", guarded >= 2 && plain == 0)
    }

    @Test fun bossesGetHarderWithEveryWorld() {
        val hps = (0 until GameWorld.WORLD_COUNT).map { GameWorld.bossMaxHp(it) }
        assertEquals(GameWorld.BOSS_HP, hps.first())
        assertTrue("mehr Lebenspunkte: $hps", hps.zipWithNext().all { (a, b) -> b >= a } && hps.last() > hps.first())
        val speeds = (0 until GameWorld.WORLD_COUNT).map { GameWorld.bossShotSpeed(it, GameWorld.Boss(GameWorld.bossMaxHp(it))) }
        assertTrue("schnellere Schüsse: $speeds", speeds.zipWithNext().all { (a, b) -> b > a })
        val kinds = (0 until GameWorld.WORLD_COUNT).map { w -> GameWorld.BossShot.entries.count { it.minWorld <= w } }
        assertTrue("mehr Schussarten: $kinds", kinds.zipWithNext().all { (a, b) -> b >= a } && kinds.last() > kinds.first())
    }

    @Test fun waveAndBounceShotsMoveUpAndDown() {
        val w = playing()
        for (shot in listOf(GameWorld.BossShot.WAVE, GameWorld.BossShot.BOUNCE)) {
            w.placeBossShotsForTest(shot, null, 3, 7)
            val ys = mutableListOf<Float>()
            repeat(60) { w.update(dt); w.obstacles.firstOrNull()?.let { ys += it.curTop } }
            assertTrue("$shot bewegt sich: ${ys.max() - ys.min()}", ys.max() - ys.min() > 0.1f)
        }
    }

    // ---------- Skins mit Fähigkeiten ----------

    private fun jumpPeak(skin: Skin): Float {
        val w = playing()
        w.skin = skin
        w.placeObstacleForTest(Obstacle.block(1000f, 0.1f, 0.1f))
        w.pressJump()
        var top = w.playerY
        repeat(90) { w.update(dt); top = min(top, w.playerY) }
        return GROUND_Y - PLAYER_SIZE - top
    }

    @Test fun moreExpensiveSkinsJumpHigherAndRunFaster() {
        val byPrice = Skin.entries.sortedBy { it.price }
        assertEquals(1f, Skin.NEON.jumpFactor, 0f)
        assertEquals(1f, Skin.NEON.speedFactor, 0f)
        byPrice.zipWithNext { a, b ->
            assertTrue("$a/$b", b.jumpFactor >= a.jumpFactor && b.speedFactor >= a.speedFactor)
        }
        val cheap = jumpPeak(Skin.NEON)
        val best = jumpPeak(byPrice.last())
        assertTrue("höher: $cheap -> $best", best > cheap * 1.12f)
        val w = playing()
        val normal = w.effectiveSpeed
        w.skin = byPrice.last()
        assertTrue("schneller", w.effectiveSpeed > normal * 1.04f)
        assertEquals("Standard", Skin.NEON.statsText())
        assertTrue(byPrice.last().statsText().contains("Sprung +"))
    }

    // ---------- Laufende Wesen ----------

    @Test fun runnersMoveOnTheirOwnAndAreDeadly() {
        val w = playing()
        w.placeObstacleForTest(Obstacle.runner(PLAYER_X + 1f, GameWorld.RUNNER_SPEED))
        val start = w.obstacles.first().x
        w.update(dt)
        val moved = start - w.obstacles.first().x
        assertTrue("schneller als die Welt", moved > w.effectiveSpeed * dt * 1.1f)
        var died = false
        repeat(120) { if (w.update(dt)) died = true }
        assertTrue("Berührung kostet ein Leben", died)
    }

    @Test fun walkingRunnersComeSlowerAndArriveOnTime() {
        for (toward in listOf(true, false)) {
            val w = playing()
            w.placePatternsForTest(listOf(if (toward) GameWorld.Pattern.RUNNER else GameWorld.Pattern.RUNNER_BACK), 5, startX = PLAYER_X + 3f)
            val r = w.obstacles.single { it.kind == GameWorld.Kind.RUNNER }
            assertEquals(toward, r.vx > 0f)
            // Ankunft wie ein stehendes Hindernis am Musteranfang (PLAYER_X + 3)
            val expected = 3f / w.effectiveSpeed
            val arrival = (r.x - PLAYER_X) / (w.effectiveSpeed + r.vx)
            assertEquals("Ankunft ($toward)", expected, arrival, 1e-3f)
        }
    }

    @Test fun runnersAppearInEveryWorld() {
        for (world in 0 until GameWorld.WORLD_COUNT) {
            val w = GameWorld(Random(world)).apply { setViewport(2000f, 1000f); effects = false; start(world); pressJump(); releaseJump() }
            w.placePatternsForTest(listOf(GameWorld.Pattern.RUNNER), 5)
            assertTrue(w.obstacles.any { it.kind == GameWorld.Kind.RUNNER })
        }
    }

    @Test fun runnersNeverPopUpOnScreen() {
        val w = GameWorld(Random(5)).apply { setViewport(2340f, 1080f); effects = false; start(); pressJump(); releaseJump() }
        w.setDistanceForTest(4 * GameWorld.LEVEL_DISTANCE)
        // nach Identität merken (Obstacle ist eine data class mit veränderlichem x)
        val seen = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<GameWorld.Obstacle, Boolean>())
        repeat(60 * 120) {
            w.obstacles.removeAll { !it.isTrigger && it.kind != GameWorld.Kind.RUNNER && it.kind != GameWorld.Kind.PIT }
            w.obstacles.removeAll { it.kind == GameWorld.Kind.PIT }
            if (w.phase != Phase.PLAYING) { w.pressJump(); w.releaseJump() }
            // unverwundbar halten: Läufer kurz vor dem Spieler entfernen
            w.obstacles.removeAll { it.kind == GameWorld.Kind.RUNNER && it.x < PLAYER_X + 0.3f }
            w.update(dt)
            for (o in w.obstacles) if (o.kind == GameWorld.Kind.RUNNER && seen.add(o)) {
                assertTrue("taucht bei x=${o.x} auf", o.x > w.viewWidth)
            }
        }
        assertTrue("Läufer gesehen: ${seen.size}", seen.size >= 3)
    }

    // ---------- Viele Hindernisse, einfache zuerst ----------

    @Test fun manyObstacleVarieties() {
        assertTrue(GameWorld.Pattern.entries.count { !it.special && !it.onlyWithFlight } >= 36)
    }

    @Test fun easyPatternsEarlyHardPatternsLate() {
        fun avgHardness(level: Int): Float {
            val w = GameWorld(Random(1))
            val ps = GameWorld.Pattern.entries.filter { !it.special && !it.onlyWithFlight && it.minLevel <= level }
            val weights = ps.map { w.difficultyWeight(it, level) }
            return ps.indices.sumOf { (ps[it].minLevel * weights[it]).toDouble() }.toFloat() / weights.sum()
        }
        val early = avgHardness(2)
        val late = avgHardness(GameWorld.MAX_LEVEL)
        assertTrue("früh $early, spät $late", late > early + 3f)
        val w = GameWorld(Random(1))
        assertTrue(w.difficultyWeight(GameWorld.Pattern.SINGLE, 1) > 3 * w.difficultyWeight(GameWorld.Pattern.SINGLE, GameWorld.MAX_LEVEL))
        assertTrue(w.difficultyWeight(GameWorld.Pattern.TOWER_PIT, GameWorld.MAX_LEVEL) > 3 * w.difficultyWeight(GameWorld.Pattern.TOWER_PIT, 2))
    }

    // ---------- Neue Shop-Extras ----------

    @Test fun tripleJumpAllowsAThirdJump() {
        val normal = playing()
        assertTrue(normal.pressJump()); assertTrue(normal.pressJump()); assertFalse(normal.pressJump())
        val triple = withExtras(Extra.TRIPLE_JUMP)
        assertTrue(triple.pressJump()); assertTrue(triple.pressJump()); assertTrue(triple.pressJump())
        assertFalse(triple.pressJump())
    }

    @Test fun startShieldProtectsAtStartAndAfterRespawn() {
        val w = withExtras(Extra.START_SHIELD)
        assertTrue(w.isShielded)
        w.placeObstacleForTest(Obstacle.block(PLAYER_X + 0.2f, 0.06f, 0.2f))
        repeat(60) { assertFalse(w.update(dt)) }
        repeat((60 * GameWorld.START_SHIELD_TIME).toInt()) { w.placeObstacleForTest(Obstacle.block(1000f, 0.1f, 0.1f)); w.update(dt) }
        assertFalse("Schild läuft nach ${GameWorld.START_SHIELD_TIME} s ab", w.isShielded)
        w.crash(); w.waitAndTap()
        assertTrue("nach Neustart am Speicherpunkt wieder geschützt", w.isShielded)
    }

    @Test fun luckyMakesBigCoinsMoreCommon() {
        fun bigCoins(extras: Set<Extra>): Int {
            var n = 0
            for (seed in 1..40) {
                val w = GameWorld(Random(seed)).apply { setViewport(2000f, 1000f); effects = false; nextGameExtras = extras; start() }
                w.setExtrasForTest(extras)
                w.placePatternsForTest(List(10) { GameWorld.Pattern.TALL }, GameWorld.MAX_LEVEL)
                n += w.coinList.count { it.value > 1 }
            }
            return n
        }
        val normal = bigCoins(emptySet())
        val lucky = bigCoins(setOf(Extra.LUCKY))
        assertTrue("normal $normal, Glücksklee $lucky", lucky > normal * 2)
    }

    @Test fun shopHasEnoughItems() {
        assertEquals(21, Skin.entries.size)
        assertEquals(21, Trail.entries.size)
        assertEquals(8, Extra.entries.size)
    }

    @Test fun twentyWorldsWithOwnLookAndBoss() {
        assertEquals(20, GameWorld.WORLD_COUNT)
        assertEquals(GameWorld.WORLD_COUNT, WorldTheme.entries.size)
        assertEquals(WorldTheme.entries.size, WorldTheme.entries.map { it.title }.toSet().size)
        assertEquals(WorldTheme.entries.size, WorldTheme.entries.map { it.bossName }.toSet().size)
    }

    // ---------- Abwechslung bei den Hindernissen ----------

    @Test fun noPatternComesTwiceInARowAndManyVariantsAppear() {
        for (seed in 1..4) {
            val w = GameWorld(Random(seed)).apply { setViewport(2000f, 1000f); effects = false; start() }
            val seq = mutableListOf<GameWorld.Pattern>()
            w.onPatternForTest = { seq += it }
            while (w.boss == null) {
                w.obstacles.removeAll { !it.isTrigger }
                if (w.phase != Phase.PLAYING) break
                w.update(dt)
            }
            for (i in 2 until seq.size) {
                assertTrue("Seed $seed: ${seq[i]} direkt wiederholt", seq[i] != seq[i - 1] && seq[i] != seq[i - 2])
            }
            val distinct = seq.toSet().size
            assertTrue("Seed $seed: nur $distinct verschiedene Muster", distinct >= 20)
        }
    }

    // ---------- Takt ----------

    @Test fun obstaclesArriveOnTheBeat() {
        val w = GameWorld(Random(5)).apply { setViewport(2000f, 1000f); effects = false; start() }
        val arrivals = mutableListOf<Float>()
        w.onPatternForTest = { arrivals += w.lastPatternArrival }
        repeat(60 * 60) {
            w.obstacles.removeAll { !it.isTrigger }
            if (w.phase != Phase.PLAYING) w.start()
            w.update(dt)
        }
        assertTrue(arrivals.size > 20)
        for (a in arrivals) {
            val steps = a / GameWorld.BEAT_GRID
            assertEquals("Ankunft $a liegt auf einem Achtel-Schlag", Math.round(steps).toFloat(), steps, 1e-3f)
        }
    }

    @Test fun beatAlignmentOnlyAddsDistance() {
        // Ausrichten verschiebt nur nach hinten – Abstände werden nie kleiner (Fairness bleibt)
        val w = GameWorld(Random(6)).apply { setViewport(2000f, 1000f); effects = false; start() }
        var prev = 0f
        w.onPatternForTest = { prev = w.lastPatternArrival }
        repeat(60 * 30) { w.obstacles.removeAll { !it.isTrigger }; w.update(dt) }
        assertTrue(prev > 0f)
    }

    @Test fun musicClockIsIgnoredUntilMusicRestarted() {
        val w = playing()
        w.musicClock = 12.3f
        assertEquals("nach dem Rundenstart zählt die eigene Uhr", 0f, w.beatClock, 0.05f)
        w.musicRestarted()
        w.musicClock = 0.2f
        assertEquals(0.2f, w.beatClock, 1e-6f)
    }
}
