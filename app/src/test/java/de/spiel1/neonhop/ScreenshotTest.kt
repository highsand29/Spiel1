package de.spiel1.neonhop

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.ScreenOrientation
import org.junit.Rule
import org.junit.Test
import kotlin.random.Random

/**
 * Rendert Spielszenen als Bilder (zur visuellen Kontrolle ohne Gerät).
 * Aufnehmen: ./gradlew recordPaparazziDebug  -> app/src/test/snapshots/images
 */
class ScreenshotTest {
    @get:Rule val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(orientation = ScreenOrientation.LANDSCAPE, screenWidth = 2340, screenHeight = 1080),
        showSystemUi = false,
    )

    private fun shoot(prepare: (GameWorld) -> Unit) {
        val world = GameWorld(Random(7))
        world.setViewport(2340f, 1080f)
        prepare(world)
        paparazzi.snapshot { GameScreen(world) }
    }

    @Test fun menu() = shoot { }

    @Test fun playing() = shoot { w ->
        w.start()
        // Ein Stück "automatisch" spielen, damit Hindernisse, Edelsteine und Tempo im Bild sind.
        repeat(60 * 20) { if (w.phase != GameWorld.Phase.PLAYING) w.start(); w.update(1 / 60f) }
        w.pressJump()
        repeat(10) { w.update(1 / 60f) }
    }

    /** Kurz vor einem Speicherpunkt-Tor, mit Münzen und Extraleben im Zähler. */
    @Test fun checkpoint() = shoot { w ->
        w.start()
        w.placePatternsForTest(listOf(GameWorld.Pattern.TALL, GameWorld.Pattern.STAIRS), atLevel = 5, startX = 1.2f)
        w.setDistanceForTest(4 * GameWorld.LEVEL_DISTANCE + GameWorld.CHECKPOINT_DISTANCE - 0.6f)
        repeat(13) {
            w.coinList += GameWorld.Coin(GameWorld.PLAYER_X + 0.035f, GameWorld.GROUND_Y - 0.035f)
            w.update(1 / 60f)
        }
    }

    /** Hängender Pfeiler, blaue Plattform-Treppe, lila Wand. */
    @Test fun newPillars() = shoot { w ->
        w.start()
        w.effects = false
        w.placePatternsForTest(
            listOf(GameWorld.Pattern.HANGING_GATE, GameWorld.Pattern.PLATFORM_STEPS, GameWorld.Pattern.REVERSE),
            atLevel = 6, startX = 0.55f,
        )
        w.update(1 / 60f)
    }

    /** Nach dem Richtungswechsel: man läuft nach links, Hindernisse kommen von links. */
    @Test fun reversed() = shoot { w ->
        w.start()
        w.effects = false
        w.placeObstacleForTest(GameWorld.Obstacle.reverse(GameWorld.PLAYER_X + 0.15f))
        repeat(60) { w.update(1 / 60f) } // Wand berühren, Schwenk abwarten
        // Hindernisse vor dem Spieler (logisch "vorne" = jetzt links auf dem Bildschirm)
        w.obstacles += GameWorld.Obstacle.block(GameWorld.PLAYER_X + 0.7f, 0.07f, 0.12f)
        w.obstacles += GameWorld.Obstacle.platform(GameWorld.PLAYER_X + 1.2f, 0.5f, 0.14f)
        w.update(1 / 60f)
    }

    @Test fun reverseWall() = shoot { w ->
        w.start()
        w.effects = false
        w.placePatternsForTest(listOf(GameWorld.Pattern.REVERSE, GameWorld.Pattern.HANGING), atLevel = 4, startX = 0.9f)
        w.update(1 / 60f)
    }

    @Test fun crashed() = shoot { w ->
        w.start()
        crash(w)
    }

    @Test fun gameOver() = shoot { w ->
        w.start()
        repeat(GameWorld.START_LIVES - 1) {
            crash(w)
            w.pressJump(); w.releaseJump() // am Speicherpunkt weiter
        }
        crash(w) // letztes Leben
    }

    private fun crash(w: GameWorld) {
        w.placeObstacleForTest(GameWorld.Obstacle.block(GameWorld.PLAYER_X + 0.3f, 0.06f, 0.1f))
        while (w.phase == GameWorld.Phase.PLAYING) w.update(1 / 60f)
        repeat(70) { w.update(1 / 60f) }
    }
}
