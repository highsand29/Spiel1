package de.spiel1.neonhop

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Komplette Spiellogik, unabhängig von Android/Compose.
 *
 * Koordinaten sind in "Einheiten" angegeben: 1 Einheit = Bildschirmhöhe.
 * y wächst nach unten (wie auf dem Bildschirm). Die sichtbare Breite ist [viewWidth].
 */
class GameWorld(private val random: Random = Random.Default) {

    /** CRASHED = Leben verloren, es geht am Speicherpunkt weiter. GAME_OVER = keine Leben mehr. */
    enum class Phase { MENU, PLAYING, PAUSED, CRASHED, GAME_OVER }

    /** Ereignisse für die Oberfläche (Vibration, Speichern, Animationen). */
    enum class Event { CRASH, GAME_OVER, CHECKPOINT, EXTRA_LIFE, LEVEL_UP, REVERSE }

    /** Spielstand, der beim Schließen der App gesichert wird. */
    data class SavedRun(
        val checkpointDistance: Float,
        val checkpointSpeed: Float,
        val lives: Int,
        val coins: Int,
        val maxDistance: Float,
    )

    /**
     * Hindernis-Muster. Jedes wird ab einem bestimmten Level freigeschaltet.
     * [extraGap] = zusätzliche Erholungszeit (Sekunden) danach, z. B. nach einem Doppelsprung.
     */
    enum class Pattern(val minLevel: Int, val extraGap: Float = 0f) {
        SINGLE(1),          // einzelner Block
        DOUBLE(2),          // zwei Blöcke hintereinander
        BAR(3, 0.1f),           // schwebender Balken: unten durchlaufen
        TALL(4, 0.2f),      // hoher Turm: nur mit Doppelsprung
        STAIRS(5, 0.1f),    // drei ansteigende Blöcke
        BAR_BLOCK(6, 0.1f),     // unter dem Balken durch, direkt danach springen
        WIDE(7, 0.15f),     // breiter, hoher Block: weiter Sprung mit gutem Timing
        TALL_DOUBLE(9, 0.2f), // Block und direkt danach ein Turm
        HANGING(2),               // Pfeiler von oben: drunter durch, nicht hineinspringen
        PLATFORM(3, 0.1f),        // blauer Pfeiler zum Draufspringen
        REVERSE(4),               // lila Wand: kehrt die Laufrichtung um
        HANGING_GATE(5, 0.1f),    // Block unter einem hängenden Pfeiler: durchs "Fenster" hüpfen
        PLATFORM_STEPS(6, 0.25f), // niedriger, dann hoher blauer Pfeiler (als Treppe benutzen)
        BLOCK_HANGING(8, 0.15f),  // über einen Block springen, danach tief bleiben
        PLATFORM_HANGING(8, 0.15f), // auf dem blauen Pfeiler unter einem hängenden durch
    }

    enum class Kind {
        BLOCK,    // vom Boden, tödlich
        BAR,      // schwebender Balken, tödlich
        HANGING,  // hängt von oben, tödlich
        PLATFORM, // vom Boden, oben begehbar – nur seitlich tödlich
        REVERSE,  // Wand über die ganze Höhe: kehrt die Richtung um
    }

    /** Hindernis als Rechteck: [top]/[bottom] in y (nach unten wachsend). */
    data class Obstacle(
        var x: Float,
        val width: Float,
        val top: Float,
        val bottom: Float,
        val kind: Kind = Kind.BLOCK,
        var used: Boolean = false,
    ) {
        val height: Float get() = bottom - top

        companion object {
            fun block(x: Float, w: Float, h: Float) = Obstacle(x, w, GROUND_Y - h, GROUND_Y)
            fun bar(x: Float, w: Float, h: Float = 0.05f) =
                Obstacle(x, w, GROUND_Y - FLOAT_GAP - h, GROUND_Y - FLOAT_GAP, Kind.BAR)
            /** Hängt von oben herab; [clearance] = freier Raum bis zum Boden. */
            fun hanging(x: Float, w: Float, clearance: Float) =
                Obstacle(x, w, CEILING, GROUND_Y - clearance, Kind.HANGING)
            fun platform(x: Float, w: Float, h: Float) = Obstacle(x, w, GROUND_Y - h, GROUND_Y, Kind.PLATFORM)
            fun reverse(x: Float, w: Float = 0.05f) = Obstacle(x, w, CEILING, GROUND_Y, Kind.REVERSE)
        }
    }

