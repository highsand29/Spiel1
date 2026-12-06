package de.spiel1.neonhop

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController

/** Einstieg für die iPhone-App (wird aus Swift aufgerufen): dasselbe Spiel wie auf Android. */
fun MainViewController(): UIViewController {
    // Bildschirm bleibt beim Spielen an
    UIApplication.sharedApplication.idleTimerDisabled = true
    return ComposeUIViewController { GameScreen() }
}
