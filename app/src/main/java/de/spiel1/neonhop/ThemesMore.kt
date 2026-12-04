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
 * Welten 9–15: eigene Designs im Stil bekannter Spiele, Sportvereine und Internet-Trends.
 * Bewusst ohne fremde Namen, Figuren, Logos oder Grafiken.
 */

private fun pm(v: Float, m: Float) = ((v % m) + m) % m
private val Gold = Color(0xFFFFD84A)
private val BossRed = Color(0xFFFF2A4A)

private fun DrawScope.stars(stars: List<Triple<Float, Float, Float>>, u: Float, t: Float, scroll: Float, alpha: Float, maxY: Float) {
    for ((sx, sy, depth) in stars) {
        val x = pm(sx * size.width - scroll * u * (0.05f + depth * 0.1f), size.width)
        val tw = 0.5f + 0.5f * sin(t * (1f + depth * 3f) + sx * 40f)
        drawCircle(Color.White.copy(alpha = (0.2f + 0.5f * tw * depth) * alpha), 1f + depth * 2f, Offset(x, sy / 0.7f * maxY * u))
    }
}

/** Rasen mit gemähten Streifen und weißen Linien (Sportplatz, Stadion). */
private fun DrawScope.pitch(u: Float, scroll: Float, alpha: Float, dark: Color, light: Color) {
    val groundTop = GROUND_Y * u
    val stripe = 0.25f * u
    var x = -pm(scroll * u, stripe * 2) - stripe * 2
    while (x < size.width + stripe * 2) {
        drawRect(light.copy(alpha = alpha), Offset(x, groundTop), Size(stripe, size.height - groundTop))
        drawRect(dark.copy(alpha = alpha), Offset(x + stripe, groundTop), Size(stripe, size.height - groundTop))
        x += stripe * 2
    }
    drawLine(Color.White.copy(alpha = 0.8f * alpha), Offset(0f, groundTop + 0.05f * u), Offset(size.width, groundTop + 0.05f * u), strokeWidth = 3f)
    val circleX = size.width * 0.5f - pm(scroll * u, 3f * u) + 1.5f * u
    drawArc(Color.White.copy(alpha = 0.6f * alpha), 0f, 180f, false, Offset(circleX - 0.3f * u, groundTop + 0.05f * u - 0.08f * u), Size(0.6f * u, 0.16f * u), style = Stroke(3f))
}

// ---------------------------------------------------------------------
// Kulissen
// ---------------------------------------------------------------------

/** Blocksturz: Spielfeld-Gitter, bunte Blockformen stapeln sich, eine fällt gerade. */
internal fun DrawScope.blockfallSky(u: Float, t: Float, scroll: Float, alpha: Float) {
    val cell = 0.05f * u
    val colors = listOf(Color(0xFF29F0FF), Color(0xFFFF4CC8), Color(0xFFFFE14A), Color(0xFF7CFF6A), Color(0xFFFF7A1A), Color(0xFFB45CFF))
    // Gitter im Hintergrund
    var gx = -pm(scroll * u * 0.2f, cell)
    while (gx < size.width) { drawLine(Color.White.copy(alpha = 0.05f * alpha), Offset(gx, 0f), Offset(gx, GROUND_Y * u), strokeWidth = 1f); gx += cell }
    var gy = 0f
    while (gy < GROUND_Y * u) { drawLine(Color.White.copy(alpha = 0.05f * alpha), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f); gy += cell }
    // eigene Formen (nicht nur aus 4 Steinen): Ecke, Winkel, Kreuz, Treppe, Balken
    val shapes = listOf(
        listOf(0 to 0, 1 to 0, 0 to 1),
        listOf(0 to 0, 1 to 0, 2 to 0, 2 to 1, 2 to 2),
        listOf(1 to 0, 0 to 1, 1 to 1, 2 to 1, 1 to 2),
        listOf(0 to 0, 1 to 0, 1 to 1, 2 to 1, 2 to 2),
        listOf(0 to 0, 1 to 0, 2 to 0),
    )
    fun piece(ox: Float, oy: Float, shape: List<Pair<Int, Int>>, col: Color, a: Float) {
        for ((cx, cy) in shape) {
            val p = Offset(ox + cx * cell, oy + cy * cell)
            drawRect(col.copy(alpha = 0.55f * a), p, Size(cell, cell))
            drawRect(Color.White.copy(alpha = 0.35f * a), p, Size(cell, cell * 0.18f))
            drawRect(Color.Black.copy(alpha = 0.4f * a), p, Size(cell, cell), style = Stroke(1.5f))
        }
    }
    // gestapelte Formen am Boden (Parallaxe)
    val spacing = cell * 4
    var x = -pm(scroll * u * 0.3f, spacing) - spacing
    var i = 0
    while (x < size.width + spacing) {
        val col = ((x + scroll * u * 0.3f) / spacing).toInt()
        val shape = shapes[((col % 5) + 5) % 5]
        val h = 1 + ((col * 7 % 3) + 3) % 3
        for (layer in 0 until h) piece(x, GROUND_Y * u - (layer + 1) * cell * 3, shape, colors[((col + layer) % 6 + 6) % 6], alpha)
        x += spacing; i++
    }
    // eine Form fällt herab und dreht sich
    val fallX = size.width * 0.62f
    val fallY = pm(t * 0.15f * u, GROUND_Y * u * 0.6f)
    rotate(((t * 0.5f).toInt() % 4) * 90f, Offset(fallX + cell * 1.5f, fallY + cell * 1.5f)) {
        piece(fallX, fallY, shapes[2], colors[(t * 0.5f).toInt() % 6], alpha)
    }
}

internal fun DrawScope.blockfallGround(u: Float, scroll: Float, alpha: Float) {
    val groundTop = GROUND_Y * u
    val cell = 0.05f * u
    var x = -pm(scroll * u, cell)
    while (x < size.width + cell) {
        var y = groundTop
        while (y < size.height) {
            drawRect(Color(0xFF1A1A3A).copy(alpha = alpha), Offset(x, y), Size(cell, cell))
            drawRect(Color(0xFF29F0FF).copy(alpha = 0.12f * alpha), Offset(x, y), Size(cell, cell), style = Stroke(1f))
            y += cell
        }
        x += cell
    }
}