    data class Coin(var x: Float, val y: Float, var collected: Boolean = false)

    data class Particle(
        var x: Float, var y: Float,
        var vx: Float, var vy: Float,
        var life: Float, val maxLife: Float,
        val hue: Int,
    )

    var phase = Phase.MENU
        private set

    var viewWidth = 2f
        private set

    // Spieler
    var playerY = GROUND_Y - PLAYER_SIZE
        private set
    var playerVy = 0f
        private set
    var jumpsUsed = 0
        private set
    var rotation = 0f
        private set

    // Laufrichtung. Die Logik rechnet immer "vorwärts" (Hindernisse kommen von rechts);
    // bei [mirrored] wird die Welt nur gespiegelt gezeichnet, d. h. man läuft nach links.
    var mirrored = false
        private set
    /** Kameraschwenk nach einem Richtungswechsel (in Einheiten, läuft gegen 0). */
    var cameraOffset = 0f
        private set
    /** Physische Kameraposition – für den Hintergrund (Sterne, Gitter). */
    var scroll = 0f
        private set
    private var patternsSinceReverse = 0

    // Fortschritt
    var speed = START_SPEED
        private set
    var distance = 0f
        private set
    var coins = 0
        private set
    var lives = START_LIVES
        private set
    /** Strecke des letzten Speicherpunkts – dort geht es nach einem Zusammenstoß weiter. */
    var checkpointDistance = 0f
        private set
    private var checkpointSpeed = START_SPEED
    /** Weiteste erreichte Strecke in diesem Spiel (Punkte gehen beim Zurücksetzen nicht verloren). */
    var maxDistance = 0f
        private set
    /** Zählen nach dem Ereignis herunter (für kleine Animationen in der Anzeige). */
    var checkpointFlash = 0f
        private set
    var lifeFlash = 0f
        private set

    /** Ereignisse seit dem letzten Abholen durch die Oberfläche. */
    val events = ArrayDeque<Event>()

    /** Strecke des nächsten Speicherpunkts. */
    val nextCheckpointDistance: Float
        get() = (kotlin.math.floor(checkpointDistance / CHECKPOINT_DISTANCE) + 1f) * CHECKPOINT_DISTANCE
    var time = 0f
        private set
    var deathFlash = 0f
        private set
    /** Sekunden seit dem Ende der Runde. */
    var timeSinceDeath = 0f
        private set

    /** Aktuelles Level (1..[MAX_LEVEL]), steigt mit der zurückgelegten Strecke. */
    val level: Int get() = min(MAX_LEVEL, 1 + (distance / LEVEL_DISTANCE).toInt())


    /** 0 = Level 1, 1 = höchstes Level. */
    private val difficulty: Float get() = (level - 1f) / (MAX_LEVEL - 1f)

    /** Erst nach einer kurzen Pause darf eine neue Runde gestartet werden. */
    val canRestart: Boolean
        get() = (phase == Phase.GAME_OVER || phase == Phase.CRASHED) && timeSinceDeath >= RESTART_DELAY

    val score: Int get() = (maxDistance * 10f).toInt() + coins * COIN_POINTS

    /** Münzen bis zum nächsten Extraleben. */
    val coinsToNextLife: Int get() = COINS_PER_LIFE - coins % COINS_PER_LIFE

    val obstacles = mutableListOf<Obstacle>()
    val coinList = mutableListOf<Coin>()
    val particles = mutableListOf<Particle>()

    private var nextSpawnX = 0f
    private var holdingJump = false

    fun setViewport(widthPx: Float, heightPx: Float) {
        if (heightPx > 0f) viewWidth = widthPx / heightPx
    }

    /** Neues Spiel ganz von vorne. */
    fun start() {
        coins = 0
        lives = START_LIVES
        checkpointDistance = 0f
        checkpointSpeed = START_SPEED
        maxDistance = 0f
        respawn()
    }

    /** Gespeichertes Spiel fortsetzen (beim letzten Speicherpunkt). */
    fun resumeRun(run: SavedRun) {
        coins = run.coins
        lives = run.lives.coerceIn(1, MAX_LIVES)
        checkpointDistance = run.checkpointDistance
        checkpointSpeed = run.checkpointSpeed
        maxDistance = run.maxDistance
        respawn()
    }

