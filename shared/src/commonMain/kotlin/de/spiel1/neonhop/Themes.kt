package de.spiel1.neonhop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import de.spiel1.neonhop.GameWorld.Companion.GROUND_Y
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Aussehen der fünf Welten. Spielerisch sind alle gleich – nur Hintergrund, Boden, Farbe der normalen Blöcke
 * und der Endgegner unterscheiden sich. Die Signalfarben (orange Türme, blaue Plattformen, cyan Hängendes,
 * lila Wände, gelbe Portale, rote/grüne Boss-Kugeln) bleiben überall gleich, damit man sich nicht umgewöhnen muss.
 */
enum class WorldTheme(
    val title: String,
    val bossName: String,
    /** Farbe normaler Blöcke. */
    val block: Color,
    /** Akzentfarbe für Bodenlinie, Level-Anzeige und Titel. */
    val accent: Color,
    /** Grundfarbe des Hintergrunds (oben → Horizont). */
    val skyTop: Color,
    val skyBottom: Color,
    val ground: Color,
) {
    NEON(
        "Neon-Stadt", "der Wächter",
        block = Color(0xFFFF2BD6), accent = Color(0xFF29F0FF),
        skyTop = Color(0xFF07021A), skyBottom = Color(0xFF3A0A4A), ground = Color(0xFF12002A),
    ),
    JUNGLE(
        "Urwald", "die Würgeblume",
        block = Color(0xFFB8FF3A), accent = Color(0xFF3AFFB0),
        skyTop = Color(0xFF01120A), skyBottom = Color(0xFF0B3A24), ground = Color(0xFF021A0D),
    ),
    ICE(
        "Antarktis", "der Frostkristall",
        block = Color(0xFFB9D9FF), accent = Color(0xFF8CF5FF),
        skyTop = Color(0xFF020818), skyBottom = Color(0xFF123A6A), ground = Color(0xFF0A2142),
    ),
    MOON(
        "Mond", "das Mutterschiff",
        block = Color(0xFFD6C9FF), accent = Color(0xFFC08CFF),
        skyTop = Color(0xFF000004), skyBottom = Color(0xFF14102A), ground = Color(0xFF1C1A2E),
    ),
    CANDY(
        "Candyland", "der Zuckerkönig",
        block = Color(0xFFFF6FD0), accent = Color(0xFFFFB3F0),
        skyTop = Color(0xFF2A0630), skyBottom = Color(0xFF8A2A7A), ground = Color(0xFF3A0838),
    ),
    // Eigene Welten im Stil bekannter Spiele-Genres (keine fremden Figuren, Namen oder Grafiken)
    BLOCKS(
        "Klotzland", "der Klotz-Golem",
        block = Color(0xFF4CFFB0), accent = Color(0xFF7CFF6A),
        skyTop = Color(0xFF061633), skyBottom = Color(0xFF1C5A7A), ground = Color(0xFF2A1A0E),
    ),
    STORM(
        "Sturm-Insel", "das Sturmauge",
        block = Color(0xFFFF5C8A), accent = Color(0xFFFFB04A),
        skyTop = Color(0xFF1A0A2E), skyBottom = Color(0xFFB8486A), ground = Color(0xFF2A1430),
    ),
    ARENA(
        "Kronen-Arena", "der Turmriese",
        block = Color(0xFF9DB4FF), accent = Color(0xFFFFD84A),
        skyTop = Color(0xFF0A1030), skyBottom = Color(0xFF2E3A7A), ground = Color(0xFF1E1A2A),
    ),
    BLOCKFALL(
        "Blocksturz", "der Block-Turm",
        block = Color(0xFFFF4CC8), accent = Color(0xFF29F0FF),
        skyTop = Color(0xFF05061A), skyBottom = Color(0xFF15183A), ground = Color(0xFF1A1A3A),
    ),
    METRO(
        "Palmenstadt", "der Kampfhubschrauber",
        block = Color(0xFFFF5CAA), accent = Color(0xFF29F0FF),
        skyTop = Color(0xFF2A0A4A), skyBottom = Color(0xFFFF7A5A), ground = Color(0xFF14101E),
    ),
    KART(
        "Kartrennbahn", "das Turbo-Kart",
        block = Color(0xFF4CFF8B), accent = Color.White,
        skyTop = Color(0xFF0A2A5A), skyBottom = Color(0xFF3A8ACA), ground = Color(0xFF2A2A30),
    ),
    POND(
        "Ententeich", "die Riesen-Gummiente",
        block = Color(0xFF5CE1E6), accent = Color(0xFFFFD84A),
        skyTop = Color(0xFF061A2A), skyBottom = Color(0xFF1E5A6A), ground = Color(0xFF5A3A1E),
    ),
    VILLAGE(
        "Dorfsportplatz", "der Flutlicht-Roboter",
        block = Color(0xFFE8E8F0), accent = Color(0xFF4CFF6A),
        skyTop = Color(0xFF040812), skyBottom = Color(0xFF14243A), ground = Color(0xFF1E5A2A),
    ),
    STADIUM(
        "Meisterstadion", "der Meister-Pokal",
        block = Color(0xFFFF3B4A), accent = Color.White,
        skyTop = Color(0xFF0A0408), skyBottom = Color(0xFF2A0A14), ground = Color(0xFF175A26),
    ),
    BRAINROT(
        "Brainrot-Chaos", "der Brainrot-König",
        block = Color(0xFFB6FF3A), accent = Color(0xFFFF4CC8),
        skyTop = Color(0xFF1A0A2A), skyBottom = Color(0xFF3A1A5A), ground = Color(0xFF1A0A2A),
    ),
    LAVA(
        "Lavaland", "der Magma-Golem",
        block = Color(0xFFFFB04A), accent = Color(0xFFFF5A1A),
        skyTop = Color(0xFF0A0202), skyBottom = Color(0xFF5A140A), ground = Color(0xFF1A0806),
    ),
    CHINA(
        "Drachental", "der Glücksdrache",
        block = Color(0xFFFF4C4C), accent = Color(0xFFFFD84A),
        skyTop = Color(0xFF0E1428), skyBottom = Color(0xFF4A3A5A), ground = Color(0xFF3A2A1E),
    ),
    TOILET(
        "Klo-Palast", "der Klopapier-Riese",
        block = Color(0xFF8CE8FF), accent = Color.White,
        skyTop = Color(0xFF0E2A3A), skyBottom = Color(0xFF2A5A6A), ground = Color(0xFF2A2A3A),
    ),
    SLEEP(
        "Traumland", "der Wecker",
        block = Color(0xFFC8B4FF), accent = Color(0xFFFFF0A0),
        skyTop = Color(0xFF070420), skyBottom = Color(0xFF2A1A5A), ground = Color(0xFF3A2A6A),
    ),
    CHRISTMAS(
        "Weihnachtsdorf", "der Riesen-Schneemann",
        block = Color(0xFFFF3B4A), accent = Color(0xFF7CFF6A),
        skyTop = Color(0xFF040A20), skyBottom = Color(0xFF1A2A5A), ground = Color(0xFFF0F6FF),
    );

    companion object {
        fun of(world: Int): WorldTheme = entries[world.coerceIn(0, entries.size - 1)]
    }
}

private val Gold = Color(0xFFFFD84A)
private val Magenta = Color(0xFFFF2BD6)
private val BossRed = Color(0xFFFF2A4A)

private fun posMod(v: Float, m: Float) = ((v % m) + m) % m

// =====================================================================
// Hintergründe
// =====================================================================

