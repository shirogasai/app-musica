package com.music.bitchord.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.music.bitchord.themes.ArtBeams
import com.music.bitchord.themes.ArtBulbs
import com.music.bitchord.themes.ArtBurst
import com.music.bitchord.themes.ArtGrain
import com.music.bitchord.themes.ArtOrnament
import com.music.bitchord.themes.ArtPattern
import com.music.bitchord.themes.ThemeArt
import com.music.bitchord.themes.isBlank
import com.music.bitchord.themes.parseHexColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Pinta el bloque `art` de un tema. Todo se dibuja aca: no hay una sola imagen
 * en el APK por esto, y el mismo archivo se ve igual en cualquier pantalla
 * porque cada medida es una fraccion del tamano de la capa.
 *
 * Se usa en dos lugares y por eso es una funcion de [DrawScope] y no un
 * composable: la galeria de temas lo pinta en miniatura, y la app lo pinta
 * detras de todo en la capa de fondo que ya existia.
 *
 * Orden de pintado: de lo grande y suave a lo chico y definido. Fondo, luces,
 * haces, estrella, trama, ornamentos, bombillas, marco y grano. Asi una flor
 * nunca queda tapada por un haz de luz.
 */
fun DrawScope.drawThemeArt(art: ThemeArt, fallbackBackground: Color = Color.Transparent) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val unit = min(w, h)

    // Fondo: si el tema trae degradado, cubre todo; si no, el color del tema.
    val gradient = art.gradient
    val from = gradient?.let { parseHexColor(it.from) }
    val to = gradient?.let { parseHexColor(it.to) }
    if (gradient != null && from != null && to != null) {
        val angle = gradient.angle
        val brush = if (angle % 180f == 90f || angle % 180f == 0f) {
            if (angle % 180f == 90f) {
                Brush.verticalGradient(colors = listOf(from, to))
            } else {
                Brush.horizontalGradient(colors = listOf(from, to))
            }
        } else {
            val radians = angle * PI.toFloat() / 180f
            val dx = cos(radians)
            val dy = sin(radians)
            val half = (w * dx + h * dy) / 2f
            Brush.linearGradient(
                colors = listOf(from, to),
                start = Offset(w / 2f - dx * half, h / 2f - dy * half),
                end = Offset(w / 2f + dx * half, h / 2f + dy * half),
            )
        }
        drawRect(brush = brush)
    } else if (fallbackBackground != Color.Transparent) {
        drawRect(color = fallbackBackground)
    }

    art.glow.forEach { glow ->
        val color = parseHexColor(glow.color) ?: return@forEach
        val radius = (glow.radius * w).coerceAtLeast(1f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = glow.alpha.coerceIn(0f, 1f)), Color.Transparent),
                center = Offset(glow.x * w, glow.y * h),
                radius = radius,
            ),
            radius = radius,
            center = Offset(glow.x * w, glow.y * h),
        )
    }

    art.beams?.let { beams -> drawBeams(beams, w, h) }
    art.burst?.let { burst -> drawBurst(burst, w, h) }
    art.pattern?.let { pattern -> drawPattern(pattern, w, h, unit) }
    art.ornaments.forEach { ornament -> drawOrnament(ornament, w, h, unit) }
    art.bulbs?.let { bulbs -> drawBulbs(bulbs, w, h, unit) }
    art.frame?.let { frame ->
        val color = parseHexColor(frame.color) ?: return@let
        val inset = frame.inset * unit
        drawRect(
            color = color.copy(alpha = frame.alpha.coerceIn(0f, 1f)),
            topLeft = Offset(inset, inset),
            size = Size((w - inset * 2f).coerceAtLeast(0f), (h - inset * 2f).coerceAtLeast(0f)),
            style = Stroke(width = (frame.width * unit).coerceAtLeast(1f)),
        )
    }
    art.grain?.let { grain -> drawGrain(grain, w, h) }
}

