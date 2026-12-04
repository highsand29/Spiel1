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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * Zeichnungen für Skins (Spielfigur) und Schweife. Werden im Spiel und als Vorschau im Shop benutzt.
 */

private val Cyan = Color(0xFF29F0FF)

/** Spielfigur im Quadrat ab [tl] mit Kantenlänge [s]. Das Auge/Gesicht schaut nach rechts (= Laufrichtung). */
fun DrawScope.drawSkin(skin: Skin, tl: Offset, s: Float, t: Float) {
    val c = tl + Offset(s / 2, s / 2)
    val r = CornerRadius(s * 0.2f)
    val line = (s * 0.07f).coerceAtLeast(2f)
    when (skin) {
        Skin.NEON -> {
            drawRoundRect(Cyan.copy(alpha = 0.25f), tl - Offset(s * 0.12f, s * 0.12f), Size(s * 1.24f, s * 1.24f), CornerRadius(s * 0.3f))
            drawRoundRect(Color(0xFF0B2B3A), tl, Size(s, s), r)
            drawRoundRect(Cyan, tl, Size(s, s), r, style = Stroke(line))
            drawCircle(Cyan, s * 0.14f, c + Offset(s * 0.18f, -s * 0.1f))
        }
        Skin.CUP -> {
            val green = Color(0xFF3DFF8B)
            // Dampf
            for (k in 0..1) {
                val x = c.x - s * 0.12f + k * s * 0.22f
                val wob = sin(t * 4f + k) * s * 0.05f
                drawLine(Color.White.copy(alpha = 0.6f), Offset(x, tl.y + s * 0.12f), Offset(x + wob, tl.y - s * 0.12f), strokeWidth = line * 0.7f, cap = StrokeCap.Round)
            }
            // Henkel (hinten = links)
            drawArc(green, 90f, 180f, false, Offset(tl.x - s * 0.02f, tl.y + s * 0.32f), Size(s * 0.36f, s * 0.38f), style = Stroke(line * 1.6f))
            // Becher
            val cup = Path().apply {
                moveTo(tl.x + s * 0.12f, tl.y + s * 0.2f); lineTo(tl.x + s * 0.95f, tl.y + s * 0.2f)
                lineTo(tl.x + s * 0.85f, tl.y + s); lineTo(tl.x + s * 0.22f, tl.y + s); close()
            }
            drawPath(cup, Color(0xFF0D4A2A))
            drawPath(cup, green, style = Stroke(line))
            drawLine(Color(0xFF7A4A2A), Offset(tl.x + s * 0.17f, tl.y + s * 0.3f), Offset(tl.x + s * 0.9f, tl.y + s * 0.3f), strokeWidth = line * 1.4f)
            drawCircle(green, s * 0.1f, c + Offset(s * 0.18f, s * 0.12f))
        }
        Skin.EARTH -> {
            drawRoundRect(Color(0xFF3AA8FF).copy(alpha = 0.3f), tl - Offset(s * 0.1f, s * 0.1f), Size(s * 1.2f, s * 1.2f), CornerRadius(s * 0.3f))
            drawRoundRect(Color(0xFF1E6BFF), tl, Size(s, s), r)
            val land = Path().apply {
                moveTo(tl.x + s * 0.1f, tl.y + s * 0.3f); cubicTo(tl.x + s * 0.35f, tl.y + s * 0.05f, tl.x + s * 0.55f, tl.y + s * 0.35f, tl.x + s * 0.35f, tl.y + s * 0.55f)
                cubicTo(tl.x + s * 0.2f, tl.y + s * 0.7f, tl.x + s * 0.05f, tl.y + s * 0.5f, tl.x + s * 0.1f, tl.y + s * 0.3f)
                moveTo(tl.x + s * 0.6f, tl.y + s * 0.6f); cubicTo(tl.x + s * 0.9f, tl.y + s * 0.5f, tl.x + s * 0.95f, tl.y + s * 0.85f, tl.x + s * 0.7f, tl.y + s * 0.9f)
                cubicTo(tl.x + s * 0.55f, tl.y + s * 0.92f, tl.x + s * 0.5f, tl.y + s * 0.7f, tl.x + s * 0.6f, tl.y + s * 0.6f)
            }
            drawPath(land, Color(0xFF3DFF8B))
            drawOval(Color.White.copy(alpha = 0.7f), Offset(tl.x + s * 0.5f, tl.y + s * 0.15f), Size(s * 0.35f, s * 0.12f))
            drawRoundRect(Color.White.copy(alpha = 0.8f), tl, Size(s, s), r, style = Stroke(line * 0.7f))
        }
        Skin.PUMPKIN -> {
            val orange = Color(0xFFFF8A1A)
            drawRoundRect(orange.copy(alpha = 0.25f), tl - Offset(s * 0.1f, s * 0.1f), Size(s * 1.2f, s * 1.2f), CornerRadius(s * 0.4f))
            drawLine(Color(0xFF3DFF8B), Offset(c.x, tl.y + s * 0.12f), Offset(c.x + s * 0.12f, tl.y - s * 0.08f), strokeWidth = line * 1.6f, cap = StrokeCap.Round)
            for (k in -1..1) drawOval(orange, Offset(c.x - s * 0.5f + (k + 1) * s * 0.17f, tl.y + s * 0.1f), Size(s * 0.66f, s * 0.9f))
            for (k in -1..1) drawOval(Color(0xFFB34A00), Offset(c.x - s * 0.5f + (k + 1) * s * 0.17f, tl.y + s * 0.1f), Size(s * 0.66f, s * 0.9f), style = Stroke(line * 0.6f))
            val glow = Color(0xFFFFE14A)
            val eye = Path().apply { moveTo(c.x + s * 0.05f, c.y - s * 0.02f); lineTo(c.x + s * 0.18f, c.y - s * 0.2f); lineTo(c.x + s * 0.3f, c.y - s * 0.02f); close() }
            drawPath(eye, glow)
            val mouth = Path().apply {
                moveTo(c.x - s * 0.2f, c.y + s * 0.12f); lineTo(c.x + s * 0.38f, c.y + s * 0.12f); lineTo(c.x + s * 0.28f, c.y + s * 0.3f)
                lineTo(c.x + s * 0.15f, c.y + s * 0.22f); lineTo(c.x + s * 0.02f, c.y + s * 0.3f); lineTo(c.x - s * 0.1f, c.y + s * 0.22f); close()
            }
            drawPath(mouth, glow)
        }
        Skin.ROBOT -> {
            val steel = Color(0xFFB9C3D9)
            drawLine(steel, Offset(c.x, tl.y), Offset(c.x, tl.y - s * 0.2f), strokeWidth = line)
            drawCircle(if ((t * 3).toInt() % 2 == 0) Color(0xFFFF3B6B) else Color(0xFF7A1A30), s * 0.08f, Offset(c.x, tl.y - s * 0.22f))
            drawRoundRect(Color(0xFF2A3040), tl, Size(s, s), CornerRadius(s * 0.12f))
            drawRoundRect(steel, tl, Size(s, s), CornerRadius(s * 0.12f), style = Stroke(line))
            // Visier mit Lauflicht
            drawRoundRect(Color.Black, Offset(tl.x + s * 0.15f, tl.y + s * 0.25f), Size(s * 0.75f, s * 0.24f), CornerRadius(s * 0.1f))
            val scan = tl.x + s * 0.2f + ((sin(t * 3f) + 1f) / 2f) * s * 0.55f
            drawCircle(Color(0xFFFF2A4A), s * 0.08f, Offset(scan, tl.y + s * 0.37f))
            for (k in 0..2) drawLine(steel.copy(alpha = 0.6f), Offset(tl.x + s * (0.3f + k * 0.18f), tl.y + s * 0.65f), Offset(tl.x + s * (0.3f + k * 0.18f), tl.y + s * 0.85f), strokeWidth = line * 0.7f)
        }
        Skin.DIAMOND -> {
            val ice = Color(0xFF9BF6FF)
            drawCircle(ice.copy(alpha = 0.25f + 0.1f * sin(t * 5f)), s * 0.75f, c)
            val gem = Path().apply {
                moveTo(tl.x + s * 0.2f, tl.y + s * 0.1f); lineTo(tl.x + s * 0.8f, tl.y + s * 0.1f); lineTo(tl.x + s, tl.y + s * 0.38f)
                lineTo(c.x, tl.y + s); lineTo(tl.x, tl.y + s * 0.38f); close()
            }
            drawPath(gem, Brush.linearGradient(listOf(Color(0xFFE0FFFF), ice, Color(0xFF3A8BFF)), tl, tl + Offset(s, s)))
            drawPath(gem, Color.White, style = Stroke(line * 0.8f))
            drawLine(Color.White.copy(alpha = 0.7f), Offset(tl.x, tl.y + s * 0.38f), Offset(tl.x + s, tl.y + s * 0.38f), strokeWidth = line * 0.5f)
            drawLine(Color.White.copy(alpha = 0.7f), Offset(tl.x + s * 0.35f, tl.y + s * 0.38f), Offset(c.x, tl.y + s), strokeWidth = line * 0.5f)
            drawLine(Color.White.copy(alpha = 0.7f), Offset(tl.x + s * 0.65f, tl.y + s * 0.38f), Offset(c.x, tl.y + s), strokeWidth = line * 0.5f)
            // Funkeln
            val sp = (t * 2f) % 1f
            drawCircle(Color.White.copy(alpha = 1f - sp), s * 0.06f * (1f + sp), Offset(tl.x + s * 0.72f, tl.y + s * 0.22f))
        }
        else -> drawSkinMore(skin, tl, s, t)
    }
}

