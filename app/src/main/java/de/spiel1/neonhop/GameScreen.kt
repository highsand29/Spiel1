package de.spiel1.neonhop

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.PathEffect
import android.content.SharedPreferences
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.key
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.max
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
private const val KEY_WORLDS = "worlds_unlocked"
private const val KEY_SCORES = "highscores"

private fun today(): String = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yy"))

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
    val bossMaxHp: Int,
    val world: Int,
    val goodieReady: GameWorld.Goodie?,
    val goodieActive: GameWorld.Goodie?,
    val goodieLeft: Float, // 0..1, in 2-%-Schritten (damit nicht jedes Bild neu aufgebaut wird)
    val extras: Set<Extra>,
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
    bossMaxHp = boss?.maxHp ?: GameWorld.BOSS_HP,
    world = world,
    goodieReady = goodieReady,
    goodieActive = activeGoodie,
    goodieLeft = (goodieTime / GameWorld.GOODIE_DURATION * 50f).toInt() / 50f,
    extras = runExtras,
)

@Composable
fun GameScreen(
    world: GameWorld = remember { GameWorld() },
    enableSound: Boolean = true,
    unlockAllWorlds: Boolean? = null,
    initialShopOpen: Boolean = false,
    initialShopTab: Int = 0,
    initialProfile: Profile? = null,
    initialHighscores: Highscores? = null,
    initialScoresOpen: Boolean = false,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    val stars = remember { List(70) { Triple(Math.random().toFloat(), Math.random().toFloat() * 0.7f, Math.random().toFloat()) } }

    var frame by remember { mutableLongStateOf(0L) }
    var hud by remember { mutableStateOf(world.hudState()) }
    var best by remember { mutableIntStateOf(prefs.getInt(KEY_BEST, 0)) }
    var newRecord by remember { mutableStateOf(false) }
    var savedRun by remember { mutableStateOf(loadRun(prefs)) }
    var shopOpen by remember { mutableStateOf(initialShopOpen) }
    var profile by remember { mutableStateOf(initialProfile ?: Profile.decode { prefs.getString("p_$it", null) }) }
    fun updateProfile(p: Profile?) {
        if (p == null) return
        profile = p
        prefs.edit().apply { p.encode().forEach { (k, v) -> putString("p_$k", v) } }.apply()
    }
    var scoresOpen by remember { mutableStateOf(initialScoresOpen) }
    var highscores by remember { mutableStateOf(initialHighscores ?: Highscores.decode(prefs.getString(KEY_SCORES, null))) }
    /** Platz des zuletzt beendeten Spiels in der Tabelle (zum Hervorheben), null = nicht drin. */
    var lastRank by remember { mutableStateOf<Int?>(null) }
    // Zurück-Taste: Shop/Tabelle schließen, sonst im Spiel pausieren
    BackHandler(enabled = shopOpen) { shopOpen = false }
    BackHandler(enabled = !shopOpen && scoresOpen) { scoresOpen = false }
    // In Test-Builds sind alle Welten wählbar, im Store nur die schon erreichten
    val allUnlocked = unlockAllWorlds ?: ((context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0)
    var worldsUnlocked by remember {
        mutableIntStateOf(if (allUnlocked) GameWorld.WORLD_COUNT else max(1, prefs.getInt(KEY_WORLDS, 1)))
    }
    fun unlockWorld(n: Int) {
        if (n > worldsUnlocked) {
            worldsUnlocked = n.coerceAtMost(GameWorld.WORLD_COUNT)
            prefs.edit().putInt(KEY_WORLDS, worldsUnlocked).apply()
        }
    }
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
                world.nextGameExtras = profile.activeExtras()
                world.skin = profile.skin
                world.musicClock = sound?.musicPositionSeconds()
                world.update(dt)
                fun finishRun(won: Boolean) {
                    newRecord = world.score > best
                    if (newRecord) {
                        best = world.score
                        prefs.edit().putInt(KEY_BEST, best).apply()
                    }
                    val (table, rank) = highscores.add(
                        ScoreEntry(world.score, world.world, if (won) GameWorld.MAX_LEVEL else world.level, today(), won),
                    )
                    highscores = table
                    lastRank = rank
                    prefs.edit().putString(KEY_SCORES, table.encode()).apply()
                    storeRun(prefs, null)
                    savedRun = null
                }
                while (world.events.isNotEmpty()) {
                    val e = world.events.removeFirst()
                    sfxFor(e)?.let { sound?.play(it, rate = if (e == Event.JUMP || e == Event.DOUBLE_JUMP) chordRate(world) else 1f) }
                    when (e) {
                        Event.CRASH -> {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            save()
                        }
                        Event.GAME_OVER -> {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            finishRun(won = false)
                        }
                        Event.WON -> finishRun(won = true)
                        Event.RUN_START -> { sound?.restartMusic(); world.musicRestarted() }
                        Event.ABORTED -> finishRun(won = false)
                        Event.WORLD_CLEAR -> {
                            unlockWorld(world.world + 2)
                            save()
                        }
                        Event.GOODIE_READY -> save()
                        // jede Münze landet auch auf dem Konto
                        Event.COIN -> updateProfile(profile.earn(if (Extra.DOUBLE_COINS in world.runExtras) 2 else 1))
                        Event.BIG_COIN -> updateProfile(profile.earn(GameWorld.BIG_COIN_VALUE * if (Extra.DOUBLE_COINS in world.runExtras) 2 else 1))
                        // neues Spiel: jedes Extra verbraucht eines seiner Spiele
                        Event.NEW_GAME -> updateProfile(profile.consumeGame())
                        Event.CHECKPOINT, Event.EXTRA_LIFE -> save()
                        Event.REVERSE, Event.GRAVITY, Event.BOSS_HIT ->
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
                fun fingerHeight(pos: Offset) =
                    ViewTransform(world, size.width.toFloat(), size.height.toFloat()).toLogicalY(pos)
                awaitEachGesture {
                    val down = awaitFirstDown()
                    // Auf dem Startbildschirm startet ein Tipp nichts – gespielt wird nur über die Welt-Felder
                    if (world.phase == Phase.MENU) return@awaitEachGesture
                    world.touchDown(fingerHeight(down.position))
                    // Finger verfolgen (beim Fliegen steuert seine Höhe den Spieler)
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        world.touchMove(fingerHeight(change.position))
                    }
                    world.touchUp()
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            @Suppress("UNUSED_EXPRESSION") frame // bei jedem Frame neu zeichnen
            world.setViewport(size.width, size.height)
            drawWorld(world, stars, profile.skin, profile.trail)
        }
        Overlay(
            hud = hud,
            best = best,
            newRecord = newRecord,
            savedRun = if (hud.phase == Phase.MENU) savedRun else null,
            worldsUnlocked = worldsUnlocked,
            onGoodie = { world.activateGoodie() },
            onSelectWorld = { w ->
                storeRun(prefs, null)
                savedRun = null
                world.start(w)
            },
            muted = muted,
            onToggleMute = {
                muted = !muted
                sound?.muted = muted
                prefs.edit().putBoolean(KEY_MUTED, muted).apply()
            },
            onOpenShop = { shopOpen = true },
            onContinue = { savedRun?.let { world.resumeRun(it) } },
            wallet = profile.coins,
            highscores = highscores,
            lastRank = lastRank,
            onOpenScores = { scoresOpen = true },
            onPause = { world.pause() },
            onResume = { world.resume() },
            onAbort = { world.abort() },
        )
        if (scoresOpen) HighscoreScreen(highscores, lastRank, onClose = { scoresOpen = false })
        if (shopOpen) ShopScreen(
            initialTab = initialShopTab,
            profile = profile,
            onChange = { updateProfile(it) },
            onClose = { shopOpen = false },
        )
    }
}

// ---------- Sound ----------

private fun sfxFor(e: Event): Synth.Sfx? = when (e) {
    Event.JUMP -> Synth.Sfx.JUMP
    Event.DOUBLE_JUMP -> Synth.Sfx.DOUBLE_JUMP
    Event.COIN -> Synth.Sfx.COIN
    Event.BIG_COIN -> Synth.Sfx.BIG_COIN
    Event.CRASH -> Synth.Sfx.CRASH
    Event.GAME_OVER -> Synth.Sfx.GAME_OVER
    Event.CHECKPOINT -> Synth.Sfx.CHECKPOINT
    Event.EXTRA_LIFE -> Synth.Sfx.EXTRA_LIFE
    Event.REVERSE -> Synth.Sfx.REVERSE
    Event.GRAVITY -> Synth.Sfx.GRAVITY
    Event.BOSS_APPEAR -> Synth.Sfx.BOSS_APPEAR
    Event.BOSS_SHOT -> Synth.Sfx.BOSS_SHOT
    Event.BOSS_HIT -> Synth.Sfx.BOSS_HIT
    Event.BOSS_DEFEATED -> Synth.Sfx.BOSS_DEFEATED
    Event.WON, Event.WORLD_CLEAR -> Synth.Sfx.VICTORY
    Event.GOODIE_READY -> Synth.Sfx.GOODIE_READY
    Event.GOODIE_START -> Synth.Sfx.POWER_UP
    Event.GOODIE_END -> Synth.Sfx.POWER_DOWN
    Event.SHIELD_SMASH -> Synth.Sfx.SMASH
    Event.LEVEL_UP, Event.NEW_GAME, Event.ABORTED, Event.RUN_START -> null
}

/**
 * Tonhöhe für Sprungtöne passend zum Akkord, der gerade in der Musik läuft (Grundton des Taktes).
 * Spielmusik a-Moll: Am–F–C–G, Bossmusik d-Moll: Dm–B♭–Gm–A (Halbtöne relativ zu A).
 */
private fun chordRate(w: GameWorld): Float {
    val boss = w.boss != null
    val bpm = if (boss) 140f else GameWorld.MUSIC_BPM
    val bar = ((w.beatClock / (4 * 60f / bpm)).toInt() % 4 + 4) % 4
    val semis = if (boss) intArrayOf(5, 1, -2, 0)[bar] else intArrayOf(0, -4, 3, -2)[bar]
    return Math.pow(2.0, semis / 12.0).toFloat()
}

private fun musicFor(w: GameWorld): Synth.Track? = when (w.phase) {
    Phase.MENU, Phase.PLAYING, Phase.PAUSED, Phase.CRASHED ->
        if (w.boss != null && w.boss?.dying?.let { it < 0f } == true) Synth.Track.BOSS else Synth.Track.MAIN
    Phase.GAME_OVER, Phase.WON, Phase.WORLD_CLEAR -> null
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
        world = p.getInt("run_world", 0),
        bonus = p.getInt("run_bonus", 0),
        goodie = p.getString("run_goodie", null)?.let { n -> GameWorld.Goodie.entries.firstOrNull { it.name == n } },
        extras = p.getString("run_extras", "").orEmpty().split(',').mapNotNull { n -> Extra.entries.firstOrNull { it.name == n } }.toSet(),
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
            .putInt("run_world", run.world)
            .putInt("run_bonus", run.bonus)
            .putString("run_goodie", run.goodie?.name)
            .putString("run_extras", run.extras.joinToString(",") { it.name })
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
    worldsUnlocked: Int,
    onGoodie: () -> Unit,
    onSelectWorld: (Int) -> Unit,
    muted: Boolean,
    onToggleMute: () -> Unit,
    onContinue: () -> Unit,
    onOpenShop: () -> Unit,
    wallet: Int,
    highscores: Highscores,
    lastRank: Int?,
    onOpenScores: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onAbort: () -> Unit,
) {
    // Zurück-Taste im Spiel = Pause
    BackHandler(enabled = hud.phase == Phase.PLAYING) { onPause() }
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
                // aktive Shop-Extras als kleine Symbole
                for (e in hud.extras) {
                    Spacer(Modifier.width(10.dp))
                    Canvas(Modifier.size(20.dp)) { drawExtraIcon(e, Offset(size.width / 2, size.height / 2), size.minDimension * 0.45f) }
                }
            }
            if (hud.bossHp >= 0) {
                BossBar(hud.bossHp, hud.bossMaxHp, WorldTheme.of(hud.world).bossName, Modifier.align(Alignment.TopCenter))
            } else {
                Row(Modifier.align(Alignment.TopCenter), verticalAlignment = Alignment.CenterVertically) {
                    FlagIcon(18.dp, if (hud.checkpointFlash) Green else Green.copy(alpha = 0.5f))
                    Spacer(Modifier.width(4.dp))
                    HudText("LV ${hud.world + 1}-${hud.level}", WorldTheme.of(hud.world).block)
                }
            }
            Row(Modifier.align(Alignment.TopEnd), verticalAlignment = Alignment.CenterVertically) {
                HudText("${hud.score}", Color.White)
                if (hud.phase == Phase.PLAYING) {
                    Spacer(Modifier.width(12.dp))
                    PauseButton(onPause)
                }
            }
            // Goodie-Taste unten links: erscheint, sobald ein Goodie bereit ist; zeigt beim Wirken die Restzeit
            if (hud.goodieActive != null || hud.goodieReady != null) {
                GoodieButton(
                    ready = if (hud.phase == Phase.PLAYING) hud.goodieReady else null,
                    active = hud.goodieActive,
                    left = hud.goodieLeft,
                    onClick = onGoodie,
                    modifier = Modifier.align(Alignment.BottomStart),
                )
            }
        }

        when (hud.phase) {
            // scrollbar, falls der Bildschirm zu niedrig ist (z. B. mit "Weiterspielen"-Knopf)
            Phase.MENU -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 34.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("NEON HOP", color = Cyan, fontSize = 32.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                Text(
                    "Tippen = Springen · Halten = höher · 2× = Doppelsprung · ${GameWorld.COINS_PER_GOODIE} Münzen = 1 Goodie",
                    color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                if (savedRun != null) {
                    // Gespeichertes Spiel fortsetzen
                    OutlinedButton(
                        onClick = onContinue,
                        border = BorderStroke(2.dp, Cyan),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Cyan.copy(alpha = 0.2f), contentColor = Cyan),
                        modifier = Modifier.height(38.dp),
                    ) {
                        Text(
                            "▶ Weiterspielen: ${WorldTheme.of(savedRun.world).title} · Level ${1 + (savedRun.checkpointDistance / GameWorld.LEVEL_DISTANCE).toInt()} · ${savedRun.lives} Leben",
                            fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                }
                Text(
                    if (savedRun != null) "… oder neue Welt wählen:" else "Wähle eine Welt:",
                    color = Gold, fontSize = 14.sp, fontFamily = FontFamily.Monospace,
                )
                Spacer(Modifier.height(4.dp))
                // Welten-Raster: 3 Reihen à 5 Felder; gesperrte Welten ausgegraut
                for (row in 0 until (GameWorld.WORLD_COUNT + 4) / 5) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 2.dp)) {
                        for (col in 0 until 5) {
                            val w = row * 5 + col
                            if (w >= GameWorld.WORLD_COUNT) break
                            val theme = WorldTheme.of(w)
                            val open = w < worldsUnlocked
                            OutlinedButton(
                                onClick = { if (open) onSelectWorld(w) },
                                enabled = open,
                                border = BorderStroke(1.5.dp, if (open) theme.block else Color.Gray.copy(alpha = 0.5f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = Background.copy(alpha = 0.85f),
                                    contentColor = theme.block,
                                    disabledContainerColor = Background.copy(alpha = 0.6f),
                                    disabledContentColor = Color.Gray,
                                ),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp),
                                modifier = Modifier.width(132.dp).height(31.dp),
                            ) {
                                Text(
                                    "${w + 1} ${if (open) theme.title else "???"}",
                                    fontFamily = FontFamily.Monospace, fontSize = 11.sp, maxLines = 1,
                                )
                            }
                        }
                    }
                }
                if (best > 0) Text("Rekord: $best", color = Gold.copy(alpha = 0.8f), fontSize = 13.sp, fontFamily = FontFamily.Monospace)
            }
            Phase.PAUSED -> PauseScreen(hud, wallet, highscores, onResume, onOpenShop, onAbort)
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
                    when {
                        newRecord -> "Neuer Rekord!"
                        lastRank != null -> "Platz ${lastRank + 1} in der Highscore-Tabelle!"
                        else -> "Rekord: $best"
                    },
                    "",
                    // Hinweis erst zeigen, wenn ein Tipp auch wirklich neu startet
                    if (hud.canRestart) "Tippe, um zum Startbildschirm zu gehen" else " ",
                ),
                footer = null,
            )
            Phase.WORLD_CLEAR -> CenterText(
                title = "WELT GESCHAFFT!",
                titleColor = Gold,
                lines = listOf(
                    "Du hast ${WorldTheme.of(hud.world).bossName} besiegt!",
                    "Nächste Welt: ${WorldTheme.of(hud.world + 1).title}",
                    "Punkte: ${hud.score} · ${hud.lives} Leben · ${hud.coins} Münzen",
                    "",
                    if (hud.canRestart) "Tippe, um weiterzuspielen" else " ",
                ),
                footer = null,
            )
            Phase.WON -> CenterText(
                title = "GEWONNEN!",
                titleColor = Gold,
                lines = listOf(
                    "Du hast alle ${GameWorld.WORLD_COUNT} Welten geschafft!",
                    "Punkte: ${hud.score}",
                    when {
                        newRecord -> "Neuer Rekord!"
                        lastRank != null -> "Platz ${lastRank + 1} in der Highscore-Tabelle!"
                        else -> "Rekord: $best"
                    },
                    "",
                    if (hud.canRestart) "Tippe, um zum Startbildschirm zu gehen" else " ",
                ),
                footer = null,
            )
            Phase.PLAYING -> Unit
        }

        // Ton an/aus – nur außerhalb des Spiels, damit es beim Spielen nicht stört
        if (hud.phase != Phase.PLAYING) {
            SpeakerButton(muted, onToggleMute, Modifier.align(Alignment.TopEnd))
        }
        // Shop – nur auf der Startseite
        if (hud.phase == Phase.MENU) {
            Row(Modifier.align(Alignment.TopStart), verticalAlignment = Alignment.CenterVertically) {
                ShopButton(onOpenShop, wallet, Modifier)
                Spacer(Modifier.width(18.dp))
                ScoresButton(onOpenScores)
            }
        }
    }
}