private fun DrawScope.drawBeams(beams: ArtBeams, w: Float, h: Float) {
    val color = parseHexColor(beams.color) ?: return
    val origin = Offset(beams.x * w, beams.y * h)
    val count = beams.count.coerceIn(1, 40)
    val length = kotlin.math.hypot(w, h) * 1.2f
    val step = if (count == 1) 0f else beams.spread / (count - 1)
    val halfWidth = (beams.width / 2f) * PI.toFloat() / 180f
    for (i in 0 until count) {
        // 90 grados apunta hacia abajo: el abanico se abre desde el borde de arriba.
        val angle = (90f - beams.spread / 2f + i * step) * PI.toFloat() / 180f
        val path = Path().apply {
            moveTo(origin.x, origin.y)
            lineTo(origin.x + length * cos(angle - halfWidth), origin.y + length * sin(angle - halfWidth))
            lineTo(origin.x + length * cos(angle + halfWidth), origin.y + length * sin(angle + halfWidth))
            close()
        }
        drawPath(path, color = color.copy(alpha = beams.alpha.coerceIn(0f, 1f)))
    }
}

private fun DrawScope.drawBurst(burst: ArtBurst, w: Float, h: Float) {
    val color = parseHexColor(burst.color) ?: return
    val center = Offset(burst.x * w, burst.y * h)
    val spikes = burst.spikes.coerceIn(3, 60)
    val outer = burst.outer * w
    val inner = (burst.inner * w).coerceAtMost(outer * 0.95f)
    val path = Path()
    for (i in 0 until spikes * 2) {
        val radius = if (i % 2 == 0) outer else inner
        val angle = (burst.rotation + i * 180f / spikes) * PI.toFloat() / 180f
        val x = center.x + radius * cos(angle)
        val y = center.y + radius * sin(angle)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color = color.copy(alpha = burst.alpha.coerceIn(0f, 1f)))
}

private fun DrawScope.drawPattern(pattern: ArtPattern, w: Float, h: Float, unit: Float) {
    val color = parseHexColor(pattern.color) ?: return
    val spacing = (pattern.spacing * unit).coerceAtLeast(8f)
    val radius = (pattern.size * unit).coerceAtLeast(1f)
    val alpha = pattern.alpha.coerceIn(0f, 1f)
    if (alpha <= 0f) return
    val flowers = pattern.kind.trim().lowercase() == "flowers"
    var row = 0
    var y = spacing / 2f
    while (y < h) {
        val offset = if (row % 2 == 0) 0f else spacing / 2f
        var x = spacing / 2f + offset - spacing
        while (x < w) {
            val fade = if (pattern.fadeDown) (1f - y / h).coerceIn(0f, 1f) else 1f
            val c = color.copy(alpha = alpha * fade)
            if (flowers) {
                drawFlower(Offset(x, y), radius, c, centerColor = null, outlineColor = null, petals = 5, rotation = 0f)
            } else {
                drawCircle(color = c, radius = radius, center = Offset(x, y))
            }
            x += spacing
        }
        y += spacing
        row++
    }
}

private fun DrawScope.drawOrnament(ornament: ArtOrnament, w: Float, h: Float, unit: Float) {
    val color = parseHexColor(ornament.color) ?: return
    // El ornamento entra completo o no se pinta: nunca se corta en el borde.
    val radius = (ornament.size * unit).coerceIn(1f, unit / 2f)
    val cx = (ornament.x * w).coerceIn(radius, (w - radius).coerceAtLeast(radius))
    val cy = (ornament.y * h).coerceIn(radius, (h - radius).coerceAtLeast(radius))
    val center = Offset(cx, cy)
    val alpha = ornament.alpha.coerceIn(0f, 1f)
    val centerColor = parseHexColor(ornament.center)
    val outlineColor = parseHexColor(ornament.outline)

    when (ornament.kind.trim().lowercase()) {
        "disc" -> {
            if (!ornament.ring) drawCircle(color = color.copy(alpha = alpha), radius = radius, center = center)
            if (ornament.ring || centerColor != null) {
                val ringColor = centerColor ?: color
                drawCircle(
                    color = ringColor.copy(alpha = alpha),
                    radius = radius,
                    center = center,
                    style = Stroke(width = (radius * 0.06f).coerceAtLeast(1f)),
                )
            }
        }
        else -> drawFlower(
            center = center,
            radius = radius,
            petalColor = color.copy(alpha = alpha),
            centerColor = centerColor?.copy(alpha = alpha),
            outlineColor = outlineColor?.copy(alpha = alpha),
            petals = ornament.petals.coerceIn(3, 12),
            rotation = ornament.rotation,
            ring = ornament.ring,
        )
    }
}

