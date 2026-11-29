package de.spiel1.neonhop

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import de.spiel1.neonhop.GameWorld.Companion.GROUND_Y
import de.spiel1.neonhop.GameWorld.Companion.PLAYER_SIZE
import de.spiel1.neonhop.GameWorld.Companion.PLAYER_X
import de.spiel1.neonhop.GameWorld.Phase
import kotlin.math.sin

private val Background = Color(0xFF07021A)
private val Cyan = Color(0xFF29F0FF)
private val Magenta = Color(0xFFFF2BD6)
private val Gold = Color(0xFFFFD84A)
private val Orange = Color(0xFFFF7A1A)

private const val PREFS = "neonhop"
private const val KEY_BEST = "best"

@Composable
fun GameScreen(world: GameWorld = remember { GameWorld() }) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    val stars = remember { List(70) { Triple(Math.random().toFloat(), Math.random().toFloat() * 0.7f, Math.random().toFloat()) } }

    var frame by remember { mutableLongStateOf(0L) }
    var best by remember { mutableIntStateOf(prefs.getInt(KEY_BEST, 0)) }
    var newRecord by remember { mutableStateOf(false) }

    // Spielschleife: läuft synchron zur Bildwiederholrate.
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else (now - last) / 1_000_000_000f
                last = now
                if (world.update(dt)) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    newRecord = world.score > best
                    if (newRecord) {
                        best = world.score
                        prefs.edit().putInt(KEY_BEST, best).apply()
                    }
                }
                frame = now
            }
        }
    }

    // App geht in den Hintergrund -> automatisch pausieren.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { world.pause() }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    world.pressJump()
                    waitForUpOrCancellation()
                    world.releaseJump()
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            @Suppress("UNUSED_EXPRESSION") frame // bei jedem Frame neu zeichnen
            world.setViewport(size.width, size.height)
            drawWorld(world, stars)
        }

        val f = frame // Overlay ebenfalls pro Frame aktualisieren
        Overlay(world, best, newRecord, f)
    }
}

@Composable
private fun Overlay(world: GameWorld, best: Int, newRecord: Boolean, @Suppress("UNUSED_PARAMETER") frame: Long) {
    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
        if (world.phase == Phase.PLAYING || world.phase == Phase.PAUSED) {
            Text(
                "${world.score}",
                Modifier.align(Alignment.TopEnd),
                color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace,
            )
            Text(
                "◆ ${world.gemsCollected}",
                Modifier.align(Alignment.TopStart),
                color = Gold, fontSize = 22.sp, fontFamily = FontFamily.Monospace,
            )
            Text(
                "LEVEL ${world.level}",
                Modifier.align(Alignment.TopCenter),
                color = Magenta, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace,
            )
        }
        // Einblendung beim Levelaufstieg
        if (world.phase == Phase.PLAYING && world.levelUpTimer > 0f) {
            val a = (world.levelUpTimer / GameWorld.LEVEL_BANNER_TIME).coerceIn(0f, 1f)
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "LEVEL ${world.level}",
                    color = Gold.copy(alpha = a), fontSize = (44 + 16 * a).sp,
                    fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace,
                )
                if (world.level == GameWorld.MAX_LEVEL) {
                    Text("Maximum erreicht!", color = Color.White.copy(alpha = a), fontSize = 18.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }
        when (world.phase) {
            Phase.MENU -> CenterText(
                title = "NEON HOP",
                lines = listOf("Tippen zum Springen · Halten für höher", "Zweimal tippen = Doppelsprung", "Orange Türme nur mit Doppelsprung!", "", "Tippe, um zu starten"),
                footer = if (best > 0) "Rekord: $best" else null,
            )
            Phase.PAUSED -> CenterText("PAUSE", listOf("Tippe, um weiterzuspielen"), null)
            Phase.GAME_OVER -> CenterText(
                title = "GAME OVER",
                lines = listOf(
                    "Punkte: ${world.score}  ·  Level ${world.level}",
                    if (newRecord) "Neuer Rekord!" else "Rekord: $best",
                    "",
                    // Hinweis erst zeigen, wenn ein Tipp auch wirklich neu startet
                    if (world.canRestart) "Tippe für eine neue Runde" else " ",
                ),
                footer = null,
            )
            Phase.PLAYING -> Unit
        }
    }
}

