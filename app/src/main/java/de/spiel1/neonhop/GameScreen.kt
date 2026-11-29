package de.spiel1.neonhop

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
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
import kotlin.math.PI
import de.spiel1.neonhop.GameWorld.Mode
import de.spiel1.neonhop.GameWorld.Companion.FLIP_SUM

private val Background = Color(0xFF07021A)
private val Cyan = Color(0xFF29F0FF)
private val Magenta = Color(0xFFFF2BD6)
private val Gold = Color(0xFFFFD84A)
private val Orange = Color(0xFFFF7A1A)
private val Green = Color(0xFF3DFF8B)
private val HeartRed = Color(0xFFFF3B6B)
private val Blue = Color(0xFF4D8BFF)
private val Violet = Color(0xFFB45CFF)
private val Teal = Color(0xFF2AFFD5)
private val BossRed = Color(0xFFFF2A4A)

private const val PREFS = "neonhop"
private const val KEY_BEST = "best"
private const val KEY_MUTED = "muted"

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
    val bossHp: Int, // -1 = kein Boss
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
    bossHp = boss?.let { if (it.dying >= 0f) 0 else it.hp } ?: -1,
)

@Composable
fun GameScreen(world: GameWorld = remember { GameWorld() }, enableSound: Boolean = true) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    val stars = remember { List(70) { Triple(Math.random().toFloat(), Math.random().toFloat() * 0.7f, Math.random().toFloat()) } }

    var frame by remember { mutableLongStateOf(0L) }
    var hud by remember { mutableStateOf(world.hudState()) }
    var best by remember { mutableIntStateOf(prefs.getInt(KEY_BEST, 0)) }
    var newRecord by remember { mutableStateOf(false) }
    var savedRun by remember { mutableStateOf(loadRun(prefs)) }
    var muted by remember { mutableStateOf(prefs.getBoolean(KEY_MUTED, false)) }
    val sound = remember {
        if (enableSound) runCatching { SoundEngine(context) }.getOrNull()?.also { it.muted = muted } else null
    }
    DisposableEffect(sound) { onDispose { sound?.release() } }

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
                fun finishRun() {
                    newRecord = world.score > best
                    if (newRecord) {
                        best = world.score
                        prefs.edit().putInt(KEY_BEST, best).apply()
                    }
                    storeRun(prefs, null)
                    savedRun = null
                }
                while (world.events.isNotEmpty()) {
                    val e = world.events.removeFirst()
                    sfxFor(e)?.let { sound?.play(it) }
                    when (e) {
                        Event.CRASH -> {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            save()
                        }
                        Event.GAME_OVER -> {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            finishRun()
                        }
                        Event.WON -> finishRun()
                        Event.CHECKPOINT, Event.EXTRA_LIFE -> save()
                        Event.REVERSE, Event.GRAVITY, Event.SHAFT_ENTER, Event.BOSS_HIT ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        else -> Unit
                    }
                }
                sound?.music(musicFor(world))
                frame = now
                hud = world.hudState()
            }
        }
    }

    // App geht in den Hintergrund -> pausieren und Spielstand sichern.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        world.pause()
        sound?.onPause()
        if (world.phase != Phase.MENU && world.phase != Phase.GAME_OVER && world.phase != Phase.WON) save()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { sound?.onResume() }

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
            muted = muted,
            onToggleMute = {
                muted = !muted
                sound?.muted = muted
                prefs.edit().putBoolean(KEY_MUTED, muted).apply()
            },
            onNewGame = {
                storeRun(prefs, null)
                savedRun = null
                world.start()
            },
        )
    }
}

// ---------- Sound ----------

