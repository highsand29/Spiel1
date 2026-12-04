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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/*
 * Die weiteren 15 Skins und 15 Schweife aus dem Shop.
 * Jede Figur passt in ein Quadrat ab [tl] mit Kantenlänge [s] und schaut nach rechts (Laufrichtung).
 */

/** Kleine gemeinsame Bausteine: Augen, die nach rechts schauen. */
private fun DrawScope.eyes(c: Offset, s: Float, spread: Float = 0.18f, y: Float = -0.08f, size: Float = 0.11f, pupil: Color = Color.Black) {
    for (dx in listOf(-spread, spread)) {
        val e = c + Offset((dx + 0.08f) * s, y * s)
        drawCircle(Color.White, size * s, e)
        drawCircle(pupil, size * s * 0.5f, e + Offset(size * s * 0.35f, 0f))
    }
}

private fun DrawScope.shine(tl: Offset, s: Float) {
    drawOval(Color.White.copy(alpha = 0.35f), tl + Offset(s * 0.18f, s * 0.12f), Size(s * 0.25f, s * 0.12f))
}

fun DrawScope.drawSkinMore(skin: Skin, tl: Offset, s: Float, t: Float) {
    val c = tl + Offset(s / 2, s / 2)
    val r = s / 2
    val line = (s * 0.06f).coerceAtLeast(2f)
    when (skin) {
        Skin.SOCCER -> {
            drawCircle(Color.White, r, c)
            val pent = Path()
            for (k in 0 until 5) {
                val a = k * 72f * PI.toFloat() / 180f - PI.toFloat() / 2
                val p = c + Offset(cos(a), sin(a)) * (r * 0.38f)
                if (k == 0) pent.moveTo(p.x, p.y) else pent.lineTo(p.x, p.y)
            }
            pent.close()
            drawPath(pent, Color(0xFF111111))
            for (k in 0 until 5) {
                val a = k * 72f * PI.toFloat() / 180f - PI.toFloat() / 2
                drawLine(Color(0xFF111111), c + Offset(cos(a), sin(a)) * (r * 0.38f), c + Offset(cos(a), sin(a)) * r, strokeWidth = line * 0.7f)
                drawCircle(Color(0xFF111111), r * 0.16f, c + Offset(cos(a + 0.63f), sin(a + 0.63f)) * (r * 0.92f))
            }
            drawCircle(Color(0xFF29F0FF), r, c, style = Stroke(line * 0.6f))
        }
        Skin.BASKETBALL -> {
            drawCircle(Color(0xFFFF8A1A), r, c)
            drawLine(Color(0xFF3A1A00), c - Offset(r, 0f), c + Offset(r, 0f), strokeWidth = line)
            drawLine(Color(0xFF3A1A00), c - Offset(0f, r), c + Offset(0f, r), strokeWidth = line)
            drawArc(Color(0xFF3A1A00), -60f, 120f, false, c - Offset(r * 1.6f, r), Size(r * 1.4f, r * 2f), style = Stroke(line))
            drawArc(Color(0xFF3A1A00), 120f, 120f, false, c + Offset(r * 0.2f, -r), Size(r * 1.4f, r * 2f), style = Stroke(line))
            shine(tl, s)
        }
        Skin.PIZZA -> {
            val slice = Path().apply { moveTo(tl.x, tl.y + s * 0.1f); lineTo(tl.x + s, c.y); lineTo(tl.x, tl.y + s * 0.9f); close() }
            drawPath(slice, Color(0xFFFFD27A))
            drawPath(slice, Color(0xFFC07A2A), style = Stroke(line))
            drawLine(Color(0xFFC07A2A), Offset(tl.x, tl.y + s * 0.1f), Offset(tl.x, tl.y + s * 0.9f), strokeWidth = line * 2.2f)
            for ((dx, dy) in listOf(0.25f to 0.35f, 0.5f to 0.5f, 0.25f to 0.65f)) drawCircle(Color(0xFFE03A3A), s * 0.08f, tl + Offset(dx * s, dy * s))
            drawCircle(Color(0xFF3A8A3A), s * 0.04f, tl + Offset(0.62f * s, 0.42f * s))
        }
        Skin.DONUT -> {
            drawCircle(Color(0xFFD9A066), r, c)
            drawCircle(Color(0xFFFF7EC8), r * 0.85f, c)
            val sprinkle = listOf(Color.White, Color(0xFFFFE14A), Color(0xFF29F0FF), Color(0xFF7CFF6A))
            for (k in 0 until 10) {
                val a = k * 0.63f + 0.3f
                val p = c + Offset(cos(a), sin(a)) * (r * 0.6f)
                drawLine(sprinkle[k % 4], p, p + Offset(cos(a * 3), sin(a * 3)) * (r * 0.15f), strokeWidth = line * 0.8f, cap = StrokeCap.Round)
            }
            drawCircle(Color(0xFF07021A), r * 0.28f, c)
        }
        Skin.CAT -> {
            val fur = Color(0xFFFFA64A)
            for (side in listOf(-1f, 1f)) {
                val ear = Path().apply { moveTo(c.x + side * r * 0.75f, c.y - r * 0.3f); lineTo(c.x + side * r * 0.65f, tl.y - r * 0.1f); lineTo(c.x + side * r * 0.15f, c.y - r * 0.6f); close() }
                drawPath(ear, fur)
            }
            drawCircle(fur, r * 0.85f, c + Offset(0f, r * 0.1f))
            eyes(c + Offset(0f, r * 0.05f), s, spread = 0.17f, size = 0.09f, pupil = Color(0xFF2A6A2A))
            drawCircle(Color(0xFFFF6FA0), s * 0.04f, c + Offset(s * 0.08f, s * 0.12f))
            for (side in listOf(-1f, 1f)) drawLine(Color(0xFF5A2A00), c + Offset(s * 0.2f, s * 0.14f), c + Offset(s * 0.48f, s * (0.1f + side * 0.06f)), strokeWidth = 1.5f)
        }
        Skin.PANDA -> {
            for (side in listOf(-1f, 1f)) drawCircle(Color.Black, r * 0.3f, c + Offset(side * r * 0.65f, -r * 0.65f))
            drawCircle(Color.White, r * 0.9f, c)
            for (side in listOf(-1f, 1f)) drawOval(Color.Black, c + Offset((side * 0.18f + 0.08f) * s - s * 0.1f, -s * 0.18f), Size(s * 0.2f, s * 0.24f))
            for (side in listOf(-1f, 1f)) drawCircle(Color.White, s * 0.04f, c + Offset((side * 0.18f + 0.12f) * s, -s * 0.06f))
            drawOval(Color.Black, c + Offset(s * 0.02f, s * 0.08f), Size(s * 0.14f, s * 0.08f))
        }
        Skin.ALIEN -> {
            drawOval(Color(0xFF7CFF6A), tl + Offset(s * 0.05f, s * 0.05f), Size(s * 0.9f, s * 0.95f))
            for (side in listOf(-1f, 1f)) {
                drawOval(Color.Black, c + Offset((side * 0.17f + 0.06f) * s - s * 0.12f, -s * 0.16f), Size(s * 0.24f, s * 0.3f))
                drawCircle(Color.White, s * 0.04f, c + Offset((side * 0.17f + 0.1f) * s, -s * 0.06f))
            }
            drawLine(Color(0xFF7CFF6A), Offset(c.x, tl.y + s * 0.08f), Offset(c.x + s * 0.1f, tl.y - s * 0.15f), strokeWidth = line)
            drawCircle(Color(0xFFFF4CC8), s * 0.06f, Offset(c.x + s * 0.1f, tl.y - s * 0.15f))
        }
        Skin.GHOST -> {
            val wob = sin(t * 6f) * s * 0.03f
            val body = Path().apply {
                moveTo(tl.x + s * 0.05f, tl.y + s * 0.95f)
                lineTo(tl.x + s * 0.05f, c.y)
                cubicTo(tl.x + s * 0.05f, tl.y - s * 0.05f, tl.x + s * 0.95f, tl.y - s * 0.05f, tl.x + s * 0.95f, c.y)
                lineTo(tl.x + s * 0.95f, tl.y + s * 0.95f)
                for (k in 3 downTo 0) {
                    val x = tl.x + s * (0.05f + 0.225f * k)
                    quadraticTo(x + s * 0.11f, tl.y + s * 0.8f + wob, x, tl.y + s * 0.95f)
                }
                close()
            }
            drawPath(body, Color.White.copy(alpha = 0.9f))
            eyes(c, s, size = 0.09f)
            drawOval(Color(0xFF3A3A5A), c + Offset(s * 0.02f, s * 0.12f), Size(s * 0.16f, s * 0.12f))
        }
        Skin.NINJA -> {
            drawRoundRect(Color(0xFF1A1A2A), tl, Size(s, s), CornerRadius(s * 0.25f))
            drawRect(Color(0xFFF2C79A), tl + Offset(0f, s * 0.3f), Size(s, s * 0.22f))
            for (dx in listOf(0.38f, 0.68f)) drawLine(Color.Black, tl + Offset(s * dx, s * 0.41f), tl + Offset(s * (dx + 0.12f), s * 0.41f), strokeWidth = line * 1.1f)
            // Stirnband-Enden flattern nach hinten
            val flap = sin(t * 12f) * s * 0.06f
            drawLine(Color(0xFFE03A3A), tl + Offset(0f, s * 0.24f), tl + Offset(-s * 0.3f, s * 0.15f + flap), strokeWidth = line * 1.4f)
            drawLine(Color(0xFFE03A3A), tl + Offset(0f, s * 0.28f), tl + Offset(-s * 0.28f, s * 0.3f - flap), strokeWidth = line * 1.4f)
            drawRect(Color(0xFFE03A3A), tl + Offset(0f, s * 0.22f), Size(s, s * 0.08f))
        }
        Skin.ASTRONAUT -> {
            drawRoundRect(Color(0xFFE8E8F0), tl, Size(s, s), CornerRadius(s * 0.35f))
            drawRoundRect(Brush.linearGradient(listOf(Color(0xFF1E3A8A), Color(0xFF6AC8FF)), tl, tl + Offset(s, s)), tl + Offset(s * 0.22f, s * 0.2f), Size(s * 0.72f, s * 0.45f), CornerRadius(s * 0.2f))
            drawOval(Color.White.copy(alpha = 0.6f), tl + Offset(s * 0.62f, s * 0.26f), Size(s * 0.18f, s * 0.08f))
            drawRect(Color(0xFFB0B0C0), tl + Offset(-s * 0.1f, s * 0.35f), Size(s * 0.12f, s * 0.4f))
            drawCircle(Color(0xFFFF4C6A), s * 0.05f, tl + Offset(s * 0.3f, s * 0.82f))
        }
        Skin.WATERMELON -> {
            val half = Path().apply { moveTo(tl.x, c.y - s * 0.1f); lineTo(tl.x + s, c.y - s * 0.1f); arcTo(androidx.compose.ui.geometry.Rect(tl.x, tl.y - s * 0.1f, tl.x + s, tl.y + s * 0.9f), 0f, 180f, false); close() }
            drawPath(half, Color(0xFF2E8A3A))
            val inner = Path().apply { moveTo(tl.x + s * 0.08f, c.y - s * 0.1f); lineTo(tl.x + s * 0.92f, c.y - s * 0.1f); arcTo(androidx.compose.ui.geometry.Rect(tl.x + s * 0.08f, tl.y - s * 0.02f, tl.x + s * 0.92f, tl.y + s * 0.82f), 0f, 180f, false); close() }
            drawPath(inner, Color(0xFFFF4C6A))
            for (dx in listOf(0.3f, 0.5f, 0.7f)) drawOval(Color.Black, tl + Offset(s * dx - s * 0.03f, s * 0.55f), Size(s * 0.06f, s * 0.09f))
        }
        Skin.STRAWBERRY -> {
            val berry = Path().apply {
                moveTo(c.x, tl.y + s); cubicTo(tl.x - s * 0.05f, tl.y + s * 0.5f, tl.x + s * 0.1f, tl.y + s * 0.15f, c.x, tl.y + s * 0.2f)
                cubicTo(tl.x + s * 0.9f, tl.y + s * 0.15f, tl.x + s * 1.05f, tl.y + s * 0.5f, c.x, tl.y + s); close()
            }
            drawPath(berry, Color(0xFFE8304A))
            for (k in 0 until 8) drawOval(Color(0xFFFFE08A), tl + Offset(s * (0.25f + (k % 4) * 0.15f), s * (0.38f + (k / 4) * 0.22f)), Size(s * 0.05f, s * 0.07f))
            for (k in -2..2) drawLine(Color(0xFF3A9A3A), Offset(c.x, tl.y + s * 0.2f), Offset(c.x + k * s * 0.12f, tl.y + s * (0.05f + abs(k) * 0.04f)), strokeWidth = line * 1.2f, cap = StrokeCap.Round)
        }
        Skin.DICE -> {
            drawRoundRect(Color.White, tl, Size(s, s), CornerRadius(s * 0.2f))
            drawRoundRect(Color(0xFFFF4C6A), tl, Size(s, s), CornerRadius(s * 0.2f), style = Stroke(line))
            val pip = s * 0.08f
            // Augenzahl wechselt im Takt
            val n = ((t * 2).toInt() % 6) + 1
            val pos = mapOf(
                1 to listOf(0.5f to 0.5f), 2 to listOf(0.28f to 0.28f, 0.72f to 0.72f), 3 to listOf(0.28f to 0.28f, 0.5f to 0.5f, 0.72f to 0.72f),
                4 to listOf(0.28f to 0.28f, 0.72f to 0.28f, 0.28f to 0.72f, 0.72f to 0.72f),
                5 to listOf(0.28f to 0.28f, 0.72f to 0.28f, 0.5f to 0.5f, 0.28f to 0.72f, 0.72f to 0.72f),
                6 to listOf(0.28f to 0.25f, 0.72f to 0.25f, 0.28f to 0.5f, 0.72f to 0.5f, 0.28f to 0.75f, 0.72f to 0.75f),
            )
            for ((px, py) in pos.getValue(n)) drawCircle(Color(0xFF1A1A2A), pip, tl + Offset(px * s, py * s))
        }
        Skin.FROG -> {
            for (side in listOf(-1f, 1f)) {
                val e = c + Offset((side * 0.22f + 0.06f) * s, -s * 0.32f)
                drawCircle(Color(0xFF4CC84C), s * 0.16f, e)
                drawCircle(Color.White, s * 0.11f, e)
                drawCircle(Color.Black, s * 0.055f, e + Offset(s * 0.03f, 0f))
            }
            drawOval(Color(0xFF4CC84C), tl + Offset(0f, s * 0.2f), Size(s, s * 0.8f))
            drawArc(Color(0xFF1A5A1A), 20f, 140f, false, tl + Offset(s * 0.25f, s * 0.35f), Size(s * 0.6f, s * 0.4f), style = Stroke(line))
            drawCircle(Color(0xFFFF8AB0).copy(alpha = 0.6f), s * 0.06f, tl + Offset(s * 0.8f, s * 0.6f))
        }
        Skin.PENGUIN -> {
            drawOval(Color(0xFF1A1A2A), tl, Size(s, s))
            drawOval(Color.White, tl + Offset(s * 0.25f, s * 0.2f), Size(s * 0.6f, s * 0.75f))
            eyes(c + Offset(s * 0.06f, -s * 0.02f), s, spread = 0.12f, size = 0.07f)
            val beak = Path().apply { moveTo(c.x + s * 0.12f, c.y + s * 0.02f); lineTo(c.x + s * 0.4f, c.y + s * 0.08f); lineTo(c.x + s * 0.12f, c.y + s * 0.14f); close() }
            drawPath(beak, Color(0xFFFFA21A))
        }
        else -> Unit
    }
}