/** Pause-Taste oben rechts im Spiel. */
@Composable
private fun PauseButton(onClick: () -> Unit) {
    Canvas(Modifier.size(40.dp).semantics { contentDescription = "Pause" }.consumingTap(onClick)) {
        val r = size.minDimension / 2
        drawCircle(Color.White.copy(alpha = 0.12f), r)
        drawCircle(Color.White.copy(alpha = 0.7f), r - 1.5f, style = Stroke(3f))
        val w = r * 0.22f
        val h = r * 0.9f
        drawRoundRect(Color.White, Offset(r - w * 1.8f, r - h / 2), Size(w, h), CornerRadius(w / 3))
        drawRoundRect(Color.White, Offset(r + w * 0.8f, r - h / 2), Size(w, h), CornerRadius(w / 3))
    }
}

/** Pokal-Symbol. */
private fun DrawScope.drawTrophy(c: Offset, r: Float, color: Color) {
    val cup = Path().apply {
        moveTo(c.x - r * 0.65f, c.y - r * 0.8f); lineTo(c.x + r * 0.65f, c.y - r * 0.8f)
        cubicTo(c.x + r * 0.65f, c.y + r * 0.1f, c.x + r * 0.3f, c.y + r * 0.3f, c.x, c.y + r * 0.3f)
        cubicTo(c.x - r * 0.3f, c.y + r * 0.3f, c.x - r * 0.65f, c.y + r * 0.1f, c.x - r * 0.65f, c.y - r * 0.8f); close()
    }
    drawPath(cup, color)
    drawArc(color, 90f, 180f, false, Offset(c.x - r * 0.95f, c.y - r * 0.65f), Size(r * 0.6f, r * 0.6f), style = Stroke(r * 0.12f))
    drawArc(color, -90f, 180f, false, Offset(c.x + r * 0.35f, c.y - r * 0.65f), Size(r * 0.6f, r * 0.6f), style = Stroke(r * 0.12f))
    drawRect(color, Offset(c.x - r * 0.1f, c.y + r * 0.3f), Size(r * 0.2f, r * 0.35f))
    drawRoundRect(color, Offset(c.x - r * 0.45f, c.y + r * 0.62f), Size(r * 0.9f, r * 0.22f), CornerRadius(r * 0.05f))
}

