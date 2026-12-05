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
import de.spiel1.neonhop.GameWorld.Companion.GROUND_Y
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/*
 * Welten 16–20: Lava, China, Toiletten, Schlaf, Weihnachten.
 */

private fun pm(v: Float, m: Float) = ((v % m) + m) % m
private val BossRed = Color(0xFFFF2A4A)

private fun DrawScope.starsF(stars: List<Triple<Float, Float, Float>>, u: Float, t: Float, scroll: Float, alpha: Float, maxY: Float, color: Color = Color.White) {
    for ((sx, sy, depth) in stars) {
        val x = pm(sx * size.width - scroll * u * (0.05f + depth * 0.1f), size.width)
        val tw = 0.5f + 0.5f * sin(t * (1f + depth * 3f) + sx * 40f)
        drawCircle(color.copy(alpha = (0.2f + 0.6f * tw * depth) * alpha), 1f + depth * 2f, Offset(x, sy / 0.7f * maxY * u))
    }
}

private fun DrawScope.eyeF(center: Offset, eyeR: Float, l: BossLook, iris: Color = BossRed) {
    drawCircle(Color.White.copy(alpha = l.flicker), eyeR, center)
    val d = l.player - center
    val len = kotlin.math.sqrt(d.x * d.x + d.y * d.y).coerceAtLeast(1f)
    val pupil = center + d / len * (eyeR * 0.45f)
    drawCircle(iris, eyeR * (0.45f + 0.2f * l.charge), pupil)
    drawCircle(Color.White, eyeR * 0.12f, pupil - Offset(eyeR * 0.12f, eyeR * 0.12f))
}

// ---------------------------------------------------------------------
// Lava: Vulkane, Lavaflüsse, aufsteigende Glut
// ---------------------------------------------------------------------
internal fun DrawScope.lavaSky(u: Float, t: Float, scroll: Float, alpha: Float) {
    // Vulkane im Hintergrund mit glühendem Krater und Rauch
    val spacing = 1.1f * u
    var x = -pm(scroll * u * 0.15f, spacing) - spacing
    var i = 0
    while (x < size.width + spacing) {
        val h = (0.38f + 0.08f * (i % 2)) * u
        val top = GROUND_Y * u - h
        val volcano = Path().apply {
            moveTo(x - 0.35f * u, GROUND_Y * u); lineTo(x - 0.06f * u, top); lineTo(x + 0.06f * u, top); lineTo(x + 0.35f * u, GROUND_Y * u); close()
        }
        drawPath(volcano, Color(0xFF2A0E0A).copy(alpha = alpha))
        // Lavaströme an der Flanke
        drawLine(Color(0xFFFF5A1A).copy(alpha = 0.7f * alpha), Offset(x - 0.02f * u, top), Offset(x - 0.12f * u, top + h * 0.6f), strokeWidth = 4f)
        drawLine(Color(0xFFFF8A1A).copy(alpha = 0.6f * alpha), Offset(x + 0.03f * u, top), Offset(x + 0.1f * u, top + h * 0.45f), strokeWidth = 3f)
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFA21A).copy(alpha = 0.6f * alpha), Color.Transparent), Offset(x, top), 0.12f * u), 0.12f * u, Offset(x, top))
        for (k in 0 until 3) {
            val f = (t * 0.3f + k / 3f + i * 0.2f) % 1f
            drawCircle(Color(0xFF3A2A2A).copy(alpha = 0.5f * (1f - f) * alpha), (0.03f + 0.07f * f) * u, Offset(x + sin(f * 3f + i) * 0.04f * u, top - f * 0.3f * u))
        }
        x += spacing; i++
    }
    // aufsteigende Glutfunken
    for (k in 0 until 16) {
        val fx = pm(k * 0.21f * u - scroll * u * 0.3f + sin(t + k) * 0.02f * u, size.width)
        val fy = GROUND_Y * u - pm(t * (0.06f + 0.02f * (k % 3)) * u + k * 0.13f * u, GROUND_Y * u)
        drawCircle(Color(0xFFFFB04A).copy(alpha = (0.4f + 0.4f * sin(t * 6f + k)) * alpha), 2.5f, Offset(fx, fy))
    }
}

