package de.spiel1.neonhop.device

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.assertIsDisplayed
import de.spiel1.neonhop.Skin
import de.spiel1.neonhop.GameScreen
import de.spiel1.neonhop.GameWorld
import de.spiel1.neonhop.Profile
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Klickt wie ein Mensch durch den Shop – mit echtem Android-Code (Robolectric). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w800dp-h380dp-land", sdk = [34])
class ShopClickTest {
    @get:Rule val compose = createComposeRule()

    /** Fehler aus dem Spiel: Klick auf "Extras" ließ die App abstürzen (ClassCastException in ShopCard). */
    @Test fun clickExtrasTab() {
        compose.mainClock.autoAdvance = false // die Spielschleife läuft endlos – Zeit von Hand weiterdrehen
        compose.setContent { GameScreen(GameWorld(), enableSound = false, initialShopOpen = true, initialProfile = Profile(coins = 300)) }
        compose.mainClock.advanceTimeBy(300)
        compose.onNodeWithText("Extras").performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("Schnelligkeit").assertExists()
    }

    /** Alle Abteilungen in jeder Reihenfolge durchklicken, dazwischen kaufen. */
    @Test fun clickThroughAllTabsAndBuy() {
        compose.mainClock.autoAdvance = false
        compose.setContent { GameScreen(GameWorld(), enableSound = false, initialShopOpen = true, initialProfile = Profile(coins = 1000)) }
        compose.mainClock.advanceTimeBy(300)
        for (tab in listOf("Extras", "Skins", "Extras", "Schweife", "Extras", "Schweife", "Skins")) {
            compose.onNodeWithText(tab).performClick()
            compose.mainClock.advanceTimeBy(200)
        }
        compose.onNodeWithText("Extras").performClick()
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithText("30").performClick() // Schnelligkeit kaufen
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithText("noch 4 Spiele").assertExists()
        compose.onNodeWithText("Skins").performClick()
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithText("60").performClick() // Grüne Tasse kaufen
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithText("Extras").performClick()
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithText("noch 4 Spiele").assertExists()
    }

    /** Pause -> Shop -> alle Abteilungen -> zurück -> abbrechen: mit echten Klicks. */
    @Test fun pauseShopAndAbortFlow() {
        compose.mainClock.autoAdvance = false
        val world = GameWorld()
        compose.setContent { GameScreen(world, enableSound = false, initialProfile = Profile(coins = 200)) }
        compose.mainClock.advanceTimeBy(300)
        compose.runOnIdle { world.start() }
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithContentDescription("Pause").performClick()
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithText("Shop").performClick()
        compose.mainClock.advanceTimeBy(200)
        for (tab in listOf("Extras", "Schweife", "Skins", "Extras")) {
            compose.onNodeWithText(tab).performClick()
            compose.mainClock.advanceTimeBy(200)
        }
        compose.onNodeWithContentDescription("Schließen").performClick()
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithText("Spiel abbrechen").performClick()
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithText("Wirklich abbrechen?").performClick()
        compose.mainClock.advanceTimeBy(300)
        org.junit.Assert.assertEquals(GameWorld.Phase.MENU, world.phase)
    }

    /** Tipp auf den Startbildschirm startet kein Spiel – nur die Welt-Felder. */
    @Test fun tapOnStartScreenDoesNothingButWorldButtonStarts() {
        compose.mainClock.autoAdvance = false
        val world = GameWorld()
        compose.setContent { GameScreen(world, enableSound = false, unlockAllWorlds = true) }
        compose.mainClock.advanceTimeBy(300)
        // auf eine freie Stelle tippen (Titel oben), nicht auf ein Welt-Feld
        compose.onNodeWithText("NEON HOP").performTouchInput { click(center) }
        compose.mainClock.advanceTimeBy(300)
        org.junit.Assert.assertEquals(GameWorld.Phase.MENU, world.phase)
        compose.onNodeWithText("3 Antarktis").performClick()
        compose.mainClock.advanceTimeBy(300)
        org.junit.Assert.assertEquals(GameWorld.Phase.PLAYING, world.phase)
        org.junit.Assert.assertEquals(2, world.world)
    }

    /** Fehler aus dem Spiel: Im Shop ließ sich nicht scrollen. Wischen muss die hinteren Artikel samt Kauf-Knopf zeigen. */
    @Test fun shopGridScrollsBySwiping() = scrollToLastSkin()

    /** Gleiches auf einem niedrigen Bildschirm mit vergrößerter Systemschrift. */
    @Test @Config(qualifiers = "w700dp-h330dp-land") fun shopScrollsOnSmallScreenWithBigFont() {
        org.robolectric.RuntimeEnvironment.setFontScale(1.3f)
        scrollToLastSkin()
    }

    private fun scrollToLastSkin() {
        compose.mainClock.autoAdvance = false
        compose.setContent { GameScreen(GameWorld(), enableSound = false, initialShopOpen = true, initialProfile = Profile(coins = 1000)) }
        compose.mainClock.advanceTimeBy(300)
        val lastTitle = Skin.entries.last().title
        repeat(10) {
            if (compose.onAllNodesWithText(lastTitle).fetchSemanticsNodes().isNotEmpty() &&
                compose.onNodeWithText(lastTitle).isDisplayedSafe()) return@repeat
            compose.onAllNodes(hasScrollAction()).onLast().performTouchInput { swipeUp(startY = bottom - 20f, endY = top + 20f, durationMillis = 250) }
            compose.mainClock.advanceTimeBy(800)
        }
        compose.onNodeWithText(lastTitle).assertIsDisplayed()
        // und der Kauf-Knopf darunter funktioniert
        compose.onNodeWithText("${Skin.entries.last().price}").performClick()
        compose.mainClock.advanceTimeBy(300)
        compose.onAllNodesWithText("Ausgewählt").fetchSemanticsNodes().let { org.junit.Assert.assertTrue(it.isNotEmpty()) }
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.isDisplayedSafe(): Boolean =
        runCatching { assertIsDisplayed(); true }.getOrDefault(false)
}