    /** Aktueller Spielstand zum Speichern – null, wenn es nichts fortzusetzen gibt. */
    fun savedRun(): SavedRun? = when (phase) {
        Phase.PLAYING, Phase.PAUSED, Phase.CRASHED ->
            SavedRun(checkpointDistance, checkpointSpeed, lives, coins, maxDistance)
        else -> null
    }

    /** Am letzten Speicherpunkt (wieder) loslaufen. Münzen und Leben bleiben erhalten. */
    private fun respawn() {
        obstacles.clear()
        coinList.clear()
        particles.clear()
        playerY = GROUND_Y - PLAYER_SIZE
        playerVy = 0f
        jumpsUsed = 0
        rotation = 0f
        mirrored = false
        cameraOffset = 0f
        patternsSinceReverse = 0
        distance = checkpointDistance
        speed = checkpointSpeed
        deathFlash = 0f
        timeSinceDeath = 0f
        checkpointFlash = 0f
        nextSpawnX = viewWidth + 0.4f
        phase = Phase.PLAYING
    }

    fun pause() {
        if (phase == Phase.PLAYING) phase = Phase.PAUSED
    }

    fun resume() {
        if (phase == Phase.PAUSED) phase = Phase.PLAYING
    }

    /** Finger aufs Display. Gibt true zurück, wenn tatsächlich gesprungen wurde. */
    fun pressJump(): Boolean {
        when (phase) {
            Phase.MENU -> { start(); return false }
            // kurze Sperre nach dem Tod, damit hektisches Weitertippen nicht sofort neu startet
            Phase.CRASHED -> { if (canRestart) respawn(); return false }
            Phase.GAME_OVER -> { if (canRestart) start(); return false }
            Phase.PAUSED -> { resume(); return false }
            Phase.PLAYING -> Unit
        }
        holdingJump = true
        if (jumpsUsed >= MAX_JUMPS) return false
        playerVy = if (jumpsUsed == 0) -JUMP_VELOCITY else -DOUBLE_JUMP_VELOCITY
        jumpsUsed++
        burst(PLAYER_X + PLAYER_SIZE / 2, playerY + PLAYER_SIZE, 10, hue = 190)
        return true
    }

    /** Finger losgelassen: kurzer Tipp = kleiner Sprung. */
    fun releaseJump() {
        holdingJump = false
        if (phase == Phase.PLAYING && playerVy < 0f) playerVy *= 0.5f
    }