/** Landschaft der Welt [theme] (Himmel, Kulisse, Boden). [scroll] = Kameraposition. */
fun DrawScope.drawThemeLandscape(
    theme: WorldTheme, stars: List<Triple<Float, Float, Float>>, u: Float, t: Float, scroll: Float, alpha: Float,
) {
    drawRect(Brush.verticalGradient(listOf(theme.skyTop, theme.skyBottom), endY = GROUND_Y * u), alpha = alpha)
    when (theme) {
        WorldTheme.NEON -> neonSky(stars, u, t, scroll, alpha)
        WorldTheme.JUNGLE -> jungleSky(stars, u, t, scroll, alpha)
        WorldTheme.ICE -> iceSky(stars, u, t, scroll, alpha)
        WorldTheme.MOON -> moonSky(stars, u, t, scroll, alpha)
        WorldTheme.CANDY -> candySky(stars, u, t, scroll, alpha)
        WorldTheme.BLOCKS -> blockSky(u, t, scroll, alpha)
        WorldTheme.STORM -> stormSky(stars, u, t, scroll, alpha)
        WorldTheme.ARENA -> arenaSky(stars, u, t, scroll, alpha)
        WorldTheme.BLOCKFALL -> blockfallSky(u, t, scroll, alpha)
        WorldTheme.METRO -> metroSky(u, t, scroll, alpha)
        WorldTheme.KART -> kartSky(u, t, scroll, alpha)
        WorldTheme.POND -> pondSky(u, t, scroll, alpha)
        WorldTheme.VILLAGE -> villageSky(stars, u, t, scroll, alpha)
        WorldTheme.STADIUM -> stadiumSky(stars, u, t, scroll, alpha)
        WorldTheme.BRAINROT -> brainrotSky(u, t, scroll, alpha)
        WorldTheme.LAVA -> lavaSky(u, t, scroll, alpha)
        WorldTheme.CHINA -> chinaSky(u, t, scroll, alpha)
        WorldTheme.TOILET -> toiletSky(u, t, scroll, alpha)
        WorldTheme.SLEEP -> sleepSky(stars, u, t, scroll, alpha)
        WorldTheme.CHRISTMAS -> christmasSky(stars, u, t, scroll, alpha)
    }
    // Boden
    val groundTop = GROUND_Y * u
    drawRect(theme.ground, Offset(0f, groundTop), Size(size.width, size.height - groundTop), alpha = alpha)
    when (theme) {
        WorldTheme.NEON -> perspectiveGrid(Magenta, u, scroll, alpha)
        WorldTheme.JUNGLE -> jungleGround(u, t, scroll, alpha)
        WorldTheme.ICE -> perspectiveGrid(Color(0xFF8CF5FF), u, scroll, alpha * 0.8f)
        WorldTheme.MOON -> moonGround(u, scroll, alpha)
        WorldTheme.CANDY -> candyGround(u, scroll, alpha)
        WorldTheme.BLOCKS -> blockGround(u, scroll, alpha)
        WorldTheme.STORM -> stormGround(u, t, scroll, alpha)
        WorldTheme.ARENA -> arenaGround(u, scroll, alpha)
        WorldTheme.BLOCKFALL -> blockfallGround(u, scroll, alpha)
        WorldTheme.METRO -> metroGround(u, t, scroll, alpha)
        WorldTheme.KART -> kartGround(u, scroll, alpha)
        WorldTheme.POND -> pondGround(u, scroll, alpha)
        WorldTheme.VILLAGE -> villageGround(u, scroll, alpha)
        WorldTheme.STADIUM -> stadiumGround(u, scroll, alpha)
        WorldTheme.BRAINROT -> brainrotGround(u, t, scroll, alpha)
        WorldTheme.LAVA -> lavaGround(u, t, scroll, alpha)
        WorldTheme.CHINA -> chinaGround(u, scroll, alpha)
        WorldTheme.TOILET -> toiletGround(u, scroll, alpha)
        WorldTheme.SLEEP -> sleepGround(u, scroll, alpha)
        WorldTheme.CHRISTMAS -> christmasGround(u, scroll, alpha)
    }
}

private fun DrawScope.twinklingStars(stars: List<Triple<Float, Float, Float>>, u: Float, t: Float, scroll: Float, alpha: Float, color: Color = Color.White, maxY: Float = 0.7f) {
    for ((sx, sy, depth) in stars) {
        val x = posMod(sx * size.width - scroll * u * (0.05f + depth * 0.1f), size.width)
        val tw = 0.5f + 0.5f * sin(t * (1f + depth * 3f) + sx * 40f)
        drawCircle(color.copy(alpha = (0.25f + 0.5f * tw * depth) * alpha), 1f + depth * 2.5f, Offset(x, sy / 0.7f * maxY * u))
    }
}

private fun DrawScope.perspectiveGrid(color: Color, u: Float, scroll: Float, alpha: Float) {
    val groundTop = GROUND_Y * u
    val horizonX = size.width / 2
    val spacing = 0.12f * u
    var gx = -posMod(scroll * u, spacing) - size.width
    while (gx < size.width * 2) {
        drawLine(color.copy(alpha = 0.35f * alpha), Offset(gx, groundTop), Offset(horizonX + (gx - horizonX) * 2.2f, size.height), strokeWidth = 2f)
        gx += spacing
    }
    for (row in 0 until 6) {
        val p = (row + posMod(scroll * 4f, 1f)) / 6f
        val y = groundTop + (size.height - groundTop) * p * p
        drawLine(color.copy(alpha = (0.15f + 0.4f * p) * alpha), Offset(0f, y), Offset(size.width, y), strokeWidth = 2f)
    }
}

// ---- Neon-Stadt: Sterne, Synthwave-Sonne ----
private fun DrawScope.neonSky(stars: List<Triple<Float, Float, Float>>, u: Float, t: Float, scroll: Float, alpha: Float) {
    twinklingStars(stars, u, t, scroll, alpha)
    val sun = Offset(size.width * 0.72f, GROUND_Y * u - 0.02f * u)
    drawCircle(Brush.radialGradient(listOf(Magenta.copy(alpha = 0.55f * alpha), Color.Transparent), sun, 0.45f * u), 0.45f * u, sun)
    drawCircle(Brush.verticalGradient(listOf(Gold, Magenta), startY = sun.y - 0.2f * u, endY = sun.y), 0.2f * u, sun, alpha = alpha)
}

// ---- Urwald: Glühwürmchen, Blätter-Silhouetten, Lianen ----
private fun DrawScope.jungleSky(stars: List<Triple<Float, Float, Float>>, u: Float, t: Float, scroll: Float, alpha: Float) {
    // großer, grünlicher Mond
    val moon = Offset(size.width * 0.7f, 0.25f * u)
    drawCircle(Brush.radialGradient(listOf(Color(0xFF7CFFB0).copy(alpha = 0.35f * alpha), Color.Transparent), moon, 0.35f * u), 0.35f * u, moon)
    drawCircle(Color(0xFFD6FFE0).copy(alpha = 0.85f * alpha), 0.09f * u, moon)
    // zwei Ebenen Palmen/Farne (Parallaxe)
    for (layer in 0..1) {
        val speed = if (layer == 0) 0.15f else 0.35f
        val spacing = (if (layer == 0) 0.55f else 0.8f) * u
        val color = if (layer == 0) Color(0xFF0E4A2A) else Color(0xFF07301A)
        val glow = Color(0xFF3AFFB0).copy(alpha = (if (layer == 0) 0.25f else 0.45f) * alpha)
        var x = -posMod(scroll * u * speed, spacing) - spacing
        var i = 0
        while (x < size.width + spacing) {
            val h = (0.35f + 0.15f * ((i * 37 % 5) / 4f)) * u * (if (layer == 0) 0.8f else 1f)
            palm(Offset(x, GROUND_Y * u), h, color.copy(alpha = alpha), glow)
            x += spacing; i++
        }
    }
    // Lianen von oben
    for (k in 0 until 7) {
        val x = posMod(k * 0.37f * u - scroll * u * 0.5f, size.width + 0.4f * u) - 0.2f * u
        val len = (0.12f + 0.1f * ((k * 53 % 7) / 6f)) * u
        val sway = sin(t * 1.3f + k) * 0.015f * u
        drawLine(Color(0xFF3AFFB0).copy(alpha = 0.5f * alpha), Offset(x, 0f), Offset(x + sway, len), strokeWidth = 3f)
        drawCircle(Color(0xFFB8FF3A).copy(alpha = 0.7f * alpha), 0.008f * u, Offset(x + sway, len))
    }
    // Glühwürmchen statt Sterne
    for ((sx, sy, depth) in stars) {
        val x = posMod(sx * size.width - scroll * u * 0.2f * depth + sin(t * 0.7f + sx * 20f) * 0.03f * u, size.width)
        val y = (0.2f + sy * 0.75f) * u + cos(t * 0.9f + sy * 30f) * 0.02f * u
        val tw = (0.5f + 0.5f * sin(t * (2f + depth * 3f) + sx * 50f)).let { it * it }
        drawCircle(Color(0xFFE9FF6A).copy(alpha = 0.15f * tw * alpha), 0.012f * u, Offset(x, y))
        drawCircle(Color(0xFFE9FF6A).copy(alpha = 0.8f * tw * alpha), 2f + depth * 1.5f, Offset(x, y))
    }
}

private fun DrawScope.palm(foot: Offset, h: Float, color: Color, glow: Color) {
    val top = foot - Offset(-h * 0.08f, h)
    val trunk = Path().apply {
        moveTo(foot.x - h * 0.03f, foot.y); quadraticTo(foot.x + h * 0.1f, foot.y - h * 0.5f, top.x, top.y)
        lineTo(top.x + h * 0.025f, top.y); quadraticTo(foot.x + h * 0.14f, foot.y - h * 0.5f, foot.x + h * 0.03f, foot.y); close()
    }
    drawPath(trunk, color)
    for (k in 0 until 6) {
        val a = (-160f + k * 28f) * (PI / 180f).toFloat()
        val tip = top + Offset(cos(a) * h * 0.45f, sin(a) * h * 0.3f + h * 0.12f)
        val mid = top + Offset(cos(a) * h * 0.25f, sin(a) * h * 0.25f - h * 0.05f)
        val leaf = Path().apply { moveTo(top.x, top.y); quadraticTo(mid.x, mid.y - h * 0.04f, tip.x, tip.y); quadraticTo(mid.x, mid.y + h * 0.03f, top.x, top.y) }
        drawPath(leaf, color)
        drawPath(leaf, glow, style = Stroke(1.5f))
    }
}

