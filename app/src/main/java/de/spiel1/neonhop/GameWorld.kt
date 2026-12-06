package de.spiel1.neonhop

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Komplette Spiellogik, unabhängig von Android/Compose.
 *
 * Koordinaten sind in "Einheiten" angegeben: 1 Einheit = Bildschirmhöhe.
 * y wächst nach unten (wie auf dem Bildschirm).
 *
 * Wichtig: Die Logik rechnet immer im "Normalzustand" – Hindernisse kommen von rechts, der Boden ist unten.
 * Richtungswechsel (links/rechts), Schwerkraft-Umkehr (oben/unten) und Schacht-Abschnitte (senkrecht)
 * sind reine Darstellungs-Transformationen ([mirrored], [gravityFlipped], [mode]). Dadurch gelten
 * Physik und Fairness-Prüfung in allen Lagen gleich.
 */
class GameWorld(private val random: Random = Random.Default) {

    /**
     * CRASHED = Leben verloren, weiter am Speicherpunkt. GAME_OVER = keine Leben mehr.
     * WORLD_CLEAR = Endgegner einer Welt besiegt, gleich geht es in der nächsten weiter. WON = letzte Welt geschafft.
     */
    enum class Phase { MENU, PLAYING, PAUSED, CRASHED, GAME_OVER, WORLD_CLEAR, WON }

    /** Goodies: alle [COINS_PER_GOODIE] Münzen eines, per Taste auslösbar, wirkt [GOODIE_DURATION] Sekunden. */
    enum class Goodie { FLY, SHIELD, MAGNET }

    /** Ereignisse für die Oberfläche (Sound, Vibration, Speichern). */
    enum class Event {
        NEW_GAME, RUN_START, JUMP, DOUBLE_JUMP, COIN, BIG_COIN, CRASH, GAME_OVER, CHECKPOINT, EXTRA_LIFE, LEVEL_UP,
        REVERSE, GRAVITY,
        BOSS_APPEAR, BOSS_SHOT, BOSS_HIT, BOSS_DEFEATED, WORLD_CLEAR, WON,
        GOODIE_READY, GOODIE_START, GOODIE_END, SHIELD_SMASH,
        /** Spiel im Pausemenü abgebrochen (Ergebnis zählt für die Highscores). */
        ABORTED,
    }


    /** Spielstand, der beim Schließen der App gesichert wird. */
    data class SavedRun(
        val checkpointDistance: Float,
        val checkpointSpeed: Float,
        val lives: Int,
        val coins: Int,
        val maxDistance: Float,
        val world: Int = 0,
        val bonus: Int = 0,
        val goodie: Goodie? = null,
        val extras: Set<Extra> = emptySet(),
    )

    /**
     * Hindernis-Muster. Jedes wird ab einem bestimmten Level freigeschaltet.
     * [extraGap] = zusätzliche Erholungszeit (Sekunden) danach.
     * [special] = Richtungswechsel (selten, nie direkt hintereinander).
     */
    enum class Pattern(
        val minLevel: Int, val extraGap: Float = 0f, val special: Boolean = false,
        val onlyWithFlight: Boolean = false,
    ) {
        SINGLE(1),            // einzelner Block
        DOUBLE(1),            // zwei Blöcke hintereinander
        HANGING(1),           // Pfeiler von oben
        BAR(2, 0.1f),         // schwebender Balken
        PLATFORM(2, 0.1f),    // blauer Pfeiler zum Draufspringen
        TALL(3, 0.32f),                        // hoher Turm: nur mit Doppelsprung
        REVERSE(2, special = true),           // lila Wand: Richtungswechsel links/rechts
        STAIRS(4, 0.1f),                      // drei ansteigende Blöcke
        GRAVITY(3, special = true),           // gelbes Portal: Schwerkraft umkehren
        BAR_BLOCK(5, 0.1f),                   // unter dem Balken durch, direkt danach springen
        HANGING_GATE(5, 0.1f),                // Block unter hängendem Pfeiler: durchs "Fenster"
        PLATFORM_STEPS(6, 0.25f),             // niedriger, dann hoher blauer Pfeiler
        WIDE(6, 0.15f),                       // breiter, hoher Block
        BLOCK_HANGING(7, 0.15f),              // über Block springen, danach tief bleiben
        PLATFORM_HANGING(7, 0.15f),           // auf blauem Pfeiler unter hängendem durch
        TALL_DOUBLE(8, 0.32f),                 // Block und direkt danach ein Turm
        PIT(2, 0.1f),         // Abgrund im Boden: drüberspringen
        PIT_WIDE(5, 0.15f),                   // breiter Abgrund: weiter Sprung (Doppelsprung hilft)
        PIT_BLOCK(7, 0.15f),                  // Abgrund, direkt danach ein Block
        TRIPLE_SMALL(1, 0.05f),               // drei kleine Blöcke im Takt: dreimal kurz hüpfen
        BLOCK_PLATFORM(3, 0.1f),              // kleiner Block, danach blauer Pfeiler
        STAIRS_DOWN(4, 0.1f),                 // drei absteigende Blöcke
        ZIGZAG(4, 0.15f),                     // Block – hängender Pfeiler – Block: hoch, tief, hoch
        PLATFORM_GAP(5, 0.2f),                // von blauem Pfeiler über einen Abgrund zum nächsten
        PIT_PLATFORM(6, 0.15f),               // breiter Abgrund mit Trittstein in der Mitte
        BAR_DOUBLE(6, 0.15f),                 // zwei schwebende Balken mit Lücke dazwischen
        TOWER_PIT(8, 0.3f),                   // Turm, direkt dahinter ein Abgrund
        // ---- Laufende Wesen passend zur Welt (Rentier, Pinguin, …) – nicht berühren! ----
        RUNNER(2, 0.15f),                     // rennt einem entgegen
        RUNNER_BACK(3, 0.15f),                // läuft gemächlich in Laufrichtung mit
        RUNNER_BLOCK(6, 0.2f),                // Block, dann ein entgegenrennendes Wesen
        RUNNER_PAIR(7, 0.2f),                 // zwei entgegenrennende Wesen hintereinander
        RUNNER_PIT(9, 0.25f),                 // Abgrund, dahinter ein entgegenrennendes Wesen
        // ---- weitere Hindernisse ----
        LONG_HANGING(2, 0.1f),                // langer hängender Pfeiler: lange unten bleiben
        HANGING_PAIR(3, 0.1f),                // zwei hängende Pfeiler mit Lücke
        MID_BLOCK(3, 0.15f),                  // halbhoher Block: voller Sprung
        BLOCK_TRIO(4, 0.1f),                  // drei mittlere Blöcke im Takt
        PIT_DOUBLE(5, 0.15f),                 // zwei Abgründe mit schmalem Steg dazwischen
        PLATFORM_HIGH(5, 0.25f),              // hoher blauer Pfeiler: mit Doppelsprung hinauf
        STAIRS_PIT(7, 0.2f),                  // zwei Stufen, dann ein Abgrund
        BLOCK_PIT_BLOCK(8, 0.2f),             // Block – Abgrund – Block
        /** Versteckte Höhle an der Decke – nur fliegend erreichbar, voller Münzen. Kommt nur beim Fliegen. */
        CAVE(1, 0.35f, onlyWithFlight = true),
    }

    enum class Motion { NONE, WAVE, BOUNCE }

    enum class Kind {
        BLOCK,      // vom Boden, tödlich
        BAR,        // schwebender Balken, tödlich
        HANGING,    // hängt von oben, tödlich
        PLATFORM,   // vom Boden, oben begehbar – nur seitlich tödlich
        REVERSE,    // Wand: kehrt die Laufrichtung um
        GRAVITY,    // Portal: kehrt die Schwerkraft um
        SHOT,       // rote Kugel des Endbosses, tödlich
        ORB,        // grüne Kugel des Endbosses: anspringen = zurückschleudern
        PIT,        // Abgrund im Boden (kein Hindernis zum Anstoßen – man fällt hinein)
        CAVE,       // Felsboden der versteckten Höhle über dem Bildschirm (fest, aber harmlos)
        CAVE_ZONE,  // unsichtbar: Bereich der Höhle (dort reicht der Flug bis zur Höhlendecke)
        RUNNER,     // laufendes Wesen (Rentier, Pinguin, …): bewegt sich selbst, tödlich
    }

    /** Hindernis als Rechteck: [top]/[bottom] in y. [vx] = Eigengeschwindigkeit (Boss-Geschosse). */
    data class Obstacle(
        var x: Float,
        val width: Float,
        val top: Float,
        val bottom: Float,
        val kind: Kind = Kind.BLOCK,
        var used: Boolean = false,
        val vx: Float = 0f,
        /** Eigenbewegung in y (Boss-Schüsse): Welle oder Hüpfen, abhängig von x (dadurch vorhersehbar). */
        val motion: Motion = Motion.NONE,
        var yOffset: Float = 0f,
        /** Schneller Schuss (nur für die Darstellung). */
        val fast: Boolean = false,
    ) {
        val height: Float get() = bottom - top
        /** Aktuelle Ober-/Unterkante inklusive Eigenbewegung. */
        val curTop: Float get() = top + yOffset
        val curBottom: Float get() = bottom + yOffset
        /** Tore und Portale lösen etwas aus, statt zu töten. */
        val isTrigger: Boolean
            get() = kind == Kind.REVERSE || kind == Kind.GRAVITY

        companion object {
            fun block(x: Float, w: Float, h: Float) = Obstacle(x, w, GROUND_Y - h, GROUND_Y)
            fun bar(x: Float, w: Float, h: Float = 0.05f) =
                Obstacle(x, w, GROUND_Y - FLOAT_GAP - h, GROUND_Y - FLOAT_GAP, Kind.BAR)
            /** Hängt von oben herab; [clearance] = freier Raum bis zum Boden. */
            fun hanging(x: Float, w: Float, clearance: Float) =
                Obstacle(x, w, CEILING, GROUND_Y - clearance, Kind.HANGING)
            fun platform(x: Float, w: Float, h: Float) = Obstacle(x, w, GROUND_Y - h, GROUND_Y, Kind.PLATFORM)
            fun reverse(x: Float, w: Float = 0.05f) = Obstacle(x, w, CEILING, GROUND_Y, Kind.REVERSE)
            fun gate(x: Float, kind: Kind) = Obstacle(x, 0.06f, CEILING, GROUND_Y, kind)
            fun pit(x: Float, w: Float) = Obstacle(x, w, GROUND_Y, GROUND_Y + 0.5f, Kind.PIT)
            /** Boden der Höhle: Felsplatte unter dem Höhlengang an der Decke. */
            fun caveFloor(x: Float, w: Float) = Obstacle(x, w, CAVE_FLOOR_TOP, CAVE_FLOOR_BOTTOM, Kind.CAVE)
            fun caveZone(x: Float, w: Float) = Obstacle(x, w, CAVE_ROOF, CAVE_FLOOR_BOTTOM, Kind.CAVE_ZONE)
            /** Laufendes Wesen; [vx] > 0 rennt dem Spieler entgegen, [vx] < 0 läuft in Laufrichtung mit. */
            fun runner(x: Float, vx: Float) = Obstacle(x, RUNNER_WIDTH, GROUND_Y - RUNNER_HEIGHT, GROUND_Y, Kind.RUNNER, vx = vx)
        }
    }