internal fun DrawScope.lavaGround(u: Float, t: Float, scroll: Float, alpha: Float) {
    val groundTop = GROUND_Y * u
    // dunkles Gestein mit glühenden Rissen
    drawRect(Color(0xFF1A0806).copy(alpha = alpha), Offset(0f, groundTop), Size(size.width, size.height - groundTop))
    for (row in 0 until 3) {
        val path = Path()
        var px = -pm(scroll * u * (1f + row * 0.1f), 0.35f * u) - 0.35f * u
        val y = groundTop + (0.05f + row * 0.06f) * u
        path.moveTo(px, y)
        while (px < size.width + 0.35f * u) {
            path.lineTo(px + 0.1f * u, y - 0.015f * u); path.lineTo(px + 0.2f * u, y + 0.01f * u); path.lineTo(px + 0.35f * u, y)
            px += 0.35f * u
        }
        val glow = 0.5f + 0.3f * sin(t * 2f + row)
        drawPath(path, Color(0xFFFF5A1A).copy(alpha = glow * alpha), style = Stroke(3f))
    }
    // Lavasee ganz unten, wabernd
    val lavaTop = groundTop + 0.17f * u
    drawRect(Brush.verticalGradient(listOf(Color(0xFFFF8A1A), Color(0xFFB3200A)), startY = lavaTop, endY = size.height), Offset(0f, lavaTop), Size(size.width, size.height - lavaTop), alpha = alpha)
    for (k in 0 until 6) {
        val bx = pm(k * 0.4f * u - scroll * u * 0.5f, size.width)
        val f = (t * 0.8f + k * 0.37f) % 1f
        drawCircle(Color(0xFFFFE08A).copy(alpha = (1f - f) * 0.7f * alpha), (0.008f + 0.012f * f) * u, Offset(bx, lavaTop + 0.02f * u))
    }
}

// ---------------------------------------------------------------------
// China: Nebelberge, Pagoden, rote Laternen, Kirschblüten
// ---------------------------------------------------------------------
internal fun DrawScope.chinaSky(u: Float, t: Float, scroll: Float, alpha: Float) {
    // große blasse Sonne
    val sun = Offset(size.width * 0.72f, 0.25f * u)
    drawCircle(Color(0xFFFF6A5A).copy(alpha = 0.75f * alpha), 0.13f * u, sun)
    // spitze Nebelberge in zwei Ebenen
    for (layer in 0..1) {
        val speed = if (layer == 0) 0.08f else 0.2f
        val col = if (layer == 0) Color(0xFF3A4A6A) else Color(0xFF243048)
        val spacing = (if (layer == 0) 0.5f else 0.7f) * u
        var x = -pm(scroll * u * speed, spacing) - spacing
        var i = 0
        while (x < size.width + spacing) {
            val h = (0.3f + 0.12f * ((i * 3 + layer) % 3) / 2f) * u * (if (layer == 0) 1.1f else 0.8f)
            val m = Path().apply {
                moveTo(x - spacing * 0.6f, GROUND_Y * u)
                quadraticTo(x - spacing * 0.15f, GROUND_Y * u - h * 0.6f, x, GROUND_Y * u - h)
                quadraticTo(x + spacing * 0.15f, GROUND_Y * u - h * 0.6f, x + spacing * 0.6f, GROUND_Y * u); close()
            }
            drawPath(m, col.copy(alpha = alpha))
            x += spacing; i++
        }
        // Nebelband
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFFB0C0E0).copy(alpha = 0.18f * alpha), Color.Transparent), startY = GROUND_Y * u - 0.2f * u - layer * 0.08f * u, endY = GROUND_Y * u - layer * 0.08f * u), Offset(0f, GROUND_Y * u - 0.2f * u - layer * 0.08f * u), Size(size.width, 0.2f * u))
    }
    // Pagode
    val ps = 1.4f * u
    var px = -pm(scroll * u * 0.3f, ps) - ps
    while (px < size.width + ps) {
        val base = GROUND_Y * u
        for (lvl in 0 until 4) {
            val w = (0.22f - lvl * 0.04f) * u
            val y = base - (lvl + 1) * 0.07f * u
            drawRect(Color(0xFF6A1A1A).copy(alpha = alpha), Offset(px - w * 0.35f, y), Size(w * 0.7f, 0.07f * u))
            drawPath(Path().apply { moveTo(px - w * 0.6f, y + 0.01f * u); quadraticTo(px, y - 0.04f * u, px + w * 0.6f, y + 0.01f * u); lineTo(px + w * 0.5f, y); lineTo(px - w * 0.5f, y); close() }, Color(0xFF1A1A2A).copy(alpha = alpha))
            drawRect(Color(0xFFFFD08A).copy(alpha = 0.5f * alpha), Offset(px - w * 0.08f, y + 0.025f * u), Size(w * 0.16f, 0.025f * u))
        }
        px += ps
    }
    // Laternen an einer Schnur
    val lineY = 0.08f * u
    val ls = 0.35f * u
    var lx = -pm(scroll * u * 0.6f, ls) - ls
    var k = 0
    while (lx < size.width + ls) {
        val sway = sin(t * 1.5f + k) * 0.01f * u
        val c = Offset(lx + sway, lineY + 0.06f * u)
        drawLine(Color(0xFF3A2A1A).copy(alpha = alpha), Offset(lx, lineY), c, strokeWidth = 1.5f)
        drawCircle(Color(0xFFFF2A2A).copy(alpha = 0.25f * alpha), 0.05f * u, c)
        drawOval(Color(0xFFE8202A).copy(alpha = alpha), c - Offset(0.025f * u, 0.03f * u), Size(0.05f * u, 0.06f * u))
        drawRect(Color(0xFFFFD84A).copy(alpha = alpha), c - Offset(0.012f * u, 0.035f * u), Size(0.024f * u, 0.008f * u))
        drawLine(Color(0xFFFFD84A).copy(alpha = alpha), c + Offset(0f, 0.03f * u), c + Offset(0f, 0.05f * u), strokeWidth = 2f)
        lx += ls; k++
    }
    // Kirschblüten-Blätter
    for (j in 0 until 14) {
        val x = pm(j * 0.19f * u - scroll * u * 0.4f + t * 0.03f * u, size.width)
        val y = pm(j * 0.11f * u + t * 0.05f * u, GROUND_Y * u)
        rotate(t * 60f + j * 30f, Offset(x, y)) { drawOval(Color(0xFFFFB3D0).copy(alpha = 0.8f * alpha), Offset(x - 4f, y - 2f), Size(8f, 4f)) }
    }
}