private fun DrawScope.jungleGround(u: Float, t: Float, scroll: Float, alpha: Float) {
    val groundTop = GROUND_Y * u
    // Grasbüschel, die vorbeiziehen
    val spacing = 0.07f * u
    var x = -posMod(scroll * u, spacing)
    var i = 0
    while (x < size.width + spacing) {
        val h = (0.015f + 0.012f * ((i * 7 % 3))) * u
        drawLine(Color(0xFF3AFFB0).copy(alpha = 0.6f * alpha), Offset(x, groundTop), Offset(x - 0.008f * u, groundTop - h), strokeWidth = 2f)
        drawLine(Color(0xFFB8FF3A).copy(alpha = 0.5f * alpha), Offset(x + 0.01f * u, groundTop), Offset(x + 0.016f * u, groundTop - h * 0.8f), strokeWidth = 2f)
        x += spacing; i++
    }
    // leuchtende Wurzeln im Boden
    for (row in 0 until 4) {
        val y = groundTop + (0.04f + row * 0.045f) * u
        val path = Path()
        var px = -posMod(scroll * u * (1f + row * 0.2f), 0.4f * u) - 0.4f * u
        path.moveTo(px, y)
        while (px < size.width + 0.4f * u) {
            path.quadraticTo(px + 0.1f * u, y - 0.02f * u, px + 0.2f * u, y)
            path.quadraticTo(px + 0.3f * u, y + 0.02f * u, px + 0.4f * u, y)
            px += 0.4f * u
        }
        drawPath(path, Color(0xFF3AFFB0).copy(alpha = (0.25f - row * 0.05f) * alpha), style = Stroke(2f))
    }
}

// ---- Antarktis: Polarlicht, Eisberge, Schneefall ----
private fun DrawScope.iceSky(stars: List<Triple<Float, Float, Float>>, u: Float, t: Float, scroll: Float, alpha: Float) {
    twinklingStars(stars, u, t, scroll, alpha * 0.7f, maxY = 0.5f)
    // Polarlicht: wehende Bänder
    val colors = listOf(Color(0xFF3DFF8B), Color(0xFF2AFFD5), Color(0xFFB45CFF))
    for ((k, c) in colors.withIndex()) {
        val path = Path()
        val base = (0.15f + k * 0.07f) * u
        var x = 0f
        path.moveTo(0f, base)
        while (x <= size.width) {
            val y = base + sin(x / u * 2.3f + t * 0.6f + k) * 0.05f * u + sin(x / u * 5.1f - t * 0.9f) * 0.02f * u
            path.lineTo(x, y)
            x += 0.03f * u
        }
        path.lineTo(size.width, base + 0.25f * u); path.lineTo(0f, base + 0.25f * u); path.close()
        drawPath(path, Brush.verticalGradient(listOf(c.copy(alpha = 0.32f * alpha), Color.Transparent), startY = base - 0.05f * u, endY = base + 0.25f * u))
    }
    // Eisberge im Hintergrund
    val spacing = 0.9f * u
    var x = -posMod(scroll * u * 0.2f, spacing) - spacing
    var i = 0
    while (x < size.width + spacing) {
        val h = (0.18f + 0.08f * ((i * 3 % 4) / 3f)) * u
        val berg = Path().apply {
            moveTo(x, GROUND_Y * u); lineTo(x + 0.15f * u, GROUND_Y * u - h); lineTo(x + 0.25f * u, GROUND_Y * u - h * 0.8f)
            lineTo(x + 0.4f * u, GROUND_Y * u - h * 1.05f); lineTo(x + 0.6f * u, GROUND_Y * u); close()
        }
        drawPath(berg, Color(0xFF16406E).copy(alpha = alpha))
        drawPath(berg, Color(0xFF8CF5FF).copy(alpha = 0.5f * alpha), style = Stroke(2f))
        x += spacing; i++
    }
    // Schneeflocken
    for ((sx, sy, depth) in stars) {
        val fx = posMod(sx * size.width - scroll * u * 0.3f * depth + sin(t + sy * 10f) * 0.02f * u, size.width)
        val fy = posMod(sy * size.height + t * (0.05f + 0.08f * depth) * u, size.height)
        drawCircle(Color.White.copy(alpha = (0.35f + 0.4f * depth) * alpha), 1.5f + depth * 2f, Offset(fx, fy))
    }
}

// ---- Mond: Erde am Himmel, Krater ----
private fun DrawScope.moonSky(stars: List<Triple<Float, Float, Float>>, u: Float, t: Float, scroll: Float, alpha: Float) {
    twinklingStars(stars, u, t, scroll * 0.5f, alpha, maxY = 0.75f)
    for ((sx, sy, depth) in stars) { // noch mehr, kleinere Sterne
        drawCircle(Color.White.copy(alpha = 0.3f * depth * alpha), 1f, Offset(posMod((sx * 7.3f % 1f) * size.width - scroll * u * 0.02f, size.width), (sy * 3.1f % 0.7f) * u))
    }
    // Erde
    val earth = Offset(size.width * 0.75f, 0.28f * u)
    val r = 0.11f * u
    drawCircle(Brush.radialGradient(listOf(Color(0xFF3AA8FF).copy(alpha = 0.4f * alpha), Color.Transparent), earth, r * 2.2f), r * 2.2f, earth)
    drawCircle(Color(0xFF1E6BFF).copy(alpha = alpha), r, earth)
    val land = Path().apply {
        moveTo(earth.x - r * 0.5f, earth.y - r * 0.6f); cubicTo(earth.x, earth.y - r * 0.9f, earth.x + r * 0.2f, earth.y - r * 0.1f, earth.x - r * 0.1f, earth.y + r * 0.2f)
        cubicTo(earth.x - r * 0.4f, earth.y + r * 0.5f, earth.x - r * 0.8f, earth.y, earth.x - r * 0.5f, earth.y - r * 0.6f)
        moveTo(earth.x + r * 0.3f, earth.y + r * 0.3f); cubicTo(earth.x + r * 0.8f, earth.y + r * 0.1f, earth.x + r * 0.7f, earth.y + r * 0.7f, earth.x + r * 0.35f, earth.y + r * 0.75f); close()
    }
    drawPath(land, Color(0xFF3DFF8B).copy(alpha = 0.85f * alpha))
    drawCircle(Color.White.copy(alpha = 0.6f * alpha), r, earth, style = Stroke(2f))
    // Schatten (Phase)
    drawArc(Color.Black.copy(alpha = 0.45f * alpha), 60f, 180f, true, earth - Offset(r, r), Size(2 * r, 2 * r))
    // ferne Mondberge
    val path = Path()
    path.moveTo(0f, GROUND_Y * u)
    var x = -posMod(scroll * u * 0.15f, 0.5f * u) - 0.5f * u
    while (x < size.width + 0.5f * u) {
        path.lineTo(x + 0.12f * u, GROUND_Y * u - 0.09f * u); path.lineTo(x + 0.2f * u, GROUND_Y * u - 0.05f * u)
        path.lineTo(x + 0.33f * u, GROUND_Y * u - 0.13f * u); path.lineTo(x + 0.5f * u, GROUND_Y * u)
        x += 0.5f * u
    }
    path.lineTo(size.width, GROUND_Y * u); path.close()
    drawPath(path, Color(0xFF2A2640).copy(alpha = alpha))
    drawPath(path, Color(0xFFC08CFF).copy(alpha = 0.35f * alpha), style = Stroke(2f))
}

private fun DrawScope.moonGround(u: Float, scroll: Float, alpha: Float) {
    val groundTop = GROUND_Y * u
    val spacing = 0.35f * u
    var x = -posMod(scroll * u, spacing) - spacing
    var i = 0
    while (x < size.width + spacing) {
        val r = (0.03f + 0.025f * ((i * 5 % 3) / 2f)) * u
        val c = Offset(x + 0.1f * u, groundTop + (0.05f + 0.06f * ((i * 7 % 4) / 3f)) * u)
        drawOval(Color(0xFF0E0C1A).copy(alpha = alpha), c - Offset(r, r * 0.35f), Size(2 * r, r * 0.7f))
        drawArc(Color(0xFFC08CFF).copy(alpha = 0.5f * alpha), 0f, 180f, false, c - Offset(r, r * 0.35f), Size(2 * r, r * 0.7f), style = Stroke(2f))
        x += spacing; i++
    }
}