private fun sfxFor(e: Event): Synth.Sfx? = when (e) {
    Event.JUMP -> Synth.Sfx.JUMP
    Event.DOUBLE_JUMP -> Synth.Sfx.DOUBLE_JUMP
    Event.COIN -> Synth.Sfx.COIN
    Event.CRASH -> Synth.Sfx.CRASH
    Event.GAME_OVER -> Synth.Sfx.GAME_OVER
    Event.CHECKPOINT -> Synth.Sfx.CHECKPOINT
    Event.EXTRA_LIFE -> Synth.Sfx.EXTRA_LIFE
    Event.REVERSE -> Synth.Sfx.REVERSE
    Event.GRAVITY -> Synth.Sfx.GRAVITY
    Event.SHAFT_ENTER, Event.SHAFT_EXIT -> Synth.Sfx.SHAFT
    Event.BOSS_APPEAR -> Synth.Sfx.BOSS_APPEAR
    Event.BOSS_SHOT -> Synth.Sfx.BOSS_SHOT
    Event.BOSS_HIT -> Synth.Sfx.BOSS_HIT
    Event.BOSS_DEFEATED -> Synth.Sfx.BOSS_DEFEATED
    Event.WON -> Synth.Sfx.VICTORY
    Event.LEVEL_UP -> null
}

private fun musicFor(w: GameWorld): Synth.Track? = when (w.phase) {
    Phase.MENU, Phase.PLAYING, Phase.PAUSED, Phase.CRASHED ->
        if (w.boss != null && w.boss?.dying?.let { it < 0f } == true) Synth.Track.BOSS else Synth.Track.MAIN
    Phase.GAME_OVER, Phase.WON -> null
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
    muted: Boolean,
    onToggleMute: () -> Unit,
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
            if (hud.bossHp >= 0) {
                BossBar(hud.bossHp, Modifier.align(Alignment.TopCenter).padding(top = 6.dp))
            } else {
                Row(Modifier.align(Alignment.TopCenter), verticalAlignment = Alignment.CenterVertically) {
                    FlagIcon(18.dp, if (hud.checkpointFlash) Green else Green.copy(alpha = 0.5f))
                    Spacer(Modifier.width(4.dp))
                    HudText("LV ${hud.level}", Magenta)
                }
            }
            HudText("${hud.score}", Color.White, Modifier.align(Alignment.TopEnd))
        }

        when (hud.phase) {
            Phase.MENU -> CenterText(
                title = "NEON HOP",
                lines = listOf(
                    "Tippen = Springen · Halten = höher · 2× = Doppelsprung",
                    "Orange: Doppelsprung · Blau: draufspringen · Lila: Richtungswechsel",
                    "Gelb: Schwerkraft · Türkis: Schacht · ${GameWorld.COINS_PER_LIFE} Münzen = 1 Leben",
                    "Nach Level ${GameWorld.MAX_LEVEL} wartet der Wächter …",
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
            Phase.WON -> CenterText(
                title = "GEWONNEN!",
                titleColor = Gold,
                lines = listOf(
                    "Du hast den Wächter besiegt!",
                    "Punkte: ${hud.score}",
                    if (newRecord) "Neuer Rekord!" else "Rekord: $best",
                    "",
                    if (hud.canRestart) "Tippe für ein neues Spiel" else " ",
                ),
                footer = null,
            )
            Phase.PLAYING -> Unit
        }

        // Ton an/aus – nur außerhalb des Spiels, damit es beim Spielen nicht stört
        if (hud.phase != Phase.PLAYING) {
            SpeakerButton(muted, onToggleMute, Modifier.align(Alignment.TopEnd))
        }
    }
}

