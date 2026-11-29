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
    /** Färbung des Schacht-Tunnels. */
    val shaft: Color,
) {
    NEON(
        "Neon-Stadt", "der Wächter",
        block = Color(0xFFFF2BD6), accent = Color(0xFF29F0FF),
        skyTop = Color(0xFF07021A), skyBottom = Color(0xFF3A0A4A), ground = Color(0xFF12002A),
        shaft = Color(0xFF2AFFD5),
    ),
    JUNGLE(
        "Urwald", "die Würgeblume",
        block = Color(0xFFB8FF3A), accent = Color(0xFF3AFFB0),
        skyTop = Color(0xFF01120A), skyBottom = Color(0xFF0B3A24), ground = Color(0xFF021A0D),
        shaft = Color(0xFF7CFF4A),
    ),
    ICE(
        "Antarktis", "der Frostkristall",
        block = Color(0xFFB9D9FF), accent = Color(0xFF8CF5FF),
        skyTop = Color(0xFF020818), skyBottom = Color(0xFF123A6A), ground = Color(0xFF0A2142),
        shaft = Color(0xFFA9E8FF),
    ),
    MOON(
        "Mond", "das Mutterschiff",
        block = Color(0xFFD6C9FF), accent = Color(0xFFC08CFF),
        skyTop = Color(0xFF000004), skyBottom = Color(0xFF14102A), ground = Color(0xFF1C1A2E),
        shaft = Color(0xFFC08CFF),
    ),
    CANDY(
        "Candyland", "der Zuckerkönig",
        block = Color(0xFFFF6FD0), accent = Color(0xFFFFB3F0),
        skyTop = Color(0xFF2A0630), skyBottom = Color(0xFF8A2A7A), ground = Color(0xFF3A0838),
        shaft = Color(0xFFFF9BE0),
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
    if (b.dying > 1.6f) return
    val scale = if (b.dying >= 0f) (1f - b.dying / 1.6f).coerceAtLeast(0f) else 1f
    val flicker = if (b.dying >= 0f && ((t * 20).toInt() % 2 == 0)) 0.4f else 1f
    val look = BossLook(Offset(x, y), 0.15f * u * scale, t, b.charge, flicker, player)
    // Aura in Angriffsfarbe
    drawCircle(BossRed.copy(alpha = (0.15f + 0.3f * look.charge) * flicker), look.r * (1.8f + 0.3f * look.charge), look.c)
    when (theme) {
        WorldTheme.NEON -> neonGuardian(look)
        WorldTheme.JUNGLE -> jungleFlower(look, u)
        WorldTheme.ICE -> iceCrystal(look)
        WorldTheme.MOON -> moonShip(look)
        WorldTheme.CANDY -> candyKing(look)
    }
    if (b.flash > 0f) drawCircle(Color.White.copy(alpha = 0.7f * b.flash), look.r * 1.2f, look.c)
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