internal fun DrawScope.chinaGround(u: Float, scroll: Float, alpha: Float) {
    val groundTop = GROUND_Y * u
    drawRect(Color(0xFF3A2A1E).copy(alpha = alpha), Offset(0f, groundTop), Size(size.width, size.height - groundTop))
    // Steinplatten-Weg mit roter Kante
    val tile = 0.15f * u
    var x = -pm(scroll * u, tile)
    while (x < size.width + tile) {
        drawRect(Color(0xFF6A5A4A).copy(alpha = alpha), Offset(x + 2f, groundTop + 0.02f * u), Size(tile - 4f, 0.06f * u))
        x += tile
    }
    drawLine(Color(0xFFE8202A).copy(alpha = alpha), Offset(0f, groundTop + 1f), Offset(size.width, groundTop + 1f), strokeWidth = 4f)
}

// ---------------------------------------------------------------------
// Toiletten: Fliesenwand, Klopapier, Saugglocken, Seifenblasen
// ---------------------------------------------------------------------
internal fun DrawScope.toiletSky(u: Float, t: Float, scroll: Float, alpha: Float) {
    // Fliesenwand
    val tile = 0.09f * u
    var x = -pm(scroll * u * 0.3f, tile)
    while (x < size.width) {
        var y = 0f
        while (y < GROUND_Y * u) {
            drawRect(Color(0xFF9AD8E8).copy(alpha = 0.18f * alpha), Offset(x + 2f, y + 2f), Size(tile - 4f, tile - 4f))
            y += tile
        }
        x += tile
    }
    // Spiegel und Waschbecken / Klopapierrollen an der Wand
    val s = 0.9f * u
    var wx = -pm(scroll * u * 0.3f, s) - s
    var i = 0
    while (wx < size.width + s) {
        if (i % 2 == 0) {
            drawRoundRect(Color(0xFFCFEFFF).copy(alpha = 0.35f * alpha), Offset(wx, 0.15f * u), Size(0.2f * u, 0.25f * u), CornerRadius(12f))
            drawLine(Color.White.copy(alpha = 0.5f * alpha), Offset(wx + 0.03f * u, 0.2f * u), Offset(wx + 0.08f * u, 0.17f * u), strokeWidth = 4f)
        } else {
            for (k in 0 until 3) {
                val c = Offset(wx + k * 0.07f * u, GROUND_Y * u - 0.32f * u)
                drawRect(Color.White.copy(alpha = 0.85f * alpha), c, Size(0.05f * u, 0.07f * u))
                drawOval(Color(0xFFDDDDDD).copy(alpha = alpha), Offset(c.x, c.y - 0.01f * u), Size(0.05f * u, 0.02f * u))
                drawOval(Color(0xFF9A9A9A).copy(alpha = alpha), Offset(c.x + 0.015f * u, c.y - 0.006f * u), Size(0.02f * u, 0.012f * u))
            }
        }
        wx += s; i++
    }
    // Seifenblasen steigen auf
    for (k in 0 until 10) {
        val bx = pm(k * 0.31f * u - scroll * u * 0.2f + sin(t + k) * 0.03f * u, size.width)
        val by = GROUND_Y * u - pm(t * 0.05f * u + k * 0.09f * u, GROUND_Y * u)
        val r = (0.012f + 0.01f * (k % 3)) * u
        drawCircle(Color.hsv((k * 40f + t * 30f) % 360f, 0.4f, 1f, 0.5f * alpha), r, Offset(bx, by), style = Stroke(2f))
        drawCircle(Color.White.copy(alpha = 0.6f * alpha), r * 0.25f, Offset(bx - r * 0.35f, by - r * 0.35f))
    }
}

