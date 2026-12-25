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
                            val lado = (r * 2).toInt()
                            val origen = cubrir(imagen.width, imagen.height, lado, lado)
                            drawImage(
                                image = imagen,
                                srcOffset = IntOffset(origen[0], origen[1]),
                                srcSize = IntSize(origen[2], origen[3]),
                                dstOffset = IntOffset((centro.x - r).toInt(), (centro.y - r).toInt()),
                                dstSize = IntSize(lado, lado),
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

                is Turntable.Figure.Sheen -> {
                    // La franja de luz va recortada al disco: el degradado
                    // empieza y termina fuera del circulo y el circulo lo corta.
                    val ang = Math.toRadians(figure.angle.toDouble())
                    val ux = kotlin.math.cos(ang).toFloat()
                    val uy = kotlin.math.sin(ang).toFloat()
                    val centro = Offset(figure.cx, figure.cy)
                    val r = figure.radius
                    drawCircle(
                        // Dos franjas simetricas: la luz sobre el vinilo se
                        // ve a los costados, no en el medio del disco.
                        brush = Brush.linearGradient(
                            colorStops = arrayOf(
                                0f to Color.Transparent,
                                0.13f to Color.Transparent,
                                0.23f to Color(figure.color),
                                0.33f to Color.Transparent,
                                0.67f to Color.Transparent,
                                0.77f to Color(figure.color),
                                0.87f to Color.Transparent,
                                1f to Color.Transparent,
                            ),
                            start = Offset(centro.x - ux * r, centro.y - uy * r),
                            end = Offset(centro.x + ux * r, centro.y + uy * r),
                        ),
                        radius = r,
                        center = centro,
                    )
                }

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
                            val origen = cubrir(
                                imagen.width,
                                imagen.height,
                                tamano.width.toInt(),
                                tamano.height.toInt(),
                            )
                            drawImage(
                                image = imagen,
                                srcOffset = IntOffset(origen[0], origen[1]),
                                srcSize = IntSize(origen[2], origen[3]),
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

/**
 * El recorte de la textura para cubrir una caja sin deformarla: devuelve
 * izquierda, arriba, ancho y alto de la parte de la imagen que se usa. Es la
 * misma cuenta que hace el render de Python, para que la prueba y el telefono
 * muestren la misma madera.
 */
private fun cubrir(imagenAncho: Int, imagenAlto: Int, cajaAncho: Int, cajaAlto: Int): IntArray {
    if (imagenAncho <= 0 || imagenAlto <= 0 || cajaAncho <= 0 || cajaAlto <= 0) {
        return intArrayOf(0, 0, maxOf(1, imagenAncho), maxOf(1, imagenAlto))
    }
    val escala = maxOf(cajaAncho.toFloat() / imagenAncho, cajaAlto.toFloat() / imagenAlto)
    val ancho = (cajaAncho / escala).toInt().coerceIn(1, imagenAncho)
    val alto = (cajaAlto / escala).toInt().coerceIn(1, imagenAlto)
    return intArrayOf((imagenAncho - ancho) / 2, (imagenAlto - alto) / 2, ancho, alto)
}