@Composable
private fun SpeakerButton(muted: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Canvas(modifier.size(44.dp).clickable(onClick = onClick).padding(8.dp)) {
        val w = size.width
        val h = size.height
        val body = Path().apply {
            moveTo(w * 0.05f, h * 0.35f); lineTo(w * 0.3f, h * 0.35f); lineTo(w * 0.6f, h * 0.08f)
            lineTo(w * 0.6f, h * 0.92f); lineTo(w * 0.3f, h * 0.65f); lineTo(w * 0.05f, h * 0.65f); close()
        }
        val c = if (muted) Color.White.copy(alpha = 0.5f) else Cyan
        drawPath(body, c)
        if (muted) {
            drawLine(HeartRed, Offset(w * 0.7f, h * 0.3f), Offset(w * 0.98f, h * 0.7f), strokeWidth = w * 0.08f)
            drawLine(HeartRed, Offset(w * 0.98f, h * 0.3f), Offset(w * 0.7f, h * 0.7f), strokeWidth = w * 0.08f)
        } else {
            drawArc(c, -45f, 90f, false, Offset(w * 0.45f, h * 0.3f), Size(w * 0.4f, h * 0.4f), style = Stroke(w * 0.07f))
            drawArc(c, -45f, 90f, false, Offset(w * 0.35f, h * 0.12f), Size(w * 0.65f, h * 0.76f), style = Stroke(w * 0.07f))
        }
    }
}

/** Lebensbalken des Endbosses (statt der Level-Anzeige). */
@Composable
private fun BossBar(hp: Int, modifier: Modifier) {
    Canvas(modifier.size(width = 160.dp, height = 14.dp)) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(BossRed.copy(alpha = 0.2f), cornerRadius = r)
        drawRoundRect(
            BossRed, size = Size(size.width * hp / GameWorld.BOSS_HP.toFloat(), size.height), cornerRadius = r,
        )
        drawRoundRect(BossRed, cornerRadius = r, style = Stroke(2f))
        for (i in 1 until GameWorld.BOSS_HP) {
            val x = size.width * i / GameWorld.BOSS_HP
            drawLine(Background, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2f)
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
    val blend = smoothstep(world.shaftBlend)

    // ---- Hintergrund (bei Schwerkraft-Umkehr senkrecht gespiegelt, mit kurzer Klapp-Animation) ----
    drawRect(Background)
    if (blend < 1f) {
        scale(1f, world.gravityAnim, pivot = Offset(0f, FLIP_SUM / 2 * u)) {
            drawLandscape(world, stars, u, alpha = 1f - blend)
        }
    }
    if (blend > 0f) drawShaftBackground(world, stars, u, alpha = blend)

    // ---- Spielwelt in logischen Koordinaten; die Lage (Spiegelung, Drehung) macht die Transformation ----
    val up = world.shaftDirection == Mode.SHAFT_UP
    val angle = (if (up) -90f else 90f) * blend
    val anchorLogical = Offset((PLAYER_X + PLAYER_SIZE / 2) * u, GROUND_Y * u)
    val shaftAnchor = if (up) Offset(size.width / 2 + 0.45f * u, 0.85f * u) else Offset(size.width / 2 - 0.45f * u, 0.15f * u)
    val anchor = anchorLogical + (shaftAnchor - anchorLogical) * blend
    withTransform({
        translate(anchor.x, anchor.y)
        rotate(angle, Offset.Zero)
        translate(-anchorLogical.x, -anchorLogical.y)
        translate(world.cameraOffset * u, 0f)
        if (world.mirrored) scale(-1f, 1f, Offset(world.viewWidth * u / 2, 0f))
        if (world.gravityFlipped) scale(1f, -1f, Offset(0f, FLIP_SUM / 2 * u))
    }) {
        drawWorldObjects(world, u, t, blend)
    }

    // Kurzes rotes Aufblitzen beim Tod
    if (world.deathFlash > 0f) drawRect(Magenta.copy(alpha = 0.35f * world.deathFlash))
    // Roter Rand-Puls, solange der Boss angreift
    world.boss?.let { b ->
        if (b.dying < 0f) {
            val a = 0.12f + 0.25f * b.charge
            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, BossRed.copy(alpha = a)), startX = size.width * 0.75f, endX = size.width))
        }
    }
}

private fun smoothstep(x: Float) = x * x * (3f - 2f * x)
private fun posMod(v: Float, m: Float) = ((v % m) + m) % m

