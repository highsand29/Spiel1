package de.spiel1.neonhop

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Laufende Wesen passend zur Welt (eigene, im Code gezeichnete Figuren). Gezeichnet wird immer nach links
 * schauend; läuft das Wesen in Laufrichtung mit, wird es gespiegelt.
 */
fun DrawScope.drawRunner(theme: WorldTheme, o: GameWorld.Obstacle, u: Float, t: Float) {
    val x = o.x * u
    val w = o.width * u
    val h = o.height * u
    val ground = o.bottom * u
    val towardPlayer = o.vx > 0f
    val phase = t * (if (towardPlayer) 16f else 9f) + o.x * 3f
    drawOval(Color.Black.copy(alpha = 0.4f), Offset(x - w * 0.05f, ground - h * 0.06f), Size(w * 1.1f, h * 0.12f))
    scale(if (towardPlayer) 1f else -1f, 1f, Offset(x + w / 2, ground)) {
        // Staub hinter den Füßen
        for (k in 0 until 3) {
            val f = (t * 3f + k / 3f + o.x) % 1f
            drawCircle(Color.White.copy(alpha = 0.25f * (1f - f)), (0.004f + 0.012f * f) * u, Offset(x + w + f * 0.06f * u, ground - f * 0.02f * u))
        }
        val r = Box(x, ground - h, w, h, phase, t)
        when (theme) {
            WorldTheme.NEON -> drone(r)
            WorldTheme.JUNGLE -> boar(r)
            WorldTheme.ICE -> penguin(r)
            WorldTheme.MOON -> alien(r)
            WorldTheme.CANDY -> gummy(r)
            WorldTheme.BLOCKS -> cubeCritter(r)
            WorldTheme.STORM -> crab(r)
            WorldTheme.ARENA -> ram(r)
            WorldTheme.BLOCKFALL -> walkingBlock(r)
            WorldTheme.METRO -> car(r)
            WorldTheme.KART -> kart(r)
            WorldTheme.POND -> duck(r)
            WorldTheme.VILLAGE -> dog(r)
            WorldTheme.STADIUM -> ball(r)
            WorldTheme.BRAINROT -> eyeball(r)
            WorldTheme.LAVA -> magmaBeetle(r)
            WorldTheme.CHINA -> lionHead(r)
            WorldTheme.TOILET -> paperRoll(r)
            WorldTheme.SLEEP -> sheep(r)
            WorldTheme.CHRISTMAS -> reindeer(r)
        }
    }
}

/** Kasten des Wesens: links oben ([x], [y]), Größe [w]×[h]. */
private class Box(val x: Float, val y: Float, val w: Float, val h: Float, val phase: Float, val t: Float) {
    fun p(fx: Float, fy: Float) = Offset(x + w * fx, y + h * fy)
    fun s(fw: Float, fh: Float) = Size(w * fw, h * fh)
    val bottom get() = y + h
    /** Auf und ab beim Laufen (negativ = hoch). */
    val bob get() = -abs(sin(phase)) * h * 0.07f
}

private fun lerp(a: Color, b: Color, f: Float) = Color(
    a.red + (b.red - a.red) * f, a.green + (b.green - a.green) * f, a.blue + (b.blue - a.blue) * f, a.alpha,
)

private fun shade(c: Color, top: Float, bottom: Float) =
    Brush.verticalGradient(listOf(lerp(c, Color.White, 0.3f), c, lerp(c, Color.Black, 0.45f)), startY = top, endY = bottom)

private fun DrawScope.eye(c: Offset, r: Float, pupil: Color = Color.Black) {
    drawCircle(Color.White, r, c)
    drawCircle(pupil, r * 0.55f, c - Offset(r * 0.3f, 0f))
    drawCircle(Color.White, r * 0.2f, c - Offset(r * 0.45f, r * 0.25f))
}

/** Ovaler Körper mit Licht von oben. */
private fun DrawScope.body(r: Box, color: Color, l: Float, tp: Float, rt: Float, bt: Float) {
    val top = r.y + r.h * tp + r.bob
    val bottom = r.y + r.h * bt + r.bob
    drawOval(shade(color, top, bottom), Offset(r.x + r.w * l, top), Size(r.w * (rt - l), bottom - top))
}

