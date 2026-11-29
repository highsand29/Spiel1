package de.spiel1.neonhop

import de.spiel1.neonhop.GameWorld.Companion.MAX_LEVEL
import de.spiel1.neonhop.GameWorld.Companion.PLAYER_X
import de.spiel1.neonhop.GameWorld.Pattern
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Prüft mit einer vollständigen Suche über alle Tipp-/Halte-Kombinationen (pro Frame),
 * dass jedes Hindernis-Muster schaffbar ist – auch bei Höchsttempo und kleinstem Abstand.
 */
class FairnessTest {

    /** true, wenn es eine Eingabefolge gibt, mit der der Spieler alle Hindernisse überlebt. */
    private fun solvable(patterns: List<Pattern>, level: Int, seed: Int, allowDoubleJump: Boolean = true): Boolean {
        val w = GameWorld(Random(seed))
        w.effects = false
        w.setViewport(2000f, 1000f)
        w.start()
        w.placePatternsForTest(patterns, level)

        data class Node(val snap: GameWorld.Snapshot, val holding: Boolean)
        var frontier = listOf(Node(w.snapshot(), false))
        val dt = 1 / 60f
        repeat(60 * 12) {
            val next = HashMap<String, Node>()
            for (n in frontier) {
                val actions = if (n.holding) listOf(true, false) else listOf(false, true) // true = Finger unten
                for (down in actions) {
                    w.restore(n.snap)
                    if (down && !n.holding) {
                        if (!allowDoubleJump && w.jumpsUsed > 0) continue
                        w.pressJump()
                    }
                    if (!down && n.holding) w.releaseJump()
                    if (w.update(dt)) continue // gestorben
                    if (w.obstacles.all { it.x + it.width < PLAYER_X }) return true
                    val key = "${(w.playerY * 200).toInt()}|${(w.playerVy * 20).toInt()}|${w.jumpsUsed}|$down"
                    next.putIfAbsent(key, Node(w.snapshot(), down))
                }
            }
            if (next.isEmpty()) return false
            frontier = next.values.toList()
        }
        return false
    }

    @Test fun everyPatternIsSolvableFromItsUnlockLevelToMax() {
        for (p in Pattern.entries) for (level in listOf(p.minLevel, MAX_LEVEL)) for (seed in 1..8) {
            assertTrue("$p auf Level $level (Seed $seed) ist unschaffbar", solvable(listOf(p), level, seed))
        }
    }

    @Test fun everyPairOfPatternsIsSolvableAtMaxLevelWithMinimalGap() {
        for (a in Pattern.entries) for (b in Pattern.entries) for (seed in 1..4) {
            assertTrue("$a gefolgt von $b (Seed $seed) ist unschaffbar", solvable(listOf(a, b), MAX_LEVEL, seed))
        }
    }

    @Test fun towersReallyNeedTheDoubleJump() {
        for (seed in 1..5) {
            assertFalse(solvable(listOf(Pattern.TALL), Pattern.TALL.minLevel, seed, allowDoubleJump = false))
        }
    }

    @Test fun levelRisesWithDistanceAndUnlocksPatterns() {
        val w = GameWorld(Random(3)); w.setViewport(2000f, 1000f); w.start()
        var maxLevel = 1
        var sawBanner = false
        repeat(60 * 400) {
            if (w.phase != GameWorld.Phase.PLAYING) {
                // Sterben ist hier egal: Fortschritt über Testhilfe weiterlaufen lassen
                w.start()
            }
            w.placeObstacleForTest(GameWorld.Obstacle.block(1000f, 0.1f, 0.1f))
            w.update(1 / 60f)
            maxLevel = maxOf(maxLevel, w.level)
            if (GameWorld.Event.LEVEL_UP in w.events) sawBanner = true
            w.events.clear()
        }
        assertTrue("Level erreicht: $maxLevel", maxLevel >= 5)
        assertTrue(sawBanner)
        assertTrue(w.speed <= GameWorld.MAX_SPEED)
    }
}