// =====================================================================
// Schweife
// =====================================================================

private fun DrawScope.miniStar(c: Offset, r: Float, rot: Float, color: Color) {
    if (r <= 0.5f) return
    val p = Path()
    for (k in 0 until 10) {
        val a = (k * 36f + rot - 90f) * PI.toFloat() / 180f
        val rr = if (k % 2 == 0) r else r * 0.45f
        if (k == 0) p.moveTo(c.x + cos(a) * rr, c.y + sin(a) * rr) else p.lineTo(c.x + cos(a) * rr, c.y + sin(a) * rr)
    }
    p.close()
    drawPath(p, color)
}

fun DrawScope.drawTrailMore(trail: Trail, points: List<Offset>, s: Float, t: Float) {
    val n = points.size
    if (n < 2) return
    fun fade(i: Int) = 1f - i / n.toFloat()
    when (trail) {
        Trail.GOLD -> for (i in points.indices) {
            if (i % 3 != 1) continue
            val f = fade(i)
            val p = points[i] + Offset(0f, sin(i * 2.1f) * s * 0.2f)
            drawCircle(Color(0xFFFFD84A).copy(alpha = 0.3f * f), s * 0.28f * f, p)
            drawCircle(Color(0xFFFFD84A).copy(alpha = f), s * 0.14f * f, p)
        }
        Trail.BUBBLES -> for (i in points.indices) {
            if (i % 4 != 1) continue
            val f = fade(i)
            val p = points[i] + Offset(0f, -i * s * 0.03f + sin(t * 3f + i) * s * 0.1f)
            drawCircle(Color(0xFF8CF5FF).copy(alpha = 0.7f * f), s * (0.12f + 0.12f * (1f - f)), p, style = Stroke(2f))
            drawCircle(Color.White.copy(alpha = 0.7f * f), s * 0.03f, p - Offset(s * 0.04f, s * 0.04f))
        }
        Trail.LIGHTNING -> {
            val path = Path()
            for (i in points.indices step 2) {
                val jitter = if (i == 0) 0f else (sin(t * 40f + i * 7f)) * s * 0.25f
                val p = points[i] + Offset(0f, jitter)
                if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            drawPath(path, Color(0xFFFFE14A).copy(alpha = 0.35f), style = Stroke(s * 0.25f))
            drawPath(path, Color.White, style = Stroke(s * 0.07f))
        }
        Trail.SNOW -> for (i in points.indices) {
            if (i % 2 != 1) continue
            val f = fade(i)
            val p = points[i] + Offset(sin(i * 1.3f) * s * 0.15f, i * s * 0.02f)
            drawCircle(Color.White.copy(alpha = f), s * 0.07f * (0.5f + f), p)
        }
        Trail.LEAVES -> for (i in points.indices) {
            if (i % 3 != 2) continue
            val f = fade(i)
            val p = points[i] + Offset(0f, i * s * 0.025f)
            val a = t * 3f + i
            val leafColor = if (i % 2 == 0) Color(0xFF7CFF6A) else Color(0xFFFFA21A)
            drawOval(leafColor.copy(alpha = f), p - Offset(s * 0.12f * abs(cos(a)), s * 0.06f), Size(s * 0.24f * abs(cos(a)) + 1f, s * 0.12f))
        }
        Trail.NOTES -> for (i in points.indices) {
            if (i % 5 != 3) continue
            val f = fade(i)
            val p = points[i] + Offset(0f, sin(t * 4f + i) * s * 0.25f)
            val col = Color(0xFFFF7EC8).copy(alpha = f)
            drawOval(col, p - Offset(s * 0.1f, s * 0.06f), Size(s * 0.18f, s * 0.13f))
            drawLine(col, p + Offset(s * 0.07f, 0f), p + Offset(s * 0.07f, -s * 0.35f), strokeWidth = 2.5f)
            drawLine(col, p + Offset(s * 0.07f, -s * 0.35f), p + Offset(s * 0.18f, -s * 0.25f), strokeWidth = 2.5f)
        }
        Trail.PIXELS -> for (i in points.indices) {
            if (i % 2 != 0) continue
            val f = fade(i)
            val colors = listOf(Color(0xFF29F0FF), Color(0xFFFF2BD6), Color(0xFFFFE14A), Color(0xFF7CFF6A))
            val sz = s * 0.18f * (0.4f + 0.6f * f)
            val p = points[i] + Offset(0f, ((i * 37) % 5 - 2) * s * 0.08f)
            drawRect(colors[i % 4].copy(alpha = f), p - Offset(sz / 2, sz / 2), Size(sz, sz))
        }
        Trail.SMOKE -> for (i in points.indices.reversed()) {
            if (i % 2 != 0) continue
            val f = fade(i)
            drawCircle(Color(0xFF9A9AB0).copy(alpha = 0.3f * f), s * (0.15f + 0.35f * (1f - f)), points[i] + Offset(0f, -i * s * 0.015f))
        }
        Trail.CONFETTI -> for (i in points.indices) {
            val f = fade(i)
            val colors = listOf(Color(0xFFFF4C6A), Color(0xFFFFE14A), Color(0xFF29F0FF), Color(0xFF7CFF6A), Color(0xFFB45CFF))
            val p = points[i] + Offset(sin(i * 2.7f) * s * 0.3f, cos(i * 1.9f) * s * 0.3f + i * s * 0.015f)
            val a = t * 6f + i
            drawLine(colors[i % 5].copy(alpha = f), p, p + Offset(cos(a), sin(a)) * (s * 0.1f), strokeWidth = s * 0.06f)
        }
        Trail.LASER -> {
            for (i in 1 until n) {
                val f = fade(i)
                drawLine(Color(0xFF3DFF8B).copy(alpha = 0.3f * f), points[i - 1], points[i], strokeWidth = s * 0.4f * f)
                drawLine(Color.White.copy(alpha = f), points[i - 1], points[i], strokeWidth = s * 0.06f)
            }
        }
        Trail.PURPLE_FLAME -> for (i in points.indices.reversed()) {
            val f = fade(i)
            val flick = 0.8f + 0.2f * sin(t * 30f + i * 2f)
            val col = if (i < n / 3) Color(0xFFE0B0FF) else Color(0xFFB45CFF)
            drawCircle(col.copy(alpha = 0.5f * f), s * 0.4f * f * flick, points[i] + Offset(0f, -i * s * 0.02f))
        }
        Trail.ICE -> for (i in points.indices) {
            if (i % 3 != 0) continue
            val f = fade(i)
            val p = points[i]
            val r = s * 0.16f * f
            for (k in 0 until 3) {
                val a = k * PI.toFloat() / 3f + i
                drawLine(Color(0xFFB9F2FF).copy(alpha = f), p - Offset(cos(a), sin(a)) * r, p + Offset(cos(a), sin(a)) * r, strokeWidth = 2f)
            }
        }
        Trail.DOTS -> for (i in points.indices) {
            if (i % 3 != 0) continue
            drawCircle(Color(0xFF29F0FF).copy(alpha = fade(i)), s * 0.09f, points[i])
        }
        Trail.SPARKS -> for (i in points.indices) {
            val f = fade(i)
            val p = points[i] + Offset(sin(i * 3.3f + t * 5f) * s * 0.2f, cos(i * 2.2f + t * 5f) * s * 0.2f)
            miniStar(p, s * 0.1f * f, t * 200f + i * 30f, Color(0xFFFFF08A).copy(alpha = f))
        }
        Trail.RED_WHITE -> {
            for ((k, col) in listOf(Color(0xFFE8304A), Color.White).withIndex()) {
                val off = (k - 0.5f) * s * 0.18f
                for (i in 1 until n) {
                    drawLine(col.copy(alpha = 0.9f * fade(i)), points[i - 1] + Offset(0f, off), points[i] + Offset(0f, off), strokeWidth = s * 0.18f, cap = StrokeCap.Round)
                }
            }
        }
        else -> Unit
    }
}
