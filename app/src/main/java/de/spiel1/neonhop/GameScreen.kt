package de.spiel1.neonhop

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.graphics.Path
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import de.spiel1.neonhop.GameWorld.Companion.GROUND_Y
import de.spiel1.neonhop.GameWorld.Companion.PLAYER_SIZE
import de.spiel1.neonhop.GameWorld.Companion.PLAYER_X
import de.spiel1.neonhop.GameWorld.Event
import de.spiel1.neonhop.GameWorld.Kind
import de.spiel1.neonhop.GameWorld.Phase
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val Background = Color(0xFF07021A)
private val Cyan = Color(0xFF29F0FF)
private val Magenta = Color(0xFFFF2BD6)
private val Gold = Color(0xFFFFD84A)
private val Orange = Color(0xFFFF7A1A)
private val Green = Color(0xFF3DFF8B)
private val HeartRed = Color(0xFFFF3B6B)
private val Blue = Color(0xFF4D8BFF)
private val Violet = Color(0xFFB45CFF)

private const val PREFS = "neonhop"
private const val KEY_BEST = "best"

/**
 * Alles, was die Anzeige über dem Spielfeld braucht. Weil es eine data class ist,
 * zeichnet Compose die Anzeige genau dann neu, wenn sich einer der Werte ändert.
 */
@Immutable
private data class HudState(
    val phase: Phase,
    val score: Int,
    val coins: Int,
    val coinProgress: Float, // 0..1 bis zum nächsten Extraleben
    val lives: Int,
    val level: Int,
    val canRestart: Boolean,
    val checkpointFlash: Boolean,
    val lifeFlash: Boolean,
)

private fun GameWorld.hudState() = HudState(
    phase = phase,
    score = score,
    coins = coins,
    coinProgress = 1f - coinsToNextLife / GameWorld.COINS_PER_LIFE.toFloat(),
    lives = lives,
    level = level,
    canRestart = canRestart,
    checkpointFlash = checkpointFlash > 0f,
    lifeFlash = lifeFlash > 0f,
)

@Composable
fun GameScreen(world: GameWorld = remember { GameWorld() }) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    val stars = remember { List(70) { Triple(Math.random().toFloat(), Math.random().toFloat() * 0.7f, Math.random().toFloat()) } }

    var frame by remember { mutableLongStateOf(0L) }
    var hud by remember { mutableStateOf(world.hudState()) }
    var best by remember { mutableIntStateOf(prefs.getInt(KEY_BEST, 0)) }
    var newRecord by remember { mutableStateOf(false) }
    var savedRun by remember { mutableStateOf(loadRun(prefs)) }

    fun save() {
        val run = world.savedRun()
        storeRun(prefs, run)
        savedRun = run
    }

    // Spielschleife: läuft synchron zur Bildwiederholrate.
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else (now - last) / 1_000_000_000f
                last = now
                world.update(dt)
                while (world.events.isNotEmpty()) {
                    when (world.events.removeFirst()) {
                        Event.CRASH -> {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            save()
                        }
                        Event.GAME_OVER -> {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            newRecord = world.score > best
                            if (newRecord) {
                                best = world.score
                                prefs.edit().putInt(KEY_BEST, best).apply()
                            }
                            storeRun(prefs, null)
                            savedRun = null
                        }
                        Event.CHECKPOINT, Event.EXTRA_LIFE -> save()
                        Event.REVERSE -> haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        Event.LEVEL_UP -> Unit
                    }
                }
                frame = now
                hud = world.hudState()
            }
        }
    }

    // App geht in den Hintergrund -> pausieren und Spielstand sichern.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        world.pause()
        if (world.phase != Phase.MENU && world.phase != Phase.GAME_OVER) save()
    }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    val run = savedRun
                    if (world.phase == Phase.MENU && run != null) world.resumeRun(run) else world.pressJump()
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
        Overlay(
            hud = hud,
            best = best,
            newRecord = newRecord,
            savedRun = if (hud.phase == Phase.MENU) savedRun else null,
            onNewGame = {
                storeRun(prefs, null)
                savedRun = null
                world.start()
            },
        )
    }
}

// ---------- Spielstand speichern ----------

private fun loadRun(p: SharedPreferences): GameWorld.SavedRun? {
    if (!p.getBoolean("run_saved", false)) return null
    return GameWorld.SavedRun(
        checkpointDistance = p.getFloat("run_cp", 0f),
        checkpointSpeed = p.getFloat("run_speed", GameWorld.START_SPEED),
        lives = p.getInt("run_lives", GameWorld.START_LIVES),
        coins = p.getInt("run_coins", 0),
        maxDistance = p.getFloat("run_max", 0f),
    )
}