// ---- Candyland: Zuckerwatte-Wolken, Lutscher, Zuckerstangen-Boden ----
private fun DrawScope.candySky(stars: List<Triple<Float, Float, Float>>, u: Float, t: Float, scroll: Float, alpha: Float) {
    // Streusel als "Sterne"
    val sprinkleColors = listOf(Color(0xFFFFE14A), Color(0xFF6AE6FF), Color(0xFFFFFFFF), Color(0xFFB0FF6A))
    for ((k, st) in stars.withIndex()) {
        val (sx, sy, depth) = st
        val x = posMod(sx * size.width - scroll * u * (0.05f + depth * 0.1f), size.width)
        val c = Offset(x, sy * u)
        val a = (sx * 400f + t * depth) % 6.28f
        val d = Offset(cos(a), sin(a)) * (3f + depth * 3f)
        drawLine(sprinkleColors[k % 4].copy(alpha = 0.6f * alpha), c - d, c + d, strokeWidth = 2.5f)
    }
    // Zuckerwatte-Wolken
    for (k in 0 until 4) {
        val x = posMod(k * 0.7f * u - scroll * u * 0.1f, size.width + 0.6f * u) - 0.3f * u
        val y = (0.12f + 0.08f * (k % 2)) * u
        for ((dx, dy, rr) in listOf(Triple(0f, 0f, 0.06f), Triple(0.06f, -0.02f, 0.07f), Triple(0.13f, 0.005f, 0.055f))) {
            drawCircle(Color(0xFFFFB3F0).copy(alpha = 0.35f * alpha), rr * u, Offset(x + dx * u, y + dy * u))
        }
    }
    // Lutscher-Silhouetten
    val spacing = 0.75f * u
    var x = -posMod(scroll * u * 0.25f, spacing) - spacing
    var i = 0
    while (x < size.width + spacing) {
        val h = (0.22f + 0.08f * ((i * 3 % 3) / 2f)) * u
        val top = Offset(x, GROUND_Y * u - h)
        drawLine(Color(0xFFFFE6F7).copy(alpha = 0.5f * alpha), Offset(x, GROUND_Y * u), top, strokeWidth = 0.012f * u)
        val r = 0.06f * u
        drawCircle(Color(0xFF8A2A7A).copy(alpha = alpha), r, top)
        val swirl = Path()
        for (s in 0..40) {
            val a = s / 40f * 4f * PI.toFloat() + t * 0.5f
            val rr = r * s / 40f
            val p = top + Offset(cos(a) * rr, sin(a) * rr)
            if (s == 0) swirl.moveTo(p.x, p.y) else swirl.lineTo(p.x, p.y)
        }
        drawPath(swirl, Color(0xFFFF6FD0).copy(alpha = 0.8f * alpha), style = Stroke(3f))
        x += spacing; i++
    }
}

private fun DrawScope.candyGround(u: Float, scroll: Float, alpha: Float) {
    val groundTop = GROUND_Y * u
    // schräge Zuckerstangen-Streifen
    val spacing = 0.08f * u
    var x = -posMod(scroll * u, spacing * 2) - spacing * 4
    while (x < size.width + spacing * 4) {
        val stripe = Path().apply {
            moveTo(x, groundTop); lineTo(x + spacing, groundTop)
            lineTo(x + spacing - 0.2f * u, size.height); lineTo(x - 0.2f * u, size.height); close()
        }
        drawPath(stripe, Color(0xFFFF6FD0).copy(alpha = 0.3f * alpha))
        x += spacing * 2
    }
    // Zuckerguss-Kante
    val drip = Path()
    var dx = -posMod(scroll * u, 0.1f * u) - 0.1f * u
    drip.moveTo(dx, groundTop)
    while (dx < size.width + 0.1f * u) {
        drip.quadraticTo(dx + 0.05f * u, groundTop + 0.035f * u, dx + 0.1f * u, groundTop)
        dx += 0.1f * u
    }
    drawPath(drip, Color(0xFFFFE6F7).copy(alpha = 0.8f * alpha))
}

// ---- Klotzland: alles aus Würfeln ----
private fun DrawScope.blockSky(u: Float, t: Float, scroll: Float, alpha: Float) {
    val tile = 0.04f * u
    // eckige Sonne
    val sun = Offset(size.width * 0.75f, 0.2f * u)
    drawRect(Color(0xFFFFE14A).copy(alpha = 0.18f * alpha), sun - Offset(tile * 3, tile * 3), Size(tile * 6, tile * 6))
    drawRect(Color(0xFFFFE14A).copy(alpha = alpha), sun - Offset(tile * 1.5f, tile * 1.5f), Size(tile * 3, tile * 3))
    // Klotzwolken
    for (k in 0 until 4) {
        val x = posMod(k * 0.8f * u - scroll * u * 0.08f, size.width + 0.6f * u) - 0.3f * u
        val y = (0.1f + 0.07f * (k % 2)) * u
        val shape = listOf(0 to 0, 1 to 0, 2 to 0, 3 to 0, 1 to -1, 2 to -1)
        for ((cx, cy) in shape) {
            drawRect(Color.White.copy(alpha = 0.28f * alpha), Offset(x + cx * tile * 1.5f, y + cy * tile * 1.5f), Size(tile * 1.5f, tile * 1.5f))
        }
    }
    // Hügel aus Würfeln (zwei Ebenen Parallaxe)
    for (layer in 0..1) {
        val speed = if (layer == 0) 0.15f else 0.35f
        val step = tile * (if (layer == 0) 1.5f else 2f)
        val color = if (layer == 0) Color(0xFF14405A) else Color(0xFF1A5A3A)
        val edge = if (layer == 0) Color(0xFF4CC8FF) else Color(0xFF7CFF6A)
        var x = -posMod(scroll * u * speed, step) - step
        while (x < size.width + step) {
            // sanfte, stufige Hügel statt zufälliger Säulen
            val col = ((x + scroll * u * speed) / step).toInt() + layer * 17
            val tiles = (3f + 2.2f * sin(col * 0.35f) + 1.3f * sin(col * 0.11f + 1f)).let { kotlin.math.round(it).toInt().coerceAtLeast(1) }
            val h = tiles * step * (if (layer == 0) 0.9f else 0.55f)
            val top = GROUND_Y * u - h
            drawRect(color.copy(alpha = alpha), Offset(x, top), Size(step, h))
            drawRect(edge.copy(alpha = 0.45f * alpha), Offset(x, top), Size(step, step * 0.25f))
            drawRect(edge.copy(alpha = 0.18f * alpha), Offset(x, top), Size(step, h), style = Stroke(1.5f))
            x += step
        }
    }
    // schwebende Glitzerwürfel
    for (k in 0 until 10) {
        val x = posMod(k * 0.37f * u - scroll * u * 0.2f, size.width)
        val y = (0.15f + 0.45f * ((k * 53 % 10) / 10f)) * u + sin(t * 1.5f + k) * 0.02f * u
        drawRect(Color(0xFF7CFF6A).copy(alpha = (0.3f + 0.3f * sin(t * 3f + k)) * alpha), Offset(x, y), Size(tile * 0.35f, tile * 0.35f))
    }
}

private fun DrawScope.blockGround(u: Float, scroll: Float, alpha: Float) {
    val groundTop = GROUND_Y * u
    val tile = 0.06f * u
    var x = -posMod(scroll * u, tile)
    while (x < size.width + tile) {
        // Grasschicht
        drawRect(Color(0xFF2EA84A).copy(alpha = alpha), Offset(x, groundTop), Size(tile, tile * 0.3f))
        // Erd- und Steinkacheln mit Fugen
        var y = groundTop + tile * 0.3f
        var row = 0
        while (y < size.height) {
            val c = if (row < 2) Color(0xFF5A3A1E) else Color(0xFF3A3A48)
            drawRect(c.copy(alpha = alpha), Offset(x, y), Size(tile, tile))
            drawRect(Color.Black.copy(alpha = 0.35f * alpha), Offset(x, y), Size(tile, tile), style = Stroke(2f))
            y += tile; row++
        }
        x += tile
    }
    drawLine(Color(0xFF7CFF6A).copy(alpha = alpha), Offset(0f, groundTop), Offset(size.width, groundTop), strokeWidth = 3f)
}