/** Palmen-Metropole: Sonnenuntergang, Hochhäuser mit Fenstern, Palmen, Neonschilder. */
internal fun DrawScope.metroSky(u: Float, t: Float, scroll: Float, alpha: Float) {
    val sun = Offset(size.width * 0.5f, GROUND_Y * u - 0.12f * u)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFB04A).copy(alpha = 0.6f * alpha), Color.Transparent), sun, 0.55f * u), 0.55f * u, sun)
    drawCircle(Brush.verticalGradient(listOf(Color(0xFFFFE08A), Color(0xFFFF5CAA)), startY = sun.y - 0.18f * u, endY = sun.y + 0.18f * u), 0.18f * u, sun, alpha = alpha)
    // Sonnenstreifen
    for (k in 0 until 5) drawRect(Color(0xFF3A0A4A).copy(alpha = alpha), Offset(sun.x - 0.2f * u, sun.y + k * 0.03f * u), Size(0.4f * u, 0.008f * u + k * 0.002f * u))
    // Skyline in zwei Ebenen
    for (layer in 0..1) {
        val speed = if (layer == 0) 0.12f else 0.3f
        val spacing = (if (layer == 0) 0.22f else 0.3f) * u
        val col = if (layer == 0) Color(0xFF3A1450) else Color(0xFF1E0A30)
        var x = -pm(scroll * u * speed, spacing) - spacing
        while (x < size.width + spacing) {
            val idx = ((x + scroll * u * speed) / spacing).toInt() + layer * 13
            val h = (0.2f + 0.25f * ((idx * 37 % 7 + 7) % 7) / 6f) * u * (if (layer == 0) 1.2f else 0.9f)
            val w = spacing * 0.8f
            val top = GROUND_Y * u - h
            drawRect(col.copy(alpha = alpha), Offset(x, top), Size(w, h))
            // Fenster
            if (layer == 1) {
                var wy = top + 0.03f * u
                var row = 0
                while (wy < GROUND_Y * u - 0.03f * u) {
                    for (c in 0 until 3) if ((idx + row + c) % 3 != 0) drawRect(Color(0xFFFFD08A).copy(alpha = 0.55f * alpha), Offset(x + w * (0.15f + c * 0.28f), wy), Size(w * 0.14f, 0.018f * u))
                    wy += 0.04f * u; row++
                }
                // Neonschild
                if (idx % 3 == 0) {
                    val signC = if (idx % 2 == 0) Color(0xFFFF4CC8) else Color(0xFF29F0FF)
                    val on = (sin(t * 3f + idx) > -0.7f)
                    drawRoundRect(signC.copy(alpha = (if (on) 0.9f else 0.2f) * alpha), Offset(x + w * 0.1f, top + 0.05f * u), Size(w * 0.8f, 0.04f * u), CornerRadius(6f), style = Stroke(3f))
                }
            }
            x += spacing
        }
    }
    // Palmen davor
    val ps = 0.7f * u
    var px = -pm(scroll * u * 0.45f, ps) - ps
    while (px < size.width + ps) {
        val foot = Offset(px, GROUND_Y * u)
        val top = foot + Offset(0.03f * u, -0.3f * u)
        drawLine(Color(0xFF14061E).copy(alpha = alpha), foot, top, strokeWidth = 0.014f * u)
        for (k in 0 until 6) {
            val a = (-170f + k * 32f) * PI.toFloat() / 180f
            val tip = top + Offset(cos(a) * 0.12f * u, sin(a) * 0.05f * u + 0.06f * u)
            val mid = top + Offset(cos(a) * 0.06f * u, sin(a) * 0.05f * u)
            drawPath(Path().apply { moveTo(top.x, top.y); quadraticTo(mid.x, mid.y - 0.02f * u, tip.x, tip.y) }, Color(0xFF14061E).copy(alpha = alpha), style = Stroke(0.012f * u, cap = StrokeCap.Round))
        }
        px += ps
    }
}

internal fun DrawScope.metroGround(u: Float, t: Float, scroll: Float, alpha: Float) {
    val groundTop = GROUND_Y * u
    drawRect(Color(0xFF14101E).copy(alpha = alpha), Offset(0f, groundTop), Size(size.width, size.height - groundTop))
    // Straße mit Mittelstreifen und Lichtspuren
    val dash = 0.18f * u
    var x = -pm(scroll * u * 1.3f, dash * 2)
    val midY = groundTop + 0.1f * u
    while (x < size.width) { drawLine(Color(0xFFFFE14A).copy(alpha = 0.7f * alpha), Offset(x, midY), Offset(x + dash, midY), strokeWidth = 4f); x += dash * 2 }
    for (k in 0 until 3) {
        val lx = pm(t * 0.9f * u + k * 0.8f * u, size.width + 0.6f * u) - 0.3f * u
        drawLine(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFFF2A4A).copy(alpha = 0.8f * alpha)), startX = lx - 0.3f * u, endX = lx), Offset(lx - 0.3f * u, midY + 0.04f * u), Offset(lx, midY + 0.04f * u), strokeWidth = 4f)
        val rx = size.width - pm(t * 1.2f * u + k * 0.7f * u, size.width + 0.6f * u) + 0.3f * u
        drawLine(Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.8f * alpha), Color.Transparent), startX = rx, endX = rx + 0.3f * u), Offset(rx, midY - 0.04f * u), Offset(rx + 0.3f * u, midY - 0.04f * u), strokeWidth = 4f)
    }
}

