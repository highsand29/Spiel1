package de.spiel1.neonhop

import androidx.compose.ui.platform.ComposeView
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.ScreenOrientation
import org.junit.Rule
import org.junit.Test

/** Stellt den Wechsel zwischen den Shop-Abteilungen nach (mehrere Bilder hintereinander). */
class ShopSwitchTest {
    @get:Rule val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(orientation = ScreenOrientation.LANDSCAPE, screenWidth = 2340, screenHeight = 1080),
        showSystemUi = false,
    )

    private fun switchTo(tab: Int, profile: Profile) {
        val view = ComposeView(paparazzi.context).apply {
            setContent { ShopTabSwitchForTest(profile, switchTo = tab, switchAfterMs = 200) }
        }
        paparazzi.gif(view, start = 0L, end = 1000L, fps = 10)
    }

    @Test fun skinsToExtrasEmptyProfile() = switchTo(2, Profile())
    @Test fun skinsToExtrasRichProfile() = switchTo(2, Profile(coins = 500).buyExtra(Extra.SMALL)!!)
    @Test fun skinsToTrails() = switchTo(1, Profile(coins = 500))
}

/** Gleicher Wechsel mit großer Systemschrift auf einem kleinen Handy. */
class ShopSwitchBigFontTest {
    @get:Rule val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.NEXUS_5.copy(orientation = ScreenOrientation.LANDSCAPE, screenWidth = 1920, screenHeight = 1080, fontScale = 2.0f),
        showSystemUi = false,
    )

    @Test fun skinsToExtras() {
        val view = ComposeView(paparazzi.context).apply {
            setContent { ShopTabSwitchForTest(Profile(coins = 500).buyExtra(Extra.SMALL)!!, switchTo = 2, switchAfterMs = 200) }
        }
        paparazzi.gif(view, start = 0L, end = 1000L, fps = 10)
    }
}
