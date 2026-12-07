package de.spiel1.neonhop

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import kotlinx.browser.document

/** Einstieg der Web-Version: dasselbe Spiel wie auf Android und iPhone. */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    ComposeViewport(document.body!!) { GameScreen() }
}
