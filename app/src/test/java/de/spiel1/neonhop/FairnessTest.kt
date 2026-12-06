package de.spiel1.neonhop

import de.spiel1.neonhop.GameWorld.BossShot
import de.spiel1.neonhop.GameWorld.Companion.MAX_LEVEL
import de.spiel1.neonhop.GameWorld.Companion.PLAYER_X
import de.spiel1.neonhop.GameWorld.Kind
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

    /**
     * true, wenn es eine Eingabefolge gibt, mit der der Spieler alle gefährlichen Hindernisse überlebt.
     * [setup] legt die Hindernisse in eine frisch gestartete Welt.
     */
    private fun solvable(seed: Int, allowDoubleJump: Boolean = true, setup: (GameWorld) -> Unit): Boolean {
        val w = GameWorld(Random(seed))
        w.effects = false
        w.setViewport(2000f, 1000f)
        w.start()
        setup(w)

        data class Node(val snap: GameWorld.Snapshot, val holding: Boolean)
        var frontier = listOf(Node(w.snapshot(), false))
        val dt = 1 / 60f
        fun done() = w.obstacles.all { it.x + it.width < PLAYER_X || it.kind == Kind.ORB }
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
                    if (w.update(dt)) continue // Leben verloren
                    if (done()) return true
                    val key = "${(w.playerY * 200).toInt()}|${(w.playerVy * 20).toInt()}|${w.jumpsUsed}|$down|${w.gravityFlipped}"
                    next.putIfAbsent(key, Node(w.snapshot(), down))
                }
            }
            if (next.isEmpty()) return false
            frontier = next.values.toList()
        }
        return false
    }

    private fun solvable(
        patterns: List<Pattern>, level: Int, seed: Int, allowDoubleJump: Boolean = true,
        extras: Set<Extra> = emptySet(), skin: Skin = Skin.NEON,
    ) = solvable(seed, allowDoubleJump) {
        it.setExtrasForTest(extras)
        it.skin = skin
        it.placePatternsForTest(patterns, level)
    }

    /** Das Shop-Extra "Schnelligkeit" macht 15 % schneller als das normale Höchsttempo – muss trotzdem fair bleiben. */
    @Test fun everythingIsSolvableWithTurbo() {
        for (p in Pattern.entries) for (seed in 1..3) {
            assertTrue("Turbo: $p (Seed $seed)", solvable(listOf(p), MAX_LEVEL, seed, extras = setOf(Extra.TURBO)))
        }
        for (a in Pattern.entries) for (b in Pattern.entries) {
            assertTrue("Turbo: $a gefolgt von $b", solvable(listOf(a, b), MAX_LEVEL, 1, extras = setOf(Extra.TURBO)))
        }
    }

    /** Der teuerste Skin springt höher und ist schneller – zusammen mit Turbo der schnellste Fall. */
    @Test fun everythingIsSolvableWithBestSkinAndTurbo() {
        val best = Skin.entries.maxBy { it.price }
        for (a in Pattern.entries) for (b in Pattern.entries) {
            assertTrue("Bester Skin + Turbo: $a gefolgt von $b", solvable(listOf(a, b), MAX_LEVEL, 1, extras = setOf(Extra.TURBO), skin = best))
        }
    }

        @Test fun everythingIsSolvableAsMini() {
        for (a in Pattern.entries) for (b in Pattern.entries) {
            assertTrue("Mini: $a gefolgt von $b", solvable(listOf(a, b), MAX_LEVEL, 1, extras = setOf(Extra.SMALL)))
        }
    }

    @Test fun everyPatternIsSolvableFromItsUnlockLevelToMax() {
        for (p in Pattern.entries) for (level in listOf(p.minLevel, MAX_LEVEL)) for (seed in 1..6) {
            assertTrue("$p auf Level $level (Seed $seed) ist unschaffbar", solvable(listOf(p), level, seed))
        }
    }

    @Test fun everyPairOfPatternsIsSolvableAtMaxLevelWithMinimalGap() {
        for (a in Pattern.entries) for (b in Pattern.entries) for (seed in 1..2) {
            assertTrue("$a gefolgt von $b (Seed $seed) ist unschaffbar", solvable(listOf(a, b), MAX_LEVEL, seed))
        }
    }


    /** Jede Welt: jede Folge zweier Schüsse (eine Sekunde Abstand) – mit vollem und fast besiegtem Boss. */
    @Test fun everyPairOfBossShotsIsSurvivableInEveryWorld() {
        for (world in 0 until GameWorld.WORLD_COUNT) {
            val maxHp = GameWorld.bossMaxHp(world)
            val shots = BossShot.entries.filter { it.minWorld <= world }
            for (hp in listOf(maxHp, 1)) for (a in shots) for (b in shots) {
                assertTrue(
                    "Welt ${world + 1}, Boss-HP $hp: $a gefolgt von $b ist unschaffbar",
                    solvable(1) { it.placeBossShotsForTest(a, b, hp, world) },
                )
            }
        }
    }

    /**
     * Das Tor ist wirklich schwierig: mit einem vollen Sprung kommt man nur in einem winzigen Zeitfenster
     * durch die Lücke (beim Aufsteigen) – der sichere Weg ist ein kurzer Hüpfer.
     */
    @Test fun gateShotIsHard() {
        fun survives(jumpAt: Int, releaseAfter: Int?): Boolean {
            val t = GameWorld(Random(1)).apply { setViewport(2000f, 1000f); effects = false; start(); placeBossShotsForTest(BossShot.GATE, null, 1, 3) }
            repeat(120) { f ->
                if (f == jumpAt) t.pressJump()
                if (releaseAfter != null && f == jumpAt + releaseAfter) t.releaseJump()
                if (t.update(1 / 60f)) return false
            }
            return true
        }
        val fullJump = (0 until 60).count { survives(it, null) }
        val shortHop = (0 until 60).count { survives(it, 1) }
        println("Tor: voller Sprung $fullJump/60, kurzer Hüpfer $shortHop/60 Zeitpunkte")
        assertTrue("voller Sprung höchstens in 3 Bildern ($fullJump)", fullJump <= 3)
        assertTrue("kurzer Hüpfer klappt ($shortHop)", shortHop >= 2)
        assertTrue("Hüpfer deutlich leichter", shortHop >= 3 * fullJump)
    }

    @Test fun towersReallyNeedTheDoubleJump() {
        for (seed in 1..5) {
            assertFalse(solvable(listOf(Pattern.TALL), Pattern.TALL.minLevel, seed, allowDoubleJump = false))
        }
    }

    @Test fun levelRisesWithDistanceAndUnlocksPatterns() {
        val w = GameWorld(Random(3)); w.setViewport(2000f, 1000f); w.start()
        var maxLevel = 1
        var sawLevelUp = false
        repeat(60 * 400) {
            if (w.phase != GameWorld.Phase.PLAYING) w.start()
            w.placeObstacleForTest(GameWorld.Obstacle.block(1000f, 0.1f, 0.1f))
            w.update(1 / 60f)
            maxLevel = maxOf(maxLevel, w.level)
            if (GameWorld.Event.LEVEL_UP in w.events) sawLevelUp = true
            w.events.clear()
        }
        assertTrue("Level erreicht: $maxLevel", maxLevel >= 5)
        assertTrue(sawLevelUp)
        assertTrue(w.speed <= GameWorld.MAX_SPEED)
    }
}