// ---- Sturm-Insel: Abendhimmel, Sturmwand, Kisten am Fallschirm ----
private fun DrawScope.stormSky(stars: List<Triple<Float, Float, Float>>, u: Float, t: Float, scroll: Float, alpha: Float) {
    twinklingStars(stars, u, t, scroll, alpha * 0.6f, maxY = 0.35f)
    // tiefstehende Sonne
    val sun = Offset(size.width * 0.32f, GROUND_Y * u - 0.3f * u)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFB04A).copy(alpha = 0.5f * alpha), Color.Transparent), sun, 0.4f * u), 0.4f * u, sun)
    drawCircle(Color(0xFFFFD08A).copy(alpha = alpha), 0.1f * u, sun)
    // Sturmwand rechts: violette, wabernde Wolkensäule mit Blitzen
    val wallX = size.width * 0.78f
    val wall = Path()
    wall.moveTo(size.width, 0f)
    var y = 0f
    while (y <= GROUND_Y * u) {
        val wob = sin(y / u * 9f + t * 2f) * 0.03f * u + sin(y / u * 23f - t * 3f) * 0.012f * u
        wall.lineTo(wallX + wob, y)
        y += 0.02f * u
    }
    wall.lineTo(size.width, GROUND_Y * u); wall.close()
    drawPath(wall, Brush.horizontalGradient(listOf(Color(0xFFB45CFF).copy(alpha = 0.25f * alpha), Color(0xFF5A1A8A).copy(alpha = 0.7f * alpha)), startX = wallX - 0.05f * u, endX = size.width))
    if (((t * 1.7f) % 3f) < 0.12f) {
        val bolt = Path().apply {
            moveTo(wallX + 0.1f * u, 0.05f * u); lineTo(wallX + 0.05f * u, 0.25f * u); lineTo(wallX + 0.12f * u, 0.27f * u); lineTo(wallX + 0.06f * u, 0.5f * u)
        }
        drawPath(bolt, Color.White.copy(alpha = alpha), style = Stroke(4f))
        drawRect(Color.White.copy(alpha = 0.08f * alpha))
    }
    // ferne Inseln mit Palmen
    val spacing = 0.9f * u
    var x = -posMod(scroll * u * 0.18f, spacing) - spacing
    while (x < size.width + spacing) {
        val hill = Path().apply {
            moveTo(x, GROUND_Y * u); quadraticTo(x + 0.25f * u, GROUND_Y * u - 0.16f * u, x + 0.5f * u, GROUND_Y * u); close()
        }
        drawPath(hill, Color(0xFF3A1A40).copy(alpha = alpha))
        val palm = Offset(x + 0.25f * u, GROUND_Y * u - 0.12f * u)
        drawLine(Color(0xFF3A1A40).copy(alpha = alpha), palm, palm - Offset(-0.02f * u, 0.12f * u), strokeWidth = 0.012f * u)
        for (k in 0 until 5) {
            val a = (-160f + k * 35f) * PI.toFloat() / 180f
            val top = palm - Offset(-0.02f * u, 0.12f * u)
            drawLine(Color(0xFF3A1A40).copy(alpha = alpha), top, top + Offset(cos(a), sin(a) + 0.4f) * (0.07f * u), strokeWidth = 0.01f * u)
        }
        x += spacing
    }
    // Versorgungskisten schweben am Fallschirm herab
    for (k in 0 until 2) {
        val cx = posMod(k * 1.1f * u + 0.4f * u - scroll * u * 0.3f, size.width * 0.75f)
        val cy = posMod(t * 0.03f * u + k * 0.3f * u, 0.55f * u) + 0.05f * u
        val sway = sin(t * 1.5f + k) * 0.01f * u
        drawArc(Color(0xFF4CC8FF).copy(alpha = 0.8f * alpha), 180f, 180f, true, Offset(cx - 0.05f * u + sway, cy - 0.04f * u), Size(0.1f * u, 0.07f * u))
        drawLine(Color.White.copy(alpha = 0.5f * alpha), Offset(cx - 0.045f * u + sway, cy - 0.005f * u), Offset(cx - 0.015f * u, cy + 0.06f * u), strokeWidth = 1.5f)
        drawLine(Color.White.copy(alpha = 0.5f * alpha), Offset(cx + 0.045f * u + sway, cy - 0.005f * u), Offset(cx + 0.015f * u, cy + 0.06f * u), strokeWidth = 1.5f)
        drawRect(Color(0xFFB45CFF).copy(alpha = alpha), Offset(cx - 0.02f * u, cy + 0.06f * u), Size(0.04f * u, 0.035f * u))
        drawRect(Color(0xFFFFD84A).copy(alpha = alpha), Offset(cx - 0.02f * u, cy + 0.074f * u), Size(0.04f * u, 0.006f * u))
    }
}

private fun DrawScope.stormGround(u: Float, t: Float, scroll: Float, alpha: Float) {
    val groundTop = GROUND_Y * u
    // Sand mit Wellenlinien
    for (row in 0 until 4) {
        val y = groundTop + (0.04f + row * 0.045f) * u
        val path = Path()
        var px = -posMod(scroll * u * (1f + row * 0.15f), 0.3f * u) - 0.3f * u
        path.moveTo(px, y)
        while (px < size.width + 0.3f * u) {
            path.quadraticTo(px + 0.075f * u, y - 0.012f * u, px + 0.15f * u, y)
            path.quadraticTo(px + 0.225f * u, y + 0.012f * u, px + 0.3f * u, y)
            px += 0.3f * u
        }
        drawPath(path, Color(0xFFFFB04A).copy(alpha = (0.3f - row * 0.06f) * alpha), style = Stroke(2f))
    }
    // violetter Sturmnebel am rechten Rand
    drawRect(
        Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFF5A1A8A).copy(alpha = (0.4f + 0.1f * sin(t * 2f)) * alpha)), startX = size.width * 0.75f, endX = size.width),
        Offset(size.width * 0.75f, groundTop), Size(size.width * 0.25f, size.height - groundTop),
    )
}

// ---- Kronen-Arena: Burgtürme, Tribüne, Steinboden ----
private fun DrawScope.arenaSky(stars: List<Triple<Float, Float, Float>>, u: Float, t: Float, scroll: Float, alpha: Float) {
    twinklingStars(stars, u, t, scroll, alpha, maxY = 0.4f)
    // Tribüne mit Zuschauer-Lichtpunkten
    val standTop = GROUND_Y * u - 0.22f * u
    drawRect(Color(0xFF1A1640).copy(alpha = alpha), Offset(0f, standTop), Size(size.width, 0.22f * u))
    for (row in 0 until 4) {
        val y = standTop + (0.03f + row * 0.045f) * u
        var x = -posMod(scroll * u * 0.25f, 0.05f * u)
        var k = 0
        while (x < size.width) {
            val colors = listOf(Color(0xFF4C8BFF), Color(0xFFFF4C6A), Color(0xFFFFD84A))
            val bounce = if ((k + row) % 3 == 0) sin(t * 8f + k) * 0.005f * u else 0f
            drawCircle(colors[(k + row) % 3].copy(alpha = 0.55f * alpha), 0.009f * u, Offset(x, y + bounce))
            x += 0.05f * u; k++
        }
    }
    drawLine(Color(0xFFFFD84A).copy(alpha = 0.6f * alpha), Offset(0f, standTop), Offset(size.width, standTop), strokeWidth = 3f)
    // Burgtürme mit Fahnen (Parallaxe)
    val spacing = 1.1f * u
    var x = -posMod(scroll * u * 0.3f, spacing) - spacing
    var i = 0
    while (x < size.width + spacing) {
        val blue = i % 2 == 0
        val c = if (blue) Color(0xFF2E4A9A) else Color(0xFF9A2E4A)
        val edge = if (blue) Color(0xFF6E9BFF) else Color(0xFFFF6E8A)
        val w = 0.14f * u
        val h = 0.38f * u
        val top = GROUND_Y * u - h
        drawRect(c.copy(alpha = alpha), Offset(x, top), Size(w, h))
        for (k in 0 until 4) if (k % 2 == 0) drawRect(c.copy(alpha = alpha), Offset(x + k * w / 4, top - 0.03f * u), Size(w / 4, 0.03f * u))
        drawRect(edge.copy(alpha = 0.6f * alpha), Offset(x, top), Size(w, h), style = Stroke(2f))
        // Fenster
        drawRect(Color(0xFFFFD84A).copy(alpha = (0.5f + 0.3f * sin(t * 2f + i)) * alpha), Offset(x + w * 0.4f, top + h * 0.3f), Size(w * 0.2f, h * 0.15f))
        // Fahne
        val pole = Offset(x + w / 2, top - 0.03f * u)
        drawLine(Color.White.copy(alpha = 0.7f * alpha), pole, pole - Offset(0f, 0.1f * u), strokeWidth = 2f)
        val flag = Path().apply {
            moveTo(pole.x, pole.y - 0.1f * u)
            quadraticTo(pole.x + 0.04f * u, pole.y - 0.1f * u + sin(t * 4f + i) * 0.01f * u, pole.x + 0.07f * u, pole.y - 0.085f * u)
            lineTo(pole.x, pole.y - 0.065f * u); close()
        }
        drawPath(flag, edge.copy(alpha = alpha))
        x += spacing; i++
    }
}

private fun DrawScope.arenaGround(u: Float, scroll: Float, alpha: Float) {
    val groundTop = GROUND_Y * u
    // Steinplatten im Versatz
    val tile = 0.12f * u
    for (row in 0 until 4) {
        val y = groundTop + row * tile * 0.5f
        var x = -posMod(scroll * u + row * tile * 0.5f, tile) - tile
        while (x < size.width + tile) {
            drawRect(Color(0xFF3A3650).copy(alpha = alpha), Offset(x + 2f, y + 2f), Size(tile - 4f, tile * 0.5f - 4f))
            x += tile
        }
    }
    drawLine(Color(0xFFFFD84A).copy(alpha = alpha), Offset(0f, groundTop), Offset(size.width, groundTop), strokeWidth = 3f)
}

// =====================================================================
// Endgegner – gleiche Spielmechanik, eigenes Aussehen
// =====================================================================

/** Gemeinsame Infos für alle Boss-Zeichnungen. */
class BossLook(
    val c: Offset,
    val r: Float,
    val t: Float,
    val charge: Float,
    val flicker: Float,
    val player: Offset,
)