/** Kartrennbahn: Tribüne, Zielflaggen-Banner, Reifenstapel, Asphalt mit Randstein. */
internal fun DrawScope.kartSky(u: Float, t: Float, scroll: Float, alpha: Float) {
    // Wolken
    for (k in 0 until 4) {
        val x = pm(k * 0.7f * u - scroll * u * 0.05f, size.width + 0.5f * u) - 0.25f * u
        val y = (0.08f + 0.06f * (k % 2)) * u
        for ((dx, rr) in listOf(0f to 0.05f, 0.06f to 0.065f, 0.13f to 0.045f)) drawCircle(Color.White.copy(alpha = 0.25f * alpha), rr * u, Offset(x + dx * u, y))
    }
    // Tribüne
    val standTop = GROUND_Y * u - 0.3f * u
    drawRect(Color(0xFF1A2A4A).copy(alpha = alpha), Offset(0f, standTop), Size(size.width, 0.22f * u))
    val colors = listOf(Color(0xFFFF4C6A), Color(0xFFFFE14A), Color(0xFF29F0FF), Color.White)
    for (row in 0 until 4) {
        var x = -pm(scroll * u * 0.2f, 0.045f * u)
        var k = 0
        while (x < size.width) {
            val hop = if ((k + row) % 4 == 0) abs(sin(t * 6f + k)) * 0.008f * u else 0f
            drawCircle(colors[(k + row) % 4].copy(alpha = 0.6f * alpha), 0.009f * u, Offset(x, standTop + 0.03f * u + row * 0.045f * u - hop))
            x += 0.045f * u; k++
        }
    }
    // Zielflaggen-Banner
    val bannerY = standTop + 0.22f * u
    val sq = 0.025f * u
    var bx = -pm(scroll * u * 0.5f, sq * 2)
    var col = 0
    while (bx < size.width) {
        drawRect((if (col % 2 == 0) Color.White else Color.Black).copy(alpha = alpha), Offset(bx, bannerY), Size(sq, sq))
        drawRect((if (col % 2 == 1) Color.White else Color.Black).copy(alpha = alpha), Offset(bx, bannerY + sq), Size(sq, sq))
        bx += sq; col++
    }
    // Reifenstapel
    val spacing = 0.6f * u
    var tx = -pm(scroll * u * 0.7f, spacing) - spacing
    while (tx < size.width + spacing) {
        for (k in 0 until 3) {
            val c = Offset(tx, GROUND_Y * u - 0.025f * u - k * 0.04f * u)
            drawOval(Color(0xFF151515).copy(alpha = alpha), c - Offset(0.05f * u, 0.022f * u), Size(0.1f * u, 0.044f * u))
            drawOval((if (k % 2 == 0) Color(0xFFFF4C6A) else Color.White).copy(alpha = 0.8f * alpha), c - Offset(0.05f * u, 0.022f * u), Size(0.1f * u, 0.044f * u), style = Stroke(2.5f))
        }
        tx += spacing
    }
}

internal fun DrawScope.kartGround(u: Float, scroll: Float, alpha: Float) {
    val groundTop = GROUND_Y * u
    drawRect(Color(0xFF2A2A30).copy(alpha = alpha), Offset(0f, groundTop), Size(size.width, size.height - groundTop))
    // rot-weißer Randstein
    val curb = 0.06f * u
    var x = -pm(scroll * u, curb * 2)
    while (x < size.width) {
        drawRect(Color(0xFFFF2A4A).copy(alpha = alpha), Offset(x, groundTop), Size(curb, 0.025f * u))
        drawRect(Color.White.copy(alpha = alpha), Offset(x + curb, groundTop), Size(curb, 0.025f * u))
        x += curb * 2
    }
    // Fahrbahnmarkierung
    val dash = 0.15f * u
    var dx = -pm(scroll * u, dash * 2)
    while (dx < size.width) { drawLine(Color.White.copy(alpha = 0.6f * alpha), Offset(dx, groundTop + 0.11f * u), Offset(dx + dash, groundTop + 0.11f * u), strokeWidth = 4f); dx += dash * 2 }
}

/** Ententeich: Wasser mit Wellen, Schilf, Seerosen, schwimmende Gummienten, Holzsteg als Boden. */
internal fun DrawScope.pondSky(u: Float, t: Float, scroll: Float, alpha: Float) {
    val moon = Offset(size.width * 0.78f, 0.18f * u)
    drawCircle(Color(0xFFFFF6D0).copy(alpha = 0.25f * alpha), 0.12f * u, moon)
    drawCircle(Color(0xFFFFF6D0).copy(alpha = 0.9f * alpha), 0.06f * u, moon)
    // Teich
    val waterTop = GROUND_Y * u - 0.18f * u
    drawRect(Brush.verticalGradient(listOf(Color(0xFF0E5A6A), Color(0xFF06303A)), startY = waterTop, endY = GROUND_Y * u), Offset(0f, waterTop), Size(size.width, 0.18f * u), alpha = alpha)
    for (k in 0 until 4) {
        val y = waterTop + (0.03f + k * 0.04f) * u
        var x = -pm(scroll * u * (0.2f + k * 0.1f) + t * 0.05f * u, 0.2f * u)
        while (x < size.width) { drawLine(Color(0xFF8CF5FF).copy(alpha = 0.25f * alpha), Offset(x, y), Offset(x + 0.08f * u, y), strokeWidth = 2f); x += 0.2f * u }
    }
    // Schilf
    val rs = 0.12f * u
    var rx = -pm(scroll * u * 0.35f, rs) - rs
    var i = 0
    while (rx < size.width + rs) {
        if (i % 3 != 2) {
            val h = (0.15f + 0.06f * (i % 2)) * u
            val sway = sin(t * 1.5f + i) * 0.01f * u
            drawLine(Color(0xFF2A6A3A).copy(alpha = alpha), Offset(rx, waterTop + 0.02f * u), Offset(rx + sway, waterTop - h), strokeWidth = 3f)
            drawRoundRect(Color(0xFF6A4A2A).copy(alpha = alpha), Offset(rx + sway - 0.008f * u, waterTop - h - 0.005f * u), Size(0.016f * u, 0.05f * u), CornerRadius(8f))
        }
        rx += rs; i++
    }
    // Seerosen und Gummienten
    val ds = 0.5f * u
    var dx = -pm(scroll * u * 0.25f, ds) - ds
    var k = 0
    while (dx < size.width + ds) {
        val y = waterTop + 0.07f * u + sin(t * 2f + k) * 0.006f * u
        drawOval(Color(0xFF3AA84A).copy(alpha = alpha), Offset(dx - 0.04f * u, y + 0.03f * u), Size(0.08f * u, 0.025f * u))
        val duck = Offset(dx + 0.15f * u, y)
        drawOval(Gold.copy(alpha = alpha), duck - Offset(0.03f * u, 0.012f * u), Size(0.06f * u, 0.03f * u))
        drawCircle(Gold.copy(alpha = alpha), 0.014f * u, duck + Offset(0.022f * u, -0.018f * u))
        drawOval(Color(0xFFFF8A1A).copy(alpha = alpha), duck + Offset(0.03f * u, -0.02f * u), Size(0.014f * u, 0.007f * u))
        drawCircle(Color.Black.copy(alpha = alpha), 0.003f * u, duck + Offset(0.026f * u, -0.022f * u))
        dx += ds; k++
    }
}

