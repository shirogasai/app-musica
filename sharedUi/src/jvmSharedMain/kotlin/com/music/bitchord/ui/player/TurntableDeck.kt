package com.music.bitchord.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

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
    /** Las texturas de la app por nombre (madera, metal). Sin ellas, color plano. */
    texture: (String) -> ImageBitmap? = { null },
) {
    Canvas(modifier) {
        val figures = Turntable.figures(
            width = size.width,
            height = size.height,
            state = Turntable.State(spin = spin, crateFront = crateFront),
        )
        figures.forEach { figure ->
            when (figure) {
                is Turntable.Figure.Disc -> {
                    val imagen = figure.texture?.let(texture)
                    if (imagen != null) {
                        val centro = Offset(figure.cx, figure.cy)
                        val r = figure.radius
                        clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(centro, r)) }) {
                            drawImage(
                                image = imagen,
                                dstOffset = IntOffset((centro.x - r).toInt(), (centro.y - r).toInt()),
                                dstSize = IntSize((r * 2).toInt(), (r * 2).toInt()),
                            )
                        }
                        drawCircle(
                            color = Color(figure.color),
                            radius = r,
                            center = centro,
                        )
                    } else {
                        drawCircle(
                            color = Color(figure.color),
                            radius = figure.radius,
                            center = Offset(figure.cx, figure.cy),
                        )
                    }
                }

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

                is Turntable.Figure.Plate -> {
                    val imagen = figure.texture?.let(texture)
                    val esquina = androidx.compose.ui.geometry.CornerRadius(figure.corner, figure.corner)
                    val tamano = androidx.compose.ui.geometry.Size(
                        figure.right - figure.left,
                        figure.bottom - figure.top,
                    )
                    if (imagen != null) {
                        val forma = Path().apply {
                            addRoundRect(
                                androidx.compose.ui.geometry.RoundRect(
                                    left = figure.left,
                                    top = figure.top,
                                    right = figure.right,
                                    bottom = figure.bottom,
                                    topLeftCornerRadius = esquina,
                                    topRightCornerRadius = esquina,
                                    bottomRightCornerRadius = esquina,
                                    bottomLeftCornerRadius = esquina,
                                ),
                            )
                        }
                        clipPath(forma) {
                            drawImage(
                                image = imagen,
                                dstOffset = IntOffset(figure.left.toInt(), figure.top.toInt()),
                                dstSize = IntSize(tamano.width.toInt(), tamano.height.toInt()),
                            )
                        }
                    }
                    // El color va encima de la textura como velo, o solo si no
                    // hay textura.
                    drawRoundRect(
                        color = Color(figure.color),
                        topLeft = Offset(figure.left, figure.top),
                        size = tamano,
                        cornerRadius = esquina,
                    )
                }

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