    /** Ein Simulationsschritt. Gibt true zurück, wenn der Spieler in diesem Schritt gestorben ist. */
    fun update(dtRaw: Float): Boolean {
        val dt = min(dtRaw, 1f / 30f) // große Ruckler nicht durch Wände teleportieren lassen
        time += dt
        updateParticles(dt)
        if (deathFlash > 0f) deathFlash = max(0f, deathFlash - dt * 2f)
        if (phase == Phase.GAME_OVER || phase == Phase.CRASHED) timeSinceDeath += dt
        if (checkpointFlash > 0f) checkpointFlash = max(0f, checkpointFlash - dt)
        if (lifeFlash > 0f) lifeFlash = max(0f, lifeFlash - dt)
        if (phase != Phase.PLAYING) return false

        // Tempo steigt bis zur Obergrenze des aktuellen Levels
        speed = min(levelMaxSpeed(level), speed + ACCELERATION * dt)
        val dx = speed * dt
        val levelBefore = level
        distance += dx
        scroll += if (mirrored) -dx else dx
        if (cameraOffset != 0f) {
            // weicher Schwenk (exponentiell), am Ende auf 0 einrasten
            cameraOffset *= kotlin.math.exp(-dt * 7f)
            if (abs(cameraOffset) < 0.002f) cameraOffset = 0f
        }
        maxDistance = max(maxDistance, distance)
        if (level > levelBefore) emit(Event.LEVEL_UP)
        // Speicherpunkt erreicht?
        if (distance >= nextCheckpointDistance) {
            checkpointDistance = nextCheckpointDistance
            checkpointSpeed = speed
            checkpointFlash = FLASH_TIME
            emit(Event.CHECKPOINT)
            burst(PLAYER_X + PLAYER_SIZE / 2, playerY, 25, hue = 140, power = 1.2f)
        }

        // Spielerphysik
        val pad = PLAYER_SIZE * 0.15f
        val prevBottom = playerY + PLAYER_SIZE
        playerVy += GRAVITY * dt
        playerY += playerVy * dt
        // Boden: normalerweise der Erdboden, sonst die Oberseite eines blauen Pfeilers unter dem Spieler
        var support = GROUND_Y
        for (o in obstacles) {
            if (o.kind == Kind.PLATFORM && PLAYER_X + PLAYER_SIZE - pad > o.x && PLAYER_X + pad < o.x + o.width &&
                prevBottom <= o.top + LAND_TOLERANCE
            ) support = min(support, o.top)
        }
        val floor = support - PLAYER_SIZE
        if (playerY >= floor) {
            if (jumpsUsed > 0 && playerVy > 0.3f) burst(PLAYER_X + PLAYER_SIZE / 2, support, 6, hue = 300)
            playerY = floor
            playerVy = 0f
            jumpsUsed = 0
            // auf die nächste Vierteldrehung einrasten
            rotation = (Math.round(rotation / 90f) * 90f) % 360f
        } else {
            rotation = (rotation + 360f * dt * 1.4f) % 360f
        }

        // Welt bewegen
        obstacles.forEach { it.x -= dx }
        coinList.forEach { it.x -= dx }
        nextSpawnX -= dx
        obstacles.removeAll { it.x + it.width < -0.2f }
        coinList.removeAll { it.x < -0.2f || it.collected }

        while (nextSpawnX < viewWidth + 0.5f) spawnPattern()

        // Edelsteine einsammeln
        val cx = PLAYER_X + PLAYER_SIZE / 2
        val cy = playerY + PLAYER_SIZE / 2
        for (g in coinList) {
            if (!g.collected && dist2(cx, cy, g.x, g.y) < (PLAYER_SIZE * 0.5f + COIN_RADIUS).let { it * it }) {
                g.collected = true
                coins++
                if (coins % COINS_PER_LIFE == 0 && lives < MAX_LIVES) {
                    lives++
                    lifeFlash = FLASH_TIME
                    emit(Event.EXTRA_LIFE)
                }
                burst(g.x, g.y, 12, hue = 50)
            }
        }

        // Kollision (mit etwas Toleranz zugunsten des Spielers)
        val pl = PLAYER_X + pad
        val pr = PLAYER_X + PLAYER_SIZE - pad
        val pt = playerY + pad
        val pb = playerY + PLAYER_SIZE - pad
        for (o in obstacles) {
            if (pr > o.x && pl < o.x + o.width && pb > o.top && pt < o.bottom) {
                when (o.kind) {
                    Kind.REVERSE -> if (!o.used) { reverseDirection(o); return false }
                    // auf dem blauen Pfeiler stehen ist erlaubt
                    Kind.PLATFORM -> if (playerY + PLAYER_SIZE <= o.top + LAND_TOLERANCE) continue else { die(); return true }
                    else -> { die(); return true }
                }
            }
        }
        return false
    }

    /**
     * Gegen eine lila Wand gelaufen: Die Welt wird um den Spieler gespiegelt. Was hinter ihm lag,
     * verschwindet; was vor ihm lag (inkl. der Wand), liegt jetzt hinter ihm. Der Kameraschwenk
     * sorgt dafür, dass nichts auf dem Bildschirm springt.
     */
    private fun reverseDirection(wall: Obstacle) {
        val axis = 2 * PLAYER_X + PLAYER_SIZE // Spiegelachse = Mitte des Spielers (verdoppelt)
        // Hinter dem Spieler liegende Hindernisse würden sonst direkt vor ihm auftauchen -> entfernen
        val behind = obstacles.filter { it !== wall && it.x + it.width <= PLAYER_X + PLAYER_SIZE * 0.5f }
        behind.forEach { burst(it.x + it.width / 2, (it.top.coerceAtLeast(0f) + it.bottom) / 2, 6, hue = 280) }
        obstacles.removeAll(behind)
        obstacles.forEach { it.x = axis - it.x - it.width }
        wall.used = true
        wall.x -= 0.02f
        coinList.removeAll { it.x <= PLAYER_X + PLAYER_SIZE * 0.5f }
        coinList.forEach { it.x = axis - it.x }
        particles.forEach { it.x = axis - it.x; it.vx = -it.vx }
        nextSpawnX = max(nextSpawnX, viewWidth + 0.4f)
        patternsSinceReverse = 0

        // Auf dem Bildschirm verschiebt sich durch Spiegeln + gespiegeltes Zeichnen alles um delta.
        val delta = viewWidth - axis
        mirrored = !mirrored
        cameraOffset += if (mirrored) -delta else delta
        emit(Event.REVERSE)
        burst(PLAYER_X + PLAYER_SIZE, playerY + PLAYER_SIZE / 2, 25, hue = 280, power = 1.3f)
    }