    /** Münze; [value] > 1 = seltene Mehrfach-Münze (z. B. 10×), schwer zu erreichen. */
    data class Coin(var x: Float, var y: Float, var collected: Boolean = false, val value: Int = 1) {
        val radius: Float get() = if (value > 1) BIG_COIN_RADIUS else COIN_RADIUS
    }

    data class Particle(
        var x: Float, var y: Float,
        var vx: Float, var vy: Float,
        var life: Float, val maxLife: Float,
        val hue: Int,
    )

    /** Endboss. Er schwebt rechts, ohne mitzuscrollen. */
    class Boss(val maxHp: Int = BOSS_HP) {
        var hp = maxHp
        /** Mündungsblitz direkt nach einem Schuss. */
        var muzzle = 0f
        /** 0 → 1 während er hereinfliegt. */
        var intro = 0f
        var attackTimer = 1.2f
        var attackCount = 0
        /** Aufleuchten nach einem Treffer. */
        var flash = 0f
        /** ≥ 0, sobald er explodiert (Sekunden seitdem). */
        var dying = -1f
        /** 0..1 kurz vor einem Angriff (Vorwarnung). */
        val charge: Float get() = (1f - attackTimer / 0.45f).coerceIn(0f, 1f)
    }

    /** Zurückgeschleuderte grüne Kugel auf dem Weg zum Boss. */
    data class Reflected(var x: Float, var y: Float)

    /**
     * Schussarten des Bosses. Genau ein Schuss pro Sekunde. [minWorld] = ab welcher Welt (0-basiert) er vorkommt:
     * je weiter man kommt, desto mehr und schwierigere Arten.
     */
    enum class BossShot(val minWorld: Int) {
        ORB(0),     // grün: anspringen -> Treffer
        LOW(0),     // tief: drüberspringen
        HIGH(0),    // hoch: unten bleiben
        FAST(0),    // tief und viel schneller
        BOUNCE(1),  // hüpft über den Boden: im richtigen Moment springen
        GATE(2),    // tief + hoch übereinander: mit kleinem Hüpfer durch die Lücke
        GUARDED_ORB(2), // grüne Kugel mit tiefem Schuss darunter: genau im richtigen Moment springen
        WAVE(3),    // schwingt auf und ab
        DOUBLE(4),  // zwei tiefe Schüsse dicht hintereinander: weiter Sprung
        FAST_HIGH(6), // hoch und schnell: rechtzeitig unten bleiben
    }

    /** Grüne Kugeln, mit denen man den Boss treffen kann (keine normalen Angriffe). */
    private val BossShot.isOrb get() = this == BossShot.ORB || this == BossShot.GUARDED_ORB

    var phase = Phase.MENU
        private set

    var viewWidth = 2f
        private set

    // Spieler
    /** Größe der Spielfigur (mit dem Extra "Mini" kleiner – die Sprungkraft bleibt gleich). */
    var playerSize = PLAYER_SIZE
        private set
    var playerY = GROUND_Y - PLAYER_SIZE
        private set
    var playerVy = 0f
        private set
    var jumpsUsed = 0
        private set
    var rotation = 0f
        private set

    // ---- Darstellungs-Lage ----
    /** Laufrichtung links (gespiegelte Darstellung). */
    var mirrored = false
        private set
    /** Kameraschwenk nach einem Richtungswechsel (Einheiten, läuft gegen 0). */
    var cameraOffset = 0f
        private set
    /** Schwerkraft umgekehrt: Man läuft an der Decke (senkrecht gespiegelte Darstellung). */
    var gravityFlipped = false
        private set
    /** Animiert zwischen 1 (normal) und -1 (kopfüber) – für den Hintergrund. */
    var gravityAnim = 1f
        private set
    /** Physische Kameraposition – für den Hintergrund. */
    var scroll = 0f
        private set

    // ---- Fortschritt ----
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
    private var bonusPoints = 0
    var checkpointFlash = 0f
        private set
    var lifeFlash = 0f
        private set

    var boss: Boss? = null
        private set

    /** Extras, mit denen das nächste neue Spiel startet (setzt die Oberfläche aus dem Profil). */
    var nextGameExtras: Set<Extra> = emptySet()
    /** Extras, die in diesem Spiel wirken. */
    var runExtras: Set<Extra> = emptySet()
        private set

    /** Gewählter Skin: teurere Skins springen höher und laufen schneller (siehe [Skin.jumpFactor]). */
    var skin: Skin = Skin.NEON

    /** Letzte Positionen der Spielfigur (zurückgelegte Strecke, Mitte y) – daraus wird der Schweif gezeichnet. */
    val trail = ArrayDeque<Pair<Float, Float>>()

    /** Aktuelle Welt (0 = Neon-Stadt … [WORLD_COUNT]−1). Alle Welten sind gleich schwer. */
    var world = 0
        private set

    /** Goodie, das auf der Taste liegt (noch nicht ausgelöst). */
    var goodieReady: Goodie? = null
        private set
    /** Gerade wirkendes Goodie und Restzeit. */
    var activeGoodie: Goodie? = null
        private set
    var goodieTime = 0f
        private set
    /** Beim Fliegen: gewünschte Höhe (logisch, Mitte des Spielers) oder null, wenn kein Finger unten ist. */
    private var flightTarget: Float? = null
    /** Fliegen wirkt nur im laufenden Spiel – nach einem Zusammenstoß muss ein Tipp wieder neu starten. */
    val isFlying: Boolean get() = activeGoodie == Goodie.FLY && phase == Phase.PLAYING
    /** Schutzschild: Goodie oder Startschild (Shop-Extra). */
    val isShielded: Boolean get() = activeGoodie == Goodie.SHIELD || startShieldTime > 0f
    /** Restzeit des Startschilds (Shop-Extra "Startschild"). */
    var startShieldTime = 0f
        private set
    /** Sprünge bis zum Boden: 2, mit dem Extra "Dreifachsprung" 3. */
    val maxJumps: Int get() = if (Extra.TRIPLE_JUMP in runExtras) 3 else MAX_JUMPS
    /** Chance auf 10er-Münzen, mit "Glücksklee" dreifach. */
    private val bigCoinChance: Float get() = BIG_COIN_CHANCE * if (Extra.LUCKY in runExtras) 3f else 1f
    val reflected = mutableListOf<Reflected>()

    /** Ereignisse seit dem letzten Abholen durch die Oberfläche. */
    val events = ArrayDeque<Event>()

    val nextCheckpointDistance: Float
        get() = (floor(checkpointDistance / CHECKPOINT_DISTANCE) + 1f) * CHECKPOINT_DISTANCE
    var time = 0f
        private set
    var deathFlash = 0f
        private set
    /**
     * Senkrechte Kameraposition (Einheiten, 0 = normal, negativ = nach oben geschwenkt).
     * Folgt hohen Sprüngen ein wenig und fährt in der Höhle ganz nach oben.
     */
    var cameraY = 0f
        private set

    /** Kamerawackeln (0..1) nach Zusammenstößen und Treffern. */
    var shake = 0f
        private set
    /** Stauchung der Figur nach einer Landung (0..1). */
    var landSquash = 0f
        private set
    var timeSinceDeath = 0f
        private set

    /** Aktuelles Level (1..[MAX_LEVEL]), steigt mit der zurückgelegten Strecke. */
    val level: Int get() = min(MAX_LEVEL, 1 + (distance / LEVEL_DISTANCE).toInt())

    /** 0 = Level 1, 1 = höchstes Level. */
    private val difficulty: Float get() = (level - 1f) / (MAX_LEVEL - 1f)

    val canRestart: Boolean
        get() = (phase == Phase.GAME_OVER || phase == Phase.CRASHED || phase == Phase.WON || phase == Phase.WORLD_CLEAR) &&
            timeSinceDeath >= RESTART_DELAY

    val score: Int get() = (maxDistance * 10f).toInt() + coins * COIN_POINTS + bonusPoints

    val coinsToNextLife: Int get() = COINS_PER_LIFE - coins % COINS_PER_LIFE

    /** Tatsächliche Laufgeschwindigkeit (im Schacht etwas langsamer, weil man weniger weit sieht). */
    val effectiveSpeed: Float
        get() = speed * (if (Extra.TURBO in runExtras) TURBO_FACTOR else 1f) * skin.speedFactor

    /** Wie weit man nach vorne sieht (logisch). */
    val lookAhead: Float get() = viewWidth

    /** Logische x-Position des Bosses (fliegt beim Auftauchen von rechts herein). */
    val bossX: Float
        get() {
            val b = boss ?: return viewWidth + 1f
            val t = 1f - b.intro
            return viewWidth - 0.42f + t * t * 1.2f
        }
    val bossY: Float get() = 0.4f + 0.035f * sin(time * 2.1f)

    val obstacles = mutableListOf<Obstacle>()
    val coinList = mutableListOf<Coin>()
    val particles = mutableListOf<Particle>()