private fun storeRun(p: SharedPreferences, run: GameWorld.SavedRun?) {
    val e = p.edit()
    if (run == null) {
        e.putBoolean("run_saved", false)
    } else {
        e.putBoolean("run_saved", true)
            .putFloat("run_cp", run.checkpointDistance)
            .putFloat("run_speed", run.checkpointSpeed)
            .putInt("run_lives", run.lives)
            .putInt("run_coins", run.coins)
            .putFloat("run_max", run.maxDistance)
    }
    e.apply()
}

// ---------- Anzeige ----------

@Composable
private fun Overlay(
    hud: HudState,
    best: Int,
    newRecord: Boolean,
    savedRun: GameWorld.SavedRun?,
    onNewGame: () -> Unit,
) {
    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
        // Kleine Anzeigen am Rand – während des Spiels der einzige sichtbare Text.
        if (hud.phase == Phase.PLAYING || hud.phase == Phase.PAUSED) {
            Row(Modifier.align(Alignment.TopStart), verticalAlignment = Alignment.CenterVertically) {
                HeartIcon(20.dp, if (hud.lifeFlash) Color.White else HeartRed)
                Spacer(Modifier.width(4.dp))
                HudText("${hud.lives}", if (hud.lifeFlash) Gold else Color.White)
                Spacer(Modifier.width(16.dp))
                CoinIcon(20.dp, hud.coinProgress)
                Spacer(Modifier.width(4.dp))
                HudText("${hud.coins}", Gold)
            }
            Row(Modifier.align(Alignment.TopCenter), verticalAlignment = Alignment.CenterVertically) {
                FlagIcon(18.dp, if (hud.checkpointFlash) Green else Green.copy(alpha = 0.5f))
                Spacer(Modifier.width(4.dp))
                HudText("LV ${hud.level}", Magenta)
            }
            HudText("${hud.score}", Color.White, Modifier.align(Alignment.TopEnd))
        }

        when (hud.phase) {
            Phase.MENU -> CenterText(
                title = "NEON HOP",
                lines = listOf(
                    "Tippen = Springen · Halten = höher · 2× = Doppelsprung",
                    "Orange: Doppelsprung · Blau: draufspringen · Lila: Richtungswechsel",
                    "${GameWorld.COINS_PER_LIFE} Münzen = 1 Extraleben · grüne Tore = Speicherpunkte",
                    "",
                    if (savedRun != null) "Tippe, um weiterzuspielen" else "Tippe, um zu starten",
                ),
                footer = when {
                    savedRun != null -> "Level ${1 + (savedRun.checkpointDistance / GameWorld.LEVEL_DISTANCE).toInt()} · " +
                        "${savedRun.lives} Leben · ${savedRun.coins} Münzen"
                    best > 0 -> "Rekord: $best"
                    else -> null
                },
            ) {
                if (savedRun != null) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onNewGame,
                        border = BorderStroke(1.dp, Magenta),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Magenta),
                    ) { Text("Neues Spiel", fontFamily = FontFamily.Monospace) }
                }
            }
            Phase.PAUSED -> CenterText("PAUSE", listOf("Tippe, um weiterzuspielen"), null)
            Phase.CRASHED -> CenterText(
                title = "AUTSCH!",
                titleColor = Orange,
                lines = listOf("Ein Leben verloren – deine ${hud.coins} Münzen behältst du."),
                footer = null,
            ) {
                Spacer(Modifier.height(10.dp))
                Row { repeat(hud.lives) { HeartIcon(24.dp, HeartRed); Spacer(Modifier.width(4.dp)) } }
                Spacer(Modifier.height(10.dp))
                Text(
                    if (hud.canRestart) "Tippe, um am Speicherpunkt weiterzuspielen" else " ",
                    color = Color.White, fontSize = 16.sp, fontFamily = FontFamily.Monospace,
                )
            }
            Phase.GAME_OVER -> CenterText(
                title = "GAME OVER",
                lines = listOf(
                    "Punkte: ${hud.score}  ·  Level ${hud.level}",
                    if (newRecord) "Neuer Rekord!" else "Rekord: $best",
                    "",
                    // Hinweis erst zeigen, wenn ein Tipp auch wirklich neu startet
                    if (hud.canRestart) "Tippe für ein neues Spiel" else " ",
                ),
                footer = null,
            )
            Phase.PLAYING -> Unit
        }
    }
}

