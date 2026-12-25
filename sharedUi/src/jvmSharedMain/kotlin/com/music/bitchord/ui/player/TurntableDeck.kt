package com.music.bitchord.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * El tocadiscos dibujado en pantalla.
 *
 * No decide nada: pide las figuras a [Turntable] y las pinta. Todo lo que se
 * ve aca sale de esa lista, la misma que el test vuelca a JSON para mirarla
 * sin instalar la app.
 *
 * [spin] es la vuelta del disco en 0..1 y [crateFront] cual de las seis fundas
 * esta adelante.
 */
@Composable
fun TurntableDeck(
    modifier: Modifier = Modifier,
    spin: Float = 0f,
    crateFront: Int = 0,
) {
    Canvas(modifier) {
        val figures = Turntable.figures(
            width = size.width,
            height = size.height,
            state = Turntable.State(spin = spin, crateFront = crateFront),
        )
        figures.forEach { figure ->
            when (figure) {
                is Turntable.Figure.Disc -> drawCircle(
                    color = Color(figure.color),
                    radius = figure.radius,
                    center = Offset(figure.cx, figure.cy),
                )

                is Turntable.Figure.Dot -> drawCircle(
                    color = Color(figure.color),
                    radius = figure.radius,
                    center = Offset(figure.cx, figure.cy),
                )

                is Turntable.Figure.Glow -> drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(figure.color), Color.Transparent),
                        center = Offset(figure.cx, figure.cy),
                        radius = figure.radius,
                    ),
                    radius = figure.radius,
                    center = Offset(figure.cx, figure.cy),
                )

                is Turntable.Figure.Plate -> drawRoundRect(
                    color = Color(figure.color),
                    topLeft = Offset(figure.left, figure.top),
                    size = androidx.compose.ui.geometry.Size(
                        figure.right - figure.left,
                        figure.bottom - figure.top,
                    ),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(figure.corner, figure.corner),
                )

                is Turntable.Figure.Ring -> drawCircle(
                    color = Color(figure.color),
                    radius = figure.radius,
                    center = Offset(figure.cx, figure.cy),
                    style = Stroke(width = figure.width),
                )

                is Turntable.Figure.Bar -> drawLine(
                    color = Color(figure.color),
                    start = Offset(figure.x0, figure.y0),
                    end = Offset(figure.x1, figure.y1),
                    strokeWidth = figure.width,
                )

                is Turntable.Figure.Sleeve -> {
                    val points = figure.points
                    val path = Path()
                    if (points.size >= 4) {
                        path.moveTo(points[0], points[1])
                        var i = 2
                        while (i + 1 < points.size) {
                            path.lineTo(points[i], points[i + 1])
                            i += 2
                        }
                        path.close()
                        drawPath(path = path, color = Color(figure.color))
                    }
                }
            }
        }
    }
}