/** Beine, die abwechselnd schwingen (von [top] bis zum Boden). */
private fun DrawScope.legs(r: Box, top: Float, color: Color, count: Int = 4, from: Float = 0.25f, to: Float = 0.8f, width: Float = 0.09f) {
    for (i in 0 until count) {
        val bx = r.x + r.w * (from + (to - from) * i / (count - 1).coerceAtLeast(1))
        val swing = sin(r.phase + i * PI.toFloat() * 0.5f * (if (i % 2 == 0) 1f else -1f) + i) * r.w * 0.1f
        drawLine(color, Offset(bx, r.y + r.h * top + r.bob), Offset(bx + swing, r.bottom - 1f), strokeWidth = r.w * width, cap = StrokeCap.Round)
    }
}

private fun DrawScope.wheel(c: Offset, rad: Float, t: Float) {
    drawCircle(Color(0xFF151515), rad, c)
    drawCircle(Color(0xFF9A9A9A), rad * 0.5f, c)
    val a = -t * 14f
    drawLine(Color(0xFF151515), c + Offset(cos(a), sin(a)) * rad * 0.5f, c - Offset(cos(a), sin(a)) * rad * 0.5f, strokeWidth = rad * 0.25f)
}

// ---------------- die Wesen (alle schauen nach links) ----------------

/** Neon: schwebende Drohne mit Leuchtauge und Düsenflamme. */
private fun DrawScope.drone(r: Box) {
    val hover = sin(r.t * 6f) * r.h * 0.06f
    val flame = 0.6f + 0.4f * abs(sin(r.phase * 2f))
    drawOval(Brush.verticalGradient(listOf(Color(0xFF29F0FF), Color.Transparent), startY = r.y + r.h * 0.7f + hover, endY = r.bottom), r.p(0.3f, 0.7f) + Offset(0f, hover), r.s(0.4f, 0.3f * flame))
    drawRoundRect(shade(Color(0xFF5A6A8A), r.y + r.h * 0.2f, r.y + r.h * 0.75f), r.p(0.05f, 0.2f) + Offset(0f, hover), r.s(0.9f, 0.55f), CornerRadius(r.w * 0.25f))
    drawCircle(Color(0xFF29F0FF).copy(alpha = 0.35f), r.w * 0.2f, r.p(0.3f, 0.47f) + Offset(0f, hover))
    drawCircle(Color(0xFF29F0FF), r.w * 0.11f, r.p(0.3f, 0.47f) + Offset(0f, hover))
    drawLine(Color(0xFFB0C4FF), r.p(0.5f, 0.2f) + Offset(0f, hover), r.p(0.6f, 0.02f) + Offset(0f, hover), strokeWidth = 3f)
    drawCircle(Color(0xFFFF2BD6), r.w * 0.04f, r.p(0.6f, 0.02f) + Offset(0f, hover))
}

/** Urwald: Wildschwein mit Hauern. */
private fun DrawScope.boar(r: Box) {
    val c = Color(0xFF6B4226)
    legs(r, 0.6f, Color(0xFF3E2414))
    body(r, c, 0.12f, 0.25f, 1f, 0.75f)
    drawCircle(c, r.w * 0.2f, r.p(0.17f, 0.47f) + Offset(0f, r.bob))
    drawOval(Color(0xFFD9A07A), r.p(-0.06f, 0.45f) + Offset(0f, r.bob), r.s(0.16f, 0.16f))
    drawLine(Color(0xFFFFF4D6), r.p(0.02f, 0.6f) + Offset(0f, r.bob), r.p(-0.06f, 0.42f) + Offset(0f, r.bob), strokeWidth = r.w * 0.05f, cap = StrokeCap.Round)
    eye(r.p(0.17f, 0.38f) + Offset(0f, r.bob), r.w * 0.05f, Color(0xFFB00000))
    // Borsten
    for (k in 0 until 5) drawLine(Color(0xFF2A160A), r.p(0.35f + k * 0.12f, 0.27f) + Offset(0f, r.bob), r.p(0.4f + k * 0.12f, 0.15f) + Offset(0f, r.bob), strokeWidth = 3f)
}