internal fun DrawScope.toiletGround(u: Float, scroll: Float, alpha: Float) {
    val groundTop = GROUND_Y * u
    // Schachbrett-Fliesen
    val tile = 0.08f * u
    var x = -pm(scroll * u, tile * 2) - tile * 2
    var col = 0
    while (x < size.width + tile) {
        var y = groundTop
        var row = 0
        while (y < size.height) {
            drawRect((if ((col + row) % 2 == 0) Color(0xFFEAEAF0) else Color(0xFF2A2A3A)).copy(alpha = alpha), Offset(x, y), Size(tile, tile))
            y += tile; row++
        }
        x += tile; col++
    }
    // Saugglocken stehen am Rand
    val ps = 1.3f * u
    var px = -pm(scroll * u, ps) + 0.4f * u
    while (px < size.width + ps) {
        drawLine(Color(0xFF8A5A2A).copy(alpha = alpha), Offset(px, groundTop - 0.02f * u), Offset(px, groundTop - 0.15f * u), strokeWidth = 0.012f * u)
        drawArc(Color(0xFFE8202A).copy(alpha = alpha), 180f, 180f, true, Offset(px - 0.04f * u, groundTop - 0.04f * u), Size(0.08f * u, 0.07f * u))
        px += ps
    }
}

// ---------------------------------------------------------------------
// Schlaf: Nachthimmel mit Mond, Wolken, springende Schäfchen, Zzz
// ---------------------------------------------------------------------
internal fun DrawScope.sleepSky(stars: List<Triple<Float, Float, Float>>, u: Float, t: Float, scroll: Float, alpha: Float) {
    starsF(stars, u, t, scroll * 0.3f, alpha, 0.6f, Color(0xFFFFF6C0))
    // Mondsichel mit Schlafmütze
    val m = Offset(size.width * 0.78f, 0.22f * u)
    drawCircle(Color(0xFFFFF0A0).copy(alpha = 0.25f * alpha), 0.15f * u, m)
    drawCircle(Color(0xFFFFF0A0).copy(alpha = alpha), 0.09f * u, m)
    drawCircle(Color(0xFF1A1440).copy(alpha = alpha), 0.08f * u, m + Offset(0.04f * u, -0.02f * u))
    drawArc(Color(0xFF3A2A1A).copy(alpha = alpha), 20f, 140f, false, Offset(m.x - 0.07f * u, m.y - 0.02f * u), Size(0.06f * u, 0.03f * u), style = Stroke(3f))
    // weiche Wolken
    for (k in 0 until 5) {
        val x = pm(k * 0.6f * u - scroll * u * 0.07f, size.width + 0.5f * u) - 0.25f * u
        val y = (0.35f + 0.08f * (k % 3)) * u
        for ((dx, rr) in listOf(0f to 0.05f, 0.06f to 0.065f, 0.13f to 0.05f)) drawCircle(Color(0xFF6A6AB0).copy(alpha = 0.35f * alpha), rr * u, Offset(x + dx * u, y))
    }
    // Schäfchen hüpfen über einen Zaun
    val fs = 0.9f * u
    var fx = -pm(scroll * u * 0.35f, fs) - fs
    var i = 0
    while (fx < size.width + fs) {
        val fenceX = fx + 0.3f * u
        for (k in 0 until 3) drawLine(Color(0xFFB08A5A).copy(alpha = alpha), Offset(fenceX + k * 0.03f * u, GROUND_Y * u), Offset(fenceX + k * 0.03f * u, GROUND_Y * u - 0.08f * u), strokeWidth = 3f)
        drawLine(Color(0xFFB08A5A).copy(alpha = alpha), Offset(fenceX - 0.01f * u, GROUND_Y * u - 0.06f * u), Offset(fenceX + 0.07f * u, GROUND_Y * u - 0.06f * u), strokeWidth = 3f)
        val ph = (t * 0.6f + i * 0.5f) % 1f
        val sx = fenceX - 0.15f * u + ph * 0.36f * u
        val sy = GROUND_Y * u - 0.03f * u - sin(ph * PI.toFloat()) * 0.12f * u
        for ((dx, dy) in listOf(-0.02f to 0f, 0f to -0.012f, 0.02f to 0f, 0f to 0.008f)) drawCircle(Color.White.copy(alpha = alpha), 0.02f * u, Offset(sx + dx * u, sy + dy * u))
        drawOval(Color(0xFF2A2A3A).copy(alpha = alpha), Offset(sx + 0.025f * u, sy - 0.015f * u), Size(0.022f * u, 0.016f * u))
        fx += fs; i++
    }
    // Zzz steigen auf
    for (k in 0 until 3) {
        val f = (t * 0.25f + k / 3f) % 1f
        val p = Offset(size.width * 0.3f + f * 0.1f * u, 0.4f * u - f * 0.3f * u)
        val z = 0.02f * u * (0.6f + f)
        val path = Path().apply { moveTo(p.x, p.y); lineTo(p.x + z, p.y); lineTo(p.x, p.y + z); lineTo(p.x + z, p.y + z) }
        drawPath(path, Color.White.copy(alpha = (1f - f) * 0.8f * alpha), style = Stroke(3f))
    }
}