/**
 * Schweif aus Punkten [points] (Mitte der Figur, Index 0 = direkt hinter der Figur), [s] = Figurgröße.
 */
fun DrawScope.drawTrail(trail: Trail, points: List<Offset>, s: Float, t: Float) {
    val n = points.size
    if (n < 2) return
    fun fade(i: Int) = 1f - i / n.toFloat()
    when (trail) {
        Trail.NEON -> for (i in points.indices.reversed()) {
            if (i % 3 != 2) continue
            val p = points[i]
            drawRoundRect(Cyan.copy(alpha = 0.25f * fade(i)), p - Offset(s / 2, s / 2), Size(s, s), CornerRadius(s * 0.2f))
        }
        Trail.BLUE -> for (i in 1 until n) {
            val f = fade(i)
            drawLine(Color(0xFF3D7BFF).copy(alpha = 0.25f * f), points[i - 1], points[i], strokeWidth = s * 0.9f * f, cap = StrokeCap.Round)
            drawLine(Color(0xFF8FB8FF).copy(alpha = 0.8f * f), points[i - 1], points[i], strokeWidth = s * 0.3f * f, cap = StrokeCap.Round)
        }
        Trail.RAINBOW -> {
            val colors = listOf(0xFFFF3B3B, 0xFFFF9A1A, 0xFFFFE14A, 0xFF3DFF8B, 0xFF3D7BFF, 0xFFB45CFF).map { Color(it) }
            for ((k, col) in colors.withIndex()) {
                val off = (k - 2.5f) * s * 0.13f
                for (i in 1 until n) {
                    drawLine(col.copy(alpha = 0.9f * fade(i)), points[i - 1] + Offset(0f, off), points[i] + Offset(0f, off), strokeWidth = s * 0.13f, cap = StrokeCap.Round)
                }
            }
        }
        Trail.STARS -> for (i in points.indices) {
            if (i % 3 != 1) continue
            val f = fade(i)
            val tw = 0.6f + 0.4f * sin(t * 10f + i)
            drawStar(points[i] + Offset(0f, sin(i * 1.7f) * s * 0.25f), s * 0.42f * (0.4f + 0.6f * f) * tw, (t * 90f + i * 40f), Color(0xFFFFE14A).copy(alpha = f))
        }
        Trail.FIRE -> for (i in points.indices.reversed()) {
            val f = fade(i)
            val flick = 0.8f + 0.2f * sin(t * 30f + i * 2f)
            val col = when {
                i < n / 4 -> Color(0xFFFFF08A)
                i < n / 2 -> Color(0xFFFFA21A)
                else -> Color(0xFFFF3B1A)
            }
            drawCircle(col.copy(alpha = 0.55f * f), s * 0.42f * f * flick, points[i] + Offset(0f, -i * s * 0.02f))
        }
        Trail.HEARTS -> for (i in points.indices) {
            if (i % 4 != 2) continue
            val f = fade(i)
            drawSmallHeart(points[i] + Offset(0f, sin(t * 4f + i) * s * 0.2f), s * 0.25f * f, Color(0xFFFF5C9A).copy(alpha = f))
        }
        else -> drawTrailMore(trail, points, s, t)
    }
}