@Composable
private fun HudText(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(text, modifier, color = color, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
}

@Composable
private fun CenterText(
    title: String,
    lines: List<String>,
    footer: String?,
    titleColor: Color = Cyan,
    extra: @Composable () -> Unit = {},
) {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, color = titleColor, fontSize = 44.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
        Spacer(Modifier.height(8.dp))
        lines.forEach {
            Text(it, color = Color.White, fontSize = 16.sp, textAlign = TextAlign.Center, fontFamily = FontFamily.Monospace)
        }
        if (footer != null) {
            Spacer(Modifier.height(8.dp))
            Text(footer, color = Gold, fontSize = 18.sp, fontFamily = FontFamily.Monospace)
        }
        extra()
    }
}

// ---------- kleine Symbole (selbst gezeichnet, keine Schrift-Abhängigkeit) ----------

@Composable
private fun HeartIcon(size: Dp, color: Color) {
    Canvas(Modifier.size(size)) { drawHeart(Offset(this.size.width / 2, this.size.height / 2), this.size.width * 0.5f, color) }
}

/** Münze mit Fortschrittsring bis zum nächsten Extraleben. */
@Composable
private fun CoinIcon(size: Dp, progress: Float) {
    Canvas(Modifier.size(size)) {
        val r = this.size.width / 2
        val c = Offset(r, r)
        drawCircle(Gold.copy(alpha = 0.25f), r, c, style = Stroke(r * 0.22f))
        drawArc(Gold, -90f, 360f * progress, false, style = Stroke(r * 0.22f))
        drawCircle(Gold, r * 0.55f, c)
    }
}

@Composable
private fun FlagIcon(size: Dp, color: Color) {
    Canvas(Modifier.size(size)) { drawFlag(Offset(this.size.width * 0.25f, this.size.height), this.size.height, color) }
}

private fun DrawScope.drawHeart(center: Offset, r: Float, color: Color) {
    val p = Path().apply {
        moveTo(center.x, center.y + r * 0.85f)
        cubicTo(center.x - r * 1.3f, center.y, center.x - r * 0.9f, center.y - r * 1.1f, center.x, center.y - r * 0.45f)
        cubicTo(center.x + r * 0.9f, center.y - r * 1.1f, center.x + r * 1.3f, center.y, center.x, center.y + r * 0.85f)
        close()
    }
    drawPath(p, color)
}

/** Fahne: [foot] = Fußpunkt der Stange, [h] = Höhe. */
private fun DrawScope.drawFlag(foot: Offset, h: Float, color: Color) {
    drawLine(color, foot, foot - Offset(0f, h), strokeWidth = h * 0.09f)
    val top = foot - Offset(0f, h)
    val p = Path().apply {
        moveTo(top.x, top.y)
        lineTo(top.x + h * 0.6f, top.y + h * 0.2f)
        lineTo(top.x, top.y + h * 0.4f)
        close()
    }
    drawPath(p, color)
}