/** Antarktis: watschelnder Pinguin. */
private fun DrawScope.penguin(r: Box) {
    rotate(sin(r.phase) * 10f, r.p(0.5f, 1f)) {
        drawOval(Color(0xFFFF9A1A), r.p(0.15f, 0.9f), r.s(0.3f, 0.1f))
        drawOval(Color(0xFFFF9A1A), r.p(0.5f, 0.9f), r.s(0.3f, 0.1f))
        drawOval(shade(Color(0xFF1A2230), r.y, r.bottom), r.p(0.15f, 0.05f), r.s(0.7f, 0.9f))
        drawOval(Color(0xFFF4F8FF), r.p(0.22f, 0.3f), r.s(0.45f, 0.6f))
        drawOval(Color(0xFF1A2230), r.p(0.62f, 0.35f), r.s(0.2f, 0.4f))
        eye(r.p(0.32f, 0.22f), r.w * 0.06f)
        val beak = Path().apply { moveTo(r.x + r.w * 0.2f, r.y + r.h * 0.27f); lineTo(r.x - r.w * 0.02f, r.y + r.h * 0.32f); lineTo(r.x + r.w * 0.2f, r.y + r.h * 0.36f); close() }
        drawPath(beak, Color(0xFFFF9A1A))
    }
}

/** Mond: grüner Krabbel-Alien mit drei Stielaugen. */
private fun DrawScope.alien(r: Box) {
    legs(r, 0.65f, Color(0xFF2E8B3A), count = 6, from = 0.12f, to = 0.88f, width = 0.06f)
    body(r, Color(0xFF5BE36A), 0.05f, 0.35f, 0.95f, 0.8f)
    for (k in 0..2) {
        val bx = 0.25f + k * 0.22f
        val sway = sin(r.t * 5f + k) * 0.04f
        drawLine(Color(0xFF2E8B3A), r.p(bx, 0.4f), r.p(bx + sway, 0.08f), strokeWidth = 3f)
        eye(r.p(bx + sway, 0.08f), r.w * 0.06f, Color(0xFF7A00FF))
    }
}

/** Candyland: hüpfendes Gummibärchen (durchscheinend). */
private fun DrawScope.gummy(r: Box) {
    val hop = -abs(sin(r.phase * 0.6f)) * r.h * 0.25f
    val c = Color(0xFFFF3B6B).copy(alpha = 0.85f)
    drawOval(c, r.p(0.2f, 0.4f) + Offset(0f, hop), r.s(0.6f, 0.55f))
    drawCircle(c, r.w * 0.24f, r.p(0.45f, 0.3f) + Offset(0f, hop))
    drawCircle(c, r.w * 0.09f, r.p(0.27f, 0.12f) + Offset(0f, hop))
    drawCircle(c, r.w * 0.09f, r.p(0.63f, 0.12f) + Offset(0f, hop))
    drawOval(c, r.p(0.08f, 0.5f) + Offset(0f, hop), r.s(0.2f, 0.15f))
    drawOval(Color.White.copy(alpha = 0.45f), r.p(0.3f, 0.2f) + Offset(0f, hop), r.s(0.15f, 0.1f))
    drawCircle(Color(0xFF6A0020), r.w * 0.03f, r.p(0.36f, 0.3f) + Offset(0f, hop))
    drawCircle(Color(0xFF6A0020), r.w * 0.03f, r.p(0.52f, 0.3f) + Offset(0f, hop))
}