/**
 * Una flor de petalos redondos alrededor de un centro. Con [ring] solo se dibuja
 * el contorno, que es la flor grande que decora sin tapar el texto.
 */
private fun DrawScope.drawFlower(
    center: Offset,
    radius: Float,
    petalColor: Color,
    centerColor: Color?,
    outlineColor: Color?,
    petals: Int,
    rotation: Float,
    ring: Boolean = false,
) {
    val petalRadius = radius * 0.42f
    val distance = radius - petalRadius * 0.6f
    val strokeWidth = (radius * 0.1f).coerceAtLeast(1f)
    for (i in 0 until petals) {
        val angle = (rotation + i * 360f / petals) * PI.toFloat() / 180f
        val cx = center.x + distance * cos(angle)
        val cy = center.y + distance * sin(angle)
        rotate(degrees = rotation + i * 360f / petals, pivot = Offset(cx, cy)) {
            drawOval(
                color = if (ring) (outlineColor ?: petalColor) else petalColor,
                topLeft = Offset(cx - petalRadius, cy - petalRadius * 0.68f),
                size = Size(petalRadius * 2f, petalRadius * 1.36f),
                style = if (ring) Stroke(width = strokeWidth) else androidx.compose.ui.graphics.drawscope.Fill,
            )
        }
    }
    centerColor?.let { drawCircle(color = it, radius = radius * 0.2f, center = center) }
}

private fun DrawScope.drawBulbs(bulbs: ArtBulbs, w: Float, h: Float, unit: Float) {
    val color = parseHexColor(bulbs.color) ?: return
    val alpha = bulbs.alpha.coerceIn(0f, 1f)
    val inset = (bulbs.inset * unit).coerceAtLeast(1f)
    val spacing = (bulbs.spacing * unit).coerceAtLeast(4f)
    val radius = (bulbs.size * unit).coerceAtLeast(1f)
    val vertical = bulbs.side.trim().lowercase().let { it == "left" || it == "right" }
    val available = (if (vertical) h else w) - inset * 2f
    if (available <= 0f) return
    // Cuantas caben, en vez de cuantas se piden: la tira no se sale del borde.
    val count = (available / spacing).toInt().coerceAtLeast(1) + 1
    val step = if (count == 1) 0f else available / (count - 1)
    val fixed = when (bulbs.side.trim().lowercase()) {
        "right" -> w - inset
        "bottom" -> h - inset
        else -> inset
    }
    for (i in 0 until count) {
        val along = inset + i * step
        val center = if (vertical) Offset(fixed, along) else Offset(along, fixed)
        if (bulbs.glow) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = alpha * 0.5f), Color.Transparent),
                    center = center,
                    radius = radius * 3.2f,
                ),
                radius = radius * 3.2f,
                center = center,
            )
        }
        drawCircle(color = color.copy(alpha = alpha), radius = radius, center = center)
    }
}

private fun DrawScope.drawGrain(grain: ArtGrain, w: Float, h: Float) {
    val alpha = grain.alpha.coerceIn(0f, 1f)
    if (alpha <= 0f) return
    val count = ((w * h / 100_000f) * grain.density).toInt().coerceIn(0, 6000)
    if (count == 0) return
    // Ruido determinista: el mismo tema se ve igual en cada arranque, y no
    // cuesta memoria guardar una lista de puntos.
    var state = (grain.seed * 2654435761L) and 0xFFFFFFFFL
    repeat(count) {
        state = (state * 1664525L + 1013904223L) and 0xFFFFFFFFL
        val x = (state ushr 8).toFloat() / 16777216f * w
        state = (state * 1664525L + 1013904223L) and 0xFFFFFFFFL
        val y = (state ushr 8).toFloat() / 16777216f * h
        drawCircle(
            color = Color.White.copy(alpha = alpha),
            radius = 0.7f,
            center = Offset(x, y),
        )
    }
}

/**
 * La capa de arte como fondo de una pantalla. Si el tema no trae arte no pinta
 * nada, asi que las pantallas que ya existian no cambian.
 */
@Composable
fun ThemeArtBackground(art: ThemeArt?, background: Color, modifier: Modifier = Modifier) {
    if (art == null || art.isBlank()) return
    Canvas(modifier.fillMaxSize()) {
        drawThemeArt(art, fallbackBackground = background)
    }
}