/** Synthwave-Landschaft: Himmel, Sterne, Sonne, Gitterboden. */
private fun DrawScope.drawLandscape(world: GameWorld, stars: List<Triple<Float, Float, Float>>, u: Float, alpha: Float) {
    val t = world.time
    val scroll = world.scroll
    drawRect(Brush.verticalGradient(listOf(Background, Color(0xFF1B0638), Color(0xFF3A0A4A)), endY = GROUND_Y * u), alpha = alpha)
    for ((starX, sy, depth) in stars) {
        val x = posMod(starX * size.width - scroll * u * (0.05f + depth * 0.1f), size.width)
        val twinkle = 0.5f + 0.5f * sin(t * (1f + depth * 3f) + starX * 40f)
        drawCircle(Color.White.copy(alpha = (0.25f + 0.5f * twinkle * depth) * alpha), radius = 1f + depth * 2.5f, center = Offset(x, sy * u))
    }
    val sun = Offset(size.width * 0.72f, GROUND_Y * u - 0.02f * u)
    drawCircle(Brush.radialGradient(listOf(Magenta.copy(alpha = 0.55f * alpha), Color.Transparent), sun, 0.45f * u), 0.45f * u, sun)
    drawCircle(Brush.verticalGradient(listOf(Gold, Magenta), startY = sun.y - 0.2f * u, endY = sun.y), 0.2f * u, sun, alpha = alpha)

    val groundTop = GROUND_Y * u
    drawRect(Color(0xFF12002A), Offset(0f, groundTop), Size(size.width, size.height - groundTop), alpha = alpha)
    val horizonX = size.width / 2
    val spacing = 0.12f * u
    var gx = -posMod(scroll * u, spacing) - size.width
    while (gx < size.width * 2) {
        val bottomX = horizonX + (gx - horizonX) * 2.2f
        drawLine(Magenta.copy(alpha = 0.35f * alpha), Offset(gx, groundTop), Offset(bottomX, size.height), strokeWidth = 2f)
        gx += spacing
    }
    for (row in 0 until 6) {
        val p = (row + posMod(scroll * 4f, 1f)) / 6f
        val y = groundTop + (size.height - groundTop) * p * p
        drawLine(Magenta.copy(alpha = (0.15f + 0.4f * p) * alpha), Offset(0f, y), Offset(size.width, y), strokeWidth = 2f)
    }
}

/** Hintergrund im Schacht: dunkler Tunnel mit vorbeiziehenden Leuchtstreifen. */
private fun DrawScope.drawShaftBackground(world: GameWorld, stars: List<Triple<Float, Float, Float>>, u: Float, alpha: Float) {
    val dir = if (world.shaftDirection == Mode.SHAFT_UP) 1f else -1f // beim Hochlaufen ziehen Streifen nach unten
    drawRect(Brush.horizontalGradient(listOf(Color(0xFF020B1A), Color(0xFF0A1F3A), Color(0xFF020B1A))), alpha = alpha)
    for ((starX, sy, depth) in stars) {
        val y = posMod(sy * size.height + dir * world.scroll * u * (0.1f + depth * 0.3f), size.height)
        drawLine(
            Teal.copy(alpha = 0.15f * depth * alpha), Offset(starX * size.width, y), Offset(starX * size.width, y + 0.04f * u * (1 + depth)),
            strokeWidth = 1f + depth * 2f,
        )
    }
    val spacing = 0.2f * u
    var y = posMod(dir * world.scroll * u, spacing) - spacing
    while (y < size.height + spacing) {
        drawLine(Teal.copy(alpha = 0.08f * alpha), Offset(0f, y), Offset(size.width, y), strokeWidth = 2f)
        y += spacing
    }
}