internal fun DrawScope.sleepGround(u: Float, scroll: Float, alpha: Float) {
    val groundTop = GROUND_Y * u
    // Bettdecke mit Karomuster
    drawRect(Color(0xFF3A2A6A).copy(alpha = alpha), Offset(0f, groundTop), Size(size.width, size.height - groundTop))
    val c = 0.1f * u
    var x = -pm(scroll * u, c)
    while (x < size.width) { drawLine(Color(0xFF6A5AB0).copy(alpha = 0.5f * alpha), Offset(x, groundTop), Offset(x, size.height), strokeWidth = 2f); x += c }
    var y = groundTop + c / 2
    while (y < size.height) { drawLine(Color(0xFF6A5AB0).copy(alpha = 0.5f * alpha), Offset(0f, y), Offset(size.width, y), strokeWidth = 2f); y += c }
    // Kissenkante
    drawRoundRect(Color(0xFFE8E0FF).copy(alpha = 0.9f * alpha), Offset(-10f, groundTop - 4f), Size(size.width + 20f, 0.02f * u), CornerRadius(10f))
}

// ---------------------------------------------------------------------
// Weihnachten: verschneites Dorf, Tannen mit Lichterketten, Geschenke, Schneefall
// ---------------------------------------------------------------------
internal fun DrawScope.christmasSky(stars: List<Triple<Float, Float, Float>>, u: Float, t: Float, scroll: Float, alpha: Float) {
    starsF(stars, u, t, scroll, alpha * 0.6f, 0.4f)
    // Häuser mit Schneedächern und warmen Fenstern
    val hs = 0.5f * u
    var hx = -pm(scroll * u * 0.15f, hs) - hs
    var i = 0
    while (hx < size.width + hs) {
        val w = 0.3f * u
        val h = (0.12f + 0.04f * (i % 2)) * u
        val top = GROUND_Y * u - h
        drawRect(Color(0xFF3A2030).copy(alpha = alpha), Offset(hx, top), Size(w, h))
        drawPath(Path().apply { moveTo(hx - 0.02f * u, top); lineTo(hx + w / 2, top - 0.08f * u); lineTo(hx + w + 0.02f * u, top); close() }, Color.White.copy(alpha = 0.9f * alpha))
        for (k in 0..1) drawRect(Color(0xFFFFD08A).copy(alpha = (0.6f + 0.2f * sin(t + i + k)) * alpha), Offset(hx + (0.05f + k * 0.14f) * u, top + 0.03f * u), Size(0.06f * u, 0.05f * u))
        hx += hs; i++
    }
    // Tannen mit blinkenden Lichtern
    val ts = 0.55f * u
    var tx = -pm(scroll * u * 0.4f, ts) - ts
    var j = 0
    while (tx < size.width + ts) {
        val base = GROUND_Y * u
        for (lvl in 0 until 3) {
            val w = (0.14f - lvl * 0.035f) * u
            val y = base - lvl * 0.07f * u
            drawPath(Path().apply { moveTo(tx - w, y); lineTo(tx, y - 0.11f * u); lineTo(tx + w, y); close() }, Color(0xFF1E5A2A).copy(alpha = alpha))
            drawPath(Path().apply { moveTo(tx - w * 0.8f, y - 0.01f * u); lineTo(tx, y - 0.1f * u); lineTo(tx - w * 0.2f, y - 0.01f * u); close() }, Color.White.copy(alpha = 0.6f * alpha))
        }
        val lights = listOf(Color(0xFFFF2A4A), Color(0xFFFFD84A), Color(0xFF29F0FF), Color(0xFF7CFF6A))
        for (k in 0 until 7) {
            val on = ((t * 3f).toInt() + k + j) % 3 != 0
            val ly = base - 0.03f * u - k * 0.03f * u
            val lxo = sin(k * 2.1f) * (0.09f - k * 0.011f) * u
            drawCircle(lights[(k + j) % 4].copy(alpha = (if (on) 1f else 0.3f) * alpha), 3.5f, Offset(tx + lxo, ly))
        }
        // Stern an der Spitze
        val sp = Offset(tx, base - 0.25f * u)
        val star = Path()
        for (k in 0 until 10) {
            val a = (k * 36f - 90f) * PI.toFloat() / 180f
            val rr = if (k % 2 == 0) 0.02f * u else 0.009f * u
            if (k == 0) star.moveTo(sp.x + cos(a) * rr, sp.y + sin(a) * rr) else star.lineTo(sp.x + cos(a) * rr, sp.y + sin(a) * rr)
        }
        star.close()
        drawPath(star, Color(0xFFFFD84A).copy(alpha = alpha))
        tx += ts; j++
    }
    // Schneefall
    for ((sx, sy, depth) in stars) {
        val fx = pm(sx * size.width - scroll * u * 0.3f * depth + sin(t + sy * 10f) * 0.02f * u, size.width)
        val fy = pm(sy * size.height + t * (0.05f + 0.08f * depth) * u, size.height)
        drawCircle(Color.White.copy(alpha = (0.4f + 0.4f * depth) * alpha), 1.5f + depth * 2f, Offset(fx, fy))
    }
}