fun DrawScope.drawThemeBoss(theme: WorldTheme, b: GameWorld.Boss, x: Float, y: Float, u: Float, t: Float, player: Offset) {
    val ground = GROUND_Y * u
    // Explosion: Druckwellen und greller Kern
    if (b.dying >= 0f) {
        for (k in 0 until 3) {
            val f = (b.dying * 0.9f - k * 0.2f).coerceIn(0f, 1f)
            if (f > 0f) drawCircle(Color.White.copy(alpha = 0.6f * (1f - f)), 0.15f * u * (1f + 6f * f), Offset(x, y), style = Stroke(8f * (1f - f) + 1f))
        }
        if (b.dying < 0.25f) drawCircle(Color.White.copy(alpha = 1f - b.dying * 4f), 0.3f * u, Offset(x, y))
    }
    if (b.dying > 1.6f) return
    val scale = if (b.dying >= 0f) (1f - b.dying / 1.6f).coerceAtLeast(0f) else 1f
    val flicker = if (b.dying >= 0f && ((t * 20).toInt() % 2 == 0)) 0.4f else 1f
    // Wackeln bei Treffer, leichtes "Atmen" im Leerlauf
    val shake = sin(t * 90f) * 0.012f * u * b.flash + if (b.dying >= 0f) sin(t * 70f) * 0.02f * u else 0f
    val breath = 1f + 0.035f * sin(t * 2.2f)
    val c = Offset(x + shake, y)
    val r = 0.15f * u * scale * breath
    val look = BossLook(c, r, t, b.charge, flicker, player)

    // Schatten am Boden
    val shadowW = r * 2.6f * (1f - (ground - y) / u * 0.6f).coerceIn(0.3f, 1f)
    drawOval(Color.Black.copy(alpha = 0.35f * flicker), Offset(c.x - shadowW / 2, ground - r * 0.12f), Size(shadowW, r * 0.24f))

    // Aura, die vor dem Schuss anschwillt
    drawCircle(BossRed.copy(alpha = (0.12f + 0.25f * look.charge) * flicker), r * (1.8f + 0.3f * look.charge), c)
    when (theme) {
        WorldTheme.NEON -> neonGuardian(look)
        WorldTheme.JUNGLE -> jungleFlower(look, u)
        WorldTheme.ICE -> iceCrystal(look)
        WorldTheme.MOON -> moonShip(look)
        WorldTheme.CANDY -> candyKing(look)
        WorldTheme.BLOCKS -> blockGolem(look)
        WorldTheme.STORM -> stormEye(look)
        WorldTheme.ARENA -> towerGiant(look)
        WorldTheme.BLOCKFALL -> blockTowerBoss(look)
        WorldTheme.METRO -> helicopterBoss(look)
        WorldTheme.KART -> kartBoss(look)
        WorldTheme.POND -> duckBoss(look)
        WorldTheme.VILLAGE -> floodlightBoss(look)
        WorldTheme.STADIUM -> trophyBoss(look)
        WorldTheme.BRAINROT -> brainrotBoss(look)
        WorldTheme.LAVA -> magmaBoss(look)
        WorldTheme.CHINA -> dragonBoss(look)
        WorldTheme.TOILET -> paperBoss(look)
        WorldTheme.SLEEP -> alarmBoss(look)
        WorldTheme.CHRISTMAS -> snowmanBoss(look)
    }

    // Risse: einer pro verlorenem Lebenspunkt
    val damage = b.maxHp - b.hp
    for (k in 0 until damage) {
        val a = k * 2.399f + 0.5f // goldener Winkel -> gleichmäßig verteilt
        val p0 = c + Offset(cos(a), sin(a)) * (r * 0.2f)
        val p1 = c + Offset(cos(a + 0.25f), sin(a + 0.25f)) * (r * 0.55f)
        val p2 = c + Offset(cos(a - 0.1f), sin(a - 0.1f)) * (r * 0.9f)
        drawLine(Color.Black.copy(alpha = 0.7f * flicker), p0, p1, strokeWidth = 3f)
        drawLine(Color.Black.copy(alpha = 0.7f * flicker), p1, p2, strokeWidth = 3f)
        drawLine(Color(0xFFFFB04A).copy(alpha = 0.5f * flicker), p1, p2, strokeWidth = 1f)
    }
    // Rauch, wenn er fast besiegt ist
    if (b.hp <= (b.maxHp + 2) / 3 && b.dying < 0f) {
        for (k in 0 until 4) {
            val f = (t * 0.6f + k / 4f) % 1f
            drawCircle(Color(0xFF555566).copy(alpha = 0.45f * (1f - f)), r * (0.15f + 0.35f * f), c + Offset(r * (0.3f * sin(k * 2f + t)), -r * (0.8f + 1.4f * f)))
        }
    }

    // Lade-Ring zieht sich vor dem Schuss an der Mündung zusammen, danach Mündungsblitz
    val muzzle = Offset(x - 0.12f * u + 0.03f * u, y + r * 0.45f)
    if (look.charge > 0f && b.dying < 0f) {
        drawCircle(BossRed.copy(alpha = look.charge), r * (0.9f - 0.65f * look.charge), muzzle, style = Stroke(3f))
        drawCircle(Color(0xFFFFB04A).copy(alpha = look.charge), r * 0.12f * look.charge, muzzle)
    }
    if (b.muzzle > 0f) {
        for (k in 0 until 6) {
            val a = PI.toFloat() + (k - 2.5f) * 0.3f
            drawLine(Color(0xFFFFE14A).copy(alpha = b.muzzle), muzzle, muzzle + Offset(cos(a), sin(a)) * (r * 0.6f * b.muzzle), strokeWidth = 4f)
        }
        drawCircle(Color.White.copy(alpha = b.muzzle), r * 0.2f * b.muzzle, muzzle)
    }
    if (b.flash > 0f) drawCircle(Color.White.copy(alpha = 0.6f * b.flash), r * 1.25f, c)
}

/** Auge, das dem Spieler folgt. */
private fun DrawScope.eye(center: Offset, eyeR: Float, look: BossLook, iris: Color = BossRed) {
    drawCircle(Color.White.copy(alpha = look.flicker), eyeR, center)
    val d = look.player - center
    val len = sqrt(d.x * d.x + d.y * d.y).coerceAtLeast(1f)
    val pupil = center + d / len * (eyeR * 0.45f)
    drawCircle(iris, eyeR * (0.45f + 0.2f * look.charge), pupil)
    drawCircle(Color.White, eyeR * 0.12f, pupil - Offset(eyeR * 0.12f, eyeR * 0.12f))
}

private fun DrawScope.polygon(c: Offset, r: Float, n: Int, rot: Float): Path {
    val p = Path()
    for (i in 0 until n) {
        val a = i / n.toFloat() * 2 * PI.toFloat() + rot
        val px = c.x + cos(a) * r
        val py = c.y + sin(a) * r
        if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
    }
    p.close()
    return p
}

// Neon-Stadt: der Wächter (Sechseck mit Stacheln)
private fun DrawScope.neonGuardian(l: BossLook) {
    val c = l.c; val r = l.r; val t = l.t
    val spikes = Path()
    for (i in 0 until 10) {
        val a = (i / 10f) * 2 * PI.toFloat() + t * 0.6f
        spikes.moveTo(c.x + cos(a - 0.18f) * r * 0.9f, c.y + sin(a - 0.18f) * r * 0.9f)
        spikes.lineTo(c.x + cos(a) * r * 1.45f, c.y + sin(a) * r * 1.45f)
        spikes.lineTo(c.x + cos(a + 0.18f) * r * 0.9f, c.y + sin(a + 0.18f) * r * 0.9f)
        spikes.close()
    }
    drawPath(spikes, Magenta.copy(alpha = l.flicker))
    val hex = polygon(c, r, 6, -t * 0.3f)
    drawPath(hex, Color(0xFF2A0020).copy(alpha = l.flicker))
    drawPath(hex, BossRed.copy(alpha = l.flicker), style = Stroke(6f))
    for (i in 0 until 6) {
        drawArc(Magenta.copy(alpha = 0.8f * l.flicker), i * 60f + t * 120f, 35f, false, c - Offset(r * 0.7f, r * 0.7f), Size(r * 1.4f, r * 1.4f), style = Stroke(4f))
    }
    eye(c, r * 0.38f, l)
}