    private fun die() {
        lives--
        phase = if (lives > 0) Phase.CRASHED else Phase.GAME_OVER
        emit(if (lives > 0) Event.CRASH else Event.GAME_OVER)
        deathFlash = 1f
        timeSinceDeath = 0f
        burst(PLAYER_X + PLAYER_SIZE / 2, playerY + PLAYER_SIZE / 2, 40, hue = 330, power = 1.4f)
    }

    private fun emit(e: Event) {
        events += e
        while (events.size > 32) events.removeFirst() // falls niemand abholt (z. B. in Tests)
    }

    private fun spawnPattern() {
        val pattern = pickPattern()
        patternsSinceReverse = if (pattern == Pattern.REVERSE) 0 else patternsSinceReverse + 1
        val end = addPattern(pattern, nextSpawnX, difficulty)
        nextSpawnX = end + gapAfter(pattern, difficulty, random.nextFloat())
    }

    /** Zufälliges Muster aus den freigeschalteten. Neue Muster kommen mit der Zeit häufiger. */
    private fun pickPattern(): Pattern {
        val unlocked = Pattern.entries.filter {
            it.minLevel <= level && (it != Pattern.REVERSE || patternsSinceReverse >= 4)
        }
        val weights = unlocked.map { p ->
            when (p) {
                Pattern.SINGLE -> max(0.6f, 3f - 0.3f * level)
                Pattern.REVERSE -> 0.5f // selten
                else -> 1f + 0.15f * (level - p.minLevel)
            }
        }
        var r = random.nextFloat() * weights.sum()
        for ((i, p) in unlocked.withIndex()) {
            r -= weights[i]
            if (r <= 0f) return p
        }
        return unlocked.last()
    }

    /** Abstand bis zum nächsten Muster: schrumpft mit dem Level, wächst mit dem Tempo (Reaktionszeit bleibt fair). */
    private fun gapAfter(p: Pattern, d: Float, roll: Float): Float {
        val minGap = speed * (0.75f - 0.3f * d + p.extraGap)
        val extra = speed * roll * (0.9f - 0.55f * d)
        return minGap + extra
    }