internal fun DrawScope.christmasGround(u: Float, scroll: Float, alpha: Float) {
    val groundTop = GROUND_Y * u
    drawRect(Brush.verticalGradient(listOf(Color(0xFFF0F6FF), Color(0xFFB8C8E8)), startY = groundTop, endY = size.height), Offset(0f, groundTop), Size(size.width, size.height - groundTop), alpha = alpha)
    // Geschenke im Schnee
    val gs = 0.9f * u
    var gx = -pm(scroll * u, gs) + 0.3f * u
    var i = 0
    val colors = listOf(Color(0xFFE8202A), Color(0xFF2A8A3A), Color(0xFF3A6AFF))
    while (gx < size.width + gs) {
        val c = colors[((i % 3) + 3) % 3]
        val top = groundTop + 0.03f * u
        drawRect(c.copy(alpha = alpha), Offset(gx, top), Size(0.06f * u, 0.05f * u))
        drawRect(Color(0xFFFFD84A).copy(alpha = alpha), Offset(gx + 0.025f * u, top), Size(0.01f * u, 0.05f * u))
        drawRect(Color(0xFFFFD84A).copy(alpha = alpha), Offset(gx, top + 0.02f * u), Size(0.06f * u, 0.01f * u))
        gx += gs; i++
    }
}

// ---------------------------------------------------------------------
// Endgegner
// ---------------------------------------------------------------------

/** Lava: der Magma-Golem – glühender Felsklumpen mit Lavaadern, tropft. */
internal fun DrawScope.magmaBoss(l: BossLook) {
    val c = l.c; val r = l.r; val t = l.t
    val rock = Path()
    for (k in 0 until 9) {
        val a = k / 9f * 2f * PI.toFloat()
        val rr = r * (0.85f + 0.12f * sin(k * 2.7f))
        if (k == 0) rock.moveTo(c.x + cos(a) * rr, c.y + sin(a) * rr) else rock.lineTo(c.x + cos(a) * rr, c.y + sin(a) * rr)
    }
    rock.close()
    drawPath(rock, Color(0xFF2A1410).copy(alpha = l.flicker))
    // Lavaadern pulsieren, heller beim Laden
    val glow = 0.6f + 0.4f * sin(t * 4f) + 0.4f * l.charge
    for (k in 0 until 5) {
        val a = k * 1.3f
        drawLine(Color(0xFFFF7A1A).copy(alpha = glow.coerceAtMost(1f) * l.flicker), c + Offset(cos(a), sin(a)) * (r * 0.2f), c + Offset(cos(a + 0.3f), sin(a + 0.3f)) * (r * 0.85f), strokeWidth = 5f)
    }
    drawPath(rock, Color(0xFFFF5A1A).copy(alpha = 0.8f * l.flicker), style = Stroke(4f))
    // Lavatropfen
    val f = (t * 1.2f) % 1f
    drawCircle(Color(0xFFFFA21A).copy(alpha = (1f - f) * l.flicker), r * 0.1f, c + Offset(r * 0.3f, r * (0.85f + f * 1.2f)))
    eyeF(c + Offset(-r * 0.25f, -r * 0.15f), r * 0.22f, l, iris = Color(0xFFFF5A1A))
    eyeF(c + Offset(r * 0.25f, -r * 0.2f), r * 0.17f, l, iris = Color(0xFFFF5A1A))
}

/** China: der Glücksdrache – roter Drachenkopf mit goldenen Hörnern und wehenden Barteln. */
internal fun DrawScope.dragonBoss(l: BossLook) {
    val c = l.c; val r = l.r; val t = l.t
    // Schlängelnder Körper hinter dem Kopf
    val body = Path()
    for (k in 0..20) {
        val f = k / 20f
        val p = c + Offset(r * (0.3f + f * 1.6f), sin(f * 6f - t * 3f) * r * 0.35f + r * 0.3f)
        if (k == 0) body.moveTo(p.x, p.y) else body.lineTo(p.x, p.y)
    }
    drawPath(body, Color(0xFFC81A1A).copy(alpha = l.flicker), style = Stroke(r * 0.35f, cap = StrokeCap.Round))
    drawPath(body, Color(0xFFFFD84A).copy(alpha = 0.7f * l.flicker), style = Stroke(r * 0.06f, cap = StrokeCap.Round))
    // Kopf
    drawRoundRect(Color(0xFFE8202A).copy(alpha = l.flicker), Offset(c.x - r * 0.9f, c.y - r * 0.5f), Size(r * 1.4f, r * 0.9f), CornerRadius(r * 0.35f))
    // Maul (öffnet sich beim Laden)
    val open = r * 0.15f * l.charge
    drawRoundRect(Color(0xFFE8202A).copy(alpha = l.flicker), Offset(c.x - r * 1.15f, c.y - r * 0.05f + open), Size(r * 0.7f, r * 0.3f), CornerRadius(r * 0.12f))
    drawRect(Color(0xFF3A0A0A).copy(alpha = l.flicker), Offset(c.x - r * 1.1f, c.y - r * 0.02f), Size(r * 0.6f, open + 2f))
    // Hörner
    for (side in listOf(-0.2f, 0.25f)) drawLine(Color(0xFFFFD84A).copy(alpha = l.flicker), c + Offset(side * r, -r * 0.45f), c + Offset(side * r + r * 0.25f, -r * 0.95f), strokeWidth = r * 0.1f, cap = StrokeCap.Round)
    // Barteln wehen
    for (k in 0..1) {
        val p = Path().apply {
            moveTo(c.x - r * 1.0f, c.y + r * 0.05f * k)
            quadraticTo(c.x - r * 1.4f, c.y + r * (0.3f + 0.2f * sin(t * 3f + k)), c.x - r * 1.7f, c.y + r * (0.15f + 0.3f * sin(t * 2f + k)))
        }
        drawPath(p, Color(0xFFFFD84A).copy(alpha = l.flicker), style = Stroke(3f))
    }
    // Mähne
    for (k in 0 until 5) drawCircle(Color(0xFFFFA21A).copy(alpha = l.flicker), r * 0.14f, c + Offset(r * (0.5f + 0.02f * k), -r * 0.4f + k * r * 0.2f))
    eyeF(c + Offset(-r * 0.35f, -r * 0.18f), r * 0.17f, l, iris = Color(0xFF1A1A1A))
}