// Urwald: die Würgeblume (Blüte mit Zähnen am Stiel)
private fun DrawScope.jungleFlower(l: BossLook, u: Float) {
    val c = l.c; val r = l.r; val t = l.t
    // Stiel bis zum Boden mit Blättern
    val ground = GROUND_Y * u
    val stem = Path().apply {
        moveTo(c.x, c.y + r * 0.6f)
        cubicTo(c.x - r * 0.8f, c.y + r * 2f, c.x + r * 0.8f, ground - r * 1.2f, c.x + r * 0.1f, ground)
    }
    drawPath(stem, Color(0xFF1F8A3A).copy(alpha = l.flicker), style = Stroke(r * 0.22f))
    drawPath(stem, Color(0xFFB8FF3A).copy(alpha = 0.6f * l.flicker), style = Stroke(3f))
    for (k in 0..1) {
        val leafBase = Offset(c.x + (if (k == 0) -0.3f else 0.35f) * r, ground - r * (0.8f + k * 0.9f))
        val dir = if (k == 0) -1f else 1f
        val leaf = Path().apply {
            moveTo(leafBase.x, leafBase.y)
            quadraticTo(leafBase.x + dir * r * 0.7f, leafBase.y - r * 0.6f, leafBase.x + dir * r * 1.3f, leafBase.y - r * 0.2f + sin(t * 2 + k) * r * 0.1f)
            quadraticTo(leafBase.x + dir * r * 0.6f, leafBase.y + r * 0.1f, leafBase.x, leafBase.y)
        }
        drawPath(leaf, Color(0xFF1F8A3A).copy(alpha = l.flicker))
        drawPath(leaf, Color(0xFFB8FF3A).copy(alpha = 0.7f * l.flicker), style = Stroke(2f))
    }
    // Blütenblätter
    for (i in 0 until 8) {
        val a = i / 8f * 2 * PI.toFloat() + sin(t * 1.5f) * 0.1f
        rotate(a * 180f / PI.toFloat(), c) {
            drawOval(Color(0xFFFF3B8A).copy(alpha = l.flicker), Offset(c.x + r * 0.4f, c.y - r * 0.28f), Size(r * 1.05f, r * 0.56f))
            drawOval(Color(0xFFFFB3D9).copy(alpha = 0.7f * l.flicker), Offset(c.x + r * 0.4f, c.y - r * 0.28f), Size(r * 1.05f, r * 0.56f), style = Stroke(2.5f))
        }
    }
    // Maul mit Zähnen
    drawCircle(Color(0xFF3A0016).copy(alpha = l.flicker), r * 0.62f, c)
    val teeth = Path()
    for (i in 0 until 12) {
        val a = i / 12f * 2 * PI.toFloat()
        val a2 = (i + 0.5f) / 12f * 2 * PI.toFloat()
        teeth.moveTo(c.x + cos(a) * r * 0.62f, c.y + sin(a) * r * 0.62f)
        teeth.lineTo(c.x + cos(a2) * r * (0.38f - 0.1f * l.charge), c.y + sin(a2) * r * (0.38f - 0.1f * l.charge))
        teeth.lineTo(c.x + cos(a + 2 * PI.toFloat() / 12f) * r * 0.62f, c.y + sin(a + 2 * PI.toFloat() / 12f) * r * 0.62f)
    }
    drawPath(teeth, Color(0xFFFFF4D6).copy(alpha = l.flicker))
    eye(c, r * 0.24f, l, iris = Color(0xFFB8FF3A))
}

// Antarktis: der Frostkristall (Schneeflocke)
private fun DrawScope.iceCrystal(l: BossLook) {
    val c = l.c; val r = l.r; val t = l.t
    val ice = Color(0xFFB9F2FF)
    for (i in 0 until 6) {
        val a = i / 6f * 2 * PI.toFloat() + t * 0.25f
        val dir = Offset(cos(a), sin(a))
        val tip = c + dir * (r * 1.45f)
        drawLine(ice.copy(alpha = l.flicker), c, tip, strokeWidth = r * 0.12f)
        drawLine(Color.White.copy(alpha = l.flicker), c, tip, strokeWidth = r * 0.04f)
        for (k in 1..2) {
            val base = c + dir * (r * (0.55f + 0.35f * k))
            for (s in listOf(-1f, 1f)) {
                val b = a + s * 0.8f
                drawLine(ice.copy(alpha = l.flicker), base, base + Offset(cos(b), sin(b)) * (r * 0.3f), strokeWidth = r * 0.07f)
            }
        }
        drawCircle(Color.White.copy(alpha = 0.8f * l.flicker), r * 0.07f, tip)
    }
    val core = polygon(c, r * 0.62f, 6, t * 0.25f + PI.toFloat() / 6)
    drawPath(core, Color(0xFF0A2A50).copy(alpha = l.flicker))
    drawPath(core, ice.copy(alpha = l.flicker), style = Stroke(5f))
    eye(c, r * 0.32f, l, iris = Color(0xFF2A7BFF))
}

// Mond: das Mutterschiff (UFO)
private fun DrawScope.moonShip(l: BossLook) {
    val c = l.c; val r = l.r; val t = l.t
    // Traktorstrahl, wenn er gleich schießt
    if (l.charge > 0f) {
        val beam = Path().apply { moveTo(c.x - r * 0.3f, c.y + r * 0.2f); lineTo(c.x + r * 0.3f, c.y + r * 0.2f); lineTo(c.x + r, c.y + r * 2.5f); lineTo(c.x - r, c.y + r * 2.5f); close() }
        drawPath(beam, Brush.verticalGradient(listOf(Color(0xFF3DFF8B).copy(alpha = 0.35f * l.charge), Color.Transparent), startY = c.y, endY = c.y + r * 2.5f))
    }
    // Kuppel
    drawArc(Color(0xFF9BF6FF).copy(alpha = 0.35f * l.flicker), 180f, 180f, true, c - Offset(r * 0.6f, r * 0.75f), Size(r * 1.2f, r * 1.2f))
    drawArc(Color(0xFF9BF6FF).copy(alpha = l.flicker), 180f, 180f, false, c - Offset(r * 0.6f, r * 0.75f), Size(r * 1.2f, r * 1.2f), style = Stroke(3f))
    // Alien in der Kuppel (das Auge)
    drawCircle(Color(0xFF3DFF8B).copy(alpha = l.flicker), r * 0.36f, c - Offset(0f, r * 0.2f))
    eye(c - Offset(0f, r * 0.22f), r * 0.2f, l, iris = Color(0xFF1A0030))
    // Untertasse
    drawOval(Color(0xFF2A2640).copy(alpha = l.flicker), c - Offset(r * 1.4f, r * 0.05f), Size(r * 2.8f, r * 0.6f))
    drawOval(Color(0xFFC08CFF).copy(alpha = l.flicker), c - Offset(r * 1.4f, r * 0.05f), Size(r * 2.8f, r * 0.6f), style = Stroke(4f))
    // Lauflichter
    for (i in 0 until 8) {
        val f = i / 7f
        val px = c.x - r * 1.15f + f * r * 2.3f
        val py = c.y + r * 0.25f + sin(f * PI.toFloat()) * r * 0.12f
        val on = ((t * 8).toInt() + i) % 4 == 0
        drawCircle((if (on) Gold else Color(0xFFFF6FD0)).copy(alpha = (if (on) 1f else 0.5f) * l.flicker), r * 0.07f, Offset(px, py))
    }
}

// Candyland: der Zuckerkönig (Cupcake mit Krone)
private fun DrawScope.candyKing(l: BossLook) {
    val c = l.c; val r = l.r; val t = l.t
    // Förmchen
    val cup = Path().apply {
        moveTo(c.x - r * 0.95f, c.y + r * 0.1f); lineTo(c.x + r * 0.95f, c.y + r * 0.1f)
        lineTo(c.x + r * 0.7f, c.y + r * 1.15f); lineTo(c.x - r * 0.7f, c.y + r * 1.15f); close()
    }
    drawPath(cup, Color(0xFF6AE6FF).copy(alpha = l.flicker))
    for (i in -3..3) {
        drawLine(Color(0xFF2A7BFF).copy(alpha = 0.6f * l.flicker), Offset(c.x + i * r * 0.26f, c.y + r * 0.1f), Offset(c.x + i * r * 0.19f, c.y + r * 1.15f), strokeWidth = 3f)
    }
    // Sahnehaube (wackelt)
    val wob = sin(t * 3f) * r * 0.04f
    for ((dy, rr) in listOf(0f to 1.0f, -0.45f to 0.78f, -0.85f to 0.5f)) {
        drawOval(Color(0xFFFF6FD0).copy(alpha = l.flicker), Offset(c.x - r * rr + wob, c.y + r * (dy - 0.32f)), Size(2 * r * rr, r * 0.62f))
        drawOval(Color(0xFFFFB3F0).copy(alpha = l.flicker), Offset(c.x - r * rr + wob, c.y + r * (dy - 0.32f)), Size(2 * r * rr, r * 0.62f), style = Stroke(3f))
    }
    // Streusel
    val sprinkle = listOf(Gold, Color(0xFF6AE6FF), Color.White, Color(0xFFB0FF6A))
    for (i in 0 until 10) {
        val a = i * 2.4f
        val p = c + Offset(cos(a) * r * 0.75f * ((i % 3 + 1) / 3f), -r * 0.1f + sin(a) * r * 0.2f - (i % 3) * r * 0.25f)
        drawLine(sprinkle[i % 4].copy(alpha = l.flicker), p, p + Offset(cos(a * 3) * r * 0.1f, sin(a * 3) * r * 0.1f), strokeWidth = 4f)
    }
    // Krone
    val crownBase = c.y - r * 1.2f
    val crown = Path().apply {
        moveTo(c.x - r * 0.45f, crownBase); lineTo(c.x - r * 0.45f, crownBase - r * 0.35f); lineTo(c.x - r * 0.22f, crownBase - r * 0.15f)
        lineTo(c.x, crownBase - r * 0.42f); lineTo(c.x + r * 0.22f, crownBase - r * 0.15f); lineTo(c.x + r * 0.45f, crownBase - r * 0.35f)
        lineTo(c.x + r * 0.45f, crownBase); close()
    }
    drawPath(crown, Gold.copy(alpha = l.flicker))
    drawCircle(BossRed.copy(alpha = l.flicker), r * 0.07f, Offset(c.x, crownBase - r * 0.12f))
    // böse Augen
    eye(c + Offset(-r * 0.32f, -r * 0.35f), r * 0.18f, l)
    eye(c + Offset(r * 0.32f, -r * 0.35f), r * 0.18f, l)
    // Mund
    drawArc(Color(0xFF3A0838).copy(alpha = l.flicker), 200f, 140f, false, c - Offset(r * 0.35f, r * 0.05f), Size(r * 0.7f, r * 0.5f), style = Stroke(5f))
    if (abs(l.charge) > 0f) drawCircle(BossRed.copy(alpha = 0.3f * l.charge), r * 0.2f, c + Offset(0f, r * 0.15f))
}

