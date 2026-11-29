package de.spiel1.neonhop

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
    enum class Event { CRASH, GAME_OVER, CHECKPOINT, EXTRA_LIFE, LEVEL_UP }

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
    }

    data class Obstacle(var x: Float, val width: Float, val height: Float, val floating: Boolean = false) {
        /** Oberkante des Hindernisses. Schwebende Balken hängen in der Luft. */
        fun top(): Float = if (floating) GROUND_Y - FLOAT_GAP - height else GROUND_Y - height
        fun bottom(): Float = if (floating) GROUND_Y - FLOAT_GAP else GROUND_Y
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
        playerVy += GRAVITY * dt
        playerY += playerVy * dt
        val floor = GROUND_Y - PLAYER_SIZE
        if (playerY >= floor) {
            if (jumpsUsed > 0 && playerVy > 0.3f) burst(PLAYER_X + PLAYER_SIZE / 2, GROUND_Y, 6, hue = 300)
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
        val pad = PLAYER_SIZE * 0.15f
        val pl = PLAYER_X + pad
        val pr = PLAYER_X + PLAYER_SIZE - pad
        val pt = playerY + pad
        val pb = playerY + PLAYER_SIZE - pad
        for (o in obstacles) {
            if (pr > o.x && pl < o.x + o.width && pb > o.top() && pt < o.bottom()) {
                die()
                return true
            }
        }
        return false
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
        val end = addPattern(pattern, nextSpawnX, difficulty)
        nextSpawnX = end + gapAfter(pattern, difficulty, random.nextFloat())
    }

    /** Zufälliges Muster aus den freigeschalteten. Neue Muster kommen mit der Zeit häufiger. */
    private fun pickPattern(): Pattern {
        val unlocked = Pattern.entries.filter { it.minLevel <= level }
        val weights = unlocked.map { p ->
            if (p == Pattern.SINGLE) max(0.6f, 3f - 0.3f * level) else 1f + 0.15f * (level - p.minLevel)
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
        fun block(bx: Float, w: Float, h: Float) { obstacles += Obstacle(bx, w, h) }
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
                obstacles += Obstacle(x, w, 0.05f, floating = true)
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
                obstacles += Obstacle(x, w, 0.05f, floating = true)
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
    )

    internal fun snapshot() = Snapshot(playerY, playerVy, jumpsUsed, speed, distance, obstacles.map { it.copy() }, phase, lives)

    internal fun restore(s: Snapshot) {
        playerY = s.playerY; playerVy = s.playerVy; jumpsUsed = s.jumpsUsed; speed = s.speed
        distance = s.distance; phase = s.phase; lives = s.lives
        events.clear()
        obstacles.clear()
        s.obstacles.forEach { obstacles += it.copy() }
    }

    companion object {
        const val GROUND_Y = 0.8f
        const val PLAYER_X = 0.25f
        const val PLAYER_SIZE = 0.07f
        const val FLOAT_GAP = 0.11f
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