/** Toiletten: der Klopapier-Riese – eine riesige Rolle, die sich abrollt. */
internal fun DrawScope.paperBoss(l: BossLook) {
    val c = l.c; val r = l.r; val t = l.t
    // abgerolltes Papier flattert nach links
    val strip = Path().apply {
        moveTo(c.x - r * 0.75f, c.y + r * 0.4f)
        for (k in 1..12) {
            val f = k / 12f
            lineTo(c.x - r * (0.75f + f * 1.4f), c.y + r * (0.4f + f * 0.6f) + sin(f * 8f + t * 6f) * r * 0.08f)
        }
        lineTo(c.x - r * 2.15f, c.y + r * 1.15f)
        for (k in 12 downTo 1) {
            val f = k / 12f
            lineTo(c.x - r * (0.75f + f * 1.4f), c.y + r * (0.65f + f * 0.6f) + sin(f * 8f + t * 6f) * r * 0.08f)
        }
        close()
    }
    drawPath(strip, Color.White.copy(alpha = 0.95f * l.flicker))
    // Rolle (Zylinder)
    drawRect(Color(0xFFF4F4F8).copy(alpha = l.flicker), Offset(c.x - r * 0.75f, c.y - r * 0.6f), Size(r * 1.5f, r * 1.2f))
    for (k in 1..4) drawLine(Color(0xFFD0D0DA).copy(alpha = l.flicker), Offset(c.x - r * 0.75f + k * r * 0.3f, c.y - r * 0.6f), Offset(c.x - r * 0.75f + k * r * 0.3f, c.y + r * 0.6f), strokeWidth = 1.5f)
    drawOval(Color.White.copy(alpha = l.flicker), Offset(c.x - r * 0.75f, c.y - r * 0.8f), Size(r * 1.5f, r * 0.4f))
    drawOval(Color(0xFF9A8A6A).copy(alpha = l.flicker), Offset(c.x - r * 0.2f, c.y - r * 0.7f), Size(r * 0.4f, r * 0.2f))
    // Gesicht
    eyeF(c + Offset(-r * 0.3f, -r * 0.1f), r * 0.2f, l, iris = Color(0xFF3A6AFF))
    eyeF(c + Offset(r * 0.25f, -r * 0.1f), r * 0.2f, l, iris = Color(0xFF3A6AFF))
    drawArc(Color(0xFF3A2A2A).copy(alpha = l.flicker), 200f, 140f, false, Offset(c.x - r * 0.3f, c.y + r * 0.15f), Size(r * 0.6f, r * 0.3f), style = Stroke(4f))
}