internal fun DrawScope.pondGround(u: Float, scroll: Float, alpha: Float) {
    val groundTop = GROUND_Y * u
    drawRect(Color(0xFF5A3A1E).copy(alpha = alpha), Offset(0f, groundTop), Size(size.width, size.height - groundTop))
    val plank = 0.14f * u
    var x = -pm(scroll * u, plank)
    while (x < size.width + plank) {
        drawRect(Color(0xFF3A2410).copy(alpha = alpha), Offset(x, groundTop), Size(3f, size.height - groundTop))
        drawCircle(Color(0xFF2A1A0A).copy(alpha = alpha), 2.5f, Offset(x + plank * 0.5f, groundTop + 0.03f * u))
        x += plank
    }
    for (k in 1..3) drawLine(Color(0xFF3A2410).copy(alpha = 0.6f * alpha), Offset(0f, groundTop + k * 0.06f * u), Offset(size.width, groundTop + k * 0.06f * u), strokeWidth = 2f)
}

/** Dorfsportplatz: Flutlichtmasten, Vereinsheim, Werbebanden, Rasen mit Linien. */
internal fun DrawScope.villageSky(stars: List<Triple<Float, Float, Float>>, u: Float, t: Float, scroll: Float, alpha: Float) {
    stars(stars, u, t, scroll, alpha * 0.7f, 0.4f)
    // Vereinsheim
    val hx = size.width * 0.15f - pm(scroll * u * 0.15f, size.width + 0.6f * u) + size.width
    val hx2 = pm(hx, size.width + 0.6f * u) - 0.3f * u
    val houseTop = GROUND_Y * u - 0.22f * u
    drawRect(Color(0xFF2A2A3A).copy(alpha = alpha), Offset(hx2, houseTop), Size(0.4f * u, 0.18f * u))
    drawPath(Path().apply { moveTo(hx2 - 0.02f * u, houseTop); lineTo(hx2 + 0.2f * u, houseTop - 0.09f * u); lineTo(hx2 + 0.42f * u, houseTop); close() }, Color(0xFF5A2A2A).copy(alpha = alpha))
    for (k in 0 until 3) drawRect(Color(0xFFFFD08A).copy(alpha = 0.7f * alpha), Offset(hx2 + (0.05f + k * 0.12f) * u, houseTop + 0.05f * u), Size(0.07f * u, 0.05f * u))
    // Flutlichtmasten mit Lichtkegeln
    val ms = 1.2f * u
    var mx = -pm(scroll * u * 0.25f, ms) - ms
    while (mx < size.width + ms) {
        val top = Offset(mx, 0.12f * u)
        drawPath(Path().apply { moveTo(top.x - 0.06f * u, top.y + 0.04f * u); lineTo(top.x + 0.06f * u, top.y + 0.04f * u); lineTo(top.x + 0.5f * u, GROUND_Y * u); lineTo(top.x - 0.5f * u, GROUND_Y * u); close() },
            Brush.verticalGradient(listOf(Color(0xFFFFFDE0).copy(alpha = 0.22f * alpha), Color.Transparent), startY = top.y, endY = GROUND_Y * u))
        drawLine(Color(0xFF4A4A5A).copy(alpha = alpha), Offset(mx, GROUND_Y * u), top, strokeWidth = 0.012f * u)
        drawRect(Color(0xFF4A4A5A).copy(alpha = alpha), top - Offset(0.07f * u, 0.03f * u), Size(0.14f * u, 0.07f * u))
        for (r in 0..1) for (c in 0..2) drawCircle(Color(0xFFFFFDE0).copy(alpha = alpha), 0.012f * u, top + Offset((c - 1) * 0.04f * u, (r - 0.5f) * 0.03f * u))
        mx += ms
    }
    // Werbebanden
    val bandTop = GROUND_Y * u - 0.05f * u
    val bw = 0.4f * u
    var bx = -pm(scroll * u * 0.9f, bw) - bw
    var i = 0
    val bandColors = listOf(Color(0xFF3DFF8B), Color.White, Color(0xFF29F0FF), Color(0xFFFFE14A))
    while (bx < size.width + bw) {
        drawRect(Color(0xFF14141E).copy(alpha = alpha), Offset(bx, bandTop), Size(bw - 4f, 0.05f * u))
        drawRect(bandColors[((i % 4) + 4) % 4].copy(alpha = 0.7f * alpha), Offset(bx + bw * 0.1f, bandTop + 0.018f * u), Size(bw * 0.6f, 0.014f * u))
        bx += bw; i++
    }
}

internal fun DrawScope.villageGround(u: Float, scroll: Float, alpha: Float) = pitch(u, scroll, alpha, Color(0xFF1E5A2A), Color(0xFF247034))