/** Rekorde-Knopf auf der Startseite. */
@Composable
private fun ScoresButton(onClick: () -> Unit) {
    Row(Modifier.consumingTap(onClick).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(32.dp)) { drawTrophy(Offset(size.width / 2, size.height / 2), size.minDimension / 2, Cyan) }
        Spacer(Modifier.width(6.dp))
        Text("REKORDE", color = Cyan, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
    }
}

/** Fängt alle Berührungen ab (für ganzseitige Bildschirme über dem Spiel). */
/**
 * Fängt Berührungen ab, damit das Spiel dahinter nicht reagiert. Es wird nur das Aufsetzen des Fingers
 * verbraucht – Wischbewegungen bleiben frei, sonst könnten scrollbare Inhalte (Shop) nicht scrollen.
 */
private fun Modifier.blockTouches() = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false).consume()
    }
}

/**
 * Pausebildschirm: Spielstand, Kontostand, Weiter / Shop / Abbrechen und die Highscore-Tabelle.
 * Das Spiel steht still, bis "Weiter" gedrückt wird.
 */
@Composable
private fun PauseScreen(
    hud: HudState,
    wallet: Int,
    highscores: Highscores,
    onResume: () -> Unit,
    onShop: () -> Unit,
    onAbort: () -> Unit,
) {
    var confirmAbort by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().blockTouches()) {
        Canvas(Modifier.fillMaxSize()) { drawRect(Background.copy(alpha = 0.88f)) }
        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 4.dp)) {
            // Links: Spielstand und Knöpfe
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("PAUSE", color = Cyan, fontSize = 40.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.height(6.dp))
                StatLine("Punkte", "${hud.score}", Color.White)
                StatLine("Münzen im Spiel", "${hud.coins}", Gold)
                StatLine("Leben", "${hud.lives}", HeartRed)
                StatLine("Welt", "${WorldTheme.of(hud.world).title} · Level ${hud.level}", WorldTheme.of(hud.world).block)
                Row(Modifier.width(300.dp).padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Münzkonto", color = Color.White.copy(alpha = 0.7f), fontSize = 15.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                    WalletBadge(wallet)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MenuButton("Weiter", Cyan, filled = true) { confirmAbort = false; onResume() }
                    MenuButton("Shop", Gold) { confirmAbort = false; onShop() }
                }
                Spacer(Modifier.height(8.dp))
                MenuButton(if (confirmAbort) "Wirklich abbrechen?" else "Spiel abbrechen", HeartRed, filled = confirmAbort) {
                    if (confirmAbort) onAbort() else confirmAbort = true
                }
            }
            // Rechts: Highscores
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                HighscoreTable(highscores, highlight = null)
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String, color: Color) {
    Row(Modifier.width(300.dp).padding(vertical = 2.dp)) {
        Text(label, color = Color.White.copy(alpha = 0.7f), fontSize = 15.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
        Text(value, color = color, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun MenuButton(label: String, color: Color, filled: Boolean = false, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        border = BorderStroke(2.dp, color),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (filled) color.copy(alpha = 0.25f) else Background.copy(alpha = 0.6f),
            contentColor = color,
        ),
    ) { Text(label, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
}

/** Die 10 besten Spiele. [highlight] = Platz, der hervorgehoben wird (das gerade beendete Spiel). */
@Composable
private fun HighscoreTable(highscores: Highscores, highlight: Int?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(26.dp)) { drawTrophy(Offset(size.width / 2, size.height / 2), size.minDimension / 2, Gold) }
        Spacer(Modifier.width(8.dp))
        Text("HIGHSCORES", color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
    }
    Spacer(Modifier.height(6.dp))
    if (highscores.entries.isEmpty()) {
        Text("Noch keine Einträge – spiel eine Runde!", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp, fontFamily = FontFamily.Monospace)
        return
    }
    for ((i, e) in highscores.entries.withIndex()) {
        val hi = i == highlight
        val color = when {
            hi -> Gold
            i == 0 -> Cyan
            else -> Color.White.copy(alpha = 0.85f)
        }
        Row(
            Modifier
                .width(360.dp)
                .background(if (hi) Gold.copy(alpha = 0.15f) else Color.Transparent, RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp, vertical = 1.dp),
        ) {
            val style = @Composable { text: String, w: Modifier, align: TextAlign ->
                Text(text, w, color = color, fontSize = 14.sp, fontFamily = FontFamily.Monospace, textAlign = align, fontWeight = if (hi || i == 0) FontWeight.Bold else FontWeight.Normal)
            }
            style("${i + 1}.", Modifier.width(32.dp), TextAlign.End)
            style("${e.score}", Modifier.width(80.dp), TextAlign.End)
            Spacer(Modifier.width(12.dp))
            style(if (e.won) "Alle Welten ★" else "${WorldTheme.of(e.world).title} ${e.level}", Modifier.weight(1f), TextAlign.Start)
            style(e.date, Modifier.width(76.dp), TextAlign.End)
        }
    }
}

/** Highscores als eigene Seite (vom Startbildschirm aus). */
@Composable
private fun HighscoreScreen(highscores: Highscores, highlight: Int?, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize().blockTouches()) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(Background, Color(0xFF1B0638), Color(0xFF2A0A3A))))
        }
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            HighscoreTable(highscores, highlight)
        }
        CloseButton(onClose, Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(12.dp))
    }
}

/** Tipp abfangen, damit er nicht zusätzlich das Spiel startet oder einen Sprung auslöst. */
private fun Modifier.consumingTap(onTap: () -> Unit) = pointerInput(onTap) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        down.consume()
        val up = waitForUpOrCancellation()
        if (up != null) { up.consume(); onTap() }
    }
}

/** Einkaufstaschen-Symbol oben links auf der Startseite. */
@Composable
private fun ShopButton(onClick: () -> Unit, wallet: Int, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.consumingTap(onClick).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(36.dp)) { drawShopBag(Offset(size.width / 2, size.height / 2), size.minDimension / 2, Gold) }
            Spacer(Modifier.width(6.dp))
            Text("SHOP", color = Gold, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }
        Spacer(Modifier.width(14.dp))
        WalletBadge(wallet)
    }
}