/** Schlaf: der Wecker – klingelt und hüpft, bevor er schießt. */
internal fun DrawScope.alarmBoss(l: BossLook) {
    val c = l.c; val r = l.r; val t = l.t
    val ring = l.charge > 0f
    val jiggle = if (ring) sin(t * 60f) * r * 0.06f else 0f
    val cc = c + Offset(jiggle, 0f)
    // Füße
    for (side in listOf(-1f, 1f)) drawLine(Color(0xFF8A8A9A).copy(alpha = l.flicker), cc + Offset(side * r * 0.5f, r * 0.75f), cc + Offset(side * r * 0.75f, r * 1.05f), strokeWidth = r * 0.12f, cap = StrokeCap.Round)
    // Glocken oben
    for (side in listOf(-1f, 1f)) {
        val bc = cc + Offset(side * r * 0.6f, -r * 0.85f)
        drawArc(Color(0xFFFFD84A).copy(alpha = l.flicker), 180f, 180f, true, bc - Offset(r * 0.3f, r * 0.25f), Size(r * 0.6f, r * 0.5f))
        if (ring) for (k in 0..1) drawArc(Color.White.copy(alpha = 0.7f * l.flicker), 200f, 140f, false, bc - Offset(r * (0.45f + k * 0.15f), r * (0.35f + k * 0.12f)), Size(r * (0.9f + k * 0.3f), r * (0.7f + k * 0.24f)), style = Stroke(2.5f))
    }
    // Gehäuse
    drawCircle(Color(0xFFE8202A).copy(alpha = l.flicker), r * 0.85f, cc)
    drawCircle(Color(0xFFF8F4E8).copy(alpha = l.flicker), r * 0.7f, cc)
    for (k in 0 until 12) {
        val a = k * PI.toFloat() / 6f
        drawLine(Color(0xFF3A3A4A).copy(alpha = l.flicker), cc + Offset(cos(a), sin(a)) * (r * 0.58f), cc + Offset(cos(a), sin(a)) * (r * 0.66f), strokeWidth = if (k % 3 == 0) 4f else 2f)
    }
    // Zeiger drehen sich
    val minute = t * 2f
    val hour = t * 0.2f
    drawLine(Color(0xFF1A1A2A).copy(alpha = l.flicker), cc, cc + Offset(cos(minute), sin(minute)) * (r * 0.5f), strokeWidth = 3f)
    drawLine(Color(0xFF1A1A2A).copy(alpha = l.flicker), cc, cc + Offset(cos(hour), sin(hour)) * (r * 0.32f), strokeWidth = 5f)
    // grimmige Augen über dem Zifferblatt
    eyeF(cc + Offset(-r * 0.28f, -r * 0.28f), r * 0.14f, l)
    eyeF(cc + Offset(r * 0.28f, -r * 0.28f), r * 0.14f, l)
}

/** Weihnachten: der Riesen-Schneemann – mit Zylinder, Karottennase und Schal. */
internal fun DrawScope.snowmanBoss(l: BossLook) {
    val c = l.c; val r = l.r; val t = l.t
    // Körperkugeln
    drawCircle(Color(0xFFF0F6FF).copy(alpha = l.flicker), r * 0.75f, c + Offset(0f, r * 0.55f))
    drawCircle(Color(0xFFF8FBFF).copy(alpha = l.flicker), r * 0.55f, c - Offset(0f, r * 0.35f))
    drawCircle(Color(0xFFB8C8E8).copy(alpha = 0.6f * l.flicker), r * 0.75f, c + Offset(0f, r * 0.55f), style = Stroke(3f))
    // Knöpfe
    for (k in 0..2) drawCircle(Color(0xFF1A1A2A).copy(alpha = l.flicker), r * 0.06f, c + Offset(0f, r * (0.3f + k * 0.22f)))
    // Schal weht
    drawRect(Color(0xFFE8202A).copy(alpha = l.flicker), Offset(c.x - r * 0.5f, c.y - r * 0.05f), Size(r, r * 0.14f))
    val wave = sin(t * 5f) * r * 0.08f
    drawPath(Path().apply { moveTo(c.x + r * 0.3f, c.y); quadraticTo(c.x + r * 0.7f, c.y + r * 0.2f + wave, c.x + r * 0.95f, c.y + r * 0.1f - wave); lineTo(c.x + r * 0.9f, c.y + r * 0.25f); quadraticTo(c.x + r * 0.6f, c.y + r * 0.35f, c.x + r * 0.25f, c.y + r * 0.12f); close() }, Color(0xFFE8202A).copy(alpha = l.flicker))
    // Zylinder
    drawRect(Color(0xFF1A1A2A).copy(alpha = l.flicker), Offset(c.x - r * 0.55f, c.y - r * 0.85f), Size(r * 1.1f, r * 0.1f))
    drawRect(Color(0xFF1A1A2A).copy(alpha = l.flicker), Offset(c.x - r * 0.35f, c.y - r * 1.3f), Size(r * 0.7f, r * 0.48f))
    drawRect(Color(0xFF2A8A3A).copy(alpha = l.flicker), Offset(c.x - r * 0.35f, c.y - r * 0.95f), Size(r * 0.7f, r * 0.08f))
    // Karottennase zeigt zum Spieler (nach links)
    drawPath(Path().apply { moveTo(c.x - r * 0.05f, c.y - r * 0.38f); lineTo(c.x - r * 0.55f, c.y - r * 0.3f); lineTo(c.x - r * 0.05f, c.y - r * 0.26f); close() }, Color(0xFFFF8A1A).copy(alpha = l.flicker))
    eyeF(c + Offset(-r * 0.22f, -r * 0.5f), r * 0.11f, l, iris = Color(0xFF1A1A2A))
    eyeF(c + Offset(r * 0.18f, -r * 0.5f), r * 0.11f, l, iris = Color(0xFF1A1A2A))
    // Schneeflocken wirbeln beim Laden
    if (l.charge > 0f) for (k in 0 until 8) {
        val a = k * PI.toFloat() / 4f + t * 2f
        drawCircle(Color.White.copy(alpha = l.charge * l.flicker), 4f, c + Offset(cos(a), sin(a)) * (r * 1.2f))
    }
}
