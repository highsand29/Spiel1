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

    @Test fun levelUp() = shoot { w ->
        w.start()
        w.placePatternsForTest(listOf(GameWorld.Pattern.TALL, GameWorld.Pattern.STAIRS), atLevel = 5, startX = 0.9f)
        w.setDistanceForTest(4 * GameWorld.LEVEL_DISTANCE - 0.01f) // knapp vor Level 5
        repeat(3) { w.update(1 / 60f) }
    }

    @Test fun gameOver() = shoot { w ->
        w.start()
        w.placeObstacleForTest(GameWorld.Obstacle(GameWorld.PLAYER_X + 0.3f, 0.06f, 0.1f))
        repeat(90) { w.update(1 / 60f) }
    }
}