/** Kontostand: Münze + Betrag. */
@Composable
private fun WalletBadge(wallet: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CoinIcon(22.dp, 1f)
        Spacer(Modifier.width(5.dp))
        Text("$wallet", color = Gold, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
    }
}

private fun DrawScope.drawShopBag(c: Offset, r: Float, color: Color) {
    // Tasche
    val bag = Path().apply {
        moveTo(c.x - r * 0.8f, c.y - r * 0.35f); lineTo(c.x + r * 0.8f, c.y - r * 0.35f)
        lineTo(c.x + r * 0.95f, c.y + r * 0.95f); lineTo(c.x - r * 0.95f, c.y + r * 0.95f); close()
    }
    drawPath(bag, color.copy(alpha = 0.25f))
    drawPath(bag, color, style = Stroke(r * 0.13f))
    // Henkel
    drawArc(color, 180f, 180f, false, Offset(c.x - r * 0.42f, c.y - r * 0.85f), Size(r * 0.84f, r * 1.0f), style = Stroke(r * 0.13f))
    // Münze auf der Tasche
    drawCircle(color, r * 0.24f, Offset(c.x, c.y + r * 0.35f))
}

private enum class ShopTab(val title: String) { SKINS("Skins"), TRAILS("Schweife"), EXTRAS("Extras") }

/**
 * Shop mit drei Abteilungen. Bezahlt wird mit dem Münzkonto.
 * Die Seite fängt alle Berührungen ab, damit dahinter kein Spiel startet.
 */
@Composable
private fun ShopScreen(initialTab: Int, profile: Profile, onChange: (Profile?) -> Unit, onClose: () -> Unit) {
    var tab by remember { mutableStateOf(ShopTab.entries[initialTab.coerceIn(0, ShopTab.entries.size - 1)]) }
    ShopContent(tab, { tab = it }, profile, onChange, onClose)
}

/** Nur für Tests: zeigt den Shop und wechselt nach [switchAfterMs] in die Abteilung [switchTo] (wie ein Klick). */
@Composable
internal fun ShopTabSwitchForTest(profile: Profile, switchTo: Int, switchAfterMs: Long) {
    var tab by remember { mutableStateOf(ShopTab.SKINS) }
    LaunchedEffect(Unit) {
        // über die Bildwechsel zählen (delay() läuft in Screenshot-Tests nicht)
        var start = 0L
        while (true) {
            val now = withFrameNanos { it }
            if (start == 0L) start = now
            if ((now - start) / 1_000_000 >= switchAfterMs) break
        }
        tab = ShopTab.entries[switchTo]
    }
    ShopContent(tab, { tab = it }, profile, {}, {})
}

@Composable
private fun ShopContent(tab: ShopTab, onTab: (ShopTab) -> Unit, profile: Profile, onChange: (Profile?) -> Unit, onClose: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .blockTouches()
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(Background, Color(0xFF1B0638), Color(0xFF2A0A3A))))
        }
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Kopfzeile: Titel, Kontostand, Schließen
            Box(Modifier.fillMaxWidth()) {
                Row(Modifier.align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically) {
                    Canvas(Modifier.size(34.dp)) { drawShopBag(Offset(size.width / 2, size.height / 2), size.minDimension / 2, Gold) }
                    Spacer(Modifier.width(8.dp))
                    Text("SHOP", color = Gold, fontSize = 30.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                    Spacer(Modifier.width(20.dp))
                    WalletBadge(profile.coins)
                }
                // Abteilungen
                Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (tb in ShopTab.entries) {
                        val sel = tb == tab
                        OutlinedButton(
                            onClick = { onTab(tb) },
                            border = BorderStroke(if (sel) 2.dp else 1.dp, if (sel) Cyan else Color.White.copy(alpha = 0.4f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (sel) Cyan.copy(alpha = 0.18f) else Color.Transparent,
                                contentColor = if (sel) Cyan else Color.White.copy(alpha = 0.7f),
                            ),
                        ) { Text(tb.title, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold) }
                    }
                }
                CloseButton(onClose, Modifier.align(Alignment.CenterEnd))
            }
            Spacer(Modifier.height(10.dp))
            Text(
                when (tab) {
                    ShopTab.SKINS -> "${Skin.entries.size} Skins · einmal kaufen, jederzeit tragen · nach oben wischen für mehr"
                    ShopTab.TRAILS -> "${Trail.entries.size} Schweife · einmal kaufen, jederzeit wählen · nach oben wischen für mehr"
                    ShopTab.EXTRAS -> "${Extra.entries.size} Extras · gelten für die nächsten ${Profile.GAMES_PER_EXTRA} Spiele · nochmal kaufen verlängert"
                },
                color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp, fontFamily = FontFamily.Monospace,
            )
            Spacer(Modifier.height(8.dp))
            // Raster, das man nach oben/unten scrollt und sich der Bildschirmgröße anpasst – so ist jede Karte
            // erreichbar, auch auf niedrigen Bildschirmen oder mit großer Systemschrift.
            // Eigener Scroll-Zustand je Abteilung (key), damit Compose beim Wechsel alles frisch aufbaut
            // (gleiche Absicherung wie gegen den früheren Absturz beim Klick auf "Extras").
            key(tab) { LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp),
            ) {
                when (tab) {
                    ShopTab.SKINS -> items(Skin.entries, key = { it.name }) { sk ->
                        val owned = sk in profile.ownedSkins
                        ShopCard(
                            title = sk.title,
                            subtitle = sk.statsText(),
                            price = sk.price,
                            state = when {
                                profile.skin == sk -> CardState.EQUIPPED
                                owned -> CardState.OWNED
                                profile.canAfford(sk.price) -> CardState.BUYABLE
                                else -> CardState.TOO_EXPENSIVE
                            },
                            onAction = { onChange(if (owned) profile.equipSkin(sk) else profile.buySkin(sk)) },
                        ) { t -> val sz = size.minDimension * 0.55f; drawSkin(sk, Offset((size.width - sz) / 2, (size.height - sz) / 2 + sz * 0.1f), sz, t) }
                    }
                    ShopTab.TRAILS -> items(Trail.entries, key = { it.name }) { tr ->
                        val owned = tr in profile.ownedTrails
                        ShopCard(
                            title = tr.title,
                            subtitle = null,
                            price = tr.price,
                            state = when {
                                profile.trail == tr -> CardState.EQUIPPED
                                owned -> CardState.OWNED
                                profile.canAfford(tr.price) -> CardState.BUYABLE
                                else -> CardState.TOO_EXPENSIVE
                            },
                            onAction = { onChange(if (owned) profile.equipTrail(tr) else profile.buyTrail(tr)) },
                        ) { t ->
                            // Vorschau: Würfel mit Schweif in einer Sprungkurve
                            val sz = size.minDimension * 0.3f
                            val head = Offset(size.width * 0.78f, size.height * 0.45f)
                            val pts = (0 until GameWorld.TRAIL_LENGTH).map { i ->
                                val f = i / GameWorld.TRAIL_LENGTH.toFloat()
                                head + Offset(-f * size.width * 0.75f, sin(f * 3.2f + t * 2f) * size.height * 0.15f * f)
                            }
                            drawTrail(tr, pts.drop(2), sz, t)
                            drawSkin(profile.skin, head - Offset(sz / 2, sz / 2), sz, t)
                        }
                    }
                    ShopTab.EXTRAS -> items(Extra.entries, key = { it.name }) { ex ->
                        val left = profile.gamesLeft(ex)
                        ShopCard(
                            title = ex.title,
                            subtitle = ex.description,
                            badge = if (left > 0) "noch $left ${if (left == 1) "Spiel" else "Spiele"}" else null,
                            price = ex.price,
                            state = if (profile.canAfford(ex.price)) CardState.BUYABLE else CardState.TOO_EXPENSIVE,
                            highlight = left > 0,
                            onAction = { onChange(profile.buyExtra(ex)) },
                        ) { _ -> drawExtraIcon(ex, Offset(size.width / 2, size.height / 2), size.minDimension * 0.32f) }
                    }
                }
            } }
        }
    }
}

private enum class CardState { BUYABLE, TOO_EXPENSIVE, OWNED, EQUIPPED }