    /** Baut ein Muster ab Position [x] und gibt dessen rechtes Ende zurück. */
    private fun addPattern(p: Pattern, x: Float, d: Float): Float {
        fun rnd(from: Float, to: Float) = from + random.nextFloat() * (to - from)
        fun block(bx: Float, w: Float, h: Float) { obstacles += Obstacle.block(bx, w, h) }
        fun coinRow(from: Float, to: Float, y: Float, n: Int) {
            for (i in 0 until n) coinList += Coin(from + (to - from) * (i + 0.5f) / n, y)
        }
        return when (p) {
            Pattern.SINGLE -> {
                val w = rnd(0.05f, 0.10f + 0.05f * d)
                val h = rnd(0.05f, 0.12f + 0.06f * d)
                block(x, w, h)
                if (random.nextFloat() < 0.5f) coinList += Coin(x + w / 2, GROUND_Y - h - 0.17f)
                x + w
            }
            Pattern.DOUBLE -> {
                val h = rnd(0.06f, 0.11f + 0.03f * d)
                val gap = 0.22f - 0.04f * d
                block(x, 0.06f, h)
                block(x + gap, 0.06f, h + 0.04f)
                coinList += Coin(x + gap / 2 + 0.03f, GROUND_Y - h - 0.22f)
                x + gap + 0.06f
            }
            Pattern.BAR -> {
                val w = rnd(0.25f, 0.5f + 0.3f * d)
                obstacles += Obstacle.bar(x, w)
                coinList += Coin(x + w / 2, GROUND_Y - PLAYER_SIZE * 0.6f)
                x + w
            }
            Pattern.TALL -> {
                val w = rnd(0.06f, 0.09f)
                val h = rnd(0.27f, 0.31f)
                block(x, w, h)
                coinList += Coin(x + w / 2, GROUND_Y - h - 0.06f)
                x + w
            }
            Pattern.STAIRS -> {
                val step = 0.2f - 0.03f * d
                block(x, 0.06f, 0.06f)
                block(x + step, 0.06f, 0.11f)
                block(x + 2 * step, 0.06f, 0.16f)
                coinList += Coin(x + 2 * step + 0.03f, GROUND_Y - 0.33f)
                x + 2 * step + 0.06f
            }
            Pattern.BAR_BLOCK -> {
                val w = rnd(0.3f, 0.45f)
                val gap = rnd(0.28f, 0.36f) - 0.04f * d
                obstacles += Obstacle.bar(x, w)
                coinList += Coin(x + w / 2, GROUND_Y - PLAYER_SIZE * 0.6f)
                block(x + w + gap, 0.06f, rnd(0.06f, 0.09f))
                x + w + gap + 0.06f
            }
            Pattern.WIDE -> {
                val w = rnd(0.3f, 0.4f + 0.1f * d)
                val h = rnd(0.10f, 0.15f)
                block(x, w, h)
                coinList += Coin(x + w / 2, GROUND_Y - h - 0.12f)
                x + w
            }
            Pattern.TALL_DOUBLE -> {
                val h = rnd(0.06f, 0.09f)
                block(x, 0.06f, h)
                val gap = rnd(0.45f, 0.55f)
                block(x + gap, 0.07f, rnd(0.26f, 0.29f))
                coinList += Coin(x + gap / 2, GROUND_Y - 0.3f)
                x + gap + 0.07f
            }
            Pattern.HANGING -> {
                val w = rnd(0.12f, 0.22f + 0.1f * d)
                val clearance = rnd(0.13f, 0.2f)
                obstacles += Obstacle.hanging(x, w, clearance)
                coinList += Coin(x + w / 2, GROUND_Y - PLAYER_SIZE * 0.6f)
                x + w
            }
            Pattern.PLATFORM -> {
                val w = rnd(0.45f, 0.7f)
                val h = rnd(0.12f, 0.17f)
                obstacles += Obstacle.platform(x, w, h)
                coinRow(x, x + w, GROUND_Y - h - 0.04f, 3)
                x + w
            }
            Pattern.REVERSE -> {
                obstacles += Obstacle.reverse(x)
                x + 0.05f
            }
            Pattern.HANGING_GATE -> {
                val w = rnd(0.06f, 0.09f)
                val h = rnd(0.05f, 0.07f)
                val clearance = rnd(0.27f, 0.31f) - 0.02f * d
                block(x, w, h)
                obstacles += Obstacle.hanging(x - 0.03f, w + 0.06f, clearance)
                coinList += Coin(x + w / 2, GROUND_Y - h - 0.07f)
                x + w + 0.03f
            }
            Pattern.PLATFORM_STEPS -> {
                val w1 = rnd(0.28f, 0.34f)
                val h1 = rnd(0.13f, 0.16f)
                val gap = rnd(0.1f, 0.14f)
                val w2 = rnd(0.32f, 0.4f)
                val h2 = rnd(0.30f, 0.33f)
                obstacles += Obstacle.platform(x, w1, h1)
                obstacles += Obstacle.platform(x + w1 + gap, w2, h2)
                coinRow(x + w1 + gap, x + w1 + gap + w2, GROUND_Y - h2 - 0.04f, 3)
                x + w1 + gap + w2
            }
            Pattern.BLOCK_HANGING -> {
                val h = rnd(0.08f, 0.11f)
                block(x, 0.06f, h)
                val gap = rnd(0.3f, 0.38f)
                val w = rnd(0.14f, 0.2f)
                obstacles += Obstacle.hanging(x + 0.06f + gap, w, rnd(0.2f, 0.24f))
                x + 0.06f + gap + w
            }
            Pattern.PLATFORM_HANGING -> {
                val w = rnd(0.6f, 0.75f)
                val h = rnd(0.12f, 0.15f)
                obstacles += Obstacle.platform(x, w, h)
                obstacles += Obstacle.hanging(x + 0.25f, rnd(0.18f, 0.25f), h + 0.13f)
                coinRow(x, x + 0.22f, GROUND_Y - h - 0.04f, 2)
                x + w
            }
        }
    }

    /** Partikeleffekte (in Tests abschaltbar, damit Simulationen schneller laufen). */
    internal var effects = true

    private fun burst(x: Float, y: Float, count: Int, hue: Int, power: Float = 1f) {
        if (!effects) return
        repeat(count) {
            val angle = random.nextFloat() * (2 * Math.PI).toFloat()
            val v = (0.1f + random.nextFloat() * 0.35f) * power
            val life = 0.3f + random.nextFloat() * 0.5f
            particles += Particle(
                x, y,
                kotlin.math.cos(angle) * v, kotlin.math.sin(angle) * v,
                life, life, hue + random.nextInt(-20, 21),
            )
        }
        if (particles.size > MAX_PARTICLES) particles.subList(0, particles.size - MAX_PARTICLES).clear()
    }