/** Meisterstadion: großer Stadionring mit roten Lichtbändern, Fanblöcke mit Fahnen, Feuerwerk. */
internal fun DrawScope.stadiumSky(stars: List<Triple<Float, Float, Float>>, u: Float, t: Float, scroll: Float, alpha: Float) {
    stars(stars, u, t, scroll, alpha * 0.5f, 0.3f)
    // Stadion-Schale
    val top = GROUND_Y * u - 0.42f * u
    drawRect(Brush.verticalGradient(listOf(Color(0xFF5A0A14), Color(0xFF2A0610)), startY = top, endY = GROUND_Y * u), Offset(0f, top), Size(size.width, 0.42f * u), alpha = alpha)
    // pulsierende rote Lichtbänder an der Fassade
    for (k in 0 until 3) {
        val y = top + (0.04f + k * 0.05f) * u
        val pulse = 0.6f + 0.4f * sin(t * 2f + k)
        drawLine(Color(0xFFFF2A4A).copy(alpha = pulse * alpha), Offset(0f, y), Offset(size.width, y), strokeWidth = 0.012f * u)
    }
    // Fanblöcke: rot-weiße Fahnen wehen
    val fs = 0.06f * u
    var fx = -pm(scroll * u * 0.3f, fs)
    var k = 0
    while (fx < size.width) {
        val baseY = top + 0.2f * u + (k % 3) * 0.06f * u
        val wave = sin(t * 5f + k * 0.7f) * 0.012f * u
        val col = if ((k / 2) % 2 == 0) Color(0xFFE8304A) else Color.White
        drawLine(Color(0xFF8A8A9A).copy(alpha = alpha), Offset(fx, baseY + 0.06f * u), Offset(fx, baseY), strokeWidth = 1.5f)
        drawPath(Path().apply { moveTo(fx, baseY); quadraticTo(fx + 0.02f * u, baseY + wave, fx + 0.04f * u, baseY + 0.005f * u); lineTo(fx + 0.04f * u, baseY + 0.025f * u); quadraticTo(fx + 0.02f * u, baseY + 0.02f * u + wave, fx, baseY + 0.025f * u); close() }, col.copy(alpha = alpha))
        fx += fs; k++
    }
    // Flutlicht-Dach
    drawLine(Color.White.copy(alpha = 0.7f * alpha), Offset(0f, top), Offset(size.width, top), strokeWidth = 4f)
    // Feuerwerk über dem Stadion
    for (f in 0 until 2) {
        val phase = (t * 0.5f + f * 0.5f) % 1f
        val c = Offset(size.width * (0.3f + 0.4f * f), top - 0.15f * u)
        if (phase > 0.3f) {
            val r = (phase - 0.3f) / 0.7f
            for (s in 0 until 12) {
                val a = s * PI.toFloat() / 6f
                drawCircle((if (f == 0) Color(0xFFFF4C6A) else Color.White).copy(alpha = (1f - r) * alpha), 3f, c + Offset(cos(a), sin(a)) * (r * 0.12f * u))
            }
        }
    }
}

internal fun DrawScope.stadiumGround(u: Float, scroll: Float, alpha: Float) = pitch(u, scroll, alpha, Color(0xFF175A26), Color(0xFF1E6E30))

/** Brainrot-Chaos: wechselnde Farben, Glupschaugen-Wolken, tanzende Pylonen mit Sonnenbrillen, Glitch-Streifen. */
internal fun DrawScope.brainrotSky(u: Float, t: Float, scroll: Float, alpha: Float) {
    // Farbverlauf, dessen Farbton langsam wandert
    val h = (t * 20f) % 360f
    drawRect(Brush.verticalGradient(listOf(Color.hsv(h, 0.6f, 0.25f), Color.hsv((h + 80f) % 360f, 0.7f, 0.45f)), endY = GROUND_Y * u), alpha = alpha)
    // Glupschaugen-Wolken
    for (k in 0 until 4) {
        val x = pm(k * 0.75f * u - scroll * u * 0.1f, size.width + 0.6f * u) - 0.3f * u
        val y = (0.12f + 0.08f * (k % 2)) * u + sin(t * 2f + k) * 0.01f * u
        for ((dx, rr) in listOf(0f to 0.05f, 0.06f to 0.065f, 0.13f to 0.045f)) drawCircle(Color.White.copy(alpha = 0.8f * alpha), rr * u, Offset(x + dx * u, y))
        for ((ex, er) in listOf(0.04f to 0.022f, 0.09f to 0.014f)) {
            val e = Offset(x + ex * u, y - 0.005f * u)
            drawCircle(Color.White.copy(alpha = alpha), er * u, e)
            drawCircle(Color.Black.copy(alpha = alpha), er * u * 0.5f, e + Offset(cos(t * 3f + k + ex * 50f), sin(t * 2.3f + ex * 30f)) * (er * u * 0.4f))
        }
    }
    // tanzende Pylonen mit Sonnenbrille
    val ps = 0.55f * u
    var px = -pm(scroll * u * 0.4f, ps) - ps
    var i = 0
    while (px < size.width + ps) {
        val hop = abs(sin(t * 5f + i)) * 0.03f * u
        val base = Offset(px, GROUND_Y * u - hop)
        rotate(sin(t * 5f + i) * 12f, base) {
            drawPath(Path().apply { moveTo(base.x - 0.04f * u, base.y); lineTo(base.x, base.y - 0.13f * u); lineTo(base.x + 0.04f * u, base.y); close() }, Color(0xFFFF7A1A).copy(alpha = alpha))
            drawRect(Color.White.copy(alpha = alpha), Offset(base.x - 0.024f * u, base.y - 0.07f * u), Size(0.048f * u, 0.015f * u))
            drawRect(Color.Black.copy(alpha = alpha), Offset(base.x - 0.022f * u, base.y - 0.1f * u), Size(0.044f * u, 0.012f * u))
        }
        px += ps; i++
    }
    // Glitch-Streifen
    if (((t * 3f) % 2f) < 0.15f) {
        for (k in 0 until 3) {
            val y = pm(t * 333f * (k + 1), GROUND_Y * u)
            drawRect(Color.hsv((h + k * 120f) % 360f, 1f, 1f).copy(alpha = 0.35f * alpha), Offset(0f, y), Size(size.width, 0.015f * u))
        }
    }
}

internal fun DrawScope.brainrotGround(u: Float, t: Float, scroll: Float, alpha: Float) {
    val groundTop = GROUND_Y * u
    val cell = 0.08f * u
    var x = -pm(scroll * u, cell * 2) - cell * 2
    var col = 0
    while (x < size.width + cell) {
        var y = groundTop
        var row = 0
        while (y < size.height) {
            if ((col + row) % 2 == 0) drawRect(Color.hsv(((t * 40f) + col * 30f + row * 50f) % 360f, 0.8f, 0.5f).copy(alpha = alpha), Offset(x, y), Size(cell, cell))
            y += cell; row++
        }
        x += cell; col++
    }
}

// ---------------------------------------------------------------------
// Endgegner
// ---------------------------------------------------------------------