/** Artikel-Karte: Vorschau, Name, Beschreibung, Kauf-/Auswahl-Knopf. */
@Composable
private fun ShopCard(
    title: String,
    subtitle: String?,
    price: Int,
    state: CardState,
    highlight: Boolean = false,
    badge: String? = null,
    onAction: () -> Unit,
    preview: DrawScope.(Float) -> Unit,
) {
    // eigene kleine Uhr für die Vorschau-Animation
    var t by remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) withFrameNanos { now -> if (last != 0L) t += (now - last) / 1e9f; last = now }
    }
    val border = when {
        state == CardState.EQUIPPED || highlight -> Green
        state == CardState.OWNED -> Cyan.copy(alpha = 0.6f)
        else -> Color.White.copy(alpha = 0.25f)
    }
    Column(
        Modifier
            .fillMaxWidth()
            .height(210.dp)
            .background(Color(0xFF14082A), RoundedCornerShape(16.dp))
            .border(if (state == CardState.EQUIPPED || highlight) 2.dp else 1.dp, border, RoundedCornerShape(16.dp))
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.fillMaxWidth().height(78.dp)) { preview(t) }
        Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center)
        if (subtitle != null) {
            Text(subtitle, color = Color.White.copy(alpha = 0.65f), fontSize = 10.sp, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center, lineHeight = 12.sp)
        }
        if (badge != null) {
            Spacer(Modifier.height(3.dp))
            Text(badge, color = Green, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }
        Spacer(Modifier.weight(1f))
        val (label, color, enabled) = when (state) {
            CardState.EQUIPPED -> Triple("Ausgewählt", Green, false)
            CardState.OWNED -> Triple("Auswählen", Cyan, true)
            CardState.BUYABLE -> Triple(if (price == 0) "Gratis" else "$price", Gold, true)
            CardState.TOO_EXPENSIVE -> Triple("$price", Color.White.copy(alpha = 0.35f), false)
        }
        OutlinedButton(
            onClick = onAction,
            enabled = enabled,
            border = BorderStroke(1.dp, color),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = color, disabledContentColor = color),
            modifier = Modifier.fillMaxWidth().height(36.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp),
        ) {
            if (state == CardState.BUYABLE || state == CardState.TOO_EXPENSIVE) {
                Canvas(Modifier.size(14.dp)) {
                    drawCircle(color, size.minDimension / 2)
                }
                Spacer(Modifier.width(5.dp))
            }
            Text(label, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}

@Composable
private fun CloseButton(onClick: () -> Unit, modifier: Modifier) {
    Canvas(modifier.size(44.dp).semantics { contentDescription = "Schließen" }.consumingTap(onClick).padding(10.dp)) {
        drawLine(Color.White, Offset.Zero, Offset(size.width, size.height), strokeWidth = 4.dp.toPx())
        drawLine(Color.White, Offset(size.width, 0f), Offset(0f, size.height), strokeWidth = 4.dp.toPx())
    }
}

@Composable
private fun SpeakerButton(muted: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Canvas(modifier.size(44.dp).consumingTap(onClick).padding(8.dp)) {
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

/**
 * Runde Taste unten links. Fängt den Tipp selbst ab (damit nicht gleichzeitig gesprungen wird).
 * [ready] = auslösbares Goodie, [active] = wirkendes Goodie mit Restzeit [left].
 */
@Composable
private fun GoodieButton(ready: GameWorld.Goodie?, active: GameWorld.Goodie?, left: Float, onClick: () -> Unit, modifier: Modifier) {
    val shown = active ?: ready ?: return
    val color = goodieColor(shown)
    Canvas(
        modifier
            .size(72.dp)
            .pointerInput(ready, active) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    if (active == null && ready != null) onClick()
                    waitForUpOrCancellation()?.consume()
                }
            }
    ) {
        val c = Offset(size.width / 2, size.height / 2)
        val r = size.minDimension / 2 - 4f
        if (active != null) {
            drawCircle(color.copy(alpha = 0.15f), r, c)
            drawArc(color, -90f, 360f * left, false, c - Offset(r, r), Size(2 * r, 2 * r), style = Stroke(6f))
        } else {
            drawCircle(color.copy(alpha = 0.25f), r, c)
            drawCircle(color, r, c, style = Stroke(5f))
        }
        drawGoodieIcon(shown, c, r * 0.55f, if (active != null) color.copy(alpha = 0.7f) else Color.White)
    }
}

private fun goodieColor(g: GameWorld.Goodie) = when (g) {
    GameWorld.Goodie.FLY -> Cyan
    GameWorld.Goodie.SHIELD -> Magenta
    GameWorld.Goodie.MAGNET -> Gold
}

/** Symbole: Flügel (Fliegen), Schild (Unverwundbar), Hufeisenmagnet (Münzmagnet). */
private fun DrawScope.drawGoodieIcon(g: GameWorld.Goodie, c: Offset, r: Float, color: Color) {
    when (g) {
        GameWorld.Goodie.FLY -> for (side in listOf(-1f, 1f)) {
            val wing = Path().apply {
                moveTo(c.x, c.y + r * 0.3f)
                quadraticTo(c.x + side * r * 0.5f, c.y - r * 1.0f, c.x + side * r * 1.1f, c.y - r * 0.7f)
                quadraticTo(c.x + side * r * 0.9f, c.y - r * 0.2f, c.x + side * r * 1.0f, c.y + r * 0.05f)
                quadraticTo(c.x + side * r * 0.6f, c.y + r * 0.1f, c.x, c.y + r * 0.3f)
            }
            drawPath(wing, color)
        }
        GameWorld.Goodie.SHIELD -> {
            val shield = Path().apply {
                moveTo(c.x, c.y - r); lineTo(c.x + r * 0.85f, c.y - r * 0.6f)
                quadraticTo(c.x + r * 0.8f, c.y + r * 0.6f, c.x, c.y + r)
                quadraticTo(c.x - r * 0.8f, c.y + r * 0.6f, c.x - r * 0.85f, c.y - r * 0.6f); close()
            }
            drawPath(shield, color)
            drawLine(Background, Offset(c.x - r * 0.35f, c.y), Offset(c.x - r * 0.05f, c.y + r * 0.3f), strokeWidth = r * 0.18f)
            drawLine(Background, Offset(c.x - r * 0.05f, c.y + r * 0.3f), Offset(c.x + r * 0.4f, c.y - r * 0.3f), strokeWidth = r * 0.18f)
        }
        GameWorld.Goodie.MAGNET -> {
            drawArc(color, 0f, 180f, false, c - Offset(r * 0.75f, r * 0.55f), Size(r * 1.5f, r * 1.5f), style = Stroke(r * 0.38f))
            for (side in listOf(-1f, 1f)) {
                val x = c.x + side * r * 0.75f
                drawLine(color, Offset(x, c.y + r * 0.2f), Offset(x, c.y - r * 0.75f), strokeWidth = r * 0.38f)
                drawLine(Color.White, Offset(x, c.y - r * 0.55f), Offset(x, c.y - r * 0.9f), strokeWidth = r * 0.38f)
            }
        }
    }
}

/** Lebensbalken des Endbosses (statt der Level-Anzeige). */
@Composable
private fun BossBar(hp: Int, maxHp: Int, name: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        // Name klein über dem Balken ("der Klotz-Golem" -> "KLOTZ-GOLEM")
        Text(
            name.substringAfter(' ').uppercase(), color = BossRed, fontSize = 12.sp,
            fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, letterSpacing = 2.sp,
        )
        Spacer(Modifier.height(2.dp))
        Canvas(Modifier.size(width = 180.dp, height = 14.dp)) {
            val r = CornerRadius(size.height / 2)
            drawRoundRect(BossRed.copy(alpha = 0.2f), cornerRadius = r)
            drawRoundRect(
                Brush.horizontalGradient(listOf(Color(0xFFFF7A1A), BossRed)),
                size = Size(size.width * hp / maxHp.toFloat(), size.height), cornerRadius = r,
            )
            drawRoundRect(BossRed, cornerRadius = r, style = Stroke(2f))
            for (i in 1 until maxHp) {
                val x = size.width * i / maxHp
                drawLine(Background, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2f)
            }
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

private fun DrawScope.drawWorld(world: GameWorld, stars: List<Triple<Float, Float, Float>>, skin: Skin = Skin.NEON, trail: Trail = Trail.NEON) {
    val u = size.height // 1 Einheit = Bildschirmhöhe
    val t = world.time
    val vt = ViewTransform(world, size.width, size.height)
    val theme = WorldTheme.of(world.world)

    // ---- Hintergrund (bei Schwerkraft-Umkehr senkrecht gespiegelt, mit kurzer Klapp-Animation) ----
    drawRect(theme.skyTop)
    scale(1f, world.gravityAnim, pivot = Offset(0f, FLIP_SUM / 2 * u)) {
        // Hintergrund bewegt sich langsamer als die Spielwelt mit (Tiefenwirkung beim Kameraschwenk)
        translate(0f, -world.cameraY * 0.6f * u * world.gravityAnim) {
            drawThemeLandscape(theme, stars, u, t, world.scroll, alpha = 1f)
        }
    }
    // Lichtstrahlen von oben links in der Farbe der Welt (Farbstimmung)
    for (k in 0 until 3) {
        val x0 = size.width * (0.1f + 0.3f * k) + sin(t * 0.3f + k) * 0.05f * u
        val ray = Path().apply {
            moveTo(x0, 0f); lineTo(x0 + 0.12f * u, 0f); lineTo(x0 + 0.5f * u, size.height); lineTo(x0 + 0.2f * u, size.height); close()
        }
        drawPath(ray, Brush.verticalGradient(listOf(theme.accent.copy(alpha = 0.07f), Color.Transparent), startY = 0f, endY = size.height * 0.9f))
    }

    // Dunst über dem Horizont (Tiefe)
    val horizon = vt.toScreen(0f, GROUND_Y).y
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, theme.skyBottom.copy(alpha = 0.35f), Color.Transparent), startY = horizon - 0.18f * u, endY = horizon + 0.04f * u),
        Offset(0f, horizon - 0.18f * u), Size(size.width, 0.22f * u),
    )

    // ---- Spielwelt in logischen Koordinaten; Lage (Spiegelung) macht die Transformation ----
    val shakeX = sin(t * 83f) * world.shake * 0.015f * u
    val shakeY = cos(t * 67f) * world.shake * 0.012f * u
    withTransform({ translate(shakeX, shakeY); vt.applyTo(this) }) {
        drawWorldObjects(world, theme, u, t, skin, trail)
    }

    // leichte Abdunklung am Bildrand (Vignette)
    drawRect(
        Brush.radialGradient(
            listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f)),
            center = Offset(size.width / 2, size.height / 2), radius = size.width * 0.75f,
        ),
    )

    // Geschwindigkeitsstreifen bei hohem Tempo
    val speedFx = ((world.speed - 1.35f) / 0.8f).coerceIn(0f, 1f)
    if (speedFx > 0f && world.phase == Phase.PLAYING) {
        for (k in 0 until 10) {
            val y = size.height * ((k * 0.137f + 0.05f) % 0.75f)
            val len = (0.15f + 0.1f * (k % 3)) * u
            val x = size.width - posMod(t * (2.5f + k % 4) * u + k * 0.37f * u, size.width + len)
            drawLine(
                Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.25f * speedFx)), startX = x, endX = x + len),
                Offset(x, y), Offset(x + len, y), strokeWidth = 2f,
            )
        }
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
    // Beim Fliegen: Ziel-Linie auf Fingerhöhe (in Bildschirm-Koordinaten über toScreen gerechnet)
    if (world.isFlying) {
        val a = vt.toScreen(PLAYER_X - 0.15f, world.playerY + world.playerSize / 2)
        val b = vt.toScreen(PLAYER_X + world.playerSize + 0.15f, world.playerY + world.playerSize / 2)
        drawLine(Cyan.copy(alpha = 0.35f), a, b, strokeWidth = 2f)
    }
}

