package de.spiel1.neonhop

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import kotlinx.browser.document

/** Einstieg der Web-Version: dasselbe Spiel wie auf Android und iPhone. */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    // Eigener Container (statt body), damit Ladeanzeige, Dreh-Hinweis und Vollbild-Knopf sichtbar bleiben
    val host = document.getElementById("game") ?: document.body!!
    ComposeViewport(host) { GameScreen() }
}