private fun DrawScope.bossEye(center: Offset, eyeR: Float, l: BossLook, iris: Color = BossRed) {
    drawCircle(Color.White.copy(alpha = l.flicker), eyeR, center)
    val d = l.player - center
    val len = kotlin.math.sqrt(d.x * d.x + d.y * d.y).coerceAtLeast(1f)
    val pupil = center + d / len * (eyeR * 0.45f)
    drawCircle(iris, eyeR * (0.45f + 0.2f * l.charge), pupil)
    drawCircle(Color.White, eyeR * 0.12f, pupil - Offset(eyeR * 0.12f, eyeR * 0.12f))
}

/** Blocksturz: der Block-Turm – gestapelte bunte Blöcke, die wackeln. */
internal fun DrawScope.blockTowerBoss(l: BossLook) {
    val c = l.c; val r = l.r; val t = l.t
    val cell = r * 0.5f
    val colors = listOf(Color(0xFF29F0FF), Color(0xFFFF4CC8), Color(0xFFFFE14A), Color(0xFF7CFF6A), Color(0xFFFF7A1A), Color(0xFFB45CFF))
    val layout = listOf(-1 to 2, 0 to 2, 1 to 2, -1 to 1, 0 to 1, 0 to 0, 1 to 0, 0 to -1, -1 to -1)
    for ((k, cell2) in layout.withIndex()) {
        val (gx, gy) = cell2
        val wob = sin(t * 4f + gy) * cell * 0.15f
        val p = c + Offset(gx * cell - cell / 2 + wob, gy * cell - cell * 0.8f)
        drawRect(colors[k % 6].copy(alpha = l.flicker), p, Size(cell, cell))
        drawRect(Color.White.copy(alpha = 0.4f * l.flicker), p, Size(cell, cell * 0.18f))
        drawRect(Color.Black.copy(alpha = 0.5f * l.flicker), p, Size(cell, cell), style = Stroke(2.5f))
    }
    bossEye(c + Offset(0f, -cell * 1.3f), cell * 0.38f, l)
}

/** Palmen-Metropole: der Kampfhubschrauber mit Rotor und Suchscheinwerfer. */
internal fun DrawScope.helicopterBoss(l: BossLook) {
    val c = l.c; val r = l.r; val t = l.t
    // Suchscheinwerfer
    drawPath(Path().apply { moveTo(c.x - r * 0.6f, c.y + r * 0.3f); lineTo(c.x - r * 2.2f, c.y + r * 2.4f); lineTo(c.x - r * 0.9f, c.y + r * 2.4f); close() },
        Brush.verticalGradient(listOf(Color(0xFFFFFDE0).copy(alpha = (0.25f + 0.25f * l.charge) * l.flicker), Color.Transparent), startY = c.y, endY = c.y + r * 2.4f))
    // Heckausleger
    drawRect(Color(0xFF2A2A3A).copy(alpha = l.flicker), Offset(c.x + r * 0.4f, c.y - r * 0.12f), Size(r * 1.1f, r * 0.2f))
    rotate(t * 1500f, Offset(c.x + r * 1.5f, c.y - r * 0.02f)) {
        drawLine(Color(0xFF9A9AB0).copy(alpha = l.flicker), Offset(c.x + r * 1.5f, c.y - r * 0.3f), Offset(c.x + r * 1.5f, c.y + r * 0.26f), strokeWidth = 4f)
    }
    // Rumpf
    drawOval(Color(0xFF2A2A3A).copy(alpha = l.flicker), Offset(c.x - r * 0.9f, c.y - r * 0.45f), Size(r * 1.6f, r * 0.9f))
    drawOval(Color(0xFFFF4CC8).copy(alpha = l.flicker), Offset(c.x - r * 0.9f, c.y - r * 0.45f), Size(r * 1.6f, r * 0.9f), style = Stroke(3f))
    // Kufen
    drawLine(Color(0xFF9A9AB0).copy(alpha = l.flicker), Offset(c.x - r * 0.8f, c.y + r * 0.6f), Offset(c.x + r * 0.5f, c.y + r * 0.6f), strokeWidth = 4f)
    for (dx in listOf(-0.5f, 0.2f)) drawLine(Color(0xFF9A9AB0).copy(alpha = l.flicker), Offset(c.x + dx * r, c.y + r * 0.4f), Offset(c.x + dx * r, c.y + r * 0.6f), strokeWidth = 3f)
    // Rotor (dreht schnell -> breiter, halbdurchsichtiger Streifen)
    val sweep = abs(sin(t * 25f))
    drawLine(Color(0xFFB0B0C0).copy(alpha = 0.6f * l.flicker), Offset(c.x - r * 1.4f * sweep - r * 0.1f, c.y - r * 0.6f), Offset(c.x + r * 1.4f * sweep + r * 0.1f, c.y - r * 0.6f), strokeWidth = 5f)
    drawLine(Color(0xFF9A9AB0).copy(alpha = l.flicker), Offset(c.x, c.y - r * 0.45f), Offset(c.x, c.y - r * 0.6f), strokeWidth = 4f)
    // Cockpit = Auge
    bossEye(c + Offset(-r * 0.45f, -r * 0.05f), r * 0.3f, l, iris = Color(0xFF29F0FF))
}

