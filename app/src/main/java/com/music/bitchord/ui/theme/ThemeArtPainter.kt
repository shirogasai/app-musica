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
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.music.bitchord.themes.ArtOp
import com.music.bitchord.themes.ThemeArt
import com.music.bitchord.themes.buildArtOps
import com.music.bitchord.themes.isBlank

/**
 * Pinta el bloque `art` de un tema.
 *
 * Aca no hay geometria: la decide [buildArtOps], que no depende de Compose. Este
 * archivo solo traduce cada figura a la llamada de dibujo que le corresponde.
 * Por eso el test que renderiza a PNG (que recorre la misma lista de figuras con
 * otro dibujante) prueba lo que la app pinta de verdad, y no una maqueta hecha
 * aparte.
 *
 * Se usa en dos lugares: la galeria lo pinta en miniatura, y la app lo pinta
 * detras de todo en la capa de fondo que ya existia.
 */
fun DrawScope.drawThemeArt(art: ThemeArt, fallbackBackground: Color = Color.Transparent) {
    if (size.width <= 0f || size.height <= 0f) return
    if (fallbackBackground != Color.Transparent) drawRect(color = fallbackBackground)
    buildArtOps(art, size.width, size.height).forEach { op -> drawArtOp(op) }
}

private fun DrawScope.drawArtOp(op: ArtOp) {
    when (op) {
        is ArtOp.LinearFill -> drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(op.from), Color(op.to)),
                start = Offset(op.startX, op.startY),
                end = Offset(op.endX, op.endY),
            ),
        )

        is ArtOp.Glow -> {
            val center = Offset(op.cx, op.cy)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(op.color), Color.Transparent),
                    center = center,
                    radius = op.radius,
                ),
                radius = op.radius,
                center = center,
            )
        }

        is ArtOp.Polygon -> {
            val points = op.points
            if (points.size >= 6) {
                val path = Path()
                path.moveTo(points[0], points[1])
                var i = 2
                while (i + 1 < points.size) {
                    path.lineTo(points[i], points[i + 1])
                    i += 2
                }
                path.close()
                drawPath(path = path, color = Color(op.color))
            }
        }

        is ArtOp.Circle -> {
            val center = Offset(op.cx, op.cy)
            if (op.strokeWidth > 0f) {
                drawCircle(
                    color = Color(op.color),
                    radius = op.radius,
                    center = center,
                    style = Stroke(width = op.strokeWidth),
                )
            } else {
                drawCircle(color = Color(op.color), radius = op.radius, center = center)
            }
        }

        is ArtOp.Oval -> {
            val center = Offset(op.cx, op.cy)
            rotate(degrees = op.rotationDeg, pivot = center) {
                drawOval(
                    color = Color(op.color),
                    topLeft = Offset(op.cx - op.rx, op.cy - op.ry),
                    size = Size(op.rx * 2f, op.ry * 2f),
                    style = if (op.strokeWidth > 0f) Stroke(width = op.strokeWidth) else Fill,
                )
            }
        }

        is ArtOp.Line -> drawLine(
            color = Color(op.color),
            start = Offset(op.x0, op.y0),
            end = Offset(op.x1, op.y1),
            strokeWidth = op.width,
        )

        is ArtOp.StrokeRect -> drawRect(
            color = Color(op.color),
            topLeft = Offset(op.left, op.top),
            size = Size((op.right - op.left).coerceAtLeast(0f), (op.bottom - op.top).coerceAtLeast(0f)),
            style = Stroke(width = op.width),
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