    private var nextSpawnX = 0f
    private var patternsSinceSpecial = 0
    /** Letzte Art von Richtungswechsel – dieselbe Art kommt selten zweimal hintereinander. */
    private var lastSpecialGroup: Pattern? = null

    fun setViewport(widthPx: Float, heightPx: Float) {
        if (heightPx > 0f) viewWidth = widthPx / heightPx
    }

    /** Neues Spiel ganz von vorne – wahlweise direkt in einer bestimmten Welt. */
    fun start(startWorld: Int = 0) {
        world = startWorld.coerceIn(0, WORLD_COUNT - 1)
        applyExtras(nextGameExtras)
        goodieReady = if (Extra.START_GOODIE in runExtras) Goodie.entries[random.nextInt(Goodie.entries.size)] else null
        coins = 0
        lives = START_LIVES + if (Extra.EXTRA_LIVES in runExtras) EXTRA_LIVES_BONUS else 0
        checkpointDistance = 0f
        checkpointSpeed = START_SPEED
        maxDistance = 0f
        bonusPoints = 0
        lastSpecialGroup = null
        respawn()
        // Zum Einstieg eine Münzspur, damit sofort etwas passiert
        coinRow(PLAYER_X + 0.5f, PLAYER_X + 1.4f, GROUND_Y - 0.04f, 5)
        emit(Event.NEW_GAME)
    }

    private fun applyExtras(extras: Set<Extra>) {
        runExtras = extras
        playerSize = if (Extra.SMALL in extras) PLAYER_SIZE * SMALL_SCALE else PLAYER_SIZE
    }

    fun resumeRun(run: SavedRun) {
        coins = run.coins
        lives = run.lives.coerceIn(1, MAX_LIVES)
        checkpointDistance = run.checkpointDistance
        checkpointSpeed = run.checkpointSpeed
        maxDistance = run.maxDistance
        bonusPoints = run.bonus
        world = run.world.coerceIn(0, WORLD_COUNT - 1)
        goodieReady = run.goodie
        applyExtras(run.extras)
        respawn()
    }

    /** Nach einem Sieg über einen Endgegner: nächste Welt, Münzen/Leben/Punkte bleiben. */
    private fun nextWorld() {
        bonusPoints += (maxDistance * 10f).toInt() // Punkte der geschafften Welt sichern
        world = min(world + 1, WORLD_COUNT - 1)
        checkpointDistance = 0f
        checkpointSpeed = START_SPEED
        maxDistance = 0f
        lastSpecialGroup = null
        respawn()
        coinRow(PLAYER_X + 0.5f, PLAYER_X + 1.4f, GROUND_Y - 0.04f, 5)
    }

    fun savedRun(): SavedRun? = when (phase) {
        Phase.PLAYING, Phase.PAUSED, Phase.CRASHED ->
            SavedRun(checkpointDistance, checkpointSpeed, lives, coins, maxDistance, world, bonusPoints, goodieReady, runExtras)
        // Welt geschafft: Spielstand zeigt schon auf den Anfang der nächsten Welt
        Phase.WORLD_CLEAR ->
            SavedRun(0f, START_SPEED, lives, coins, 0f, min(world + 1, WORLD_COUNT - 1), bonusPoints + (maxDistance * 10f).toInt(), goodieReady, runExtras)
        else -> null
    }

    /** Am letzten Speicherpunkt (wieder) loslaufen. Münzen und Leben bleiben erhalten. */
    private fun respawn() {
        obstacles.clear()
        coinList.clear()
        particles.clear()
        reflected.clear()
        boss = null
        activeGoodie = null
        goodieTime = 0f
        flightTarget = null
        startShieldTime = if (Extra.START_SHIELD in runExtras) START_SHIELD_TIME else 0f
        ownBeatClock = 0f
        waitingForMusicRestart = true
        musicClock = null
        emit(Event.RUN_START) // Oberfläche startet die Musik von vorn -> Uhr und Musik laufen gleich
        trail.clear()
        playerY = GROUND_Y - playerSize
        playerVy = 0f
        jumpsUsed = 0
        rotation = 0f
        cameraY = 0f
        mirrored = false
        cameraOffset = 0f
        gravityFlipped = false
        gravityAnim = 1f
        patternsSinceSpecial = 0
        distance = checkpointDistance
        speed = checkpointSpeed
        deathFlash = 0f
        timeSinceDeath = 0f
        checkpointFlash = 0f
        nextSpawnX = viewWidth + 0.4f
        phase = Phase.PLAYING
    }

    /** Zum Startbildschirm: Welt leer räumen, Figur steht wieder am Anfang. */
    fun goToMenu() {
        respawn()
        phase = Phase.MENU
    }

