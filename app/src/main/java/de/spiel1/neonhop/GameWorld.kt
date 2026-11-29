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

    enum class Phase { MENU, PLAYING, PAUSED, GAME_OVER }

    data class Obstacle(var x: Float, val width: Float, val height: Float, val floating: Boolean = false) {
        /** Oberkante des Hindernisses. Schwebende Balken hängen in der Luft. */
        fun top(): Float = if (floating) GROUND_Y - FLOAT_GAP - height else GROUND_Y - height
        fun bottom(): Float = if (floating) GROUND_Y - FLOAT_GAP else GROUND_Y
    }

    data class Gem(var x: Float, val y: Float, var collected: Boolean = false)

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
    var gemsCollected = 0
        private set
    var time = 0f
        private set
    var deathFlash = 0f
        private set
    /** Sekunden seit dem Ende der Runde. */
    var timeSinceDeath = 0f
        private set

    /** Erst nach einer kurzen Pause darf eine neue Runde gestartet werden. */
    val canRestart: Boolean get() = phase == Phase.GAME_OVER && timeSinceDeath >= RESTART_DELAY

    val score: Int get() = (distance * 10f).toInt() + gemsCollected * GEM_POINTS

    val obstacles = mutableListOf<Obstacle>()
    val gems = mutableListOf<Gem>()
    val particles = mutableListOf<Particle>()

    private var nextSpawnX = 0f
    private var holdingJump = false

    fun setViewport(widthPx: Float, heightPx: Float) {
        if (heightPx > 0f) viewWidth = widthPx / heightPx
    }

    fun start() {
        obstacles.clear()
        gems.clear()
        particles.clear()
        playerY = GROUND_Y - PLAYER_SIZE
        playerVy = 0f
        jumpsUsed = 0
        rotation = 0f
        speed = START_SPEED
        distance = 0f
        gemsCollected = 0
        deathFlash = 0f
        timeSinceDeath = 0f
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
        if (phase == Phase.GAME_OVER) timeSinceDeath += dt
        if (phase != Phase.PLAYING) return false

        speed = min(MAX_SPEED, speed + ACCELERATION * dt)
        val dx = speed * dt
        distance += dx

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
        gems.forEach { it.x -= dx }
        nextSpawnX -= dx
        obstacles.removeAll { it.x + it.width < -0.2f }
        gems.removeAll { it.x < -0.2f || it.collected }

        while (nextSpawnX < viewWidth + 0.5f) spawnPattern()

        // Edelsteine einsammeln
        val cx = PLAYER_X + PLAYER_SIZE / 2
        val cy = playerY + PLAYER_SIZE / 2
        for (g in gems) {
            if (!g.collected && dist2(cx, cy, g.x, g.y) < (PLAYER_SIZE * 0.5f + GEM_RADIUS).let { it * it }) {
                g.collected = true
                gemsCollected++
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
        phase = Phase.GAME_OVER
        deathFlash = 1f
        timeSinceDeath = 0f
        burst(PLAYER_X + PLAYER_SIZE / 2, playerY + PLAYER_SIZE / 2, 40, hue = 330, power = 1.4f)
    }

    private fun spawnPattern() {
        val difficulty = ((speed - START_SPEED) / (MAX_SPEED - START_SPEED)).coerceIn(0f, 1f)
        val x = nextSpawnX
        val roll = random.nextFloat()
        when {
            // schwebender Balken: unten durchlaufen (oder ganz hoch drüber)
            difficulty > 0.25f && roll < 0.18f -> {
                val w = 0.25f + random.nextFloat() * 0.25f
                obstacles += Obstacle(x, w, 0.05f, floating = true)
                gems += Gem(x + w / 2, GROUND_Y - PLAYER_SIZE * 0.6f)
                nextSpawnX = x + w
            }
            // Doppelblock: braucht Doppelsprung oder gutes Timing
            difficulty > 0.15f && roll < 0.38f -> {
                val h = 0.06f + random.nextFloat() * 0.05f
                obstacles += Obstacle(x, 0.06f, h)
                obstacles += Obstacle(x + 0.22f, 0.06f, h + 0.04f)
                gems += Gem(x + 0.14f, GROUND_Y - h - 0.22f)
                nextSpawnX = x + 0.28f
            }
            // einzelner Block
            else -> {
                val w = 0.05f + random.nextFloat() * (0.05f + 0.05f * difficulty)
                val h = 0.05f + random.nextFloat() * (0.07f + 0.05f * difficulty)
                obstacles += Obstacle(x, w, h)
                if (random.nextFloat() < 0.5f) gems += Gem(x + w / 2, GROUND_Y - h - 0.17f)
                nextSpawnX = x + w
            }
        }
        // Abstand zum nächsten Muster: schrumpft mit der Schwierigkeit, wächst mit der Geschwindigkeit,
        // damit die Reaktionszeit fair bleibt.
        val minGap = speed * (0.75f - 0.2f * difficulty)
        val extra = speed * random.nextFloat() * (0.9f - 0.4f * difficulty)
        nextSpawnX += minGap + extra
    }

    private fun burst(x: Float, y: Float, count: Int, hue: Int, power: Float = 1f) {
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

    // Testhilfe
    internal fun placeObstacleForTest(o: Obstacle) {
        obstacles.clear(); gems.clear(); obstacles += o; nextSpawnX = 1000f
    }

    companion object {
        const val GROUND_Y = 0.8f
        const val PLAYER_X = 0.25f
        const val PLAYER_SIZE = 0.07f
        const val FLOAT_GAP = 0.11f
        const val GEM_RADIUS = 0.018f
        const val GEM_POINTS = 25

        const val GRAVITY = 4.2f
        const val JUMP_VELOCITY = 1.45f
        const val DOUBLE_JUMP_VELOCITY = 1.2f
        const val MAX_JUMPS = 2
        const val RESTART_DELAY = 1.0f

        const val START_SPEED = 0.85f
        const val MAX_SPEED = 2.0f
        const val ACCELERATION = 0.012f

        private const val MAX_PARTICLES = 300
    }
}
