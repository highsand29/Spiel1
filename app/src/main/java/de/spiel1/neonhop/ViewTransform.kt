package de.spiel1.neonhop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawTransform
import de.spiel1.neonhop.GameWorld.Companion.FLIP_SUM
import de.spiel1.neonhop.GameWorld.Companion.GROUND_Y
import de.spiel1.neonhop.GameWorld.Companion.PLAYER_SIZE
import de.spiel1.neonhop.GameWorld.Companion.PLAYER_X
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Umrechnung zwischen Spiellogik (Einheiten, immer "Normalzustand") und Bildschirm (Pixel).
 *
 * Reihenfolge (von innen nach außen): Schwerkraft-Spiegelung → Links/Rechts-Spiegelung → Kameraschwenk
 * → Drehung um den Spieler-Fußpunkt (Schacht) → Verschiebung an den Ankerpunkt.
 * [applyTo] wendet genau das beim Zeichnen an; [toScreen]/[toLogicalY] rechnen es für einzelne Punkte nach
 * (z. B. für die Fingerposition beim Fliegen).
 */
class ViewTransform(world: GameWorld, width: Float, height: Float) {
    val u = height
    private val viewWidth = world.viewWidth
    val blend: Float = world.shaftBlend.let { it * it * (3f - 2f * it) }
    private val up = world.shaftDirection == GameWorld.Mode.SHAFT_UP
    val angleDeg: Float = (if (up) -90f else 90f) * blend
    private val anchorLogical = Offset((PLAYER_X + PLAYER_SIZE / 2) * u, GROUND_Y * u)
    private val shaftAnchor = if (up) Offset(width / 2 + 0.45f * u, 0.85f * u) else Offset(width / 2 - 0.45f * u, 0.15f * u)
    private val anchor = anchorLogical + (shaftAnchor - anchorLogical) * blend
    private val cam = world.cameraOffset * u
    private val mirrored = world.mirrored
    private val flipped = world.gravityFlipped
    private val rad = angleDeg * PI.toFloat() / 180f
    private val cosA = cos(rad)
    private val sinA = sin(rad)

    fun applyTo(t: DrawTransform) = with(t) {
        translate(anchor.x, anchor.y)
        rotate(angleDeg, Offset.Zero)
        translate(-anchorLogical.x, -anchorLogical.y)
        translate(cam, 0f)
        if (mirrored) scale(-1f, 1f, Offset(viewWidth * u / 2, 0f))
        if (flipped) scale(1f, -1f, Offset(0f, FLIP_SUM / 2 * u))
    }

    /** Logischer Punkt (Einheiten) → Bildschirm (Pixel). */
    fun toScreen(x: Float, y: Float): Offset {
        var px = x * u
        var py = y * u
        if (flipped) py = FLIP_SUM * u - py
        if (mirrored) px = viewWidth * u - px
        px += cam
        val qx = px - anchorLogical.x
        val qy = py - anchorLogical.y
        return Offset(anchor.x + qx * cosA - qy * sinA, anchor.y + qx * sinA + qy * cosA)
    }

    /** Bildschirm (Pixel) → logische Höhe (Einheiten). Die x-Richtung wird dabei nicht gebraucht. */
    fun toLogicalY(screen: Offset): Float {
        val px = screen.x - anchor.x
        val py = screen.y - anchor.y
        var y = -px * sinA + py * cosA + anchorLogical.y
        if (flipped) y = FLIP_SUM * u - y
        return y / u
    }
}
