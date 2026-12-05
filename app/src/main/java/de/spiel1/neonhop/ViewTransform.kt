package de.spiel1.neonhop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawTransform
import de.spiel1.neonhop.GameWorld.Companion.FLIP_SUM

/**
 * Umrechnung zwischen Spiellogik (Einheiten, immer "Normalzustand") und Bildschirm (Pixel).
 *
 * Reihenfolge (von innen nach außen): senkrechte Kamera → Schwerkraft-Spiegelung → Links/Rechts-Spiegelung → Kameraschwenk.
 * [applyTo] wendet genau das beim Zeichnen an; [toScreen]/[toLogicalY] rechnen es für einzelne Punkte nach
 * (z. B. für die Fingerposition beim Fliegen).
 */
class ViewTransform(world: GameWorld, width: Float, height: Float) {
    val u = height
    private val viewWidth = world.viewWidth
    private val cam = world.cameraOffset * u
    private val mirrored = world.mirrored
    private val flipped = world.gravityFlipped
    private val camY = world.cameraY * u

    fun applyTo(t: DrawTransform) = with(t) {
        translate(cam, 0f)
        if (mirrored) scale(-1f, 1f, Offset(viewWidth * u / 2, 0f))
        if (flipped) scale(1f, -1f, Offset(0f, FLIP_SUM / 2 * u))
        translate(0f, -camY)
    }

    /** Logischer Punkt (Einheiten) → Bildschirm (Pixel). */
    fun toScreen(x: Float, y: Float): Offset {
        var px = x * u
        var py = y * u - camY
        if (flipped) py = FLIP_SUM * u - py
        if (mirrored) px = viewWidth * u - px
        return Offset(px + cam, py)
    }

    /** Bildschirm (Pixel) → logische Höhe (Einheiten). Die x-Richtung wird dabei nicht gebraucht. */
    fun toLogicalY(screen: Offset): Float {
        var y = screen.y
        if (flipped) y = FLIP_SUM * u - y
        return (y + camY) / u
    }
}