private fun smoothstep(x: Float) = x * x * (3f - 2f * x)
private fun posMod(v: Float, m: Float) = ((v % m) + m) % m

/** Alles, was sich bewegt – in logischen Koordinaten (wird von [drawWorld] passend transformiert). */
private fun DrawScope.drawWorldObjects(world: GameWorld, theme: WorldTheme, u: Float, t: Float, skin: Skin, trail: Trail) {
    val left = -3f * u
    val right = (world.viewWidth + 3f) * u
    val groundTop = GROUND_Y * u
    // Wand-Körper im Schacht (im normalen Lauf zeichnet der Hintergrund den Boden)
    glowLine(theme.accent, Offset(left, groundTop), Offset(right, groundTop))

    // Abgründe: schwarzes Loch im Boden mit leuchtenden Kanten (überdeckt die Bodenlinie)
    for (o in world.obstacles) {
        if (o.kind != Kind.PIT) continue
        val x0 = o.x * u
        val w = o.width * u
        drawRect(
            Brush.verticalGradient(listOf(Color(0xFF05000C), Color.Black), startY = groundTop, endY = groundTop + 0.5f * u),
            Offset(x0, groundTop - 3f), Size(w, 0.5f * u + 3f),
        )
        // Warn-Glühen an beiden Kanten, nach unten auslaufend
        for (ex in listOf(x0, x0 + w)) {
            drawLine(
                Brush.verticalGradient(listOf(BossRed, Color.Transparent), startY = groundTop, endY = groundTop + 0.12f * u),
                Offset(ex, groundTop), Offset(ex, groundTop + 0.12f * u), strokeWidth = 5f,
            )
        }
        // kleine Funken, die in die Tiefe fallen
        for (k in 0 until 4) {
            val f = (t * 0.8f + k / 4f) % 1f
            drawCircle(BossRed.copy(alpha = 0.6f * (1f - f)), 3f, Offset(x0 + w * (0.2f + 0.2f * k), groundTop + f * 0.2f * u))
        }
    }

    // Versteckte Höhle über dem Bildschirm: Felsmassiv, Kristallkammer, Höhlenboden mit Eingang und Ausgang
    for (o in world.obstacles) if (o.kind == Kind.CAVE_ZONE) drawCaveChamber(o, u, t)
    for (o in world.obstacles) if (o.kind == Kind.CAVE) drawCaveFloor(o, u, t)

    // Speicherpunkt-Tore (während eines Kameraschwenks ausgeblendet, damit sie nicht springen)
    val gateAlpha = (1f - abs(world.cameraOffset) / 0.5f).coerceIn(0f, 1f)
    if (gateAlpha > 0f) {
        drawCheckpoint((PLAYER_X + (world.checkpointDistance - world.distance)) * u, u, reached = true, t, gateAlpha)
        drawCheckpoint((PLAYER_X + (world.nextCheckpointDistance - world.distance)) * u, u, reached = false, t, gateAlpha)
    }

    // Münzen (drehen sich)
    for (g in world.coinList) {
        val c = Offset(g.x * u, (g.y + 0.008f * sin(t * 5f + g.x * 10f)) * u)
        val r = g.radius * u
        if (g.value > 1) {
            // 10er-Münze: größer, violett-goldener Strahlenkranz, dreht sich nicht (damit man die Zahl sieht)
            val pulse = 0.5f + 0.5f * sin(t * 6f)
            for (k in 0 until 8) {
                val a = k * PI.toFloat() / 4f + t
                drawLine(Violet.copy(alpha = 0.6f), c + Offset(cos(a), sin(a)) * (r * 1.2f), c + Offset(cos(a), sin(a)) * (r * (1.8f + 0.4f * pulse)), strokeWidth = 4f)
            }
            drawCircle(Violet.copy(alpha = 0.3f), r * 2.4f, c)
            drawCircle(Gold, r, c)
            drawCircle(Violet, r, c, style = Stroke(r * 0.18f))
            // "10" als zwei kleine Formen (Strich + Kreis), damit keine Schrift nötig ist
            drawLine(Color(0xFF6A3A00), c + Offset(-r * 0.4f, -r * 0.45f), c + Offset(-r * 0.4f, r * 0.45f), strokeWidth = r * 0.2f)
            drawOval(Color(0xFF6A3A00), Offset(c.x - r * 0.12f, c.y - r * 0.45f), Size(r * 0.55f, r * 0.9f), style = Stroke(r * 0.18f))
            continue
        }
        val squash = 0.25f + 0.75f * abs(cos(t * 4f + g.x * 7f))
        drawCircle(Gold.copy(alpha = 0.22f), r * 2.2f, c)
        // metallischer Glanz: Licht von links oben
        drawOval(
            Brush.radialGradient(listOf(Color(0xFFFFF6C0), Gold, Color(0xFFB8860B)), center = c - Offset(r * 0.35f * squash, r * 0.35f), radius = r * 1.4f),
            Offset(c.x - r * squash, c.y - r), Size(2 * r * squash, 2 * r),
        )
        drawOval(Color(0xFFC79A00), Offset(c.x - r * squash * 0.55f, c.y - r * 0.55f), Size(2 * r * squash * 0.55f, 2 * r * 0.55f), style = Stroke(2f))
    }

    // Hindernisse
    for (o in world.obstacles) {
        val tl = Offset(o.x * u, o.top * u)
        val sz = Size(o.width * u, o.height * u)
        when (o.kind) {
            Kind.REVERSE -> drawReverseWall(tl, sz, t, o.used)
            Kind.GRAVITY -> drawGate(tl, sz, t, o.used, Gold, arrowsUp = true, arrowsDown = true)
            Kind.SHOT -> drawShot(o, u, t)
            Kind.ORB -> drawOrb(Offset(o.x * u, o.curTop * u), sz, Green, t, trail = false)
            Kind.PIT, Kind.CAVE, Kind.CAVE_ZONE -> Unit // schon oben gezeichnet
            Kind.RUNNER -> drawRunner(theme, o, u, t)
            Kind.PLATFORM -> {
                drawSolid(tl, sz, Blue, standsOnGround = true, u = u)
                glowLine(Color.White, tl, tl + Offset(sz.width, 0f))
            }
            else -> {
                val color = when {
                    o.kind == Kind.BAR || o.kind == Kind.HANGING -> Cyan
                    o.height > 0.22f -> Orange
                    else -> theme.block
                }
                drawSolid(tl, sz, color, standsOnGround = o.kind == Kind.BLOCK, u = u)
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
    world.boss?.let { drawThemeBoss(theme, it, world.bossX * u, world.bossY * u, u, t, Offset((PLAYER_X + world.playerSize / 2) * u, world.playerY * u)) }
    for (r in world.reflected) {
        val c = Offset(r.x * u, r.y * u)
        drawLine(Green.copy(alpha = 0.4f), c, c - Offset(0.12f * u, 0f), strokeWidth = 0.02f * u)
        drawCircle(Green.copy(alpha = 0.3f), 0.04f * u, c)
        drawCircle(Green, 0.022f * u, c)
    }

    // Spieler
    if (world.phase != Phase.GAME_OVER && world.phase != Phase.CRASHED && world.phase != Phase.WON && world.phase != Phase.WORLD_CLEAR) {
        val ps = world.playerSize * u
        val tl = Offset(PLAYER_X * u, world.playerY * u)
        val center = tl + Offset(ps / 2, ps / 2)
        // Goodie-Effekte; die letzten 2 Sekunden blinken sie als Warnung
        // Startschild (Shop-Extra) sieht aus wie das Schild-Goodie
        val g = world.activeGoodie ?: if (world.startShieldTime > 0f) GameWorld.Goodie.SHIELD else null
        val left = if (world.activeGoodie != null) world.goodieTime else world.startShieldTime
        val fading = left < 2f && ((t * 8).toInt() % 2 == 0)
        if (g != null && !fading) when (g) {
            GameWorld.Goodie.FLY -> {
                val flap = sin(t * 22f) * 0.5f + 0.5f
                for (side in listOf(-1f, 1f)) {
                    val wing = Path().apply {
                        moveTo(center.x - ps * 0.1f, center.y)
                        quadraticTo(center.x - ps * 0.9f, center.y + side * ps * (0.3f + 0.9f * flap), center.x - ps * 1.2f, center.y + side * ps * (0.1f + 0.5f * flap))
                        quadraticTo(center.x - ps * 0.6f, center.y + side * ps * 0.15f, center.x - ps * 0.1f, center.y)
                    }
                    drawPath(wing, Color.White.copy(alpha = 0.75f))
                    drawPath(wing, Cyan, style = Stroke(2f))
                }
            }
            GameWorld.Goodie.SHIELD -> {
                val hue = (t * 240f) % 360f
                drawCircle(Color.hsv(hue, 0.8f, 1f, 0.22f), ps * 1.05f, center)
                drawCircle(Color.hsv(hue, 0.8f, 1f), ps * 1.05f, center, style = Stroke(5f))
                drawCircle(Color.hsv((hue + 120f) % 360f, 0.8f, 1f, 0.7f), ps * 0.9f, center, style = Stroke(2f))
            }
            GameWorld.Goodie.MAGNET -> {
                for (k in 0 until 3) {
                    val f = ((t * 1.5f + k / 3f) % 1f)
                    drawCircle(Gold.copy(alpha = 0.5f * (1f - f)), ps * (0.6f + 2.2f * (1f - f)), center, style = Stroke(3f))
                }
            }
        }
        val onGround = world.playerY + world.playerSize >= GROUND_Y - 0.002f && !world.isFlying
        // Staubwölkchen hinter den Füßen beim Laufen
        if (onGround && world.phase == Phase.PLAYING) {
            for (k in 0 until 5) {
                val f = (t * 3.2f + k / 5f) % 1f
                val c = Offset(tl.x + ps * 0.2f - f * 0.16f * u, GROUND_Y * u - f * 0.035f * u - 2f)
                drawCircle(lerpColor(theme.skyBottom, Color.White, 0.5f).copy(alpha = 0.35f * (1f - f)), (0.006f + 0.018f * f) * u, c)
            }
        }
        // matte Spiegelung der Figur im Boden
        if (world.playerY + world.playerSize > GROUND_Y - 0.35f) {
            val gy = GROUND_Y * u
            val fade = (1f - (GROUND_Y - world.playerY - world.playerSize) / 0.35f).coerceIn(0f, 1f)
            drawIntoCanvas { canvas ->
                canvas.saveLayer(Rect(tl.x - ps, gy, tl.x + 2 * ps, gy + 0.4f * u), Paint().apply { alpha = 0.22f * fade })
                withTransform({ scale(1f, -1f, Offset(0f, gy)) }) { drawSkin(skin, tl, ps, t) }
                canvas.restore()
            }
        }
        // Schweif aus dem Bewegungsverlauf (folgt den Sprüngen)
        val cx = PLAYER_X + world.playerSize / 2
        val points = world.trail.drop(2).map { (d, y) -> Offset((cx - (world.distance - d)) * u, y * u) }
        drawTrail(trail, points, ps, t)
        // Schatten am Boden: kleiner und blasser, je höher die Figur ist
        val height = (GROUND_Y - (world.playerY + world.playerSize)).coerceAtLeast(0f)
        val overPit = world.obstacles.any { it.kind == Kind.PIT && PLAYER_X + world.playerSize > it.x && PLAYER_X < it.x + it.width }
        if (!overPit) {
            val k = (1f - height * 2.2f).coerceIn(0.25f, 1f)
            drawOval(Color.Black.copy(alpha = 0.4f * k), Offset(center.x - ps * 0.6f * k, GROUND_Y * u - ps * 0.08f), Size(ps * 1.2f * k, ps * 0.16f))
        }
        // Strecken beim schnellen Steigen/Fallen, Stauchen bei der Landung (Fußpunkt bleibt am Boden)
        val stretch = (abs(world.playerVy) * 0.06f).coerceAtMost(0.15f) - world.landSquash * 0.28f
        val sy = 1f + stretch
        val sx = 1f - stretch * 0.6f
        withTransform({ scale(sx, sy, Offset(center.x, tl.y + ps)) }) {
            rotate(world.rotation, center) { drawSkin(skin, tl, ps, t) }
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


/** Kugel des Bosses (rot = gefährlich, grün = zum Anspringen). */
/** Boss-Schuss: rot; schnelle mit langem Feuerschweif, Wellen mit Wellenspur, hüpfende mit Staub und Stauchung. */
private fun DrawScope.drawShot(o: GameWorld.Obstacle, u: Float, t: Float) {
    val r = o.width / 2 * u
    val c = Offset((o.x + o.width / 2) * u, (o.curTop + o.height / 2) * u)
    when (o.motion) {
        GameWorld.Motion.WAVE -> {
            // Spur zeigt, wie sich die Kugel bewegt hat
            val trail = Path()
            for (k in 0..12) {
                val x = o.x + o.width / 2 + k * 0.025f
                val y = o.top + o.height / 2 - GameWorld.WAVE_AMPLITUDE * (0.5f + 0.5f * sin(x * GameWorld.WAVE_K))
                if (k == 0) trail.moveTo(x * u, y * u) else trail.lineTo(x * u, y * u)
            }
            drawPath(trail, Brush.horizontalGradient(listOf(BossRed, Color.Transparent), startX = c.x, endX = c.x + 0.3f * u), style = Stroke(r * 0.7f))
        }
        GameWorld.Motion.BOUNCE -> {
            // Schatten am Boden, kleiner je höher
            val h = -o.yOffset / GameWorld.BOUNCE_HEIGHT
            drawOval(Color.Black.copy(alpha = 0.4f * (1f - h * 0.6f)), Offset(c.x - r * (1.2f - 0.5f * h), GROUND_Y * u - r * 0.2f), Size(r * 2 * (1.2f - 0.5f * h), r * 0.4f))
        }
        GameWorld.Motion.NONE -> Unit
    }
    if (o.fast) {
        drawLine(Brush.horizontalGradient(listOf(Color(0xFFFFB04A), Color.Transparent), startX = c.x, endX = c.x + r * 9f), c, c + Offset(r * 9f, 0f), strokeWidth = r * 1.4f)
        drawCircle(Color(0xFFFF7A1A).copy(alpha = 0.4f), r * 2.1f, c)
        drawCircle(Color(0xFFFFB04A), r, c)
        drawCircle(Color.White, r * 0.45f, c)
        return
    }
    if (o.motion == GameWorld.Motion.BOUNCE && o.yOffset > -0.02f) {
        // beim Aufprall gestaucht
        drawOval(BossRed.copy(alpha = 0.3f), Offset(c.x - r * 2f, c.y - r * 1.2f), Size(r * 4f, r * 2.4f))
        drawOval(BossRed, Offset(c.x - r * 1.3f, c.y - r * 0.7f), Size(r * 2.6f, r * 1.4f))
        return
    }
    drawOrb(Offset(o.x * u, o.curTop * u), Size(o.width * u, o.height * u), BossRed, t, trail = o.motion == GameWorld.Motion.NONE)
}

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


/**
 * Fester Körper mit Licht von oben: Verlauf hell → dunkel, Glanzkante oben, leuchtender Rand,
 * und (wenn er auf dem Boden steht) ein weicher Kontaktschatten.
 */
private fun DrawScope.drawSolid(tl: Offset, sz: Size, color: Color, standsOnGround: Boolean, u: Float) {
    if (standsOnGround) {
        drawOval(Color.Black.copy(alpha = 0.45f), Offset(tl.x - sz.width * 0.15f, tl.y + sz.height - 0.012f * u), Size(sz.width * 1.3f, 0.024f * u))
    }
    drawRoundRect(color.copy(alpha = 0.16f), tl - Offset(6f, 6f), Size(sz.width + 12f, sz.height + 12f), CornerRadius(10f))
    val top = lerpColor(color, Color.White, 0.25f)
    val bottom = lerpColor(color, Color.Black, 0.55f)
    val visibleTop = tl.y.coerceAtLeast(-2f * u)
    drawRoundRect(
        Brush.verticalGradient(listOf(top.copy(alpha = 0.75f), color.copy(alpha = 0.55f), bottom.copy(alpha = 0.75f)), startY = visibleTop, endY = tl.y + sz.height),
        tl, sz, CornerRadius(6f),
    )
    // Glanzkante oben und dunklere Kante rechts (Licht kommt von links oben)
    drawLine(Color.White.copy(alpha = 0.55f), tl + Offset(4f, 3f), tl + Offset(sz.width - 4f, 3f), strokeWidth = 3f)
    drawLine(Color.Black.copy(alpha = 0.3f), tl + Offset(sz.width - 3f, 6f), tl + Offset(sz.width - 3f, sz.height - 3f), strokeWidth = 4f)
    drawRoundRect(color, tl, sz, CornerRadius(6f), style = Stroke(width = 3f))
    // Randlicht links (Gegenlicht), das nach unten ausläuft
    drawLine(
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.7f), Color.Transparent), startY = visibleTop, endY = tl.y + sz.height),
        tl + Offset(2f, 4f), tl + Offset(2f, sz.height - 4f), strokeWidth = 2.5f,
    )
}

private fun lerpColor(a: Color, b: Color, f: Float) = Color(
    a.red + (b.red - a.red) * f, a.green + (b.green - a.green) * f, a.blue + (b.blue - a.blue) * f, a.alpha,
)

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


/** Innenraum der versteckten Höhle (liegt über dem normalen Bildschirm, sichtbar nach dem Kameraschwenk). */
private fun DrawScope.drawCaveChamber(o: GameWorld.Obstacle, u: Float, t: Float) {
    val rock = Color(0xFF2E2140)
    val rockLight = Color(0xFF4A3766)
    val x0 = o.x * u
    val x1 = (o.x + o.width) * u
    val roof = GameWorld.CAVE_ROOF * u
    val floorTop = GameWorld.CAVE_FLOOR_TOP * u
    val wall = 0.12f * u
    // Felsmassiv oberhalb der Decke und seitliche Wände
    drawRect(Brush.verticalGradient(listOf(Color(0xFF120A1C), rock), startY = roof - 1f * u, endY = roof), Offset(x0 - wall, roof - 1.5f * u), Size(x1 - x0 + 2 * wall, 1.5f * u))
    drawRect(rock, Offset(x0 - wall, roof), Size(wall, floorTop - roof))
    drawRect(rock, Offset(x1, roof), Size(wall, floorTop - roof))
    // Innenraum: dunkel mit violettem Schimmer
    drawRect(
        Brush.verticalGradient(listOf(Color(0xFF1C1030), Color(0xFF2A1450), Color(0xFF120A20)), startY = roof, endY = floorTop),
        Offset(x0, roof), Size(x1 - x0, floorTop - roof),
    )
    // Felsstruktur im Hintergrund
    for (k in 0 until 14) {
        val cx = x0 + (x1 - x0) * ((k * 0.381f) % 1f)
        val cy = roof + (floorTop - roof) * ((k * 0.617f + 0.2f) % 1f)
        drawOval(Color.White.copy(alpha = 0.03f), Offset(cx - 0.08f * u, cy - 0.03f * u), Size(0.16f * u, 0.06f * u))
    }
    // Tropfsteine an der Decke mit leuchtenden Tropfen
    var sx = x0
    var i = 0
    while (sx < x1 - 0.02f * u) {
        val len = (0.03f + 0.03f * ((i * 7) % 4) / 3f) * u
        val p = Path().apply { moveTo(sx, roof); lineTo(sx + 0.02f * u, roof + len); lineTo(sx + 0.04f * u, roof); close() }
        drawPath(p, rockLight)
        if (i % 3 == 0) {
            val f = (t * 0.7f + i * 0.13f) % 1f
            drawCircle(Teal.copy(alpha = 0.8f * (1f - f)), 0.005f * u, Offset(sx + 0.02f * u, roof + len + f * (floorTop - roof - len)))
        }
        sx += 0.05f * u; i++
    }
    drawLine(Color(0xFFB45CFF), Offset(x0, roof), Offset(x1, roof), strokeWidth = 3f)
    // große leuchtende Kristalle an den Wänden und am Boden
    for (k in 0 until 9) {
        val cx = x0 + (x1 - x0) * (0.06f + 0.11f * k)
        val glow = 0.5f + 0.5f * sin(t * 2.5f + k * 1.3f)
        val hue = if (k % 2 == 0) Teal else Violet
        val h = (0.05f + 0.03f * (k % 3)) * u
        val baseY = if (k % 3 == 1) roof else floorTop
        val dir = if (baseY == roof) 1f else -1f
        drawCircle(hue.copy(alpha = 0.18f * glow), h * 1.4f, Offset(cx, baseY + dir * h * 0.5f))
        val crystal = Path().apply {
            moveTo(cx - h * 0.25f, baseY); lineTo(cx - h * 0.1f, baseY + dir * h); lineTo(cx + h * 0.05f, baseY + dir * h * 1.1f)
            lineTo(cx + h * 0.25f, baseY); close()
        }
        drawPath(crystal, hue.copy(alpha = 0.55f + 0.45f * glow))
        drawLine(Color.White.copy(alpha = 0.6f * glow), Offset(cx - h * 0.12f, baseY), Offset(cx - h * 0.05f, baseY + dir * h * 0.9f), strokeWidth = 2f)
    }
    // Lichtsäulen in Eingang und Ausgang
    for ((gx, up) in listOf(x0 to true, x1 - GameWorld.CAVE_GAP * u to false)) {
        val gw = GameWorld.CAVE_GAP * u
        drawRect(
            Brush.verticalGradient(
                listOf(Gold.copy(alpha = 0f), Gold.copy(alpha = 0.12f), Gold.copy(alpha = 0.22f), Gold.copy(alpha = 0f)),
                startY = roof, endY = 0.22f * u,
            ),
            Offset(gx + gw * 0.15f, roof), Size(gw * 0.7f, 0.22f * u - roof),
        )
        // Pfeile: am Eingang nach oben, am Ausgang nach unten
        for (k in 0 until 3) {
            val f = (t * 0.9f + k / 3f) % 1f
            val y = if (up) 0.12f * u - f * 0.5f * u else -0.4f * u + f * 0.5f * u
            val a = (1f - abs(f - 0.5f) * 2f).coerceIn(0f, 1f)
            val cx = gx + gw / 2
            val s = 0.03f * u * (if (up) 1f else -1f)
            val arrow = Path().apply { moveTo(cx - abs(s), y + s * 0.6f); lineTo(cx, y - s * 0.4f); lineTo(cx + abs(s), y + s * 0.6f) }
            drawPath(arrow, Gold.copy(alpha = 0.9f * a), style = Stroke(5f))
        }
    }
}

/** Höhlenboden: Felsplatte zwischen Eingang und Ausgang – ragt unten in den normalen Bildschirm. */
private fun DrawScope.drawCaveFloor(o: GameWorld.Obstacle, u: Float, t: Float) {
    val x0 = o.x * u
    val w = o.width * u
    val top = o.top * u
    val h = o.height * u
    drawRoundRect(
        Brush.verticalGradient(listOf(Color(0xFF5A4478), Color(0xFF2E2140), Color(0xFF1A1226)), startY = top, endY = top + h),
        Offset(x0, top), Size(w, h), CornerRadius(12f),
    )
    // unregelmäßige Unterkante mit kleinen Tropfsteinen
    var sx = x0 + 0.02f * u
    var i = 0
    while (sx < x0 + w - 0.04f * u) {
        val len = (0.012f + 0.01f * ((i * 5) % 3)) * u
        val p = Path().apply { moveTo(sx, top + h - 1f); lineTo(sx + 0.015f * u, top + h + len); lineTo(sx + 0.03f * u, top + h - 1f); close() }
        drawPath(p, Color(0xFF1A1226))
        sx += 0.07f * u; i++
    }
    drawLine(Color(0xFFB45CFF).copy(alpha = 0.8f), Offset(x0 + 6f, top + 2f), Offset(x0 + w - 6f, top + 2f), strokeWidth = 3f)
    // Glitzern im Gestein
    for (k in 0 until 8) {
        val f = 0.5f + 0.5f * sin(t * 4f + k * 2.1f)
        drawCircle(Teal.copy(alpha = 0.7f * f), 2.5f, Offset(x0 + w * ((k * 0.29f + 0.05f) % 1f), top + h * (0.3f + 0.4f * ((k * 0.53f) % 1f))))
    }
}