private fun DrawScope.drawWorld(world: GameWorld, stars: List<Triple<Float, Float, Float>>) {
    val u = size.height // 1 Einheit = Bildschirmhöhe
    val t = world.time
    val scroll = world.scroll

    /**
     * Logische x-Position (Einheiten) -> Bildschirm-x (Pixel). Nach einem Richtungswechsel wird
     * gespiegelt gezeichnet (man läuft nach links); [GameWorld.cameraOffset] sorgt für den weichen Schwenk.
     */
    fun sx(x: Float, w: Float = 0f): Float =
        ((if (world.mirrored) world.viewWidth - x - w else x) + world.cameraOffset) * u

    fun posMod(v: Float, m: Float) = ((v % m) + m) % m

    // Himmel
    drawRect(Brush.verticalGradient(listOf(Background, Color(0xFF1B0638), Color(0xFF3A0A4A)), endY = GROUND_Y * u))

    // Sterne mit Parallaxe
    for ((starX, sy, depth) in stars) {
        val x = posMod(starX * size.width - scroll * u * (0.05f + depth * 0.1f), size.width)
        val twinkle = 0.5f + 0.5f * sin(t * (1f + depth * 3f) + starX * 40f)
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
    val offset = posMod(scroll * u, spacing)
    var gx = -offset - size.width
    while (gx < size.width * 2) {
        val bottomX = horizonX + (gx - horizonX) * 2.2f
        drawLine(Magenta.copy(alpha = 0.35f), Offset(gx, groundTop), Offset(bottomX, size.height), strokeWidth = 2f)
        gx += spacing
    }
    for (row in 0 until 6) {
        val p = (row + posMod(scroll * 4f, 1f)) / 6f
        val y = groundTop + (size.height - groundTop) * p * p
        drawLine(Magenta.copy(alpha = 0.15f + 0.4f * p), Offset(0f, y), Offset(size.width, y), strokeWidth = 2f)
    }
    glowLine(Cyan, Offset(0f, groundTop), Offset(size.width, groundTop))

    // Speicherpunkt-Tore: das zuletzt erreichte (leuchtet) und das nächste.
    // Während des Kameraschwenks ausgeblendet, damit sie nicht springen.
    val gateAlpha = (1f - abs(world.cameraOffset) / 0.5f).coerceIn(0f, 1f)
    if (gateAlpha > 0f) {
        drawCheckpoint(sx(PLAYER_X + (world.checkpointDistance - world.distance)), u, reached = true, t, gateAlpha)
        drawCheckpoint(sx(PLAYER_X + (world.nextCheckpointDistance - world.distance)), u, reached = false, t, gateAlpha)
    }

    // Münzen (drehen sich)
    for (g in world.coinList) {
        val c = Offset(sx(g.x), (g.y + 0.008f * sin(t * 5f + g.x * 10f)) * u)
        val r = GameWorld.COIN_RADIUS * u
        val squash = 0.25f + 0.75f * abs(cos(t * 4f + g.x * 7f))
        drawCircle(Gold.copy(alpha = 0.22f), r * 2.2f, c)
        drawOval(Gold, Offset(c.x - r * squash, c.y - r), Size(2 * r * squash, 2 * r))
        drawOval(Color(0xFFC79A00), Offset(c.x - r * squash * 0.55f, c.y - r * 0.55f), Size(2 * r * squash * 0.55f, 2 * r * 0.55f), style = Stroke(2f))
    }

    // Hindernisse
    for (o in world.obstacles) {
        val tl = Offset(sx(o.x, o.width), o.top * u)
        val sz = Size(o.width * u, o.height * u)
        when (o.kind) {
            Kind.REVERSE -> drawReverseWall(tl, sz, t, o.used)
            Kind.PLATFORM -> {
                // Blau mit hellem "Deckel": hier darf man draufspringen
                drawRoundRect(Blue.copy(alpha = 0.18f), tl - Offset(6f, 6f), Size(sz.width + 12f, sz.height + 12f), CornerRadius(10f))
                drawRoundRect(Blue.copy(alpha = 0.35f), tl, sz, CornerRadius(6f))
                drawRoundRect(Blue, tl, sz, CornerRadius(6f), style = Stroke(width = 4f))
                glowLine(Color.White, tl, tl + Offset(sz.width, 0f))
            }
            else -> {
                // Cyan = kommt von oben (drunter durch), Orange = Turm (Doppelsprung), Magenta = normaler Block
                val color = when {
                    o.kind == Kind.BAR || o.kind == Kind.HANGING -> Cyan
                    o.height > 0.22f -> Orange
                    else -> Magenta
                }
                drawRoundRect(color.copy(alpha = 0.18f), tl - Offset(6f, 6f), Size(sz.width + 12f, sz.height + 12f), CornerRadius(10f))
                drawRoundRect(color.copy(alpha = 0.35f), tl, sz, CornerRadius(6f))
                drawRoundRect(color, tl, sz, CornerRadius(6f), style = Stroke(width = 4f))
                if (o.kind == Kind.HANGING) {
                    // Zacken an der Unterkante: "nicht hineinspringen"
                    val teeth = (sz.width / (0.03f * u)).toInt().coerceAtLeast(2)
                    val tw = sz.width / teeth
                    val path = Path()
                    for (i in 0 until teeth) {
                        val x0 = tl.x + i * tw
                        path.moveTo(x0, tl.y + sz.height)
                        path.lineTo(x0 + tw / 2, tl.y + sz.height + 0.02f * u)
                        path.lineTo(x0 + tw, tl.y + sz.height)
                        path.close()
                    }
                    drawPath(path, color)
                }
            }
        }
    }

    // Spieler
    if (world.phase != Phase.GAME_OVER && world.phase != Phase.CRASHED) {
        val ps = PLAYER_SIZE * u
        val dir = if (world.mirrored) -1f else 1f // Laufrichtung auf dem Bildschirm
        val tl = Offset(sx(PLAYER_X, PLAYER_SIZE), world.playerY * u)
        val center = tl + Offset(ps / 2, ps / 2)
        // Schweif (hinter dem Spieler)
        for (i in 1..5) {
            drawRoundRect(
                Cyan.copy(alpha = 0.10f * (6 - i) / 5f),
                tl - Offset(dir * i * ps * 0.35f, 0f), Size(ps, ps), CornerRadius(ps * 0.2f),
            )
        }
        rotate(dir * world.rotation, center) {
            drawRoundRect(Cyan.copy(alpha = 0.25f), tl - Offset(8f, 8f), Size(ps + 16f, ps + 16f), CornerRadius(ps * 0.3f))
            drawRoundRect(Color(0xFF0B2B3A), tl, Size(ps, ps), CornerRadius(ps * 0.2f))
            drawRoundRect(Cyan, tl, Size(ps, ps), CornerRadius(ps * 0.2f), style = Stroke(width = 5f))
            drawCircle(Cyan, ps * 0.14f, center + Offset(dir * ps * 0.18f, -ps * 0.1f)) // Auge schaut in Laufrichtung
        }
    }

    // Partikel
    for (p in world.particles) {
        val a = (p.life / p.maxLife).coerceIn(0f, 1f)
        drawCircle(Color.hsv(((p.hue % 360) + 360f) % 360f, 0.8f, 1f, alpha = a), (3f + 5f * a), Offset(sx(p.x), p.y * u))
    }

    // Kurzes rotes Aufblitzen beim Tod
    if (world.deathFlash > 0f) drawRect(Magenta.copy(alpha = 0.35f * world.deathFlash))
}

/** Lila Wand über die ganze Höhe mit Pfeilen in beide Richtungen. */
private fun DrawScope.drawReverseWall(tl: Offset, sz: Size, t: Float, used: Boolean) {
    val a = if (used) 0.45f else 1f
    val pulse = 0.5f + 0.5f * sin(t * 8f)
    drawRect(Violet.copy(alpha = (0.12f + 0.12f * pulse) * a), tl - Offset(sz.width, 0f), Size(sz.width * 3, sz.height))
    drawRect(Violet.copy(alpha = 0.45f * a), tl, sz)
    drawRect(Violet.copy(alpha = a), tl, sz, style = Stroke(width = 4f))
    // Doppelpfeile ‹ › übereinander
    val cx = tl.x + sz.width / 2
    val s = sz.width * 0.35f
    var y = sz.height * 0.08f + tl.y.coerceAtLeast(0f)
    while (y < tl.y + sz.height - s) {
        val p = Path().apply {
            moveTo(cx - s * 0.2f, y - s); lineTo(cx - s * 1.0f, y); lineTo(cx - s * 0.2f, y + s)
            moveTo(cx + s * 0.2f, y - s); lineTo(cx + s * 1.0f, y); lineTo(cx + s * 0.2f, y + s)
        }
        drawPath(p, Color.White.copy(alpha = 0.85f * a), style = Stroke(width = 3f))
        y += s * 4.5f
    }
}

private fun DrawScope.glowLine(color: Color, a: Offset, b: Offset) {
    drawLine(color.copy(alpha = 0.15f), a, b, strokeWidth = 18f)
    drawLine(color.copy(alpha = 0.35f), a, b, strokeWidth = 8f)
    drawLine(color, a, b, strokeWidth = 3f)
}

/** Leuchtendes Tor am Boden. [x] = Bildschirmposition in Pixeln. */
private fun DrawScope.drawCheckpoint(x: Float, u: Float, reached: Boolean, t: Float, alpha: Float = 1f) {
    if (x < -0.1f * u || x > size.width + 0.1f * u) return
    val ground = GROUND_Y * u
    val h = 0.32f * u
    val pulse = 0.6f + 0.4f * sin(t * 6f)
    val a = (if (reached) 0.9f else 0.35f + 0.2f * pulse) * alpha
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, Green.copy(alpha = 0.35f * a)), startY = ground - h, endY = ground),
        Offset(x - 0.03f * u, ground - h), Size(0.06f * u, h),
    )
    drawLine(Green.copy(alpha = a), Offset(x, ground), Offset(x, ground - h), strokeWidth = 4f)
    drawFlag(Offset(x, ground - h + 0.06f * u), 0.06f * u, Green.copy(alpha = a))
}