/** Klotzland: kleiner Stein-Golem aus Blöcken mit Moos und glühenden Augen. */
private fun DrawScope.cubeCritter(r: Box) {
    val stone = Color(0xFF7D8590)
    for (i in 0 until 2) {
        val lift = if ((r.phase / PI.toFloat()).toInt() % 2 == i) -r.h * 0.08f else 0f
        drawRect(Color(0xFF555B63), r.p(0.25f + i * 0.32f, 0.72f) + Offset(0f, lift), r.s(0.18f, 0.28f))
    }
    val top = r.y + r.h * 0.1f + r.bob
    drawRect(shade(stone, top, top + r.h * 0.64f), Offset(r.x + r.w * 0.12f, top), r.s(0.76f, 0.64f))
    // Blockfugen
    drawLine(Color(0xFF555B63), r.p(0.12f, 0.42f) + Offset(0f, r.bob), r.p(0.88f, 0.42f) + Offset(0f, r.bob), strokeWidth = 2f)
    drawLine(Color(0xFF555B63), r.p(0.5f, 0.42f) + Offset(0f, r.bob), r.p(0.5f, 0.74f) + Offset(0f, r.bob), strokeWidth = 2f)
    // Moos oben
    drawRect(Color(0xFF4CAF50), Offset(r.x + r.w * 0.12f, top), r.s(0.76f, 0.08f))
    drawRect(Color(0xFF4CAF50), r.p(0.3f, 0.18f) + Offset(0f, r.bob), r.s(0.1f, 0.06f))
    // glühende Augen
    val glow = 0.7f + 0.3f * sin(r.t * 5f)
    drawRect(Color(0xFFFF9A1A).copy(alpha = glow), r.p(0.2f, 0.24f) + Offset(0f, r.bob), r.s(0.12f, 0.08f))
    drawRect(Color(0xFFFF9A1A).copy(alpha = glow), r.p(0.42f, 0.24f) + Offset(0f, r.bob), r.s(0.12f, 0.08f))
    // Arme
    val swing = sin(r.phase) * r.h * 0.06f
    drawRect(stone, r.p(0.0f, 0.42f) + Offset(0f, r.bob + swing), r.s(0.12f, 0.24f))
    drawRect(stone, r.p(0.88f, 0.42f) + Offset(0f, r.bob - swing), r.s(0.12f, 0.24f))
}

/** Sturm-Insel: seitwärts flitzende Krabbe. */
private fun DrawScope.crab(r: Box) {
    val c = Color(0xFFFF5A3A)
    legs(r, 0.6f, Color(0xFFC0391E), count = 6, from = 0.12f, to = 0.88f, width = 0.05f)
    body(r, c, 0.1f, 0.4f, 0.9f, 0.85f)
    val snap = abs(sin(r.phase)) * 0.06f
    for (side in listOf(0.05f, 0.95f)) {
        drawCircle(c, r.w * 0.11f, r.p(side, 0.3f))
        drawLine(Color(0xFF7A1A0A), r.p(side, 0.3f), r.p(side + (if (side < 0.5f) -snap else snap), 0.18f), strokeWidth = 3f)
    }
    eye(r.p(0.38f, 0.22f), r.w * 0.06f)
    eye(r.p(0.6f, 0.22f), r.w * 0.06f)
}

/** Kronen-Arena: stürmender Widder mit Hörnern und Panzer. */
private fun DrawScope.ram(r: Box) {
    legs(r, 0.6f, Color(0xFF4A4A5A))
    body(r, Color(0xFFE6E0D4), 0.2f, 0.2f, 1f, 0.72f)
    drawRoundRect(Color(0xFF3B6BD6), r.p(0.35f, 0.18f) + Offset(0f, r.bob), r.s(0.5f, 0.25f), CornerRadius(6f))
    drawCircle(Color(0xFFD4AF37), r.w * 0.05f, r.p(0.6f, 0.3f) + Offset(0f, r.bob))
    drawCircle(Color(0xFF8A8070), r.w * 0.17f, r.p(0.17f, 0.45f) + Offset(0f, r.bob))
    drawCircle(Color(0xFFC9A66B), r.w * 0.13f, r.p(0.25f, 0.32f) + Offset(0f, r.bob), style = Stroke(r.w * 0.07f))
    eye(r.p(0.1f, 0.43f) + Offset(0f, r.bob), r.w * 0.045f, Color(0xFFB00000))
}