    /** Laufendes Spiel abbrechen (aus dem Pausemenü). */
    fun abort() {
        if (phase != Phase.PLAYING && phase != Phase.PAUSED && phase != Phase.CRASHED) return
        emit(Event.ABORTED)
        goToMenu()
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
            Phase.CRASHED -> { if (canRestart) respawn(); return false }
            // Nach einem Spiel geht es zurück zum Startbildschirm
            Phase.GAME_OVER, Phase.WON -> { if (canRestart) goToMenu(); return false }
            Phase.WORLD_CLEAR -> { if (canRestart) nextWorld(); return false }
            Phase.PAUSED -> { resume(); return false }
            Phase.PLAYING -> Unit
        }
        if (isFlying) return false // beim Fliegen steuert der Finger die Höhe
        if (jumpsUsed >= maxJumps) return false
        playerVy = (if (jumpsUsed == 0) -JUMP_VELOCITY else -DOUBLE_JUMP_VELOCITY) * skin.jumpFactor
        jumpsUsed++
        emit(if (jumpsUsed == 1) Event.JUMP else Event.DOUBLE_JUMP)
        burst(PLAYER_X + playerSize / 2, playerY + playerSize, 10, hue = 190)
        return true
    }

    /**
     * Finger berührt das Spielfeld. [fingerY] = logische Höhe des Fingers (nur fürs Fliegen gebraucht).
     * Im Spiel: springen oder (beim Fliegen) Flughöhe setzen. Sonst: starten, fortsetzen, neu starten.
     */
    fun touchDown(fingerY: Float) {
        if (isFlying) setFlightTarget(fingerY) else pressJump()
    }

    /** Finger bewegt sich (nur beim Fliegen von Bedeutung). */
    fun touchMove(fingerY: Float) {
        if (isFlying) setFlightTarget(fingerY)
    }

    /** Finger losgelassen. */
    fun touchUp() {
        setFlightTarget(null)
        releaseJump()
    }

    /** Finger losgelassen: kurzer Tipp = kleiner Sprung. */
    fun releaseJump() {
        if (phase == Phase.PLAYING && playerVy < 0f && !isFlying) playerVy *= 0.5f
    }

    /** Goodie-Taste gedrückt. Gibt true zurück, wenn ein Goodie gestartet wurde. */
    fun activateGoodie(): Boolean {
        val g = goodieReady ?: return false
        if (phase != Phase.PLAYING || activeGoodie != null) return false
        goodieReady = null
        activeGoodie = g
        goodieTime = GOODIE_DURATION
        if (g == Goodie.FLY) { playerVy = min(playerVy, 0f); jumpsUsed = maxJumps; caveThisFlight = false }
        emit(Event.GOODIE_START)
        burst(PLAYER_X + playerSize / 2, playerY + playerSize / 2, 30, hue = goodieHue(g), power = 1.3f)
        return true
    }

    /** Beim Fliegen: Fingerposition als logische Höhe (Mitte des Spielers), null = Finger losgelassen. */
    fun setFlightTarget(y: Float?) { flightTarget = y }

    fun setCameraYForTest(y: Float) { cameraY = y }

    private fun goodieHue(g: Goodie) = when (g) { Goodie.FLY -> 190; Goodie.SHIELD -> 300; Goodie.MAGNET -> 50 }

    private fun updateGoodie(dt: Float) {
        val g = activeGoodie ?: return
        goodieTime -= dt
        if (goodieTime <= 0f) {
            activeGoodie = null
            goodieTime = 0f
            flightTarget = null
            if (g == Goodie.FLY) jumpsUsed = if (playerY >= GROUND_Y - playerSize - 0.001f) 0 else 1 // noch ein Sprung in der Luft
            emit(Event.GOODIE_END)
        }
    }

    /** Ein Simulationsschritt. Gibt true zurück, wenn der Spieler in diesem Schritt ein Leben verloren hat. */
    fun update(dtRaw: Float): Boolean {
        val dt = min(dtRaw, 1f / 30f) // große Ruckler nicht durch Wände teleportieren lassen
        time += dt
        updateParticles(dt)
        if (deathFlash > 0f) deathFlash = max(0f, deathFlash - dt * 2f)
        if (shake > 0f) shake = max(0f, shake - dt * 2.5f)
        if (landSquash > 0f) landSquash = max(0f, landSquash - dt * 6f)
        if (phase == Phase.GAME_OVER || phase == Phase.CRASHED || phase == Phase.WON || phase == Phase.WORLD_CLEAR) timeSinceDeath += dt
        if (checkpointFlash > 0f) checkpointFlash = max(0f, checkpointFlash - dt)
        if (lifeFlash > 0f) lifeFlash = max(0f, lifeFlash - dt)
        if (phase != Phase.PLAYING) return false

        animateView(dt)
        updateGoodie(dt)
        if (startShieldTime > 0f) startShieldTime = max(0f, startShieldTime - dt)
        ownBeatClock += dt

        // Tempo: steigt bis zur Obergrenze des Levels; beim Boss fest
        val target = if (boss != null) BOSS_SPEED else levelMaxSpeed(level)
        speed = if (speed < target) min(target, speed + ACCELERATION * dt) else max(target, speed - 0.5f * dt)
        val dx = effectiveSpeed * dt
        val levelBefore = level
        distance += dx
        maxDistance = max(maxDistance, distance)
        scroll += if (mirrored) -dx else dx
        if (level > levelBefore) emit(Event.LEVEL_UP)
        if (distance >= nextCheckpointDistance) {
            checkpointDistance = nextCheckpointDistance
            checkpointSpeed = speed
            checkpointFlash = FLASH_TIME
            emit(Event.CHECKPOINT)
            burst(PLAYER_X + playerSize / 2, playerY, 25, hue = 140, power = 1.2f)
        }
        if (boss == null && distance >= BOSS_DISTANCE) startBoss()

        // Spielerphysik
        val pad = playerSize * 0.15f
        val prevBottom = playerY + playerSize
        if (isFlying) {
            // Fliegen: zur Fingerhöhe gleiten; ohne Finger langsam sinken
            val ceiling = flightCeiling()
            if (playerY < ceiling - 0.001f) {
                // über der erlaubten Höhe (z. B. Höhle verlassen): sanft nach unten gleiten
                playerVy = CAVE_EXIT_SINK
                playerY = min(ceiling, playerY + playerVy * dt)
            } else {
                val target = flightTarget
                playerVy = if (target != null) {
                    ((target - playerSize / 2 - playerY) * 10f).coerceIn(-FLY_SPEED, FLY_SPEED)
                } else {
                    min(max(playerVy, 0f) + GRAVITY * 0.15f * dt, 0.45f) // Schwung nach oben verfällt sofort
                }
                playerY += playerVy * dt
                if (playerY < ceiling) { playerY = ceiling; playerVy = 0f }
            }
        } else {
            playerVy += GRAVITY * dt
            playerY += playerVy * dt
        }
        // Boden: Erdboden (außer über einem Abgrund) oder Oberseite eines blauen Pfeilers unter dem Spieler
        val overPit = !isFlying && obstacles.any { it.kind == Kind.PIT && PLAYER_X + pad >= it.x && PLAYER_X + playerSize - pad <= it.x + it.width }
        var support = if (overPit) PIT_DEPTH else GROUND_Y
        for (o in obstacles) {
            if ((o.kind == Kind.PLATFORM || o.kind == Kind.CAVE) && PLAYER_X + playerSize - pad > o.x && PLAYER_X + pad < o.x + o.width &&
                prevBottom <= o.top + LAND_TOLERANCE
            ) support = min(support, o.top)
        }
        val floor = support - playerSize
        if (playerY >= floor) {
            if (jumpsUsed > 0 && playerVy > 0.3f) {
                burst(PLAYER_X + playerSize / 2, support, 6, hue = 300)
                landSquash = min(1f, playerVy / 2.5f)
            }
            playerY = floor
            playerVy = 0f
            jumpsUsed = if (isFlying) maxJumps else 0
            rotation = (Math.round(rotation / 90f) * 90f) % 360f
        } else {
            rotation = (rotation + 360f * dt * 1.4f) % 360f
        }

        // In den Abgrund gefallen?
        if (playerY + playerSize > GROUND_Y + PIT_FALL_MARGIN) {
            if (isShielded) {
                // Schutzschild rettet: zurück nach oben schleudern
                playerVy = -JUMP_VELOCITY * 1.15f
                jumpsUsed = 1
                burst(PLAYER_X + playerSize / 2, GROUND_Y, 20, hue = 300, power = 1.3f)
                emit(Event.SHIELD_SMASH)
            } else {
                die()
                return true
            }
        }

        trail.addFirst(distance to playerY + playerSize / 2)
        while (trail.size > TRAIL_LENGTH) trail.removeLast()

        // Welt bewegen
        for (o in obstacles) o.x -= dx + o.vx * dt
        updateShotMotion()
        coinList.forEach { it.x -= dx }
        nextSpawnX -= dx
        obstacles.removeAll { it.x + it.width < -0.3f }
        coinList.removeAll { it.x < -0.3f || it.collected }

        if (boss == null) {
            while (nextSpawnX < lookAhead + SPAWN_MARGIN) spawnPattern()
        } else {
            updateBoss(dt)
            if (phase != Phase.PLAYING) return false
        }

        if (activeGoodie == Goodie.MAGNET) pullCoins(dt)
        collectCoins()

        // Kollision (mit etwas Toleranz zugunsten des Spielers)
        val pl = PLAYER_X + pad
        val pr = PLAYER_X + playerSize - pad
        val pt = playerY + pad
        val pb = playerY + playerSize - pad
        var deflect: Obstacle? = null
        for (o in obstacles) {
            if (pr > o.x && pl < o.x + o.width && pb > o.curTop && pt < o.curBottom) {
                when (o.kind) {
                    Kind.REVERSE -> if (!o.used) { reverseDirection(o); return false }
                    Kind.GRAVITY -> if (!o.used) { flipGravity(o); return false }
                    Kind.ORB -> deflect = o
                    Kind.PIT -> Unit // Abgrund: wird oben beim Boden behandelt
                    // auf blauen Pfeilern und dem Höhlenboden darf man stehen – nur seitlich ist es tödlich
                    Kind.PLATFORM -> if (playerY + playerSize <= o.top + LAND_TOLERANCE) continue else { if (!hit(o)) return true }
                    // Höhle: nie tödlich. Wer seitlich in den Felsboden fliegt, wird darunter geschoben.
                    Kind.CAVE -> if (playerY + playerSize > o.top + LAND_TOLERANCE && playerY < o.bottom) {
                        if (playerY + playerSize / 2 < (o.top + o.bottom) / 2) { playerY = o.top - playerSize; playerVy = min(playerVy, 0f) }
                        else { playerY = o.bottom; playerVy = max(playerVy, 0f) }
                    }
                    Kind.CAVE_ZONE -> Unit
                    else -> if (!hit(o)) return true
                }
            }
        }
        smashed.forEach { obstacles.remove(it) }
        smashed.clear()
        deflect?.let {
            obstacles.remove(it)
            reflected += Reflected(it.x, (it.top + it.bottom) / 2)
            burst(it.x, (it.top + it.bottom) / 2, 14, hue = 130)
        }
        return false
    }

    private fun animateView(dt: Float) {
        if (cameraOffset != 0f) {
            cameraOffset *= exp(-dt * 7f)
            if (abs(cameraOffset) < 0.002f) cameraOffset = 0f
        }
        val gTarget = if (gravityFlipped) -1f else 1f
        gravityAnim = if (gravityAnim < gTarget) min(gTarget, gravityAnim + dt * 5f) else max(gTarget, gravityAnim - dt * 5f)
        // Kamera: in der Höhle nach oben fahren, sonst hohen Sprüngen leicht folgen
        val target = if (inCaveChamber) {
            CAVE_CAMERA
        } else {
            val rise = (GROUND_Y - playerSize) - playerY
            -(max(0f, rise - 0.15f) * 0.25f).coerceAtMost(0.08f)
        }
        cameraY += (target - cameraY) * min(1f, dt * 5f)
    }

    /**
     * Wie hoch man fliegen kann: normal bis zum oberen Bildschirmrand. Im Höhlenbereich bis zur Höhlendecke –
     * außer man ist unter dem Höhlenboden, dann stößt man von unten an ihn.
     */
    private fun flightCeiling(): Float {
        val left = PLAYER_X
        val right = PLAYER_X + playerSize
        for (o in obstacles) if (o.kind == Kind.CAVE && right > o.x && left < o.x + o.width && playerY >= o.bottom - 0.03f) return o.bottom
        if (obstacles.any { it.kind == Kind.CAVE_ZONE && right > it.x && left < it.x + it.width }) return CAVE_ROOF
        return FLY_CEILING
    }

    /** Spieler ist oben in der Höhlenkammer (über der Unterkante des Höhlenbodens) – dann fährt die Kamera hoch. */
    val inCaveChamber: Boolean
        get() = playerY < CAVE_FLOOR_BOTTOM &&
            obstacles.any { it.kind == Kind.CAVE_ZONE && PLAYER_X + playerSize > it.x - 0.1f && PLAYER_X < it.x + it.width + 0.1f }

    private val smashed = mutableListOf<Obstacle>()

    /** Zusammenstoß mit [o]. Mit Schutzschild wird das Hindernis zertrümmert (true = weiterleben). */
    private fun hit(o: Obstacle): Boolean {
        if (!isShielded) { die(); return false }
        if (o !in smashed) {
            smashed += o
            burst(o.x + o.width / 2, (max(o.top, 0f) + o.bottom) / 2, 18, hue = 300, power = 1.3f)
            emit(Event.SHIELD_SMASH)
        }
        return true
    }

    /** Münzmagnet: Münzen in der Nähe fliegen zum Spieler. */
    private fun pullCoins(dt: Float) {
        val cx = PLAYER_X + playerSize / 2
        val cy = playerY + playerSize / 2
        for (g in coinList) {
            val dx = cx - g.x
            val dy = cy - g.y
            if (g.x > cx + MAGNET_RANGE || g.x < cx - 0.3f) continue
            val dist = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
            val step = min(dist, MAGNET_PULL * dt)
            g.x += dx / dist * step
            g.y += dy / dist * step
        }
    }

    private fun collectCoins() {
        val cx = PLAYER_X + playerSize / 2
        val cy = playerY + playerSize / 2
        for (g in coinList) {
            val r = playerSize * 0.5f + g.radius
            if (!g.collected && (cx - g.x) * (cx - g.x) + (cy - g.y) * (cy - g.y) < r * r) {
                g.collected = true
                val before = coins
                coins += g.value
                emit(if (g.value > 1) Event.BIG_COIN else Event.COIN)
                // Meilensteine über die Grenze zählen (eine 10er-Münze kann über mehrere springen)
                repeat(coins / COINS_PER_LIFE - before / COINS_PER_LIFE) {
                    if (lives < MAX_LIVES) {
                        lives++
                        lifeFlash = FLASH_TIME
                        emit(Event.EXTRA_LIFE)
                    }
                }
                if (coins / COINS_PER_GOODIE > before / COINS_PER_GOODIE && goodieReady == null) {
                    goodieReady = Goodie.entries[random.nextInt(Goodie.entries.size)]
                    emit(Event.GOODIE_READY)
                }
                burst(g.x, g.y, if (g.value > 1) 40 else 12, hue = if (g.value > 1) 280 else 50, power = if (g.value > 1) 1.4f else 1f)
            }
        }
    }

    private fun die() {
        // Ein laufendes Goodie endet mit dem Zusammenstoß
        activeGoodie = null
        goodieTime = 0f
        flightTarget = null
        lives--
        shake = 1f
        phase = if (lives > 0) Phase.CRASHED else Phase.GAME_OVER
        emit(if (lives > 0) Event.CRASH else Event.GAME_OVER)
        deathFlash = 1f
        timeSinceDeath = 0f
        burst(PLAYER_X + playerSize / 2, playerY + playerSize / 2, 40, hue = 330, power = 1.4f)
    }

    /** Entfernt alles, was vor dem Spieler liegt (außer [keep]), mit kleinem Effekt. */
    private fun clearAhead(keep: Obstacle? = null) {
        val ahead = obstacles.filter { it !== keep && it.x + it.width > PLAYER_X + playerSize * 0.5f }
        ahead.forEach { if (it.x < lookAhead) burst(it.x + it.width / 2, (max(it.top, 0f) + it.bottom) / 2, 6, hue = 280) }
        obstacles.removeAll(ahead)
        coinList.removeAll { it.x > PLAYER_X + playerSize * 0.5f }
    }

    /**
     * Lila Wand: Die Welt wird um den Spieler gespiegelt. Was hinter ihm lag, verschwindet; was vor ihm lag,
     * liegt jetzt hinter ihm. Der Kameraschwenk sorgt dafür, dass auf dem Bildschirm nichts springt.
     */
    private fun reverseDirection(wall: Obstacle) {
        trail.clear()
        val axis = 2 * PLAYER_X + playerSize
        val behind = obstacles.filter { it !== wall && it.x + it.width <= PLAYER_X + playerSize * 0.5f }
        behind.forEach { burst(it.x + it.width / 2, (max(it.top, 0f) + it.bottom) / 2, 6, hue = 280) }
        obstacles.removeAll(behind)
        obstacles.forEach { it.x = axis - it.x - it.width }
        wall.used = true
        wall.x = PLAYER_X - 0.01f - wall.width // sauber hinter den Spieler setzen
        coinList.removeAll { it.x <= PLAYER_X + playerSize * 0.5f }
        coinList.forEach { it.x = axis - it.x }
        particles.forEach { it.x = axis - it.x; it.vx = -it.vx }
        nextSpawnX = max(nextSpawnX, viewWidth + 0.4f)
        patternsSinceSpecial = 0

        val delta = viewWidth - axis
        mirrored = !mirrored
        cameraOffset += if (mirrored) -delta else delta
        emit(Event.REVERSE)
        burst(PLAYER_X + playerSize, playerY + playerSize / 2, 25, hue = 280, power = 1.3f)
    }

    /**
     * Gelbes Portal: Schwerkraft umkehren. Alles wird senkrecht gespiegelt, damit es auf dem Bildschirm
     * an seinem Platz bleibt – der Spieler "fällt" danach zur Decke, die jetzt sein Boden ist.
     * Vor ihm wird frei geräumt, damit er Zeit zum Umgewöhnen hat.
     */
    private fun flipGravity(portal: Obstacle) {
        trail.clear()
        portal.used = true
        clearAhead(keep = portal)
        playerY = FLIP_SUM - playerY - playerSize
        playerVy = -playerVy
        jumpsUsed = maxJumps // während des "Fallens" zur neuen Seite nicht springen
        val mirroredObstacles = obstacles.map {
            it.copy(top = FLIP_SUM - it.bottom, bottom = FLIP_SUM - it.top)
        }
        obstacles.clear()
        obstacles += mirroredObstacles
        particles.forEach { it.y = FLIP_SUM - it.y; it.vy = -it.vy }
        nextSpawnX = max(nextSpawnX, lookAhead + 0.4f)
        patternsSinceSpecial = 0
        gravityFlipped = !gravityFlipped
        emit(Event.GRAVITY)
        burst(PLAYER_X + playerSize / 2, playerY + playerSize / 2, 30, hue = 55, power = 1.3f)
    }

    // ---------- Endboss ----------

    private fun startBoss() {
        mirrored = false
        cameraOffset = 0f
        gravityFlipped = false
        clearAhead()
        boss = Boss(bossMaxHp(world))
        reflected.clear()
        emit(Event.BOSS_APPEAR)
    }

    private fun updateBoss(dt: Float) {
        val b = boss ?: return
        b.flash = max(0f, b.flash - dt * 3f)
        b.muzzle = max(0f, b.muzzle - dt * 4f)
        if (b.dying >= 0f) {
            b.dying += dt
            if (random.nextFloat() < 0.6f) {
                burst(
                    bossX + (random.nextFloat() - 0.5f) * 0.35f, bossY + (random.nextFloat() - 0.5f) * 0.35f,
                    10, hue = random.nextInt(0, 360), power = 1.8f,
                )
            }
            if (b.dying > 2.0f) {
                timeSinceDeath = 0f
                activeGoodie = null
                if (world < WORLD_COUNT - 1) {
                    phase = Phase.WORLD_CLEAR
                    emit(Event.WORLD_CLEAR)
                } else {
                    phase = Phase.WON
                    emit(Event.WON)
                }
            }
            return
        }
        b.intro = min(1f, b.intro + dt / 1.6f)

        // zurückgeschleuderte Kugeln fliegen zum Boss
        val it = reflected.iterator()
        while (it.hasNext()) {
            val r = it.next()
            r.x += 3.2f * dt
            r.y += (bossY - r.y) * min(1f, dt * 6f)
            if (r.x >= bossX - 0.08f) {
                it.remove()
                b.hp--
                b.flash = 1f
                shake = 0.6f
                emit(Event.BOSS_HIT)
                burst(bossX - 0.1f, bossY, 30, hue = 130, power = 1.5f)
                if (b.hp <= 0) {
                    b.dying = 0f
                    bonusPoints += BOSS_BONUS
                    obstacles.removeAll { o -> o.kind == Kind.SHOT || o.kind == Kind.ORB }
                    reflected.clear()
                    emit(Event.BOSS_DEFEATED)
                    return
                }
            }
        }

        if (b.intro < 1f) return
        b.attackTimer -= dt
        if (b.attackTimer <= 0f) {
            bossShoot(b)
            b.attackTimer = BOSS_SHOT_INTERVAL
        }
    }

    /** Ein Schuss pro Sekunde; jeder [orbEvery]-te ist die grüne Kugel, mit der man den Boss treffen kann. */
    private fun bossShoot(b: Boss) {
        b.attackCount++
        val shot = if (b.attackCount % orbEvery(world) == 0) {
            // ab Welt 3 ist die grüne Kugel bewacht, sobald der Boss angeschlagen ist (später immer)
            val guarded = world >= BossShot.GUARDED_ORB.minWorld && (b.hp * 2 <= b.maxHp || world >= WORLD_COUNT / 2)
            if (guarded) BossShot.GUARDED_ORB else BossShot.ORB
        } else {
            val options = BossShot.entries.filter { !it.isOrb && it.minWorld <= world }
            // schwierigere Arten deutlich häufiger, je weiter die Welt und je angeschlagener der Boss
            val rage = (b.maxHp - b.hp).toFloat() / b.maxHp
            val weights = options.map { 1f + it.minWorld * (0.15f + 0.6f * rage) }
            var r = random.nextFloat() * weights.sum()
            options.firstOrNull { o -> r -= weights[options.indexOf(o)]; r <= 0f } ?: options.last()
        }
        addBossShot(shot, bossMuzzleX, b)
        b.muzzle = 1f
        emit(Event.BOSS_SHOT)
    }

    /** Austrittspunkt der Schüsse (links vom Boss). */
    val bossMuzzleX: Float get() = bossX - 0.12f

    private fun addBossShot(shot: BossShot, x: Float, b: Boss) {
        val v = bossShotSpeed(world, b)
        fun ball(top: Float, speed: Float = v, motion: Motion = Motion.NONE, fast: Boolean = false, kind: Kind = Kind.SHOT, size: Float = 0.06f) {
            obstacles += Obstacle(x, size, top, top + size, kind, vx = speed, motion = motion, fast = fast)
        }
        when (shot) {
            BossShot.ORB -> ball(GROUND_Y - 0.28f, kind = Kind.ORB, size = 0.07f)
            BossShot.LOW -> ball(GROUND_Y - 0.06f)
            BossShot.HIGH -> ball(GROUND_Y - 0.17f)
            BossShot.FAST -> ball(GROUND_Y - 0.06f, speed = v * FAST_SHOT_FACTOR, fast = true)
            BossShot.BOUNCE -> ball(GROUND_Y - 0.06f, motion = Motion.BOUNCE)
            BossShot.GATE -> { ball(GROUND_Y - 0.06f); ball(GROUND_Y - 0.26f) }
            BossShot.WAVE -> ball(GROUND_Y - 0.06f, motion = Motion.WAVE)
            BossShot.GUARDED_ORB -> { ball(GROUND_Y - 0.28f, kind = Kind.ORB, size = 0.07f); ball(GROUND_Y - 0.06f) }
            BossShot.DOUBLE -> { ball(GROUND_Y - 0.06f); obstacles += Obstacle(x + DOUBLE_SHOT_GAP, 0.06f, GROUND_Y - 0.06f, GROUND_Y, Kind.SHOT, vx = v) }
            BossShot.FAST_HIGH -> ball(GROUND_Y - 0.17f, speed = v * FAST_SHOT_FACTOR, fast = true)
        }
        updateShotMotion()
    }

    /** Welle/Hüpfen hängt nur von der x-Position ab – jeder Schuss einer Art verhält sich gleich. */
    private fun updateShotMotion() {
        for (o in obstacles) when (o.motion) {
            Motion.NONE -> Unit
            Motion.WAVE -> o.yOffset = -WAVE_AMPLITUDE * (0.5f + 0.5f * kotlin.math.sin(o.x * WAVE_K))
            Motion.BOUNCE -> o.yOffset = -BOUNCE_HEIGHT * abs(kotlin.math.sin(o.x * BOUNCE_K))
        }
    }

    // ---------- Hindernisse erzeugen ----------

    private fun emit(e: Event) {
        events += e
        while (events.size > 64) events.removeFirst() // falls niemand abholt (z. B. in Tests)
    }

    /** Pro Flug höchstens eine Höhle. */
    private var caveThisFlight = false

    /**
     * Musik-Uhr in Sekunden (Abspielposition der Musik, von der Oberfläche gesetzt). Ohne Musik zählt
     * [ownBeatClock] mit. Hindernisse werden so gesetzt, dass sie genau auf einem Achtel-Schlag beim Spieler
     * ankommen – die Sprünge fallen dadurch in den Takt.
     */
    var musicClock: Float? = null
        set(value) { field = if (waitingForMusicRestart) null else value }
    private var ownBeatClock = 0f
    /** Nach dem Start einer Runde: eigene Uhr (ab 0) benutzen, bis die Musik bestätigt von vorn läuft. */
    private var waitingForMusicRestart = false
    val beatClock: Float get() = musicClock ?: ownBeatClock

    /** Die Oberfläche hat die Musik nach [Event.RUN_START] neu gestartet – ab jetzt gilt ihre Position. */
    fun musicRestarted() { waitingForMusicRestart = false }
    /** Ankunftszeit (Musik-Uhr) des zuletzt gebauten Musters beim Spieler – für Tests. */
    internal var lastPatternArrival = 0f
        private set

    /** Verschiebt den nächsten Bauplatz nach hinten, bis das Muster genau auf einem Achtel-Schlag ankommt. */
    private fun alignToBeat() {
        val s = effectiveSpeed
        if (s <= 0f) return
        val arrival = beatClock + (nextSpawnX - (PLAYER_X + playerSize)) / s
        val snapped = kotlin.math.ceil(arrival / BEAT_GRID - 1e-4f) * BEAT_GRID
        nextSpawnX += (snapped - arrival) * s
        lastPatternArrival = snapped
    }

    /** Die zuletzt gebauten Muster – die dürfen nicht gleich wiederkommen. */
    internal val recentPatterns = ArrayDeque<Pattern>()

    private fun spawnPattern() {
        val pattern = if (wantsCave()) Pattern.CAVE else pickPattern()
        alignToBeat()
        onPatternForTest?.invoke(pattern)
        recentPatterns.addFirst(pattern)
        while (recentPatterns.size > NO_REPEAT_WINDOW) recentPatterns.removeLast()
        if (pattern == Pattern.CAVE) caveThisFlight = true
        patternsSinceSpecial = if (pattern.special) 0 else patternsSinceSpecial + 1
        if (pattern.special) lastSpecialGroup = specialGroup(pattern)
        val end = addPattern(pattern, nextSpawnX, difficulty)
        nextSpawnX = end + gapAfter(pattern, difficulty, random.nextFloat())
    }

    /** Höhle, sobald man fliegt (einmal pro Flug), solange genug Flugzeit übrig ist. */
    private fun wantsCave(): Boolean =
        boss == null && isFlying && !caveThisFlight && goodieTime > 5f

    private fun pickPattern(): Pattern {
        // kurz vor dem Boss keine Sonder-Ereignisse mehr
        val nearBoss = distance > BOSS_DISTANCE - 8f
        // Erst wenn der vorige Wechsel ausgelöst wurde – sonst würde er beim Freiräumen verloren gehen
        val pendingSpecial = obstacles.any { it.isTrigger && !it.used }
        val allowed = Pattern.entries.filter {
            it.minLevel <= level && !it.onlyWithFlight &&
                (!it.special || (patternsSinceSpecial >= MIN_PATTERNS_BETWEEN_SPECIALS && !nearBoss && !pendingSpecial))
        }
        // Kein Muster direkt nach sich selbst (auch nicht mit nur einem anderen dazwischen)
        val unlocked = allowed.filter { it !in recentPatterns }.ifEmpty { allowed }
        val specialsUnlocked = unlocked.filter { it.special }
        val weights = unlocked.map { p ->
            when {
                // Jede Art (links/rechts, Schwerkraft, Schacht) gleich oft; Wiederholung derselben Art selten
                p.special -> {
                    val group = specialGroup(p)
                    val groupSize = specialsUnlocked.count { specialGroup(it) == group }
                    SPECIAL_WEIGHT / groupSize * (if (group == lastSpecialGroup) 0.25f else 1f)
                }
                else -> difficultyWeight(p, level)
            }
        }
        var r = random.nextFloat() * weights.sum()
        for ((i, p) in unlocked.withIndex()) {
            r -= weights[i]
            if (r <= 0f) return p
        }
        return unlocked.last()
    }

    private fun specialGroup(p: Pattern) = p

    /**
     * Am Anfang kommen vor allem die einfachen Muster, am Ende vor allem die schweren: Gewicht ist am größten,
     * wenn die Schwierigkeit des Musters (Freischalt-Level) zum Fortschritt im Level passt.
     */
    internal fun difficultyWeight(p: Pattern, level: Int): Float {
        val progress = (level - 1f) / (MAX_LEVEL - 1f)
        val hardness = (p.minLevel - 1f) / (HARDEST_PATTERN_LEVEL - 1f)
        val d = hardness - progress
        return 0.25f + 1.5f * exp(-d * d / 0.06f)
    }

    /** Abstand bis zum nächsten Muster: schrumpft mit dem Level, wächst mit dem Tempo. */
    private fun gapAfter(p: Pattern, d: Float, roll: Float): Float {
        val s = effectiveSpeed
        // enger als früher (0,7/0,75): Hindernisse stehen näher beieinander
        val minGap = s * (GAP_BASE - GAP_DIFFICULTY * d + p.extraGap)
        val extra = s * roll * (GAP_RANDOM - 0.2f * d)
        return minGap + extra
    }

    /**
     * Setzt ein laufendes Wesen so, dass es genau dann beim Spieler ankommt, wann ein stehendes Hindernis an [x]
     * ankäme (passt so zum Takt und zu den Abständen). Gibt das rechte Ende dieses "stehenden" Platzes zurück.
     */
    private fun runnerAt(start: Float, towardPlayer: Boolean): Float {
        val vx = if (towardPlayer) RUNNER_SPEED else RUNNER_BACK_SPEED
        val s = effectiveSpeed
        // nie sichtbar auf dem Bildschirm auftauchen: notfalls etwas später ankommen
        val earliest = PLAYER_X + (viewWidth + 0.15f - PLAYER_X) * s / (s + vx)
        val x = max(start, earliest)
        val x0 = PLAYER_X + (x - PLAYER_X) * (s + vx) / s
        obstacles += Obstacle.runner(x0, vx)
        coinArc(x + RUNNER_WIDTH / 2, GROUND_Y - RUNNER_HEIGHT - 0.14f)
        return x + RUNNER_WIDTH
    }

    private fun coinRow(from: Float, to: Float, y: Float, n: Int) {
        for (i in 0 until n) coinList += Coin(from + (to - from) * (i + 0.5f) / n, y)
    }

    /** Münzbogen über einem Hindernis (folgt grob einer Sprungkurve). */
    private fun coinArc(centerX: Float, topY: Float, n: Int = 3) {
        for (i in 0 until n) {
            val f = (i - (n - 1) / 2f) / ((n - 1) / 2f) // -1..1
            coinList += Coin(centerX + f * 0.14f, topY + 0.05f * f * f)
        }
    }

    /** Baut ein Muster ab Position [x] und gibt dessen rechtes Ende zurück. */
    private fun addPattern(p: Pattern, x: Float, d: Float): Float {
        fun rnd(from: Float, to: Float) = from + random.nextFloat() * (to - from)
        fun block(bx: Float, w: Float, h: Float) { obstacles += Obstacle.block(bx, w, h) }
        return when (p) {
            Pattern.SINGLE -> {
                val w = rnd(0.05f, 0.10f + 0.05f * d)
                val h = rnd(0.05f, 0.12f + 0.06f * d)
                block(x, w, h)
                coinArc(x + w / 2, GROUND_Y - h - 0.15f)
                x + w
            }
            Pattern.DOUBLE -> {
                val h = rnd(0.06f, 0.10f + 0.04f * d)
                val gap = 0.22f - 0.04f * d
                block(x, 0.06f, h)
                block(x + gap, 0.06f, h + 0.04f)
                if (random.nextFloat() < bigCoinChance) coinList += Coin(x + gap / 2 + 0.03f, BIG_COIN_Y, value = BIG_COIN_VALUE)
                else coinList += Coin(x + gap / 2 + 0.03f, GROUND_Y - h - 0.22f)
                x + gap + 0.06f
            }
            Pattern.BAR -> {
                val w = rnd(0.25f, 0.5f + 0.3f * d)
                obstacles += Obstacle.bar(x, w)
                coinRow(x, x + w, GROUND_Y - PLAYER_SIZE * 0.6f, 2)
                x + w
            }
            Pattern.TALL -> {
                val w = rnd(0.06f, 0.09f)
                val h = rnd(0.27f, 0.31f) * TOWER_SCALE
                block(x, w, h)
                coinList += Coin(x + w / 2, GROUND_Y - h - 0.06f)
                if (random.nextFloat() < bigCoinChance) coinList += Coin(x + w / 2, BIG_COIN_Y, value = BIG_COIN_VALUE)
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
                block(x + gap, 0.07f, rnd(0.26f, 0.29f) * TOWER_SCALE)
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
            Pattern.GRAVITY -> {
                obstacles += Obstacle.gate(x, Kind.GRAVITY)
                x + 0.06f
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
            Pattern.PIT -> {
                val w = rnd(0.16f, 0.24f + 0.06f * d)
                obstacles += Obstacle.pit(x, w)
                coinArc(x + w / 2, GROUND_Y - 0.2f)
                x + w
            }
            Pattern.PIT_WIDE -> {
                val w = rnd(0.32f, 0.42f + 0.08f * d)
                obstacles += Obstacle.pit(x, w)
                coinArc(x + w / 2, GROUND_Y - 0.26f, n = 5)
                // seltene 10er-Münze hoch über dem Abgrund
                if (random.nextFloat() < bigCoinChance * 2) coinList += Coin(x + w / 2, BIG_COIN_Y, value = BIG_COIN_VALUE)
                x + w
            }
            Pattern.PIT_BLOCK -> {
                val w = rnd(0.18f, 0.26f)
                obstacles += Obstacle.pit(x, w)
                val gap = rnd(0.32f, 0.4f)
                block(x + w + gap, 0.06f, rnd(0.06f, 0.1f))
                coinArc(x + w / 2, GROUND_Y - 0.2f)
                x + w + gap + 0.06f
            }
            Pattern.RUNNER -> runnerAt(x, true)
            Pattern.RUNNER_BACK -> runnerAt(x, false)
            Pattern.RUNNER_BLOCK -> {
                block(x, 0.06f, rnd(0.06f, 0.09f))
                runnerAt(x + 0.06f + rnd(0.45f, 0.55f), true)
            }
            Pattern.RUNNER_PAIR -> {
                val end = runnerAt(x, true)
                runnerAt(end + rnd(0.45f, 0.55f), true)
            }
            Pattern.RUNNER_PIT -> {
                val w = rnd(0.18f, 0.24f)
                obstacles += Obstacle.pit(x, w)
                coinArc(x + w / 2, GROUND_Y - 0.2f)
                runnerAt(x + w + rnd(0.5f, 0.6f), true)
            }
            Pattern.LONG_HANGING -> {
                val w = rnd(0.5f, 0.75f)
                obstacles += Obstacle.hanging(x, w, rnd(0.14f, 0.18f))
                coinRow(x, x + w, GROUND_Y - PLAYER_SIZE * 0.6f, 4)
                x + w
            }
            Pattern.HANGING_PAIR -> {
                val gap = rnd(0.3f, 0.4f)
                obstacles += Obstacle.hanging(x, 0.14f, rnd(0.14f, 0.18f))
                obstacles += Obstacle.hanging(x + 0.14f + gap, 0.14f, rnd(0.14f, 0.18f))
                coinRow(x, x + 0.28f + gap, GROUND_Y - PLAYER_SIZE * 0.6f, 3)
                x + 0.28f + gap
            }
            Pattern.MID_BLOCK -> {
                val w = rnd(0.07f, 0.1f)
                val h = rnd(0.16f, 0.19f)
                block(x, w, h)
                coinList += Coin(x + w / 2, GROUND_Y - h - 0.07f)
                x + w
            }
            Pattern.BLOCK_TRIO -> {
                val gap = rnd(0.36f, 0.42f) * max(1f, effectiveSpeed / 1.6f)
                for (k in 0..2) block(x + k * gap, 0.06f, rnd(0.07f, 0.1f))
                coinRow(x, x + 2 * gap + 0.06f, GROUND_Y - 0.22f, 3)
                x + 2 * gap + 0.06f
            }
            Pattern.PIT_DOUBLE -> {
                val w1 = rnd(0.17f, 0.21f)
                val land = rnd(0.28f, 0.34f)
                val w2 = rnd(0.17f, 0.21f)
                obstacles += Obstacle.pit(x, w1)
                obstacles += Obstacle.pit(x + w1 + land, w2)
                coinArc(x + w1 / 2, GROUND_Y - 0.2f)
                coinArc(x + w1 + land + w2 / 2, GROUND_Y - 0.2f)
                x + w1 + land + w2
            }
            Pattern.PLATFORM_HIGH -> {
                val w = rnd(0.4f, 0.5f)
                val h = rnd(0.24f, 0.27f)
                obstacles += Obstacle.platform(x, w, h)
                coinRow(x, x + w, GROUND_Y - h - 0.04f, 3)
                x + w
            }
            Pattern.STAIRS_PIT -> {
                val step = 0.2f
                block(x, 0.06f, 0.06f)
                block(x + step, 0.06f, 0.11f)
                val pitX = x + step + 0.06f + rnd(0.4f, 0.48f)
                val w = rnd(0.18f, 0.22f)
                obstacles += Obstacle.pit(pitX, w)
                coinArc(pitX + w / 2, GROUND_Y - 0.2f)
                pitX + w
            }
            Pattern.BLOCK_PIT_BLOCK -> {
                block(x, 0.06f, rnd(0.06f, 0.08f))
                val pitX = x + 0.06f + rnd(0.36f, 0.42f)
                val w = rnd(0.18f, 0.22f)
                obstacles += Obstacle.pit(pitX, w)
                val bx = pitX + w + rnd(0.36f, 0.42f)
                block(bx, 0.06f, rnd(0.06f, 0.08f))
                coinArc(pitX + w / 2, GROUND_Y - 0.2f)
                bx + 0.06f
            }
            Pattern.CAVE -> {
                // Versteckte Höhle ÜBER dem Bildschirm: Eingang (Lücke) – Höhlenboden – Ausgang (Lücke).
                // Münzspur zeigt den Weg nach oben, drinnen schwingt eine Welle aus 10er-Münzen.
                val w = rnd(2.6f, 3.0f)
                obstacles += Obstacle.caveZone(x, w)
                obstacles += Obstacle.caveFloor(x + CAVE_GAP, w - 2 * CAVE_GAP)
                for (k in 0 until 5) coinList += Coin(x + 0.08f + k * 0.1f, 0.35f - k * 0.13f)
                val inner0 = x + CAVE_GAP + 0.1f
                val inner1 = x + w - CAVE_GAP - 0.1f
                for (k in 0 until CAVE_BIG_COINS) {
                    val f = k / (CAVE_BIG_COINS - 1f)
                    val y = (CAVE_ROOF + CAVE_FLOOR_TOP) / 2 + kotlin.math.sin(f * 2f * PI.toFloat()) * (CAVE_FLOOR_TOP - CAVE_ROOF) * 0.2f
                    coinList += Coin(inner0 + (inner1 - inner0) * f, y, value = BIG_COIN_VALUE)
                }
                x + w
            }
            Pattern.TRIPLE_SMALL -> {
                val gap = rnd(0.34f, 0.42f) * max(1f, effectiveSpeed / 1.6f)
                for (k in 0..2) block(x + k * gap, 0.05f, rnd(0.04f, 0.06f + 0.02f * d))
                coinRow(x, x + 2 * gap + 0.05f, GROUND_Y - 0.17f, 3)
                x + 2 * gap + 0.05f
            }
            Pattern.BLOCK_PLATFORM -> {
                val h = rnd(0.05f, 0.08f)
                block(x, 0.06f, h)
                val gap = rnd(0.35f, 0.45f)
                val w = rnd(0.4f, 0.55f)
                val ph = rnd(0.12f, 0.16f)
                obstacles += Obstacle.platform(x + 0.06f + gap, w, ph)
                coinRow(x + 0.06f + gap, x + 0.06f + gap + w, GROUND_Y - ph - 0.04f, 3)
                x + 0.06f + gap + w
            }
            Pattern.STAIRS_DOWN -> {
                val step = 0.2f - 0.03f * d
                block(x, 0.06f, 0.16f)
                block(x + step, 0.06f, 0.11f)
                block(x + 2 * step, 0.06f, 0.06f)
                coinList += Coin(x + 0.03f, GROUND_Y - 0.33f)
                x + 2 * step + 0.06f
            }
            Pattern.ZIGZAG -> {
                val gap = rnd(0.38f, 0.46f)
                block(x, 0.06f, rnd(0.06f, 0.09f))
                obstacles += Obstacle.hanging(x + gap, 0.16f, rnd(0.14f, 0.18f))
                coinList += Coin(x + gap + 0.08f, GROUND_Y - PLAYER_SIZE * 0.6f)
                block(x + 2 * gap + 0.1f, 0.06f, rnd(0.06f, 0.09f))
                x + 2 * gap + 0.16f
            }
            Pattern.PLATFORM_GAP -> {
                val h = rnd(0.12f, 0.15f)
                val w1 = rnd(0.3f, 0.4f)
                val pitW = rnd(0.22f, 0.3f)
                val w2 = rnd(0.3f, 0.4f)
                obstacles += Obstacle.platform(x, w1, h)
                obstacles += Obstacle.pit(x + w1, pitW)
                obstacles += Obstacle.platform(x + w1 + pitW, w2, h)
                coinArc(x + w1 + pitW / 2, GROUND_Y - h - 0.2f)
                x + w1 + pitW + w2
            }
            Pattern.PIT_PLATFORM -> {
                val pit1 = rnd(0.2f, 0.26f)
                val stone = rnd(0.12f, 0.16f)
                val pit2 = rnd(0.2f, 0.26f)
                obstacles += Obstacle.pit(x, pit1 + stone + pit2)
                obstacles += Obstacle.platform(x + pit1, stone, 0.08f)
                coinList += Coin(x + pit1 + stone / 2, GROUND_Y - 0.08f - 0.06f)
                x + pit1 + stone + pit2
            }
            Pattern.BAR_DOUBLE -> {
                val w1 = rnd(0.25f, 0.35f)
                val gap = rnd(0.3f, 0.4f)
                val w2 = rnd(0.25f, 0.35f)
                obstacles += Obstacle.bar(x, w1)
                obstacles += Obstacle.bar(x + w1 + gap, w2)
                coinRow(x, x + w1 + gap + w2, GROUND_Y - PLAYER_SIZE * 0.6f, 4)
                x + w1 + gap + w2
            }
            Pattern.TOWER_PIT -> {
                val w = rnd(0.06f, 0.08f)
                block(x, w, rnd(0.24f, 0.27f) * TOWER_SCALE / 0.9f)
                val gap = rnd(0.5f, 0.6f)
                val pitW = rnd(0.18f, 0.24f)
                obstacles += Obstacle.pit(x + w + gap, pitW)
                coinList += Coin(x + w / 2, GROUND_Y - 0.33f)
                x + w + gap + pitW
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

    // ---------- Partikel ----------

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
            p.x += (p.vx - if (phase == Phase.PLAYING) effectiveSpeed * 0.3f else 0f) * dt
            p.y += p.vy * dt
        }
    }

    // ---------- Testhilfen ----------

    internal fun placeObstacleForTest(o: Obstacle) {
        obstacles.clear(); coinList.clear(); obstacles += o; nextSpawnX = 1000f
    }

    /** Wie [placeObstacleForTest], aber ohne vorher aufzuräumen. */
    internal fun addObstacleForTest(o: Obstacle) { obstacles += o }

    /** Legt Muster mit dem kleinstmöglichen Abstand hintereinander (schlimmster Fall). */
    internal fun placePatternsForTest(
        patterns: List<Pattern>,
        atLevel: Int,
        startX: Float = PLAYER_X + 0.8f,
    ) {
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

    /**
     * Startet den Bosskampf in Welt [inWorld] mit [hp] Lebenspunkten und legt zwei Schüsse so, wie sie im Spiel
     * im Abstand von einer Sekunde ankommen: der erste ist schon eine Sekunde unterwegs, der zweite kommt gerade heraus.
     */
    internal fun placeBossShotsForTest(first: BossShot, second: BossShot?, hp: Int, inWorld: Int) {
        obstacles.clear(); coinList.clear()
        world = inWorld
        setDistanceForTest(BOSS_DISTANCE)
        val b = Boss(bossMaxHp(inWorld)).also { it.intro = 1f; it.hp = hp; it.attackTimer = 1e9f }
        boss = b
        speed = BOSS_SPEED
        addBossShot(first, bossMuzzleX, b)
        if (second != null) {
            // ersten Schuss um eine Sekunde Flugzeit nach vorne schieben
            val v1 = obstacles.first().vx
            obstacles.forEach { it.x -= BOSS_SHOT_INTERVAL * (BOSS_SPEED + v1) }
            addBossShot(second, bossMuzzleX, b)
        }
        nextSpawnX = 1000f
    }

    internal fun setWorldForTest(w: Int) { world = w }

    internal fun startBossForTest() {
        setDistanceForTest(BOSS_DISTANCE - 0.01f)
        obstacles.clear(); coinList.clear()
        nextSpawnX = 1000f
    }

    internal var onPatternForTest: ((Pattern) -> Unit)? = null

    internal fun giveGoodieForTest(g: Goodie) { goodieReady = g }

    internal fun setExtrasForTest(extras: Set<Extra>) = applyExtras(extras)

    internal fun setDistanceForTest(d: Float) {
        distance = d
        maxDistance = max(maxDistance, d)
        checkpointDistance = floor(d / CHECKPOINT_DISTANCE) * CHECKPOINT_DISTANCE
    }

    internal class Snapshot(
        val playerY: Float, val playerVy: Float, val jumpsUsed: Int, val speed: Float,
        val distance: Float, val obstacles: List<Obstacle>, val phase: Phase, val lives: Int,
        val mirrored: Boolean, val cameraOffset: Float, val nextSpawnX: Float,
        val gravityFlipped: Boolean,
    )

    internal fun snapshot() = Snapshot(
        playerY, playerVy, jumpsUsed, speed, distance, obstacles.map { it.copy() }, phase, lives,
        mirrored, cameraOffset, nextSpawnX, gravityFlipped,
    )

    internal fun restore(s: Snapshot) {
        playerY = s.playerY; playerVy = s.playerVy; jumpsUsed = s.jumpsUsed; speed = s.speed
        distance = s.distance; phase = s.phase; lives = s.lives
        mirrored = s.mirrored; cameraOffset = s.cameraOffset; nextSpawnX = s.nextSpawnX
        gravityFlipped = s.gravityFlipped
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
        /** Spiegelachse für die Schwerkraft-Umkehr: y → FLIP_SUM − y (Boden 0,8 ↔ Decke 0,2). */
        const val FLIP_SUM = 1.0f
        /** Wie tief man in einen blauen Pfeiler "einsinken" darf und trotzdem darauf landet. */
        const val LAND_TOLERANCE = 0.025f
        const val COIN_RADIUS = 0.018f
        const val COIN_POINTS = 25

        /** Höhe der orangen Türme (0,9 = 10 % niedriger als ursprünglich). */
        const val TOWER_SCALE = 0.9f
        /** Laufende Wesen: Größe und Eigengeschwindigkeit (entgegen bzw. mitlaufend). */
        const val RUNNER_WIDTH = 0.11f
        const val RUNNER_HEIGHT = 0.1f
        const val RUNNER_SPEED = 0.3f
        const val RUNNER_BACK_SPEED = -0.2f
        /** So weit hinter dem rechten Rand werden Muster gebaut (mitlaufende Wesen tauchen sonst plötzlich auf). */
        const val SPAWN_MARGIN = 1.0f
        /** Höchstes Freischalt-Level eines Musters (= schwierigste Muster). */
        const val HARDEST_PATTERN_LEVEL = 9

        const val GRAVITY = 4.2f
        const val JUMP_VELOCITY = 1.45f
        const val DOUBLE_JUMP_VELOCITY = 1.2f
        const val MAX_JUMPS = 2
        const val RESTART_DELAY = 1.0f

        const val START_SPEED = 1.0f
        const val MAX_SPEED = 2.0f
        const val ACCELERATION = 0.02f

        const val MAX_LEVEL = 10
        const val LEVEL_DISTANCE = 22f // ≈ 220 Punkte pro Level
        const val CHECKPOINT_DISTANCE = 11f // 2 Speicherpunkte pro Level
        const val FLASH_TIME = 1.2f

        const val START_LIVES = 5
        const val MAX_LIVES = 9
        const val COINS_PER_LIFE = 10


        /** Takt der Spielmusik (112 BPM) – Hindernisse kommen auf Achtel-Schlägen an. */
        const val MUSIC_BPM = 112f
        const val BEAT = 60f / MUSIC_BPM
        const val BEAT_GRID = BEAT / 2f

        /** So viele zuletzt gebaute Muster sind für die nächste Auswahl gesperrt. */
        const val NO_REPEAT_WINDOW = 2

        // Abstand zwischen Hindernis-Mustern (in Sekunden Laufzeit)
        const val GAP_BASE = 0.52f
        const val GAP_DIFFICULTY = 0.2f
        const val GAP_RANDOM = 0.45f

        // Richtungswechsel: mindestens so viele normale Muster dazwischen, Gewicht bei der Zufallsauswahl
        const val MIN_PATTERNS_BETWEEN_SPECIALS = 2
        const val SPECIAL_WEIGHT = 11f

        // Abgrund, Mehrfach-Münzen, Höhle
        /** So tief darf man in den Abgrund sinken, bevor es ein Leben kostet. */
        const val PIT_FALL_MARGIN = 0.05f
        const val PIT_DEPTH = 2f
        const val BIG_COIN_VALUE = 10
        const val BIG_COIN_RADIUS = 0.03f
        /** Höhe der 10er-Münzen: nur mit vollem Doppelsprung im höchsten Punkt erreichbar. */
        const val BIG_COIN_Y = 0.36f
        const val BIG_COIN_CHANCE = 0.12f
        /**
         * Höhle über dem Bildschirm (y < 0 liegt oberhalb des sichtbaren Bereichs): Decke, Innenraum, Felsboden.
         * Der Felsboden ragt unten gerade so in den Bildschirm – dort sieht man den Eingang.
         */
        const val CAVE_ROOF = -0.82f
        const val CAVE_FLOOR_TOP = -0.08f
        const val CAVE_FLOOR_BOTTOM = 0.05f
        /** Breite von Eingang und Ausgang. */
        const val CAVE_GAP = 0.6f
        const val CAVE_BIG_COINS = 16
        /** Sinkgeschwindigkeit, wenn man aus der Höhle herausfliegt. */
        const val CAVE_EXIT_SINK = 1.4f
        /** Kamerahöhe in der Höhle: zeigt die ganze Kammer. */
        const val CAVE_CAMERA = CAVE_ROOF - 0.1f

        // Shop-Extras
        const val TURBO_FACTOR = 1.15f
        const val SMALL_SCALE = 0.7f
        const val EXTRA_LIVES_BONUS = 2
        const val START_SHIELD_TIME = 8f
        const val TRAIL_LENGTH = 32

        // Welten und Goodies
        const val WORLD_COUNT = 20
        const val COINS_PER_GOODIE = 20
        const val GOODIE_DURATION = 10f
        const val FLY_SPEED = 1.6f
        const val FLY_CEILING = 0.03f
        const val MAGNET_RANGE = 1.0f
        const val MAGNET_PULL = 2.6f

        // Endboss
        const val BOSS_DISTANCE = MAX_LEVEL * LEVEL_DISTANCE // nach Level 10
        /** Lebenspunkte des ersten Bosses; spätere Bosse halten mehr aus. */
        const val BOSS_HP = 8
        const val BOSS_SPEED = 1.5f
        const val BOSS_SHOT_SPEED = 0.6f
        /** Abstand der beiden Kugeln beim Doppelschuss. */
        const val DOUBLE_SHOT_GAP = 0.22f
        const val BOSS_BONUS = 2000
        /** Genau eine Sekunde zwischen zwei Schüssen. */
        const val BOSS_SHOT_INTERVAL = 1.0f
        const val FAST_SHOT_FACTOR = 1.6f
        const val WAVE_AMPLITUDE = 0.2f
        const val WAVE_K = 7.8f
        const val BOUNCE_HEIGHT = 0.2f
        const val BOUNCE_K = 6f

        /** Boss-Schwierigkeit steigt mit jeder Welt: mehr Lebenspunkte … */
        fun bossMaxHp(world: Int) = BOSS_HP + world * 7 / (WORLD_COUNT - 1)
        /** … schnellere Schüsse (auch je angeschlagener der Boss ist) … */
        fun bossShotSpeed(world: Int, b: Boss) = BOSS_SHOT_SPEED + 0.6f * world / (WORLD_COUNT - 1) + 0.05f * (b.maxHp - b.hp)
        /** … und seltener die grüne Kugel. */
        fun orbEvery(world: Int) = if (world < WORLD_COUNT / 2) 3 else 4

        fun levelMaxSpeed(level: Int): Float = min(MAX_SPEED, START_SPEED + 0.11f * (level - 1))

        private const val MAX_PARTICLES = 300
    }
}