/** Kartrennbahn: das Turbo-Kart – mit Scheinwerfer-Augen und Auspuff-Flammen. */
internal fun DrawScope.kartBoss(l: BossLook) {
    val c = l.c; val r = l.r; val t = l.t
    // Auspuff-Flammen
    for (k in 0 until 3) {
        val f = (t * 6f + k / 3f) % 1f
        drawCircle(Color(0xFFFFA21A).copy(alpha = (1f - f) * l.flicker), r * (0.15f + 0.2f * f), Offset(c.x + r * (1.05f + 0.6f * f), c.y + r * 0.1f))
    }
    // Karosserie
    drawRoundRect(Color(0xFFFF2A4A).copy(alpha = l.flicker), Offset(c.x - r, c.y - r * 0.25f), Size(r * 2f, r * 0.6f), CornerRadius(r * 0.25f))
    drawRoundRect(Color.White.copy(alpha = 0.5f * l.flicker), Offset(c.x - r, c.y - r * 0.25f), Size(r * 2f, r * 0.6f), CornerRadius(r * 0.25f), style = Stroke(3f))
    // Startnummer
    drawCircle(Color.White.copy(alpha = l.flicker), r * 0.18f, c + Offset(r * 0.3f, r * 0.05f))
    drawLine(Color.Black.copy(alpha = l.flicker), c + Offset(r * 0.3f, -r * 0.07f), c + Offset(r * 0.3f, r * 0.17f), strokeWidth = 4f)
    // Lenkrad und Helm-Fahrer (Helm mit Visier, kein bekannter Charakter)
    drawCircle(Color(0xFF1A1A2A).copy(alpha = l.flicker), r * 0.32f, c + Offset(r * 0.05f, -r * 0.5f))
    drawRoundRect(Color(0xFF29F0FF).copy(alpha = l.flicker), Offset(c.x - r * 0.25f, c.y - r * 0.6f), Size(r * 0.35f, r * 0.14f), CornerRadius(6f))
    // Räder drehen sich
    for (dx in listOf(-0.65f, 0.65f)) {
        val wc = c + Offset(dx * r, r * 0.42f)
        drawCircle(Color(0xFF151515).copy(alpha = l.flicker), r * 0.28f, wc)
        rotate(-t * 720f, wc) { drawLine(Color(0xFF9A9AB0).copy(alpha = l.flicker), wc - Offset(r * 0.18f, 0f), wc + Offset(r * 0.18f, 0f), strokeWidth = 3f) }
    }
    // Scheinwerfer-Augen vorne (links = Richtung Spieler)
    bossEye(c + Offset(-r * 0.75f, -r * 0.02f), r * 0.2f, l, iris = Color(0xFFFFA21A))
}

/** Ententeich: die Riesen-Gummiente – schaukelt auf den Wellen. */
internal fun DrawScope.duckBoss(l: BossLook) {
    val c = l.c; val r = l.r; val t = l.t
    rotate(sin(t * 2f) * 8f, c) {
        // Körper
        drawOval(Gold.copy(alpha = l.flicker), Offset(c.x - r * 1.0f, c.y - r * 0.2f), Size(r * 2f, r * 1.1f))
        drawOval(Color(0xFFE0A800).copy(alpha = l.flicker), Offset(c.x - r * 1.0f, c.y - r * 0.2f), Size(r * 2f, r * 1.1f), style = Stroke(3f))
        // Flügel
        drawOval(Color(0xFFFFC21A).copy(alpha = l.flicker), Offset(c.x + r * 0.05f, c.y + r * 0.05f), Size(r * 0.75f, r * 0.45f))
        // Kopf
        val head = c + Offset(-r * 0.5f, -r * 0.55f)
        drawCircle(Gold.copy(alpha = l.flicker), r * 0.5f, head)
        // Schnabel öffnet sich vor dem Schuss
        val open = l.charge * r * 0.12f
        drawOval(Color(0xFFFF8A1A).copy(alpha = l.flicker), Offset(head.x - r * 0.85f, head.y - r * 0.02f - open), Size(r * 0.5f, r * 0.16f))
        drawOval(Color(0xFFE06A00).copy(alpha = l.flicker), Offset(head.x - r * 0.8f, head.y + r * 0.1f + open * 0.5f), Size(r * 0.42f, r * 0.13f))
        // böse Augenbraue und Auge
        bossEye(head + Offset(-r * 0.12f, -r * 0.15f), r * 0.17f, l, iris = Color(0xFF1A1A2A))
        drawLine(Color(0xFF3A2A00).copy(alpha = l.flicker), head + Offset(-r * 0.35f, -r * 0.4f), head + Offset(r * 0.05f, -r * 0.3f), strokeWidth = 5f, cap = StrokeCap.Round)
    }
    // Wellen um die Ente
    for (k in 0 until 2) drawArc(Color(0xFF8CF5FF).copy(alpha = 0.5f * l.flicker), 200f, 140f, false, Offset(c.x - r * (1.3f + 0.2f * k), c.y + r * (0.6f + 0.05f * k)), Size(r * (2.6f + 0.4f * k), r * 0.4f), style = Stroke(3f))
}

/** Dorfsportplatz: der Flutlicht-Roboter – Mast-Körper mit Lampenkopf. */
internal fun DrawScope.floodlightBoss(l: BossLook) {
    val c = l.c; val r = l.r; val t = l.t
    // Lichtkegel nach links unten, heller beim Laden
    drawPath(Path().apply { moveTo(c.x - r * 0.6f, c.y - r * 0.4f); lineTo(c.x - r * 2.5f, c.y + r * 2.6f); lineTo(c.x - r * 0.3f, c.y + r * 2.6f); close() },
        Brush.verticalGradient(listOf(Color(0xFFFFFDE0).copy(alpha = (0.2f + 0.3f * l.charge) * l.flicker), Color.Transparent), startY = c.y, endY = c.y + r * 2.6f))
    // Mast als Körper
    drawRect(Color(0xFF4A4A5A).copy(alpha = l.flicker), Offset(c.x - r * 0.15f, c.y), Size(r * 0.3f, r * 1.4f))
    for (k in 0 until 4) drawLine(Color(0xFF7A7A8A).copy(alpha = l.flicker), Offset(c.x - r * 0.15f, c.y + k * r * 0.35f), Offset(c.x + r * 0.15f, c.y + (k + 1) * r * 0.35f), strokeWidth = 2f)
    // Arme
    val wave = sin(t * 3f) * r * 0.2f
    drawLine(Color(0xFF7A7A8A).copy(alpha = l.flicker), c + Offset(-r * 0.15f, r * 0.3f), c + Offset(-r * 0.8f, r * 0.6f + wave), strokeWidth = 5f)
    drawLine(Color(0xFF7A7A8A).copy(alpha = l.flicker), c + Offset(r * 0.15f, r * 0.3f), c + Offset(r * 0.8f, r * 0.6f - wave), strokeWidth = 5f)
    // Lampenkopf 3×2
    drawRoundRect(Color(0xFF2A2A3A).copy(alpha = l.flicker), Offset(c.x - r * 0.75f, c.y - r * 0.85f), Size(r * 1.5f, r * 0.85f), CornerRadius(8f))
    for (row in 0..1) for (col in 0..2) {
        val lc = Offset(c.x + (col - 1) * r * 0.45f, c.y - r * (0.62f - row * 0.4f))
        if (row == 0 && col == 1) continue
        drawCircle(Color(0xFFFFFDE0).copy(alpha = (0.6f + 0.4f * l.charge) * l.flicker), r * 0.15f, lc)
    }
    bossEye(Offset(c.x, c.y - r * 0.62f), r * 0.18f, l)
}