/** Blocksturz: laufender Winkelblock mit Augen. */
private fun DrawScope.walkingBlock(r: Box) {
    val c = Color(0xFF3DDCFF)
    legs(r, 0.8f, Color(0xFF1C6A80), count = 2, from = 0.3f, to = 0.7f, width = 0.08f)
    val y0 = r.bob
    val cell = r.w * 0.3f
    for ((cx, cy) in listOf(0 to 0, 0 to 1, 1 to 1, 2 to 1)) {
        val tl = Offset(r.x + r.w * 0.05f + cx * cell, r.y + r.h * 0.12f + cy * cell + y0)
        drawRect(shade(c, tl.y, tl.y + cell), tl, Size(cell - 2f, cell - 2f))
        drawRect(Color.White.copy(alpha = 0.5f), tl, Size(cell - 2f, cell - 2f), style = Stroke(2f))
    }
    eye(Offset(r.x + r.w * 0.05f + cell * 0.5f, r.y + r.h * 0.12f + cell * 0.5f + y0), cell * 0.25f)
}

/** Palmenstadt: kleiner Sportwagen. */
private fun DrawScope.car(r: Box) {
    val c = Color(0xFFFF4FA3)
    val body = Path().apply {
        moveTo(r.x, r.y + r.h * 0.75f); lineTo(r.x + r.w * 0.05f, r.y + r.h * 0.5f); lineTo(r.x + r.w * 0.3f, r.y + r.h * 0.45f)
        lineTo(r.x + r.w * 0.45f, r.y + r.h * 0.2f); lineTo(r.x + r.w * 0.8f, r.y + r.h * 0.2f); lineTo(r.x + r.w, r.y + r.h * 0.5f)
        lineTo(r.x + r.w, r.y + r.h * 0.75f); close()
    }
    drawPath(body, shade(c, r.y + r.h * 0.2f, r.y + r.h * 0.75f))
    drawPath(Path().apply { moveTo(r.x + r.w * 0.48f, r.y + r.h * 0.26f); lineTo(r.x + r.w * 0.76f, r.y + r.h * 0.26f); lineTo(r.x + r.w * 0.86f, r.y + r.h * 0.45f); lineTo(r.x + r.w * 0.38f, r.y + r.h * 0.45f); close() }, Color(0xFF9FE8FF))
    drawCircle(Color(0xFFFFF6A0), r.w * 0.05f, r.p(0.04f, 0.58f))
    wheel(r.p(0.22f, 0.8f), r.w * 0.13f, r.t)
    wheel(r.p(0.78f, 0.8f), r.w * 0.13f, r.t)
}

/** Kartrennbahn: Gokart mit Fahrer im Helm. */
private fun DrawScope.kart(r: Box) {
    drawRoundRect(shade(Color(0xFF2ECC40), r.y + r.h * 0.5f, r.y + r.h * 0.8f), r.p(0.0f, 0.52f), r.s(1f, 0.25f), CornerRadius(8f))
    drawCircle(shade(Color(0xFFFFD84A), r.y, r.y + r.h * 0.5f), r.w * 0.2f, r.p(0.55f, 0.32f))
    drawRect(Color(0xFF223355), r.p(0.38f, 0.25f), r.s(0.18f, 0.1f))
    drawLine(Color(0xFF333333), r.p(0.3f, 0.5f), r.p(0.42f, 0.38f), strokeWidth = 4f)
    wheel(r.p(0.15f, 0.82f), r.w * 0.13f, r.t)
    wheel(r.p(0.85f, 0.82f), r.w * 0.15f, r.t)
}

/** Ententeich: watschelnde Ente. */
private fun DrawScope.duck(r: Box) {
    legs(r, 0.75f, Color(0xFFFF9A1A), count = 2, from = 0.45f, to = 0.6f, width = 0.06f)
    rotate(sin(r.phase) * 6f, r.p(0.5f, 1f)) {
        body(r, Color(0xFFF7F7F2), 0.2f, 0.4f, 1f, 0.85f)
        drawCircle(Color(0xFFF7F7F2), r.w * 0.18f, r.p(0.25f, 0.28f))
        drawOval(Color(0xFFFF9A1A), r.p(-0.03f, 0.27f), r.s(0.18f, 0.1f))
        eye(r.p(0.22f, 0.22f), r.w * 0.045f, Color(0xFF2050C0))
        drawOval(Color(0xFFD8D8D0), r.p(0.5f, 0.5f), r.s(0.35f, 0.18f))
    }
}