@Composable
private fun CenterText(title: String, lines: List<String>, footer: String?) {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, color = Cyan, fontSize = 52.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
        Spacer(Modifier.height(12.dp))
        lines.forEach {
            Text(it, color = Color.White, fontSize = 18.sp, textAlign = TextAlign.Center, fontFamily = FontFamily.Monospace)
        }
        if (footer != null) {
            Spacer(Modifier.height(12.dp))
            Text(footer, color = Gold, fontSize = 20.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

private fun DrawScope.drawWorld(world: GameWorld, stars: List<Triple<Float, Float, Float>>) {
    val u = size.height // 1 Einheit = Bildschirmhöhe
    val t = world.time
    val scroll = world.distance

    // Himmel
    drawRect(Brush.verticalGradient(listOf(Background, Color(0xFF1B0638), Color(0xFF3A0A4A)), endY = GROUND_Y * u))

    // Sterne mit Parallaxe
    for ((sx, sy, depth) in stars) {
        val x = ((sx * size.width - scroll * u * (0.05f + depth * 0.1f)) % size.width + size.width) % size.width
        val twinkle = 0.5f + 0.5f * sin(t * (1f + depth * 3f) + sx * 40f)
        drawCircle(Color.White.copy(alpha = 0.25f + 0.5f * twinkle * depth), radius = 1f + depth * 2.5f, center = Offset(x, sy * u))
    }

    // Sonne am Horizont
    val sun = Offset(size.width * 0.72f, GROUND_Y * u - 0.02f * u)
    drawCircle(Brush.radialGradient(listOf(Magenta.copy(alpha = 0.55f), Color.Transparent), sun, 0.45f * u), 0.45f * u, sun)
    drawCircle(Brush.verticalGradient(listOf(Gold, Magenta), startY = sun.y - 0.2f * u, endY = sun.y), 0.2f * u, sun)

    // Boden mit perspektivischem Gitter
    val groundTop = GROUND_Y * u
    drawRect(Color(0xFF12002A), Offset(0f, groundTop), Size(size.width, size.height - groundTop))
    val horizonX = size.width / 2
    val spacing = 0.12f * u
    val offset = (scroll * u) % spacing
    var gx = -offset - size.width
    while (gx < size.width * 2) {
        val bottomX = horizonX + (gx - horizonX) * 2.2f
        drawLine(Magenta.copy(alpha = 0.35f), Offset(gx, groundTop), Offset(bottomX, size.height), strokeWidth = 2f)
        gx += spacing
    }
    var row = 0
    while (row < 6) {
        val p = ((row + (scroll * 4f) % 1f) / 6f)
        val y = groundTop + (size.height - groundTop) * p * p
        drawLine(Magenta.copy(alpha = 0.15f + 0.4f * p), Offset(0f, y), Offset(size.width, y), strokeWidth = 2f)
        row++
    }
    glowLine(Cyan, Offset(0f, groundTop), Offset(size.width, groundTop))

    // Edelsteine
    for (g in world.gems) {
        val c = Offset(g.x * u, (g.y + 0.008f * sin(t * 5f + g.x * 10f)) * u)
        val r = GameWorld.GEM_RADIUS * u
        drawCircle(Gold.copy(alpha = 0.25f), r * 2.2f, c)
        rotate(45f, c) { drawRect(Gold, Offset(c.x - r * 0.7f, c.y - r * 0.7f), Size(r * 1.4f, r * 1.4f)) }
    }

    // Hindernisse
    for (o in world.obstacles) {
        val tl = Offset(o.x * u, o.top() * u)
        val sz = Size(o.width * u, (o.bottom() - o.top()) * u)
        // Cyan = Balken (unten durch), Orange = Turm (Doppelsprung), Magenta = normaler Block
        val color = when {
            o.floating -> Cyan
            o.height > 0.22f -> Orange
            else -> Magenta
        }
        drawRoundRect(color.copy(alpha = 0.18f), tl - Offset(6f, 6f), Size(sz.width + 12f, sz.height + 12f), CornerRadius(10f))
        drawRoundRect(color.copy(alpha = 0.35f), tl, sz, CornerRadius(6f))
        drawRoundRect(color, tl, sz, CornerRadius(6f), style = Stroke(width = 4f))
    }

    // Spieler
    if (world.phase != Phase.GAME_OVER) {
        val ps = PLAYER_SIZE * u
        val tl = Offset(PLAYER_X * u, world.playerY * u)
        val center = tl + Offset(ps / 2, ps / 2)
        // Schweif
        for (i in 1..5) {
            drawRoundRect(
                Cyan.copy(alpha = 0.10f * (6 - i) / 5f),
                tl - Offset(i * ps * 0.35f, 0f), Size(ps, ps), CornerRadius(ps * 0.2f),
            )
        }
        rotate(world.rotation, center) {
            drawRoundRect(Cyan.copy(alpha = 0.25f), tl - Offset(8f, 8f), Size(ps + 16f, ps + 16f), CornerRadius(ps * 0.3f))
            drawRoundRect(Color(0xFF0B2B3A), tl, Size(ps, ps), CornerRadius(ps * 0.2f))
            drawRoundRect(Cyan, tl, Size(ps, ps), CornerRadius(ps * 0.2f), style = Stroke(width = 5f))
            drawCircle(Cyan, ps * 0.14f, center + Offset(ps * 0.18f, -ps * 0.1f))
        }
    }

    // Partikel
    for (p in world.particles) {
        val a = (p.life / p.maxLife).coerceIn(0f, 1f)
        drawCircle(Color.hsv(((p.hue % 360) + 360f) % 360f, 0.8f, 1f, alpha = a), (3f + 5f * a), Offset(p.x * u, p.y * u))
    }

    // Kurzes rotes Aufblitzen beim Tod
    if (world.deathFlash > 0f) drawRect(Magenta.copy(alpha = 0.35f * world.deathFlash))
}

private fun DrawScope.glowLine(color: Color, a: Offset, b: Offset) {
    drawLine(color.copy(alpha = 0.15f), a, b, strokeWidth = 18f)
    drawLine(color.copy(alpha = 0.35f), a, b, strokeWidth = 8f)
    drawLine(color, a, b, strokeWidth = 3f)
}