    private fun updateParticles(dt: Float) {
        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.life -= dt
            if (p.life <= 0f) { it.remove(); continue }
            p.vy += GRAVITY * 0.25f * dt
            p.x += (p.vx - if (phase == Phase.PLAYING) speed * 0.3f else 0f) * dt
            p.y += p.vy * dt
        }
    }

    private fun dist2(ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = ax - bx; val dy = ay - by
        return dx * dx + dy * dy
    }

    // ---- Testhilfen ----
    internal fun placeObstacleForTest(o: Obstacle) {
        obstacles.clear(); coinList.clear(); obstacles += o; nextSpawnX = 1000f
    }

    /** Legt Muster mit dem kleinstmöglichen Abstand hintereinander (schlimmster Fall). */
    internal fun placePatternsForTest(patterns: List<Pattern>, atLevel: Int, startX: Float = PLAYER_X + 0.8f) {
        obstacles.clear(); coinList.clear()
        setDistanceForTest((atLevel - 1) * LEVEL_DISTANCE)
        speed = levelMaxSpeed(atLevel)
        var x = startX
        for (p in patterns) {
            val end = addPattern(p, x, difficulty)
            x = end + gapAfter(p, difficulty, roll = 0f)
        }
        nextSpawnX = 1000f
    }

    internal fun setDistanceForTest(d: Float) {
        distance = d
        maxDistance = max(maxDistance, d)
        checkpointDistance = kotlin.math.floor(d / CHECKPOINT_DISTANCE) * CHECKPOINT_DISTANCE
    }

    internal class Snapshot(
        val playerY: Float, val playerVy: Float, val jumpsUsed: Int, val speed: Float,
        val distance: Float, val obstacles: List<Obstacle>, val phase: Phase, val lives: Int,
        val mirrored: Boolean, val cameraOffset: Float, val nextSpawnX: Float,
    )

    internal fun snapshot() = Snapshot(
        playerY, playerVy, jumpsUsed, speed, distance, obstacles.map { it.copy() }, phase, lives,
        mirrored, cameraOffset, nextSpawnX,
    )

    internal fun restore(s: Snapshot) {
        playerY = s.playerY; playerVy = s.playerVy; jumpsUsed = s.jumpsUsed; speed = s.speed
        distance = s.distance; phase = s.phase; lives = s.lives
        mirrored = s.mirrored; cameraOffset = s.cameraOffset; nextSpawnX = s.nextSpawnX
        events.clear()
        obstacles.clear()
        s.obstacles.forEach { obstacles += it.copy() }
    }

    companion object {
        const val GROUND_Y = 0.8f
        const val PLAYER_X = 0.25f
        const val PLAYER_SIZE = 0.07f
        const val FLOAT_GAP = 0.11f
        /** Oberkante von Dingen, die "von oben" kommen (über den Bildschirmrand hinaus). */
        const val CEILING = -0.5f
        /** Wie tief man in einen blauen Pfeiler "einsinken" darf und trotzdem darauf landet. */
        const val LAND_TOLERANCE = 0.025f
        const val COIN_RADIUS = 0.018f
        const val COIN_POINTS = 25

        const val GRAVITY = 4.2f
        const val JUMP_VELOCITY = 1.45f
        const val DOUBLE_JUMP_VELOCITY = 1.2f
        const val MAX_JUMPS = 2
        const val RESTART_DELAY = 1.0f

        const val START_SPEED = 0.85f
        const val MAX_SPEED = 2.0f
        const val ACCELERATION = 0.02f

        const val MAX_LEVEL = 10
        const val LEVEL_DISTANCE = 22f // ≈ 220 Punkte pro Level
        const val CHECKPOINT_DISTANCE = 11f // 2 Speicherpunkte pro Level
        const val FLASH_TIME = 1.2f

        const val START_LIVES = 5
        const val MAX_LIVES = 9
        const val COINS_PER_LIFE = 10

        fun levelMaxSpeed(level: Int): Float = min(MAX_SPEED, START_SPEED + 0.13f * (level - 1))

        private const val MAX_PARTICLES = 300
    }
}