/** Dorfsportplatz: rennender Hund. */
private fun DrawScope.dog(r: Box) {
    val c = Color(0xFFC88A4A)
    legs(r, 0.6f, Color(0xFF8A5A2A))
    body(r, c, 0.2f, 0.35f, 0.95f, 0.72f)
    drawCircle(c, r.w * 0.17f, r.p(0.18f, 0.35f) + Offset(0f, r.bob))
    drawOval(Color(0xFF6A3A1A), r.p(0.2f, 0.18f) + Offset(0f, r.bob), r.s(0.12f, 0.28f))
    drawCircle(Color.Black, r.w * 0.04f, r.p(0.02f, 0.4f) + Offset(0f, r.bob))
    eye(r.p(0.13f, 0.3f) + Offset(0f, r.bob), r.w * 0.04f)
    drawOval(Color(0xFFFF6A8A), r.p(0.05f, 0.47f) + Offset(0f, r.bob), r.s(0.07f, 0.12f))
    val wag = sin(r.t * 20f) * 0.08f
    drawLine(c, r.p(0.92f, 0.45f), r.p(1.05f, 0.25f + wag), strokeWidth = r.w * 0.06f, cap = StrokeCap.Round)
}

/** Meisterstadion: rollender Fußball mit Feuerschweif. */
private fun DrawScope.ball(r: Box) {
    val c = r.p(0.5f, 0.5f)
    val rad = r.h * 0.5f
    drawOval(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFFF7A1A).copy(alpha = 0.6f)), startX = r.x + r.w * 1.4f, endX = c.x), Offset(c.x, c.y - rad * 0.6f), Size(r.w * 0.9f, rad * 1.2f))
    rotate(-r.t * 600f, c) {
        drawCircle(Color.White, rad, c)
        for (k in 0 until 5) {
            val a = k * 2f * PI.toFloat() / 5f
            drawCircle(Color(0xFF151515), rad * 0.22f, c + Offset(cos(a), sin(a)) * rad * 0.62f)
        }
        drawCircle(Color(0xFF151515), rad * 0.25f, c)
    }
    drawCircle(Color.Black.copy(alpha = 0.3f), rad, c, style = Stroke(2f))
}

/** Brainrot-Chaos: wackelnder Augapfel auf Turnschuhen. */
private fun DrawScope.eyeball(r: Box) {
    legs(r, 0.6f, Color(0xFFFFC2C2), count = 2, from = 0.38f, to = 0.62f, width = 0.07f)
    for ((fx, i) in listOf(0.38f to 0, 0.62f to 1)) {
        val swing = sin(r.phase + i * PI.toFloat()) * r.w * 0.1f
        drawRoundRect(if (i == 0) Color(0xFFFF2BD6) else Color(0xFF29F0FF), Offset(r.x + r.w * fx + swing - r.w * 0.12f, r.bottom - r.h * 0.1f), r.s(0.22f, 0.1f), CornerRadius(4f))
    }
    val wob = sin(r.t * 9f) * 8f
    rotate(wob, r.p(0.5f, 0.35f)) {
        drawCircle(Color.White, r.w * 0.32f, r.p(0.5f, 0.35f))
        for (k in 0 until 4) drawLine(Color(0xFFE02040), r.p(0.75f, 0.2f + k * 0.08f), r.p(0.62f, 0.25f + k * 0.07f), strokeWidth = 1.5f)
        drawCircle(Color(0xFF2EB82E), r.w * 0.15f, r.p(0.35f, 0.35f))
        drawCircle(Color.Black, r.w * 0.08f, r.p(0.32f, 0.35f))
        drawCircle(Color.White, r.w * 0.03f, r.p(0.3f, 0.31f))
    }
}