/** Alles, was sich bewegt – in logischen Koordinaten (wird von [drawWorld] passend transformiert). */
private fun DrawScope.drawWorldObjects(world: GameWorld, u: Float, t: Float, shaftBlend: Float) {
    val left = -3f * u
    val right = (world.viewWidth + 3f) * u
    val groundTop = GROUND_Y * u
    // Wand-Körper im Schacht (im normalen Lauf zeichnet der Hintergrund den Boden)
    if (shaftBlend > 0f) drawRect(Color(0xFF0B1630).copy(alpha = shaftBlend), Offset(left, groundTop), Size(right - left, 0.8f * u))
    glowLine(if (shaftBlend > 0.5f) Teal else Cyan, Offset(left, groundTop), Offset(right, groundTop))

    // Speicherpunkt-Tore (während eines Kameraschwenks ausgeblendet, damit sie nicht springen)
    val gateAlpha = (1f - abs(world.cameraOffset) / 0.5f).coerceIn(0f, 1f)
    if (gateAlpha > 0f) {
        drawCheckpoint((PLAYER_X + (world.checkpointDistance - world.distance)) * u, u, reached = true, t, gateAlpha)
        drawCheckpoint((PLAYER_X + (world.nextCheckpointDistance - world.distance)) * u, u, reached = false, t, gateAlpha)
    }

    // Münzen (drehen sich)
    for (g in world.coinList) {
        val c = Offset(g.x * u, (g.y + 0.008f * sin(t * 5f + g.x * 10f)) * u)
        val r = GameWorld.COIN_RADIUS * u
        val squash = 0.25f + 0.75f * abs(cos(t * 4f + g.x * 7f))
        drawCircle(Gold.copy(alpha = 0.22f), r * 2.2f, c)
        drawOval(Gold, Offset(c.x - r * squash, c.y - r), Size(2 * r * squash, 2 * r))
        drawOval(Color(0xFFC79A00), Offset(c.x - r * squash * 0.55f, c.y - r * 0.55f), Size(2 * r * squash * 0.55f, 2 * r * 0.55f), style = Stroke(2f))
    }

    // Hindernisse
    for (o in world.obstacles) {
        val tl = Offset(o.x * u, o.top * u)
        val sz = Size(o.width * u, o.height * u)
        when (o.kind) {
            Kind.REVERSE -> drawReverseWall(tl, sz, t, o.used)
            Kind.GRAVITY -> drawGate(tl, sz, t, o.used, Gold, arrowsUp = true, arrowsDown = true)
            Kind.SHAFT_UP -> drawGate(tl, sz, t, o.used, Teal, arrowsUp = true, arrowsDown = false)
            Kind.SHAFT_DOWN -> drawGate(tl, sz, t, o.used, Teal, arrowsUp = false, arrowsDown = true)
            Kind.SHOT -> drawOrb(tl, sz, BossRed, t, trail = true)
            Kind.ORB -> drawOrb(tl, sz, Green, t, trail = false)
            Kind.PLATFORM -> {
                drawRoundRect(Blue.copy(alpha = 0.18f), tl - Offset(6f, 6f), Size(sz.width + 12f, sz.height + 12f), CornerRadius(10f))
                drawRoundRect(Blue.copy(alpha = 0.35f), tl, sz, CornerRadius(6f))
                drawRoundRect(Blue, tl, sz, CornerRadius(6f), style = Stroke(width = 4f))
                glowLine(Color.White, tl, tl + Offset(sz.width, 0f))
            }
            else -> {
                val color = when {
                    o.kind == Kind.BAR || o.kind == Kind.HANGING -> Cyan
                    o.height > 0.22f -> Orange
                    else -> Magenta
                }
                drawRoundRect(color.copy(alpha = 0.18f), tl - Offset(6f, 6f), Size(sz.width + 12f, sz.height + 12f), CornerRadius(10f))
                drawRoundRect(color.copy(alpha = 0.35f), tl, sz, CornerRadius(6f))
                drawRoundRect(color, tl, sz, CornerRadius(6f), style = Stroke(width = 4f))
                if (o.kind == Kind.HANGING) {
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

    // Endboss und zurückgeschleuderte Kugeln
    world.boss?.let { drawBoss(it, world.bossX * u, world.bossY * u, u, t, Offset((PLAYER_X + PLAYER_SIZE / 2) * u, world.playerY * u)) }
    for (r in world.reflected) {
        val c = Offset(r.x * u, r.y * u)
        drawLine(Green.copy(alpha = 0.4f), c, c - Offset(0.12f * u, 0f), strokeWidth = 0.02f * u)
        drawCircle(Green.copy(alpha = 0.3f), 0.04f * u, c)
        drawCircle(Green, 0.022f * u, c)
    }

    // Spieler
    if (world.phase != Phase.GAME_OVER && world.phase != Phase.CRASHED && world.phase != Phase.WON) {
        val ps = PLAYER_SIZE * u
        val tl = Offset(PLAYER_X * u, world.playerY * u)
        val center = tl + Offset(ps / 2, ps / 2)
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
            drawCircle(Cyan, ps * 0.14f, center + Offset(ps * 0.18f, -ps * 0.1f)) // Auge schaut in Laufrichtung
        }
    }

    // Partikel
    for (p in world.particles) {
        val a = (p.life / p.maxLife).coerceIn(0f, 1f)
        drawCircle(Color.hsv(((p.hue % 360) + 360f) % 360f, 0.8f, 1f, alpha = a), (3f + 5f * a), Offset(p.x * u, p.y * u))
    }
}

/** Leuchtendes Tor über die ganze Höhe mit Pfeilen (Schwerkraft-Portal oder Schacht-Eingang). */
private fun DrawScope.drawGate(tl: Offset, sz: Size, t: Float, used: Boolean, color: Color, arrowsUp: Boolean, arrowsDown: Boolean) {
    val a = if (used) 0.35f else 1f
    val pulse = 0.5f + 0.5f * sin(t * 7f)
    drawRect(color.copy(alpha = (0.10f + 0.12f * pulse) * a), tl - Offset(sz.width * 1.5f, 0f), Size(sz.width * 4, sz.height))
    drawRect(color.copy(alpha = 0.35f * a), tl, sz)
    drawLine(color.copy(alpha = a), tl, tl + Offset(0f, sz.height), strokeWidth = 4f)
    drawLine(color.copy(alpha = a), tl + Offset(sz.width, 0f), tl + Offset(sz.width, sz.height), strokeWidth = 4f)
    val cx = tl.x + sz.width / 2
    val s = sz.width * 0.4f
    val bottom = tl.y + sz.height
    var y = bottom - s * 2
    var i = 0
    // Pfeile wandern in ihre Richtung
    val shift = posMod(t * 2f, 1f) * s * 3
    while (y > max(tl.y, bottom - 60 * s) && i < 30) {
        val yy = y - shift * (if (arrowsUp && !arrowsDown) 1 else if (arrowsDown && !arrowsUp) -1 else 0)
        val path = Path()
        if (arrowsUp) { path.moveTo(cx - s, yy); path.lineTo(cx, yy - s); path.lineTo(cx + s, yy) }
        if (arrowsDown) { path.moveTo(cx - s, yy - s * 0.4f); path.lineTo(cx, yy + s * 0.6f); path.lineTo(cx + s, yy - s * 0.4f) }
        drawPath(path, Color.White.copy(alpha = 0.85f * a), style = Stroke(width = 3f))
        y -= s * 3
        i++
    }
}

private fun max(a: Float, b: Float) = if (a > b) a else b

/** Kugel des Bosses (rot = gefährlich, grün = zum Anspringen). */
private fun DrawScope.drawOrb(tl: Offset, sz: Size, color: Color, t: Float, trail: Boolean) {
    val c = tl + Offset(sz.width / 2, sz.height / 2)
    val r = sz.minDimension / 2
    if (trail) drawLine(color.copy(alpha = 0.35f), c, c + Offset(r * 4, 0f), strokeWidth = r * 1.2f)
    val pulse = 0.5f + 0.5f * sin(t * 12f)
    drawCircle(color.copy(alpha = 0.25f + 0.15f * pulse), r * 1.9f, c)
    drawCircle(color, r, c)
    drawCircle(Color.White.copy(alpha = 0.8f), r * 0.4f, c - Offset(r * 0.25f, r * 0.25f))
    if (!trail) drawCircle(color, r * (1.4f + 0.4f * pulse), c, style = Stroke(3f))
}

/** Der Endboss: ein schwebender Neon-Wächter mit Auge, das dem Spieler folgt. */
private fun DrawScope.drawBoss(b: GameWorld.Boss, x: Float, y: Float, u: Float, t: Float, player: Offset) {
    val dying = b.dying
    if (dying > 1.6f) return
    val scale = if (dying >= 0f) (1f - dying / 1.6f).coerceAtLeast(0f) else 1f
    val flicker = if (dying >= 0f && ((t * 20).toInt() % 2 == 0)) 0.4f else 1f
    val r = 0.15f * u * scale
    val c = Offset(x, y)
    val charge = b.charge
    // Aura
    drawCircle(BossRed.copy(alpha = (0.18f + 0.3f * charge) * flicker), r * (1.8f + 0.3f * charge), c)
    // Stacheln
    val spikes = Path()
    for (i in 0 until 10) {
        val a = (i / 10f) * 2 * PI.toFloat() + t * 0.6f
        val a1 = a - 0.18f
        val a2 = a + 0.18f
        spikes.moveTo(c.x + cos(a1) * r * 0.9f, c.y + sin(a1) * r * 0.9f)
        spikes.lineTo(c.x + cos(a) * r * 1.45f, c.y + sin(a) * r * 1.45f)
        spikes.lineTo(c.x + cos(a2) * r * 0.9f, c.y + sin(a2) * r * 0.9f)
        spikes.close()
    }
    drawPath(spikes, Magenta.copy(alpha = flicker))
    // Körper (Sechseck)
    val hex = Path()
    for (i in 0 until 6) {
        val a = (i / 6f) * 2 * PI.toFloat() - t * 0.3f
        val px = c.x + cos(a) * r
        val py = c.y + sin(a) * r
        if (i == 0) hex.moveTo(px, py) else hex.lineTo(px, py)
    }
    hex.close()
    drawPath(hex, Color(0xFF2A0020).copy(alpha = flicker))
    drawPath(hex, BossRed.copy(alpha = flicker), style = Stroke(width = 6f))
    // Innerer Ring
    for (i in 0 until 6) {
        drawArc(
            Magenta.copy(alpha = 0.8f * flicker), (i * 60f) + t * 120f, 35f, false,
            c - Offset(r * 0.7f, r * 0.7f), Size(r * 1.4f, r * 1.4f), style = Stroke(4f),
        )
    }
    // Auge – Pupille schaut zum Spieler
    val eyeR = r * 0.38f
    drawCircle(Color.White.copy(alpha = flicker), eyeR, c)
    val dx = player.x - c.x
    val dy = player.y - c.y
    val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
    val pupil = c + Offset(dx / len, dy / len) * (eyeR * 0.45f)
    drawCircle(BossRed, eyeR * (0.45f + 0.2f * charge), pupil)
    drawCircle(Color.White, eyeR * 0.12f, pupil - Offset(eyeR * 0.12f, eyeR * 0.12f))
    // Treffer-Blitz
    if (b.flash > 0f) drawCircle(Color.White.copy(alpha = 0.7f * b.flash), r * 1.2f, c)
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

/** Leuchtendes Tor am Boden. [x] = Position in Pixeln (logisch, vor der Transformation). */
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