// Klotzland: der Klotz-Golem (aus Würfeln zusammengesetzt)
private fun DrawScope.blockGolem(l: BossLook) {
    val c = l.c; val r = l.r; val t = l.t
    val cube = r * 0.42f
    val green = Color(0xFF7CFF6A)
    fun block(gx: Float, gy: Float, color: Color) {
        val tl = c + Offset(gx * cube - cube / 2, gy * cube - cube / 2)
        drawRect(color.copy(alpha = l.flicker), tl, Size(cube, cube))
        drawRect(green.copy(alpha = 0.75f * l.flicker), tl, Size(cube, cube), style = Stroke(2.5f))
        drawRect(Color.White.copy(alpha = 0.15f * l.flicker), tl, Size(cube, cube * 0.2f))
    }
    // Arme schwingen auf und ab
    val arm = sin(t * 3f) * 0.4f
    for (k in 0..2) { block(-2.2f, -0.6f + k + arm, Color(0xFF3A5A3A)); block(2.2f, -0.6f + k - arm, Color(0xFF3A5A3A)) }
    // Körper 3×3, Kopf darüber
    for (gx in -1..1) for (gy in 0..2) block(gx.toFloat(), gy.toFloat() - 0.2f, Color(0xFF4A6A4A))
    for (gx in -1..1) block(gx.toFloat(), -1.4f, Color(0xFF5A7A5A))
    // leuchtender Kern
    drawRect(green.copy(alpha = (0.6f + 0.4f * l.charge) * l.flicker), c + Offset(-cube * 0.35f, cube * 0.45f), Size(cube * 0.7f, cube * 0.7f))
    // Augenschlitz mit Pupille, die dem Spieler folgt
    val eyeC = c + Offset(0f, -1.4f * cube)
    drawRect(Color.Black.copy(alpha = l.flicker), eyeC - Offset(cube * 1.2f, cube * 0.18f), Size(cube * 2.4f, cube * 0.36f))
    val d = l.player - eyeC
    val len = kotlin.math.sqrt(d.x * d.x + d.y * d.y).coerceAtLeast(1f)
    val px = (d.x / len) * cube * 0.8f
    drawRect(green.copy(alpha = l.flicker), eyeC + Offset(px - cube * 0.25f, -cube * 0.12f), Size(cube * 0.5f, cube * 0.24f))
}

// Sturm-Insel: das Sturmauge (Wirbel mit Blitzauge)
private fun DrawScope.stormEye(l: BossLook) {
    val c = l.c; val r = l.r; val t = l.t
    // Wirbelarme
    for (arm in 0 until 4) {
        val p = Path()
        for (k in 0..30) {
            val f = k / 30f
            val a = arm * PI.toFloat() / 2f + f * 3.5f - t * 2f
            val rr = r * (0.4f + 1.1f * f)
            val pt = c + Offset(cos(a) * rr, sin(a) * rr * 0.8f)
            if (k == 0) p.moveTo(pt.x, pt.y) else p.lineTo(pt.x, pt.y)
        }
        drawPath(p, Color(0xFFB45CFF).copy(alpha = 0.8f * l.flicker), style = Stroke(r * 0.12f))
        drawPath(p, Color(0xFFE0B0FF).copy(alpha = 0.5f * l.flicker), style = Stroke(r * 0.04f))
    }
    // dunkle Wolkenkugel
    drawCircle(Color(0xFF2A1040).copy(alpha = l.flicker), r * 0.75f, c)
    drawCircle(Color(0xFFB45CFF).copy(alpha = l.flicker), r * 0.75f, c, style = Stroke(5f))
    // Blitze um das Auge (öfter, wenn er gleich angreift)
    if (((t * (3f + 6f * l.charge)) % 1f) < 0.3f) {
        for (k in 0 until 3) {
            val a = k * 2.1f + t
            val start = c + Offset(cos(a), sin(a)) * (r * 0.75f)
            val mid = c + Offset(cos(a + 0.2f), sin(a + 0.2f)) * (r * 1.05f)
            val end = c + Offset(cos(a - 0.1f), sin(a - 0.1f)) * (r * 1.35f)
            drawLine(Color.White.copy(alpha = l.flicker), start, mid, strokeWidth = 3f)
            drawLine(Color.White.copy(alpha = l.flicker), mid, end, strokeWidth = 3f)
        }
    }
    eye(c, r * 0.36f, l, iris = Color(0xFFFFD84A))
}

// Kronen-Arena: der Turmriese (lebender Burgturm mit Krone und Kanone)
private fun DrawScope.towerGiant(l: BossLook) {
    val c = l.c; val r = l.r; val t = l.t
    val stone = Color(0xFF4A4A6A)
    val w = r * 1.5f
    val h = r * 1.9f
    val top = c.y - h * 0.45f
    // Turmkörper mit Mauersteinen
    drawRect(stone.copy(alpha = l.flicker), Offset(c.x - w / 2, top), Size(w, h))
    for (row in 0 until 6) {
        val y = top + row * h / 6
        drawLine(Color.Black.copy(alpha = 0.3f * l.flicker), Offset(c.x - w / 2, y), Offset(c.x + w / 2, y), strokeWidth = 2f)
        val off = if (row % 2 == 0) 0f else w / 6
        var x = c.x - w / 2 + off
        while (x < c.x + w / 2) { drawLine(Color.Black.copy(alpha = 0.3f * l.flicker), Offset(x, y), Offset(x, y + h / 6), strokeWidth = 2f); x += w / 3 }
    }
    drawRect(Color(0xFF9DB4FF).copy(alpha = l.flicker), Offset(c.x - w / 2, top), Size(w, h), style = Stroke(4f))
    // Zinnen
    for (k in 0 until 5) if (k % 2 == 0) {
        drawRect(stone.copy(alpha = l.flicker), Offset(c.x - w / 2 + k * w / 5, top - r * 0.25f), Size(w / 5, r * 0.25f))
        drawRect(Color(0xFF9DB4FF).copy(alpha = l.flicker), Offset(c.x - w / 2 + k * w / 5, top - r * 0.25f), Size(w / 5, r * 0.25f), style = Stroke(3f))
    }
    // Krone schwebt darüber
    val crownY = top - r * 0.45f + sin(t * 2f) * r * 0.05f
    val crown = Path().apply {
        moveTo(c.x - r * 0.4f, crownY + r * 0.2f); lineTo(c.x - r * 0.4f, crownY - r * 0.1f); lineTo(c.x - r * 0.2f, crownY + r * 0.05f)
        lineTo(c.x, crownY - r * 0.2f); lineTo(c.x + r * 0.2f, crownY + r * 0.05f); lineTo(c.x + r * 0.4f, crownY - r * 0.1f)
        lineTo(c.x + r * 0.4f, crownY + r * 0.2f); close()
    }
    drawPath(crown, Gold.copy(alpha = l.flicker))
    // Kanone zeigt nach links (zum Spieler), Mündung glüht vor dem Schuss
    val muzzle = Offset(c.x - w / 2 - r * 0.45f, c.y + r * 0.45f)
    drawRect(Color(0xFF2A2A3A).copy(alpha = l.flicker), Offset(muzzle.x, muzzle.y - r * 0.12f), Size(r * 0.55f, r * 0.24f))
    drawCircle(BossRed.copy(alpha = (0.3f + 0.7f * l.charge) * l.flicker), r * (0.1f + 0.08f * l.charge), muzzle)
    // Fenster-Auge
    eye(Offset(c.x, top + h * 0.3f), r * 0.3f, l)
}