/** Lavaland: Magma-Käfer mit glühenden Rissen. */
private fun DrawScope.magmaBeetle(r: Box) {
    legs(r, 0.6f, Color(0xFF2A1A12), count = 6, from = 0.15f, to = 0.85f, width = 0.05f)
    body(r, Color(0xFF3A2A22), 0.1f, 0.2f, 0.98f, 0.82f)
    val glow = 0.6f + 0.4f * sin(r.t * 6f)
    val crack = Color(0xFFFF7A1A).copy(alpha = glow)
    drawLine(crack, r.p(0.55f, 0.22f), r.p(0.5f, 0.78f), strokeWidth = 3f)
    drawLine(crack, r.p(0.5f, 0.45f), r.p(0.75f, 0.35f), strokeWidth = 2f)
    drawLine(crack, r.p(0.52f, 0.6f), r.p(0.3f, 0.5f), strokeWidth = 2f)
    drawCircle(Color(0xFF2A1A12), r.w * 0.13f, r.p(0.12f, 0.5f))
    drawCircle(Color(0xFFFFD84A), r.w * 0.04f, r.p(0.08f, 0.45f))
    drawLine(Color(0xFF2A1A12), r.p(0.05f, 0.42f), r.p(-0.06f, 0.25f), strokeWidth = 3f)
}

/** Drachental: Löwentanz-Kopf mit wehendem Fell, darunter Tänzerbeine. */
private fun DrawScope.lionHead(r: Box) {
    legs(r, 0.7f, Color(0xFFFFD84A), count = 4, from = 0.25f, to = 0.85f, width = 0.07f)
    // wehender Stoffkörper
    val wave = sin(r.phase) * r.h * 0.05f
    drawPath(Path().apply {
        moveTo(r.x + r.w * 0.35f, r.y + r.h * 0.25f); quadraticTo(r.x + r.w * 0.7f, r.y + r.h * 0.1f + wave, r.x + r.w * 1.05f, r.y + r.h * 0.3f)
        lineTo(r.x + r.w * 1.0f, r.y + r.h * 0.72f); lineTo(r.x + r.w * 0.35f, r.y + r.h * 0.72f); close()
    }, Brush.verticalGradient(listOf(Color(0xFFE02020), Color(0xFFFFB000)), startY = r.y, endY = r.y + r.h * 0.72f))
    drawCircle(shade(Color(0xFFE02020), r.y, r.y + r.h * 0.7f), r.w * 0.28f, r.p(0.28f, 0.38f) + Offset(0f, r.bob))
    drawCircle(Color(0xFFFFD84A), r.w * 0.28f, r.p(0.28f, 0.38f) + Offset(0f, r.bob), style = Stroke(r.w * 0.06f))
    eye(r.p(0.2f, 0.3f) + Offset(0f, r.bob), r.w * 0.07f)
    drawRect(Color.White, r.p(0.08f, 0.5f) + Offset(0f, r.bob), r.s(0.25f, 0.06f))
    drawCircle(Color(0xFFFFD84A), r.w * 0.05f, r.p(0.28f, 0.08f) + Offset(0f, r.bob))
}

/** Klo-Palast: davonrollende Klopapierrolle mit Papierschweif. */
private fun DrawScope.paperRoll(r: Box) {
    val c = r.p(0.5f, 0.5f)
    val rad = r.h * 0.48f
    drawPath(Path().apply {
        moveTo(c.x, r.bottom - 2f); quadraticTo(r.x + r.w * 1.2f, r.bottom - 2f + sin(r.t * 8f) * 3f, r.x + r.w * 1.6f, r.bottom - 4f)
        lineTo(r.x + r.w * 1.6f, r.bottom - 10f); quadraticTo(r.x + r.w * 1.2f, r.bottom - 10f, c.x, r.bottom - 10f); close()
    }, Color(0xFFF4F4EC))
    drawCircle(shade(Color(0xFFF4F4EC), c.y - rad, c.y + rad), rad, c)
    drawCircle(Color(0xFFC8B89A), rad * 0.35f, c)
    rotate(-r.t * 500f, c) { drawLine(Color(0xFFD0D0C8), c + Offset(rad * 0.4f, 0f), c + Offset(rad * 0.95f, 0f), strokeWidth = 2f) }
}