/** Meisterstadion: der Meister-Pokal – goldener Pokal mit Henkeln, Konfetti beim Laden. */
internal fun DrawScope.trophyBoss(l: BossLook) {
    val c = l.c; val r = l.r; val t = l.t
    val gold = Brush.horizontalGradient(listOf(Color(0xFFB8860B), Color(0xFFFFE08A), Color(0xFFDAA520)), startX = c.x - r, endX = c.x + r)
    // Henkel
    for (side in listOf(-1f, 1f)) drawArc(Color(0xFFDAA520).copy(alpha = l.flicker), if (side < 0) 90f else -90f, 180f, false, Offset(c.x + side * r * 0.75f - r * 0.3f, c.y - r * 0.7f), Size(r * 0.6f, r * 0.8f), style = Stroke(r * 0.12f))
    // Schale
    drawPath(Path().apply {
        moveTo(c.x - r * 0.8f, c.y - r * 0.9f); lineTo(c.x + r * 0.8f, c.y - r * 0.9f)
        cubicTo(c.x + r * 0.8f, c.y + r * 0.1f, c.x + r * 0.3f, c.y + r * 0.3f, c.x, c.y + r * 0.3f)
        cubicTo(c.x - r * 0.3f, c.y + r * 0.3f, c.x - r * 0.8f, c.y + r * 0.1f, c.x - r * 0.8f, c.y - r * 0.9f); close()
    }, gold, alpha = l.flicker)
    // Fuß
    drawRect(Color(0xFFDAA520).copy(alpha = l.flicker), Offset(c.x - r * 0.12f, c.y + r * 0.3f), Size(r * 0.24f, r * 0.4f))
    drawRoundRect(Color(0xFF3A2A10).copy(alpha = l.flicker), Offset(c.x - r * 0.5f, c.y + r * 0.7f), Size(r, r * 0.25f), CornerRadius(6f))
    drawRect(Color(0xFFE8304A).copy(alpha = l.flicker), Offset(c.x - r * 0.5f, c.y + r * 0.76f), Size(r, r * 0.06f))
    // Glanz
    drawLine(Color.White.copy(alpha = 0.6f * l.flicker), Offset(c.x - r * 0.45f, c.y - r * 0.75f), Offset(c.x - r * 0.3f, c.y - r * 0.1f), strokeWidth = 4f)
    bossEye(Offset(c.x, c.y - r * 0.4f), r * 0.28f, l)
    // Konfetti beim Laden
    if (l.charge > 0f) for (k in 0 until 10) {
        val a = k * 0.63f + t * 3f
        val p = c + Offset(cos(a), sin(a)) * (r * (1.1f + 0.3f * l.charge))
        drawRect((if (k % 2 == 0) Color(0xFFE8304A) else Color.White).copy(alpha = l.charge * l.flicker), p, Size(5f, 9f))
    }
}

/** Brainrot-Chaos: der Brainrot-König – wabbelnder Kopf mit Glupschaugen, Propellermütze und Glitch-Kopien. */
internal fun DrawScope.brainrotBoss(l: BossLook) {
    val c = l.c; val r = l.r; val t = l.t
    fun head(off: Offset, tint: Color?, a: Float) {
        val wob = Path()
        for (k in 0..40) {
            val ang = k / 40f * 2f * PI.toFloat()
            val rr = r * (0.9f + 0.08f * sin(ang * 5f + t * 6f))
            val p = c + off + Offset(cos(ang) * rr, sin(ang) * rr * 0.9f)
            if (k == 0) wob.moveTo(p.x, p.y) else wob.lineTo(p.x, p.y)
        }
        wob.close()
        drawPath(wob, (tint ?: Color.hsv((t * 60f) % 360f, 0.6f, 0.9f)).copy(alpha = a * l.flicker))
    }
    // Glitch: verschobene Farbkopien
    if (((t * 4f) % 1f) < 0.25f) {
        head(Offset(-r * 0.08f, 0f), Color(0xFFFF2A4A), 0.4f)
        head(Offset(r * 0.08f, 0f), Color(0xFF29F0FF), 0.4f)
    }
    head(Offset.Zero, null, 1f)
    // Propellermütze
    drawArc(Color(0xFF3A6AFF).copy(alpha = l.flicker), 180f, 180f, true, Offset(c.x - r * 0.55f, c.y - r * 1.1f), Size(r * 1.1f, r * 0.6f))
    drawLine(Color.White.copy(alpha = l.flicker), Offset(c.x, c.y - r * 1.1f), Offset(c.x, c.y - r * 1.25f), strokeWidth = 3f)
    rotate(t * 900f, Offset(c.x, c.y - r * 1.25f)) {
        drawLine(Color(0xFFFFE14A).copy(alpha = l.flicker), Offset(c.x - r * 0.4f, c.y - r * 1.25f), Offset(c.x + r * 0.4f, c.y - r * 1.25f), strokeWidth = 6f, cap = StrokeCap.Round)
    }
    // verschieden große Glupschaugen, die wild herumrollen
    for ((dx, er) in listOf(-0.35f to 0.32f, 0.3f to 0.2f)) {
        val e = c + Offset(dx * r, -r * 0.2f)
        drawCircle(Color.White.copy(alpha = l.flicker), er * r, e)
        drawCircle(Color.Black.copy(alpha = l.flicker), er * r * 0.45f, e + Offset(cos(t * 7f + dx * 9f), sin(t * 5f + dx * 7f)) * (er * r * 0.4f))
    }
    // Zunge raus
    drawArc(Color(0xFF3A0A1A).copy(alpha = l.flicker), 0f, 180f, true, Offset(c.x - r * 0.35f, c.y + r * 0.15f), Size(r * 0.7f, r * 0.45f))
    drawOval(Color(0xFFFF6FA0).copy(alpha = l.flicker), Offset(c.x - r * 0.12f, c.y + r * 0.35f + abs(sin(t * 8f)) * r * 0.08f), Size(r * 0.24f, r * 0.28f))
}
