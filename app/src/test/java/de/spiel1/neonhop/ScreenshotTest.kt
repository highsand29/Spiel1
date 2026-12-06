package de.spiel1.neonhop

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.ScreenOrientation
import org.junit.Rule
import org.junit.Test
import androidx.compose.foundation.layout.fillMaxSize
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

    private fun shoot(
        unlockAll: Boolean = false, shop: Boolean = false, tab: Int = 0, profile: Profile? = null,
        scores: Highscores? = null, scoresOpen: Boolean = false,
        prepare: (GameWorld) -> Unit,
    ) {
        val world = GameWorld(Random(7))
        world.setViewport(2340f, 1080f)
        prepare(world)
        paparazzi.snapshot { GameScreen(world, enableSound = false, unlockAllWorlds = unlockAll, initialShopOpen = shop, initialShopTab = tab, initialProfile = profile, initialHighscores = scores, initialScoresOpen = scoresOpen) }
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

    private fun settle(w: GameWorld, frames: Int) = repeat(frames) { w.update(1 / 60f) }

    /** Kopfüber nach dem Schwerkraft-Portal. */
    @Test fun gravityFlipped() = shoot { w ->
        w.start(); w.effects = false
        w.placeObstacleForTest(GameWorld.Obstacle.gate(GameWorld.PLAYER_X + 0.15f, GameWorld.Kind.GRAVITY))
        settle(w, 80)
        w.obstacles += GameWorld.Obstacle.block(GameWorld.PLAYER_X + 0.6f, 0.07f, 0.12f)
        w.obstacles += GameWorld.Obstacle.hanging(GameWorld.PLAYER_X + 1.1f, 0.2f, 0.16f)
        w.obstacles += GameWorld.Obstacle.platform(GameWorld.PLAYER_X + 1.5f, 0.5f, 0.14f)
        w.update(1 / 60f)
    }

    /** Bosskampf mit roten und grünen Kugeln. */
    @Test fun boss() = shoot { w ->
        w.start(); w.effects = false
        w.startBossForTest()
        settle(w, 100)
        w.obstacles.removeAll { it.kind == GameWorld.Kind.SHOT || it.kind == GameWorld.Kind.ORB }
        w.placeBossShotsForTest(GameWorld.BossShot.GATE, GameWorld.BossShot.ORB, 2, w.world)
        settle(w, 20)
    }

    @Test fun won() = shoot { w ->
        w.start(GameWorld.WORLD_COUNT - 1); w.effects = false
        w.startBossForTest()
        settle(w, 2)
        w.boss!!.hp = 1
        w.reflected += GameWorld.Reflected(w.bossX - 0.1f, w.bossY)
        settle(w, 200)
    }

    /** Je Welt: Lauf mit Hindernissen und Bosskampf. */
    private fun worldRun(index: Int) = shoot { w ->
        w.start(index); w.effects = false
        w.placePatternsForTest(listOf(GameWorld.Pattern.SINGLE, GameWorld.Pattern.HANGING, GameWorld.Pattern.PLATFORM), atLevel = 3, startX = 0.6f)
        settle(w, 2)
    }

    private fun worldBoss(index: Int) = shoot { w ->
        w.start(index); w.effects = false
        w.startBossForTest()
        settle(w, 100)
        w.obstacles.removeAll { it.kind == GameWorld.Kind.SHOT || it.kind == GameWorld.Kind.ORB }
        w.placeBossShotsForTest(GameWorld.BossShot.GATE, GameWorld.BossShot.ORB, 2, w.world)
        settle(w, 20)
    }

    @Test fun world2Jungle() = worldRun(1)
    @Test fun world3Ice() = worldRun(2)
    @Test fun world4Moon() = worldRun(3)
    @Test fun world5Candy() = worldRun(4)
    @Test fun world6Blocks() = worldRun(5)
    @Test fun world7Storm() = worldRun(6)
    @Test fun world8Arena() = worldRun(7)
    @Test fun boss6Blocks() = worldBoss(5)
    @Test fun boss7Storm() = worldBoss(6)
    @Test fun boss8Arena() = worldBoss(7)
    /** Neue Schussarten mit angeschlagenem Boss (Risse, Rauch), Lade-Ring und Mündungsblitz. */
    private fun shotScene(world: Int, a: GameWorld.BossShot, b: GameWorld.BossShot, frames: Int) = shoot { w ->
        w.start(world); w.effects = false
        w.startBossForTest()
        settle(w, 100)
        w.placeBossShotsForTest(a, b, 2, world)
        settle(w, frames)
        w.boss!!.attackTimer = 0.15f // kurz vor dem nächsten Schuss: Lade-Ring sichtbar
        w.boss!!.muzzle = 0.6f
    }

    @Test fun shotsBounceWave() = shotScene(7, GameWorld.BossShot.BOUNCE, GameWorld.BossShot.WAVE, 12)
    @Test fun shotsFastGate() = shotScene(6, GameWorld.BossShot.FAST, GameWorld.BossShot.GATE, 10)

    @Test fun bossExploding() = shoot { w ->
        w.start(3); w.effects = false
        w.startBossForTest()
        settle(w, 110) // hereinfliegen lassen
        w.obstacles.clear()
        w.boss!!.hp = 1
        w.reflected += GameWorld.Reflected(w.bossX - 0.1f, w.bossY)
        settle(w, 24)
    }

    @Test fun world9Blockfall() = worldRun(8)
    @Test fun world10Metro() = worldRun(9)
    @Test fun world11Kart() = worldRun(10)
    @Test fun world12Pond() = worldRun(11)
    @Test fun world13Village() = worldRun(12)
    @Test fun world14Stadium() = worldRun(13)
    @Test fun world15Brainrot() = worldRun(14)
    @Test fun boss9Blockfall() = worldBoss(8)
    @Test fun boss10Metro() = worldBoss(9)
    @Test fun boss11Kart() = worldBoss(10)
    @Test fun boss12Pond() = worldBoss(11)
    @Test fun boss13Village() = worldBoss(12)
    @Test fun boss14Stadium() = worldBoss(13)
    @Test fun boss15Brainrot() = worldBoss(14)
    @Test fun shopSkinsMore() = shoot(shop = true, tab = 0, profile = Profile(coins = 2000)) { }
    @Test fun world16Lava() = worldRun(15)
    @Test fun world17China() = worldRun(16)
    @Test fun world18Toilet() = worldRun(17)
    @Test fun world19Sleep() = worldRun(18)
    @Test fun world20Christmas() = worldRun(19)
    @Test fun boss16Lava() = worldBoss(15)
    @Test fun boss17China() = worldBoss(16)
    @Test fun boss18Toilet() = worldBoss(17)
    @Test fun boss19Sleep() = worldBoss(18)
    @Test fun boss20Christmas() = worldBoss(19)
    @Test fun boss2Jungle() = worldBoss(1)
    @Test fun boss3Ice() = worldBoss(2)
    @Test fun boss4Moon() = worldBoss(3)
    @Test fun boss5Candy() = worldBoss(4)

    @Test fun menuWithWorlds() = shoot(unlockAll = true) { }

    private val shopper = Profile(coins = 487).buySkin(Skin.CUP)!!.buySkin(Skin.EARTH)!!.equipSkin(Skin.CUP)!!
        .buyTrail(Trail.STARS)!!.buyExtra(Extra.SMALL)!!

    private val table = listOf(
        ScoreEntry(18420, 4, 10, "28.11.26", won = true), ScoreEntry(9310, 2, 6, "29.11.26"), ScoreEntry(5120, 1, 4, "29.11.26"),
        ScoreEntry(3305, 0, 9, "30.11.26"), ScoreEntry(2210, 0, 7, "30.11.26"), ScoreEntry(1580, 0, 5, "30.11.26"),
        ScoreEntry(990, 0, 3, "30.11.26"),
    ).fold(Highscores()) { h, e -> h.add(e).first }

    @Test fun paused() = shoot(profile = shopper, scores = table) { w ->
        w.start(1); w.effects = false
        w.setDistanceForTest(2 * GameWorld.LEVEL_DISTANCE + 3f)
        w.placePatternsForTest(listOf(GameWorld.Pattern.PLATFORM, GameWorld.Pattern.SINGLE), atLevel = 3, startX = 1.4f)
        w.setDistanceForTest(2 * GameWorld.LEVEL_DISTANCE + 3f)
        settle(w, 10)
        w.pause()
    }

    @Test fun highscoresFromMenu() = shoot(scores = table, scoresOpen = true) { }

    @Test fun pauseButtonInGame() = shoot { w ->
        w.start(); w.effects = false
        settle(w, 30)
    }

    @Test fun menuWallet() = shoot(unlockAll = true, profile = shopper) { }
    @Test fun shop() = shoot(unlockAll = true, shop = true, profile = shopper) { }
    @Test fun shopTrails() = shoot(unlockAll = true, shop = true, tab = 1, profile = shopper) { }
    @Test fun shopExtras() = shoot(unlockAll = true, shop = true, tab = 2, profile = shopper) { }

    private fun skinRun(p: Profile, extras: Set<Extra> = emptySet()) = shoot(profile = p) { w ->
        w.nextGameExtras = extras
        w.start(); w.effects = false
        w.placeObstacleForTest(GameWorld.Obstacle.block(GameWorld.PLAYER_X + 0.9f, 0.08f, 0.12f))
        settle(w, 20)
        w.pressJump(); settle(w, 16)
    }

    @Test fun skinCupStars() = skinRun(
        Profile(skin = Skin.CUP, trail = Trail.STARS, ownedSkins = setOf(Skin.CUP), ownedTrails = setOf(Trail.STARS)),
        setOf(Extra.TURBO, Extra.DOUBLE_COINS),
    )
    @Test fun skinEarthRainbow() = skinRun(Profile(skin = Skin.EARTH, trail = Trail.RAINBOW, ownedSkins = setOf(Skin.EARTH), ownedTrails = setOf(Trail.RAINBOW)))
    @Test fun skinPumpkinFireMini() = skinRun(
        Profile(skin = Skin.PUMPKIN, trail = Trail.FIRE, ownedSkins = setOf(Skin.PUMPKIN), ownedTrails = setOf(Trail.FIRE)), setOf(Extra.SMALL),
    )
    @Test fun skinRobotHearts() = skinRun(Profile(skin = Skin.ROBOT, trail = Trail.HEARTS, ownedSkins = setOf(Skin.ROBOT), ownedTrails = setOf(Trail.HEARTS)))
    @Test fun skinDiamondBlue() = skinRun(Profile(skin = Skin.DIAMOND, trail = Trail.BLUE, ownedSkins = setOf(Skin.DIAMOND), ownedTrails = setOf(Trail.BLUE)))

    @Test fun goodieReady() = shoot { w ->
        w.start(); w.effects = false
        w.giveGoodieForTest(GameWorld.Goodie.SHIELD)
        settle(w, 30)
    }

    @Test fun goodieFlying() = shoot { w ->
        w.start(2); w.effects = false
        w.giveGoodieForTest(GameWorld.Goodie.FLY)
        w.activateGoodie()
        w.setFlightTarget(0.35f)
        w.placePatternsForTest(listOf(GameWorld.Pattern.TALL, GameWorld.Pattern.HANGING), atLevel = 5, startX = 0.7f)
        settle(w, 40)
    }

    @Test fun goodieShieldAndMagnet() = shoot { w ->
        w.start(4); w.effects = false
        w.giveGoodieForTest(GameWorld.Goodie.SHIELD)
        w.activateGoodie()
        w.giveGoodieForTest(GameWorld.Goodie.MAGNET)
        w.placePatternsForTest(listOf(GameWorld.Pattern.PLATFORM, GameWorld.Pattern.SINGLE), atLevel = 5, startX = 0.6f)
        settle(w, 10)
    }

    @Test fun worldClear() = shoot { w ->
        w.start(); w.effects = false
        w.startBossForTest()
        settle(w, 2)
        w.boss!!.hp = 1
        w.reflected += GameWorld.Reflected(w.bossX - 0.1f, w.bossY)
        settle(w, 200)
    }

    @Test fun pitAndBigCoin() = shoot { w ->
        w.start(); w.effects = false
        w.placeObstacleForTest(GameWorld.Obstacle.pit(GameWorld.PLAYER_X + 0.5f, 0.38f))
        w.coinList += GameWorld.Coin(GameWorld.PLAYER_X + 0.69f, GameWorld.BIG_COIN_Y, value = GameWorld.BIG_COIN_VALUE)
        w.obstacles += GameWorld.Obstacle.pit(GameWorld.PLAYER_X + 1.4f, 0.22f)
        settle(w, 2)
    }

    /** Höhleneingang oben am Bildschirmrand: Lichtsäule, Pfeile und Münzspur nach oben. */
    @Test fun caveWhileFlying() = shoot { w ->
        w.start(2); w.effects = false
        w.giveGoodieForTest(GameWorld.Goodie.FLY)
        w.activateGoodie()
        w.placePatternsForTest(listOf(GameWorld.Pattern.CAVE), atLevel = 3, startX = GameWorld.PLAYER_X + 0.5f)
        w.setFlightTarget(0.35f)
        settle(w, 30)
    }

    /** In der Höhle: Kamera ist nach oben gefahren, Kammer voller 10er-Münzen. */
    @Test fun caveChamber() = shoot { w ->
        w.start(2); w.effects = false
        w.giveGoodieForTest(GameWorld.Goodie.FLY)
        w.activateGoodie()
        w.setFlightTarget(0.05f)
        settle(w, 40)
        w.placePatternsForTest(listOf(GameWorld.Pattern.CAVE), atLevel = 3, startX = GameWorld.PLAYER_X - 0.1f)
        w.setFlightTarget(-0.45f)
        settle(w, 60)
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

    /** Übersicht aller Skins und Schweife (zur Kontrolle der Zeichnungen). */
    @Test fun allCosmetics() {
        paparazzi.snapshot {
            androidx.compose.foundation.Canvas(androidx.compose.ui.Modifier.fillMaxSize()) {
                drawRect(androidx.compose.ui.graphics.Color(0xFF07021A))
                val cols = 11
                val cell = size.width / cols
                for ((i, sk) in Skin.entries.withIndex()) {
                    val x = (i % cols) * cell
                    val y = (i / cols) * cell * 0.75f
                    val s = cell * 0.5f
                    drawSkin(sk, androidx.compose.ui.geometry.Offset(x + (cell - s) / 2, y + cell * 0.12f), s, 0.3f)
                }
                for ((i, tr) in Trail.entries.withIndex()) {
                    val x = (i % cols) * cell
                    val y = size.height * 0.45f + (i / cols) * cell * 0.7f
                    val head = androidx.compose.ui.geometry.Offset(x + cell * 0.85f, y + cell * 0.3f)
                    val pts = (0 until GameWorld.TRAIL_LENGTH).map { k ->
                        val f = k / GameWorld.TRAIL_LENGTH.toFloat()
                        head + androidx.compose.ui.geometry.Offset(-f * cell * 0.8f, kotlin.math.sin(f * 3f) * cell * 0.15f * f)
                    }
                    drawTrail(tr, pts.drop(2), cell * 0.18f, 0.4f)
                    drawSkin(Skin.NEON, head - androidx.compose.ui.geometry.Offset(cell * 0.09f, cell * 0.09f), cell * 0.18f, 0f)
                }
            }
        }
    }

    /** Alle 20 laufenden Wesen (eins pro Welt). */
    @Test fun allRunners() {
        paparazzi.snapshot {
            androidx.compose.foundation.Canvas(androidx.compose.ui.Modifier.fillMaxSize()) {
                drawRect(androidx.compose.ui.graphics.Color(0xFF07021A))
                val u = size.height
                val cols = 5
                for ((i, theme) in WorldTheme.entries.withIndex()) {
                    val cx = (i % cols + 0.5f) * size.width / cols
                    val row = i / cols
                    val ground = (row + 0.85f) * size.height / 4
                    drawLine(theme.accent, androidx.compose.ui.geometry.Offset(cx - 0.18f * u, ground), androidx.compose.ui.geometry.Offset(cx + 0.18f * u, ground), strokeWidth = 3f)
                    // groß gezeichnet: zwei Einheiten-Maßstab
                    val scale = 1.8f
                    val o = GameWorld.Obstacle.runner((cx / u) / scale - GameWorld.RUNNER_WIDTH / 2, if (i % 2 == 0) 0.3f else -0.2f)
                    val placed = o.copy(top = ground / u / scale - GameWorld.RUNNER_HEIGHT, bottom = ground / u / scale)
                    drawRunner(theme, placed, u * scale, 0.37f)
                }
            }
        }
    }

    /** Weihnachtswelt mit entgegenrennendem Rentier. */
    @Test fun runnerChristmas() = shoot { w ->
        w.start(19); w.effects = false
        w.pressJump(); w.releaseJump()
        w.placePatternsForTest(listOf(GameWorld.Pattern.RUNNER, GameWorld.Pattern.RUNNER_BACK), atLevel = 5, startX = GameWorld.PLAYER_X + 2.2f)
        settle(w, 50)
    }

}