/** Traumland: springendes Schaf (zum Zählen). */
private fun DrawScope.sheep(r: Box) {
    val hop = -abs(sin(r.phase * 0.5f)) * r.h * 0.2f
    legs(r, 0.65f, Color(0xFF2A2A3A))
    for (k in 0 until 6) {
        val a = k * PI.toFloat() / 3f
        drawCircle(Color(0xFFF2F2FF), r.w * 0.16f, r.p(0.58f, 0.45f) + Offset(cos(a) * r.w * 0.22f, sin(a) * r.h * 0.18f + hop))
    }
    drawCircle(Color(0xFFF8F8FF), r.w * 0.22f, r.p(0.58f, 0.45f) + Offset(0f, hop))
    drawOval(Color(0xFF2A2A3A), r.p(0.02f, 0.3f) + Offset(0f, hop), r.s(0.26f, 0.32f))
    eye(r.p(0.1f, 0.42f) + Offset(0f, hop), r.w * 0.035f)
    // "z" über dem Kopf
    drawLine(Color(0xFFB0B8FF), r.p(0.12f, 0.02f), r.p(0.24f, 0.02f), strokeWidth = 2f)
    drawLine(Color(0xFFB0B8FF), r.p(0.24f, 0.02f), r.p(0.12f, 0.12f), strokeWidth = 2f)
    drawLine(Color(0xFFB0B8FF), r.p(0.12f, 0.12f), r.p(0.24f, 0.12f), strokeWidth = 2f)
}

/** Weihnachtsdorf: Rentier mit Geweih, roter Nase und Glöckchen. */
private fun DrawScope.reindeer(r: Box) {
    val c = Color(0xFF8B5A2B)
    legs(r, 0.6f, Color(0xFF5A3A1A))
    body(r, c, 0.25f, 0.32f, 1f, 0.72f)
    drawOval(Color(0xFFE8D3B0), r.p(0.35f, 0.5f) + Offset(0f, r.bob), r.s(0.45f, 0.15f))
    val head = r.p(0.18f, 0.28f) + Offset(0f, r.bob)
    drawLine(c, r.p(0.32f, 0.45f) + Offset(0f, r.bob), head, strokeWidth = r.w * 0.12f, cap = StrokeCap.Round)
    drawOval(c, head - Offset(r.w * 0.18f, r.h * 0.08f), r.s(0.26f, 0.18f))
    // Geweih
    val antler = Color(0xFFE8D3B0)
    for (side in listOf(0f, 0.08f)) {
        val base = head + Offset(r.w * side, -r.h * 0.06f)
        drawLine(antler, base, base + Offset(r.w * 0.08f, -r.h * 0.22f), strokeWidth = 3f, cap = StrokeCap.Round)
        drawLine(antler, base + Offset(r.w * 0.04f, -r.h * 0.11f), base + Offset(-r.w * 0.04f, -r.h * 0.19f), strokeWidth = 2.5f, cap = StrokeCap.Round)
        drawLine(antler, base + Offset(r.w * 0.07f, -r.h * 0.18f), base + Offset(r.w * 0.15f, -r.h * 0.25f), strokeWidth = 2.5f, cap = StrokeCap.Round)
    }
    // leuchtende rote Nase
    val nose = head - Offset(r.w * 0.17f, -r.h * 0.01f)
    drawCircle(Color(0xFFFF2A2A).copy(alpha = 0.35f), r.w * 0.09f, nose)
    drawCircle(Color(0xFFFF2A2A), r.w * 0.045f, nose)
    eye(head + Offset(-r.w * 0.04f, -r.h * 0.03f), r.w * 0.035f)
    // Halsband mit Glöckchen
    drawLine(Color(0xFFD0202A), r.p(0.25f, 0.4f) + Offset(0f, r.bob), r.p(0.33f, 0.47f) + Offset(0f, r.bob), strokeWidth = 4f)
    drawCircle(Color(0xFFFFD84A), r.w * 0.035f, r.p(0.28f, 0.48f) + Offset(0f, r.bob))
    // Schwänzchen
    drawCircle(Color(0xFFF4F4F4), r.w * 0.05f, r.p(0.98f, 0.4f) + Offset(0f, r.bob))
}