private fun DrawScope.drawStar(c: Offset, r: Float, rotDeg: Float, color: Color) {
    if (r <= 0.5f) return
    val p = Path()
    for (k in 0 until 10) {
        val a = (k * 36f + rotDeg - 90f) * PI.toFloat() / 180f
        val rr = if (k % 2 == 0) r else r * 0.45f
        val x = c.x + cos(a) * rr
        val y = c.y + sin(a) * rr
        if (k == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    drawPath(p, color)
}

private fun DrawScope.drawSmallHeart(c: Offset, r: Float, color: Color) {
    if (r <= 0.5f) return
    val p = Path().apply {
        moveTo(c.x, c.y + r * 0.85f)
        cubicTo(c.x - r * 1.3f, c.y, c.x - r * 0.9f, c.y - r * 1.1f, c.x, c.y - r * 0.45f)
        cubicTo(c.x + r * 0.9f, c.y - r * 1.1f, c.x + r * 1.3f, c.y, c.x, c.y + r * 0.85f)
        close()
    }
    drawPath(p, color)
}

/** Symbol für ein Extra im Shop. */
fun DrawScope.drawExtraIcon(e: Extra, c: Offset, r: Float) {
    when (e) {
        Extra.TURBO -> {
            val bolt = Path().apply {
                moveTo(c.x + r * 0.2f, c.y - r); lineTo(c.x - r * 0.55f, c.y + r * 0.1f); lineTo(c.x - r * 0.05f, c.y + r * 0.1f)
                lineTo(c.x - r * 0.25f, c.y + r); lineTo(c.x + r * 0.6f, c.y - r * 0.2f); lineTo(c.x + r * 0.05f, c.y - r * 0.2f); close()
            }
            drawPath(bolt, Color(0xFFFFE14A))
        }
        Extra.SMALL -> {
            drawRoundRect(Cyan.copy(alpha = 0.4f), c - Offset(r * 0.9f, r * 0.9f), Size(r * 1.8f, r * 1.8f), CornerRadius(r * 0.3f), style = Stroke(r * 0.1f))
            drawRoundRect(Cyan, c - Offset(r * 0.45f, r * 0.45f), Size(r * 0.9f, r * 0.9f), CornerRadius(r * 0.2f))
            for (k in listOf(Offset(-1f, -1f), Offset(1f, -1f), Offset(-1f, 1f), Offset(1f, 1f))) {
                drawLine(Color.White, c + k * (r * 0.85f), c + k * (r * 0.55f), strokeWidth = r * 0.1f, cap = StrokeCap.Round)
            }
        }
        Extra.EXTRA_LIVES -> {
            drawSmallHeart(c - Offset(r * 0.35f, r * 0.1f), r * 0.6f, Color(0xFFFF3B6B))
            drawSmallHeart(c + Offset(r * 0.4f, r * 0.2f), r * 0.6f, Color(0xFFFF7A9A))
        }
        Extra.START_GOODIE -> {
            drawRoundRect(Color(0xFFB45CFF), c - Offset(r * 0.8f, r * 0.3f), Size(r * 1.6f, r * 1.1f), CornerRadius(r * 0.1f))
            drawRect(Color(0xFFFFE14A), c - Offset(r * 0.15f, r * 0.3f), Size(r * 0.3f, r * 1.1f))
            drawRect(Color(0xFFD08CFF), c - Offset(r * 0.9f, r * 0.6f), Size(r * 1.8f, r * 0.35f))
            drawCircle(Color(0xFFFFE14A), r * 0.22f, c - Offset(r * 0.25f, r * 0.75f))
            drawCircle(Color(0xFFFFE14A), r * 0.22f, c - Offset(-r * 0.25f, r * 0.75f))
        }
        Extra.TRIPLE_JUMP -> for (k in 0..2) {
            val y = c.y + r * 0.7f - k * r * 0.65f
            drawLine(Cyan, Offset(c.x - r * 0.5f, y), Offset(c.x, y - r * 0.4f), strokeWidth = r * 0.16f, cap = StrokeCap.Round)
            drawLine(Cyan, Offset(c.x, y - r * 0.4f), Offset(c.x + r * 0.5f, y), strokeWidth = r * 0.16f, cap = StrokeCap.Round)
        }
        Extra.START_SHIELD -> {
            val shield = Path().apply {
                moveTo(c.x, c.y - r); lineTo(c.x + r * 0.8f, c.y - r * 0.6f)
                quadraticTo(c.x + r * 0.75f, c.y + r * 0.55f, c.x, c.y + r)
                quadraticTo(c.x - r * 0.75f, c.y + r * 0.55f, c.x - r * 0.8f, c.y - r * 0.6f); close()
            }
            drawPath(shield, Color(0xFFFF2BD6))
            drawPath(Path().apply { moveTo(c.x - r * 0.25f, c.y - r * 0.35f); lineTo(c.x + r * 0.35f, c.y); lineTo(c.x - r * 0.25f, c.y + r * 0.35f); close() }, Color.White)
        }
        Extra.LUCKY -> {
            drawLine(Color(0xFF2A9A4A), c, c + Offset(r * 0.3f, r * 0.95f), strokeWidth = r * 0.12f)
            for (k in 0 until 4) {
                val a = k * PI.toFloat() / 2f + PI.toFloat() / 4f
                drawCircle(Color(0xFF3DFF8B), r * 0.38f, c + Offset(cos(a), sin(a)) * (r * 0.38f))
            }
        }
        Extra.DOUBLE_COINS -> {
            for ((dx, a) in listOf(-0.3f to 0.6f, 0.3f to 1f)) {
                val p = c + Offset(dx * r, 0f)
                drawCircle(Color(0xFFFFD84A).copy(alpha = a), r * 0.6f, p)
                drawCircle(Color(0xFFC79A00).copy(alpha = a), r * 0.38f, p, style = Stroke(r * 0.08f))
            }
        }
    }
}
